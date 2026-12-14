package com.nasaki.pc

import android.app.ActivityManager
import android.hardware.display.DisplayManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DiagnosticSurface = Color(0xFF16161D)

@Composable
fun DeviceDiagnosticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
    val totalRamGb = memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
    val availableRamGb = memoryInfo.availMem / (1024.0 * 1024.0 * 1024.0)
    val vulkanVersion = context.packageManager.systemAvailableFeatures
        .firstOrNull { it.name == "android.hardware.vulkan.version" }?.version ?: 0
    val vulkanLevel = context.packageManager.systemAvailableFeatures
        .firstOrNull { it.name == "android.hardware.vulkan.level" }?.version ?: 0
    val glesVersion = context.packageManager.systemAvailableFeatures
        .firstOrNull { it.name == "android.hardware.opengles.aep" }?.version ?: 0
    val hasVulkan = context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
    val nativeVulkanReport = remember { GraphicsProbe.inspect() }
    val presentationDisplays = remember(context) {
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).map { display ->
            "${display.name} • ${display.mode.physicalWidth}×${display.mode.physicalHeight}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "‹  BACK",
            color = Color(0xFFB7B7C0),
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
        )
        Text("DEVICE DIAGNOSTICS", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Hardware profile", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        DiagnosticRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
        DiagnosticRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        DiagnosticRow("CPU architecture", Build.SUPPORTED_ABIS.joinToString())
        DiagnosticRow("Available CPU cores", Runtime.getRuntime().availableProcessors().toString())
        DiagnosticRow("Total RAM", String.format("%.2f GB", totalRamGb))
        DiagnosticRow("Available RAM", String.format("%.2f GB", availableRamGb))
        Spacer(Modifier.height(8.dp))
        Text("EXTERNAL DISPLAY ROUTES", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        DiagnosticRow("Presentation displays", presentationDisplays.size.toString())
        presentationDisplays.forEachIndexed { index, display -> DiagnosticRow("Display ${index + 1}", display) }
        if (presentationDisplays.isEmpty()) {
            DiagnosticRow("Current state", "NO SECONDARY DISPLAY EXPOSED")
        }
        Text("This lists secondary displays currently exposed to Android. A Chromecast screen-mirroring route may mirror the phone without exposing an app-specific presentation display.", color = Color(0xFF9999A3), fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(8.dp))
        Text("ANDROID GRAPHICS FLAGS", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        DiagnosticRow("Vulkan hardware feature", if (hasVulkan) "AVAILABLE" else "NOT REPORTED")
        DiagnosticRow("Vulkan version code", if (vulkanVersion > 0) vulkanVersion.toString() else "NOT REPORTED")
        DiagnosticRow("Vulkan level code", if (vulkanLevel > 0) vulkanLevel.toString() else "NOT REPORTED")
        DiagnosticRow("OpenGL ES AEP", if (glesVersion > 0) "SUPPORTED" else "NOT REPORTED")
        Spacer(Modifier.height(8.dp))
        Text("NATIVE VULKAN DRIVER REPORT", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        Text(
            nativeVulkanReport,
            modifier = Modifier.fillMaxWidth()
                .background(DiagnosticSurface, RoundedCornerShape(12.dp))
                .padding(14.dp),
            color = Color(0xFFD5D5DC),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Text(
            "The native probe calls the Android Vulkan loader and enumerates the physical GPU, driver-reported API version, device extensions, queue families and device-local memory heaps. This is not a DXVK compatibility test or a Windows-game benchmark.",
            color = Color(0xFF9999A3),
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DiagnosticSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 15.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFB7B7C0), fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
