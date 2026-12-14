package com.nasaki.pc

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import java.io.File

data class RuntimeSnapshot(
    val supportedAbis: List<String>,
    val arm64Supported: Boolean,
    val totalRamGb: Double,
    val freeStorageGb: Double,
    val workspaceReady: Boolean,
    val linuxWorkspaceReady: Boolean,
    val linuxRootfsInstalled: Boolean,
    val wineInstalled: Boolean,
    val box64Installed: Boolean,
    val graphicsBridgeInstalled: Boolean
)

object RuntimeEnvironment {
    private val workspaceFolders = listOf(
        "runtime", "runtime/wine", "runtime/box64", "runtime/graphics",
        "linux", "linux/rootfs", "linux/home", "linux/tmp",
        "linux/staging", "linux/manifests", "linux/backups",
        "games", "profiles", "logs", "cache"
    )

    private val linuxFolders = listOf(
        "linux", "linux/rootfs", "linux/home", "linux/tmp",
        "linux/staging", "linux/manifests", "linux/backups"
    )

    fun workspaceRoot(context: Context): File =
        File(context.filesDir, "nasaki-pc")

    fun prepareWorkspace(context: Context): Boolean {
        val root = workspaceRoot(context)
        return workspaceFolders.all { relativePath ->
            File(root, relativePath).let { folder ->
                (folder.exists() || folder.mkdirs()) && folder.isDirectory
            }
        }
    }

    fun inspect(context: Context): RuntimeSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val stat = StatFs(context.filesDir.absolutePath)
        val root = workspaceRoot(context)
        val abis = Build.SUPPORTED_ABIS.toList()
        val totalRam = memory.totalMem / (1024.0 * 1024.0 * 1024.0)
        val freeStorage = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)

        return RuntimeSnapshot(
            supportedAbis = abis,
            arm64Supported = abis.any { it == "arm64-v8a" },
            totalRamGb = totalRam,
            freeStorageGb = freeStorage,
            workspaceReady = workspaceFolders.all { File(root, it).isDirectory },
            linuxWorkspaceReady = linuxFolders.all { File(root, it).isDirectory },
            // Only a future verified installer may create this marker after rootfs validation.
            linuxRootfsInstalled = File(root, "linux/rootfs/.nasaki-rootfs-ready").isFile,
            wineInstalled = File(root, "runtime/wine/bin/wine").let { it.isFile && it.canExecute() },
            box64Installed = File(root, "runtime/box64/box64").let { it.isFile && it.canExecute() },
            graphicsBridgeInstalled = File(root, "runtime/graphics/bridge-ready").isFile
        )
    }
}
