package com.nasaki.pc

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

data class LinuxRuntimeStatus(
    val available: Boolean,
    val prootExecutable: File,
    val rootfs: File,
    val detail: String
)

data class LinuxCommandResult(
    val started: Boolean,
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val detail: String
)

/**
 * Unprivileged Linux userspace process boundary.
 *
 * This does not create a VM or a new kernel. It can only run after a separately
 * verified PRoot executable and ARM64 root filesystem have been installed.
 */
object LinuxRuntimeEngine {
    private const val ROOTFS_MARKER = ".nasaki-rootfs-ready"

    fun inspect(context: Context): LinuxRuntimeStatus {
        val workspace = RuntimeEnvironment.workspaceRoot(context)
        val proot = File(workspace, "runtime/proot/proot")
        val rootfs = File(workspace, "linux/rootfs")
        val marker = File(rootfs, ROOTFS_MARKER)

        val prootReady = proot.isFile && proot.canExecute()
        val rootfsReady = rootfs.isDirectory && marker.isFile

        val detail = when {
            !prootReady && !rootfsReady ->
                "PRoot executable and validated ARM64 root filesystem are not installed."
            !prootReady ->
                "ARM64 root filesystem is marked ready, but the PRoot executable is missing or not executable."
            !rootfsReady ->
                "PRoot is present, but the ARM64 root filesystem has not passed installation validation."
            else ->
                "Linux userspace prerequisites detected. Run the smoke test on the target device before enabling the terminal."
        }

        return LinuxRuntimeStatus(
            available = prootReady && rootfsReady,
            prootExecutable = proot,
            rootfs = rootfs,
            detail = detail
        )
    }

    fun runArchitectureSmokeTest(context: Context): LinuxCommandResult {
        val status = inspect(context)
        if (!status.available) {
            return LinuxCommandResult(
                started = false,
                exitCode = null,
                stdout = "",
                stderr = "",
                detail = status.detail
            )
        }

        return try {
            val process = ProcessBuilder(
                status.prootExecutable.absolutePath,
                "-r", status.rootfs.absolutePath,
                "-w", "/",
                "/usr/bin/uname", "-m"
            )
                .directory(RuntimeEnvironment.workspaceRoot(context))
                .redirectErrorStream(false)
                .start()

            val finished = process.waitFor(8, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return LinuxCommandResult(
                    started = true,
                    exitCode = null,
                    stdout = "",
                    stderr = "",
                    detail = "Linux architecture smoke test timed out."
                )
            }

            val stdout = process.inputStream.bufferedReader().use { it.readText().take(4096) }
            val stderr = process.errorStream.bufferedReader().use { it.readText().take(4096) }
            val exit = process.exitValue()
            val valid = exit == 0 && stdout.trim() in setOf("aarch64", "arm64")

            LinuxCommandResult(
                started = true,
                exitCode = exit,
                stdout = stdout,
                stderr = stderr,
                detail = if (valid) {
                    "ARM64 Linux userspace smoke test passed."
                } else {
                    "Linux process ran, but the architecture check did not pass."
                }
            )
        } catch (error: Exception) {
            LinuxCommandResult(
                started = false,
                exitCode = null,
                stdout = "",
                stderr = "",
                detail = "Could not start Linux smoke test: ${error.javaClass.simpleName}: ${error.message.orEmpty()}"
            )
        }
    }
}
