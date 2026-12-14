package com.nasaki.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.LaunchedEffect
import android.view.InputDevice
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DesktopBg = Color(0xFF090A0D)
private val DesktopPanel = Color(0xFF17191F)
private val DesktopMuted = Color(0xFF9A9EAA)

@Composable
fun NasakiDesktopScreen(
    onExitDesktop: () -> Unit,
    onDiagnostics: () -> Unit,
    onFiles: () -> Unit,
    onRuntime: () -> Unit,
    onBrowser: () -> Unit
) {
    var startOpen by remember { mutableStateOf(false) }
    var activeWindow by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val connectedDevices = remember { InputDevice.getDeviceIds().mapNotNull { InputDevice.getDevice(it) }.filter { !it.isVirtual } }
    val keyboardConnected = connectedDevices.any { (it.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD }
    val mouseConnected = connectedDevices.any { (it.sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE }
    val controllerConnected = connectedDevices.any { (it.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (it.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(modifier = Modifier.fillMaxSize(), color = DesktopBg) {
        Box(modifier = Modifier.fillMaxSize().focusRequester(focusRequester).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val code = event.nativeKeyEvent.keyCode
            when {
                event.isCtrlPressed && code == AndroidKeyEvent.KEYCODE_SPACE -> { startOpen = !startOpen; true }
                code == AndroidKeyEvent.KEYCODE_ESCAPE && startOpen -> { startOpen = false; true }
                event.isCtrlPressed && code == AndroidKeyEvent.KEYCODE_Q -> { onExitDesktop(); true }
                code == AndroidKeyEvent.KEYCODE_BUTTON_B -> { if (startOpen) startOpen = false else activeWindow = null; true }
                code == AndroidKeyEvent.KEYCODE_BUTTON_START -> { startOpen = !startOpen; true }
                code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_BUTTON_A -> { if (startOpen) { startOpen = false; onRuntime() } else startOpen = true; true }
                code == AndroidKeyEvent.KEYCODE_BUTTON_X -> { onFiles(); true }
                code == AndroidKeyEvent.KEYCODE_BUTTON_Y -> { onDiagnostics(); true }
                else -> false
            }
        }.focusable()) {
            Column(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("NASAKI OS", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("DESKTOP ENVIRONMENT", color = DesktopMuted, fontSize = 9.sp, letterSpacing = 2.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("LOCAL • ANDROID HOST", color = DesktopMuted, fontSize = 9.sp)
                        Text("KEY ${if (keyboardConnected) "ON" else "—"}  •  MOUSE ${if (mouseConnected) "ON" else "—"}  •  GAMEPAD ${if (controllerConnected) "ON" else "—"}", color = if (controllerConnected) Color(0xFFB9E5C8) else DesktopMuted, fontSize = 8.sp)
                    }
                }

                Spacer(Modifier.height(30.dp))
                Text("Good evening.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                Text("Your workspace is ready.", color = DesktopMuted, fontSize = 13.sp)
                Spacer(Modifier.height(28.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    DesktopTile("▦", "My Files", "Local storage", Modifier.weight(1f)) { activeWindow = "My Files"; onFiles() }
                    DesktopTile("⌘", "Diagnostics", "Device status", Modifier.weight(1f)) { activeWindow = "Diagnostics"; onDiagnostics() }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    DesktopTile("▣", "Runtime Center", "PC components", Modifier.weight(1f)) { activeWindow = "Runtime Center"; onRuntime() }
                    DesktopTile("◎", "PC Games", "Engine not installed", Modifier.weight(1f)) { activeWindow = "PC Games" }
                }

                DesktopTile("🌐", "Browser", "Browse the web", Modifier.fillMaxWidth()) { onBrowser() }

                Spacer(Modifier.weight(1f))
                Text("NASAKI OS PREVIEW  •  DESKTOP SHELL", color = Color(0xFF666B76), fontSize = 9.sp, letterSpacing = 1.2.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp))
            }

            if (startOpen) {
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 78.dp)
                        .background(DesktopPanel, RoundedCornerShape(20.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("NASAKI", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("My Files", color = Color.White, modifier = Modifier.clickable { startOpen = false; onFiles() })
                    Text("Diagnostics", color = Color.White, modifier = Modifier.clickable { startOpen = false; onDiagnostics() })
                    Text("Runtime Center", color = Color.White, modifier = Modifier.clickable { startOpen = false; onRuntime() })
                    Text("Browser", color = Color.White, modifier = Modifier.clickable { startOpen = false; onBrowser() })
                    Text("Return to Android app", color = Color(0xFFB9E5C8), modifier = Modifier.clickable { startOpen = false; onExitDesktop() })
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0xEE17191F)).padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("◈  NASAKI", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { startOpen = !startOpen })
                Text("Ctrl + Space  •  Start", color = DesktopMuted, fontSize = 10.sp)
                Text("Ctrl + Q  •  Android", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onExitDesktop() })
            }

            if (activeWindow == "PC Games") {
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.88f)
                        .background(DesktopPanel, RoundedCornerShape(18.dp)).padding(20.dp)
                ) {
                    Text("PC GAMES", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("The Windows runtime is not installed yet. This area will become the local PC game library after Wine, Box64 and graphics validation are integrated.",
                        color = DesktopMuted, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(16.dp))
                    Text("CLOSE", color = Color.White, modifier = Modifier.align(Alignment.End).clickable { activeWindow = null })
                }
            }
        }
    }
}

@Composable
private fun DesktopTile(
    icon: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.background(DesktopPanel, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(icon, color = Color.White, fontSize = 23.sp)
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = DesktopMuted, fontSize = 10.sp)
    }
}
