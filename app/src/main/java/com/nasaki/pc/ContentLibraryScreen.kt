package com.nasaki.pc

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream

private val VaultBackground = Color(0xFF0B0B0F)
private val VaultSurface = Color(0xFF16161D)
private val SupportedExtensions = setOf("zip", "pak", "pk3", "wad", "bsp", "map", "7z")

@Composable
fun ContentLibraryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val imported = remember {
        mutableStateListOf<File>().apply {
            val folder = File(context.filesDir, "content-inbox").apply { mkdirs() }
            addAll(folder.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList())
        }
    }
    val status = remember { androidx.compose.runtime.mutableStateOf("Import game maps and mod packages into your private local inbox.") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val result = importContentFile(context, uri)
            if (result.isSuccess) {
                val file = result.getOrNull()
                if (file != null && imported.none { it.name == file.name }) imported.add(0, file)
                status.value = "Imported to local storage. It has not been installed into a game."
            } else {
                status.value = result.exceptionOrNull()?.message ?: "Import failed."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(VaultBackground).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("‹  BACK", color = Color(0xFFB7B7C0), fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp))
        Text("MAPS & MODS", color = Color(0xFF9A9AA3), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Content library", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Keep game maps and mod files together, stored on this phone.", color = Color(0xFFB7B7C0), fontSize = 13.sp, lineHeight = 19.sp)
        Column(
            modifier = Modifier.fillMaxWidth().background(VaultSurface, RoundedCornerShape(16.dp))
                .clickable { picker.launch(arrayOf("*/*")) }.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("+  IMPORT FILE", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("ZIP, PAK, PK3, WAD, BSP, MAP or 7Z", color = Color(0xFF9A9AA3), fontSize = 11.sp)
        }
        Text(status.value, color = Color(0xFFB7B7C0), fontSize = 12.sp, lineHeight = 18.sp)
        Text("LOCAL INBOX  •  ${imported.size} FILES", color = Color(0xFF9A9AA3), fontSize = 10.sp, letterSpacing = 1.5.sp)
        if (imported.isEmpty()) {
            Text("No content imported yet.", color = Color(0xFF777781), fontSize = 13.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(imported, key = { it.name }) { file ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(VaultSurface, RoundedCornerShape(12.dp)).padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(file.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(formatBytes(file.length()), color = Color(0xFF9999A3), fontSize = 10.sp)
                        }
                        Text("IMPORTED", color = Color(0xFFB9E5C8), fontSize = 9.sp, letterSpacing = 1.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text("Safety: imported files are stored only. NASAKI does not extract or install them yet. Each game needs its own verified mod and map installation rules.", color = Color(0xFF777781), fontSize = 11.sp, lineHeight = 16.sp)
    }
}

private fun importContentFile(context: Context, uri: Uri): Result<File> = runCatching {
    val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
    } ?: "imported-content"
    val extension = displayName.substringAfterLast('.', "").lowercase()
    require(extension in SupportedExtensions) {
        "Unsupported file type. Choose ZIP, PAK, PK3, WAD, BSP, MAP or 7Z."
    }
    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
    val folder = File(context.filesDir, "content-inbox").apply { mkdirs() }
    val destination = File(folder, "${System.currentTimeMillis()}_$safeName")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(destination).use { output ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 1024L * 1024L * 1024L) { "File exceeds the 1 GB import limit." }
                output.write(buffer, 0, count)
            }
        }
    } ?: error("Could not open the selected file.")
    destination
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    else -> "$bytes bytes"
}
