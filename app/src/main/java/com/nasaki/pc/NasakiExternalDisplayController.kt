package com.nasaki.pc

import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.setContent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Renders a separate NASAKI presentation only when Android exposes a secondary
 * display. Ordinary Chromecast screen mirroring may not expose one.
 */
class NasakiExternalDisplayController(private val activity: Activity) {
    private val displayManager =
        activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val presentations = mutableMapOf<Int, NasakiDesktopPresentation>()
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    fun start() {
        if (!listening) {
            displayManager.registerDisplayListener(listener, handler)
            listening = true
        }
        refresh()
    }

    fun stop() {
        if (listening) {
            displayManager.unregisterDisplayListener(listener)
            listening = false
        }
        presentations.values.forEach { runCatching { it.dismiss() } }
        presentations.clear()
    }

    private fun refresh() {
        val available = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .associateBy { it.displayId }

        presentations.keys.toList().filter { it !in available.keys }.forEach { id ->
            presentations.remove(id)?.let { runCatching { it.dismiss() } }
        }

        available.forEach { (id, display) ->
            if (presentations[id] == null) {
                runCatching {
                    NasakiDesktopPresentation(activity, display).also { presentation ->
                        presentation.show()
                        presentations[id] = presentation
                    }
                }
            }
        }
    }
}

private class NasakiDesktopPresentation(
    activity: Activity,
    display: Display
) : Presentation(activity, display) {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setContent {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090A0D)) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(36.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("NASAKI OS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                                Text("EXTERNAL WORKSPACE", color = Color(0xFF9A9EAA), fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Text("LOCAL SESSION", color = Color(0xFFB9E5C8), fontSize = 11.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Your desktop display", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                            Text("NASAKI is rendering on an Android presentation display.", color = Color(0xFFB7BAC4), fontSize = 15.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                ExternalAppTile("MY FILES", "Local workspace")
                                ExternalAppTile("RUNTIME", "Linux environment pending")
                                ExternalAppTile("BROWSER", "Android WebView")
                            }
                        }
                        Text(
                            "This is a secondary-display shell. It does not yet mean a Linux desktop or PC games are running.",
                            color = Color(0xFF777D89),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
        setContentView(composeView)
    }
}

@androidx.compose.runtime.Composable
private fun ExternalAppTile(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .background(Color(0xFF17191F), RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color(0xFF9A9EAA), fontSize = 11.sp)
    }
}
