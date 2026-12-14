package com.nasaki.pc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NasakiBackground = Color(0xFF0B0B0F)
private val NasakiSurface = Color(0xFF16161D)
private val NasakiAccent = Color(0xFFE5E5E5)

class MainActivity : ComponentActivity() {
    private lateinit var externalDisplayController: NasakiExternalDisplayController
    private var desktopSessionRequested = false

    override fun onStart() {
        super.onStart()
        if (desktopSessionRequested && ::externalDisplayController.isInitialized) {
            externalDisplayController.start()
        }
    }

    override fun onStop() {
        if (::externalDisplayController.isInitialized) externalDisplayController.stop()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        externalDisplayController = NasakiExternalDisplayController(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = NasakiBackground,
                    surface = NasakiSurface,
                    primary = NasakiAccent,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                var desktopMode by remember { mutableStateOf(false) }
                var showDiagnostics by remember { mutableStateOf(false) }
                var showContentLibrary by remember { mutableStateOf(false) }
                var showRuntimeCenter by remember { mutableStateOf(false) }
                var showBrowser by remember { mutableStateOf(false) }
                when {
                    showBrowser -> NasakiBrowserScreen(onBack = { showBrowser = false })
                    desktopMode -> NasakiDesktopScreen(
                        onExitDesktop = {
                            desktopSessionRequested = false
                            externalDisplayController.stop()
                            NasakiSessionManager.stop(this@MainActivity)
                            desktopMode = false
                        },
                        onDiagnostics = {
                            desktopSessionRequested = false
                            externalDisplayController.stop()
                            NasakiSessionManager.stop(this@MainActivity)
                            desktopMode = false
                            showDiagnostics = true
                        },
                        onFiles = {
                            desktopSessionRequested = false
                            externalDisplayController.stop()
                            NasakiSessionManager.stop(this@MainActivity)
                            desktopMode = false
                            showContentLibrary = true
                        },
                        onRuntime = {
                            desktopSessionRequested = false
                            externalDisplayController.stop()
                            NasakiSessionManager.stop(this@MainActivity)
                            desktopMode = false
                            showRuntimeCenter = true
                        },
                        onBrowser = {
                            desktopSessionRequested = false
                            externalDisplayController.stop()
                            NasakiSessionManager.stop(this@MainActivity)
                            desktopMode = false
                            showBrowser = true
                        }
                    )
                    showDiagnostics -> DeviceDiagnosticsScreen(onBack = { showDiagnostics = false })
                    showContentLibrary -> ContentLibraryScreen(onBack = { showContentLibrary = false })
                    showRuntimeCenter -> RuntimeCenterScreen(onBack = { showRuntimeCenter = false })
                    else -> NasakiHomeScreen(
                        onDesktop = {
                            val session = NasakiSessionManager.start(this@MainActivity)
                            desktopSessionRequested = session.state == NasakiSessionState.ACTIVE
                            if (desktopSessionRequested) {
                                externalDisplayController.start()
                                desktopMode = true
                            }
                        },
                        onDiagnostics = { showDiagnostics = true },
                        onContentLibrary = { showContentLibrary = true },
                        onRuntimeCenter = { showRuntimeCenter = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun NasakiHomeScreen(
    onDesktop: () -> Unit,
    onDiagnostics: () -> Unit,
    onContentLibrary: () -> Unit,
    onRuntimeCenter: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = NasakiBackground) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("NASAKI", fontSize = 13.sp, letterSpacing = 4.sp, color = Color(0xFF9A9AA3), fontWeight = FontWeight.SemiBold)
                    Text("PC", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text("LOCAL RUNTIME", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Color(0xFF9A9AA3))
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(NasakiSurface, RoundedCornerShape(20.dp)).padding(20.dp)
            ) {
                Text("YOUR PC LIBRARY", fontSize = 11.sp, letterSpacing = 1.6.sp, color = Color(0xFF9A9AA3))
                Spacer(Modifier.height(12.dp))
                Text("Your games.\\nOn your device.", fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Text("The local gaming environment is being built. No cloud streaming.", fontSize = 14.sp, lineHeight = 21.sp, color = Color(0xFFB7B7C0))
            }

            Text("NASAKI OS", fontSize = 11.sp, letterSpacing = 1.6.sp, color = Color(0xFF9A9AA3))
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF202027), RoundedCornerShape(16.dp))
                    .clickable(onClick = onDesktop).padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Enter Desktop Mode", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Turn this phone into a desktop workspace", color = Color(0xFFAAAAB5), fontSize = 12.sp)
                }
                Text("↗", color = Color.White, fontSize = 24.sp)
            }

            Text("SYSTEM TOOLS", fontSize = 11.sp, letterSpacing = 1.6.sp, color = Color(0xFF9A9AA3))
            StatusRow("Runtime center", "OPEN", Modifier.clickable(onClick = onRuntimeCenter))
            StatusRow("Device diagnostics", "OPEN", Modifier.clickable(onClick = onDiagnostics))
            StatusRow("Maps & Mods library", "OPEN", Modifier.clickable(onClick = onContentLibrary))
            StatusRow("Wine / Box64 engine", "NOT INSTALLED")

            Spacer(Modifier.weight(1f))
            Text("NASAKI OS • DESKTOP SHELL PREVIEW 0.6.0", modifier = Modifier.align(Alignment.CenterHorizontally),
                fontSize = 10.sp, letterSpacing = 1.sp, color = Color(0xFF686872))
        }
    }
}

@Composable
private fun StatusRow(label: String, status: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().background(NasakiSurface, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFFD5D5DC))
        Text(status, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold,
            color = if (status == "READY" || status == "OPEN") Color(0xFFB9E5C8) else Color(0xFF9999A3))
    }
}
