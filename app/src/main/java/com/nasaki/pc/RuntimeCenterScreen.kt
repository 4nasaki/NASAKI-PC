package com.nasaki.pc

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val RuntimeBackground = Color(0xFF0B0B0F)
private val RuntimeSurface = Color(0xFF16161D)

@Composable
fun RuntimeCenterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val snapshot = remember { mutableStateOf(RuntimeEnvironment.inspect(context)) }
    val engineStatus = remember { RuntimeEngineProvider.current().inspect(context) }
    val runtimeRefresh = remember { mutableStateOf(0) }
    val linuxStatus = remember(runtimeRefresh.value) { LinuxRuntimeEngine.inspect(context) }
    val prootPayloadAvailable = remember { mutableStateOf(ProotRuntimeInstaller.payloadAvailable(context)) }
    val message = remember { mutableStateOf("Runtime components have not been installed.") }
    val testing = remember { mutableStateOf(false) }
    val installingAlpine = remember { mutableStateOf(false) }
    val installingProot = remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Column(
        modifier = Modifier.fillMaxSize().background(RuntimeBackground)
            .verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Text("‹  BACK", color = Color(0xFFB7B7C0), fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp))
        Text("LOCAL RUNTIME", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Runtime center", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "This screen checks the phone and prepares private folders for future runtime components. It does not install or emulate Windows yet.",
            color = Color(0xFFB7B7C0), fontSize = 13.sp, lineHeight = 19.sp
        )

        Text("DEVICE REQUIREMENTS", color = Color(0xFF9A9AA3), fontSize = 10.sp, letterSpacing = 1.5.sp)
        RuntimeRow("ARM64 support", if (snapshot.value.arm64Supported) "DETECTED" else "NOT FOUND")
        RuntimeRow("Supported ABIs", snapshot.value.supportedAbis.joinToString())
        RuntimeRow("Total RAM", String.format("%.1f GB", snapshot.value.totalRamGb))
        RuntimeRow("Free app storage volume", String.format("%.1f GB", snapshot.value.freeStorageGb))

        Spacer(Modifier.height(3.dp))
        Text("RUNTIME COMPONENTS", color = Color(0xFF9A9AA3), fontSize = 10.sp, letterSpacing = 1.5.sp)
        RuntimeComponentCatalog.components.forEach { component ->
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(RuntimeSurface, RoundedCornerShape(11.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(component.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(component.purpose, color = Color(0xFFB7B7C0), fontSize = 11.sp)
                Text(component.state, color = Color(0xFFE0B86C), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(component.deviceNote, color = Color(0xFF777781), fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
        RuntimeRow("Local workspace", if (snapshot.value.workspaceReady) "PREPARED" else "NOT PREPARED")
        RuntimeRow("Linux workspace", if (snapshot.value.linuxWorkspaceReady) "PREPARED" else "NOT PREPARED")
        RuntimeRow("Linux ARM64 root filesystem", if (snapshot.value.linuxRootfsInstalled) "INSTALLED" else "NOT INSTALLED")
        RuntimeRow("PRoot userspace launcher", if (linuxStatus.prootExecutable.isFile && linuxStatus.prootExecutable.canExecute()) "DETECTED" else "NOT INSTALLED")
        RuntimeRow("Linux process engine", if (linuxStatus.available) "READY FOR DEVICE TEST" else "NOT READY")
        Text(linuxStatus.detail, color = Color(0xFF777781), fontSize = 11.sp, lineHeight = 17.sp)

        Column(
            modifier = Modifier.fillMaxWidth()
                .background(RuntimeSurface, RoundedCornerShape(11.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("ALPINE ARM64 ROOTFS CANDIDATE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            RuntimeRow("Distribution", AlpineRootfsManifest.DISTRIBUTION)
            RuntimeRow("Version / architecture", "${AlpineRootfsManifest.VERSION} / ${AlpineRootfsManifest.ARCHITECTURE}")
            RuntimeRow("Metadata", if (AlpineRootfsManifest.metadataIsValid()) "CHECKED" else "INVALID")
            RuntimeRow("Authenticated SHA-256", if (AlpineRootfsManifest.artifactTrustIsValid()) "VERIFIED" else "NOT VERIFIED")
            RuntimeRow("Install gate", if (AlpineRootfsManifest.isInstallable()) "OPEN" else "LOCKED")
            Text("The archive digest and TAR layout were authenticated and audited in CI. The installer is now available for on-device validation; its first installation and rollback must still be tested on this POCO X8 Pro. PRoot is still required to start Linux.", color = Color(0xFF777781), fontSize = 10.sp, lineHeight = 15.sp)
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .background(RuntimeSurface, RoundedCornerShape(14.dp))
                .clickable(enabled = AlpineRootfsManifest.isInstallable() && !installingAlpine.value) {
                    installingAlpine.value = true
                    message.value = "Preparing Alpine Linux installation…"
                    Thread {
                        val result = AlpineRootfsInstaller.install(context.applicationContext) { progress ->
                            mainHandler.post { message.value = progress }
                        }
                        mainHandler.post {
                            snapshot.value = RuntimeEnvironment.inspect(context)
                            message.value = result.detail
                            installingAlpine.value = false
                        }
                    }.start()
                }
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (installingAlpine.value) "INSTALLING ALPINE LINUX…" else "INSTALL ALPINE ARM64",
                color = if (AlpineRootfsManifest.isInstallable()) Color.White else Color(0xFF777781),
                fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "Downloads the authenticated 3.25.0 rootfs, checks SHA-256, extracts into private staging, validates ARM64 executables, then activates it with rollback protection. PRoot is still needed to start Linux.",
                color = Color(0xFF9A9AA3), fontSize = 11.sp, lineHeight = 16.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .background(RuntimeSurface, RoundedCornerShape(14.dp))
                .clickable(enabled = prootPayloadAvailable.value && !installingProot.value) {
                    installingProot.value = true
                    message.value = "Installing verified PRoot ARM64 runtime…"
                    Thread {
                        val result = ProotRuntimeInstaller.install(context.applicationContext)
                        mainHandler.post {
                            message.value = result.detail
                            installingProot.value = false
                            prootPayloadAvailable.value = ProotRuntimeInstaller.payloadAvailable(context)
                            snapshot.value = RuntimeEnvironment.inspect(context)
                            runtimeRefresh.value += 1
                        }
                    }.start()
                }
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (installingProot.value) "INSTALLING PROOT…" else "INSTALL PROOT ARM64 RUNTIME",
                color = if (prootPayloadAvailable.value) Color.White else Color(0xFF777781),
                fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (prootPayloadAvailable.value) {
                    "The audited PRoot 5.1.107.105 executable, shared libraries and Android loader are bundled in this APK. Install them into NASAKI's private runtime folder."
                } else {
                    "This APK does not include the verified PRoot runtime payload yet. It will appear in the APK built after the PRoot package workflow succeeds."
                },
                color = Color(0xFF9A9AA3), fontSize = 11.sp, lineHeight = 16.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .background(RuntimeSurface, RoundedCornerShape(11.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("PINNED LINUX LAUNCHER SOURCE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            RuntimeRow("PRoot source version", LinuxRuntimeManifest.PROOT_VERSION)
            RuntimeRow("Binary metadata", if (ProotRuntimeManifest.isValid()) "PINNED" else "INVALID")
            RuntimeRow("Payload in this APK", if (prootPayloadAvailable.value) "BUNDLED" else "NOT BUNDLED")
            Text("License: ${LinuxRuntimeManifest.LICENSE}; libtalloc: GPL-3.0", color = Color(0xFFB7B7C0), fontSize = 10.sp)
            Text("Dependencies: ${LinuxRuntimeManifest.REQUIRED_DEPENDENCIES}", color = Color(0xFF9A9AA3), fontSize = 10.sp)
            Text("PRoot uses a separately packaged loader through PROOT_LOADER and private shared libraries through LD_LIBRARY_PATH. Device execution still needs validation.", color = Color(0xFF777781), fontSize = 10.sp, lineHeight = 15.sp)
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .background(RuntimeSurface, RoundedCornerShape(14.dp))
                .clickable(enabled = !testing.value && linuxStatus.available) {
                    testing.value = true
                    message.value = "Running ARM64 Linux smoke test…"
                    Thread {
                        val result = LinuxRuntimeEngine.runArchitectureSmokeTest(context.applicationContext)
                        mainHandler.post {
                            message.value = buildString {
                                append(result.detail)
                                if (result.stdout.isNotBlank()) append("\nOutput: ").append(result.stdout.trim())
                                if (result.stderr.isNotBlank()) append("\nDetails: ").append(result.stderr.trim())
                                result.exitCode?.let { append("\nExit code: ").append(it) }
                            }
                            testing.value = false
                        }
                    }.start()
                }
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (testing.value) "RUNNING LINUX TEST…" else "RUN LINUX ARM64 SMOKE TEST",
                color = if (linuxStatus.available) Color.White else Color(0xFF777781),
                fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "Runs uname -m inside the installed Linux root filesystem. The test stays disabled until both PRoot and a validated rootfs exist.",
                color = Color(0xFF9A9AA3), fontSize = 11.sp
            )
        }

        RuntimeRow("Wine (Windows compatibility)", if (snapshot.value.wineInstalled) "DETECTED" else "NOT INSTALLED")
        RuntimeRow("Box64 (x86_64 translation)", if (snapshot.value.box64Installed) "DETECTED" else "NOT INSTALLED")
        RuntimeRow("Mali graphics bridge", if (snapshot.value.graphicsBridgeInstalled) "DETECTED" else "NOT INSTALLED")
        RuntimeRow("Launch engine", if (engineStatus.available) "AVAILABLE" else "UNAVAILABLE")
        Text(engineStatus.detail, color = Color(0xFF777781), fontSize = 11.sp, lineHeight = 17.sp)

        Column(
            modifier = Modifier.fillMaxWidth().background(RuntimeSurface, RoundedCornerShape(14.dp))
                .clickable {
                    val ready = RuntimeEnvironment.prepareWorkspace(context)
                    snapshot.value = RuntimeEnvironment.inspect(context)
                    message.value = if (ready) {
                        "Local Linux and runtime folders prepared successfully. No Linux distribution or executable was downloaded."
                    } else {
                        "Could not prepare every local folder. Check available storage."
                    }
                }.padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("PREPARE LOCAL WORKSPACE", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Create private folders for Linux rootfs, home, staging, manifests, backups, games, profiles, logs and cache.", color = Color(0xFF9A9AA3), fontSize = 11.sp)
        }
        Text(message.value, color = Color(0xFFB7B7C0), fontSize = 12.sp, lineHeight = 18.sp)
        Text(
            "The Linux root filesystem is not installed yet. These folders are only its private layout; a verified ARM64 distribution, loader, libraries and process launcher are still required. The Windows engine stays disabled until real device tests pass.",
            color = Color(0xFF777781), fontSize = 11.sp, lineHeight = 17.sp
        )
    }
}

@Composable
private fun RuntimeRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().background(RuntimeSurface, RoundedCornerShape(11.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFB7B7C0), fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
