package com.nasaki.pc

import android.app.Activity
import android.app.Presentation
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Renders a separate NASAKI presentation only when Android exposes a secondary
 * display. Ordinary Chromecast screen mirroring may not expose one.
 */
class NasakiExternalDisplayController(private val activity: Activity) {
    private val displayManager =
        activity.getSystemService(android.content.Context.DISPLAY_SERVICE) as DisplayManager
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        fun text(
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ) = TextView(context).apply {
            this.text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 10, 13))
            setPadding(dp(36), dp(28), dp(36), dp(24))
            gravity = Gravity.CENTER_VERTICAL
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("NASAKI OS", 20f, Color.WHITE, true))
        brand.addView(text("EXTERNAL WORKSPACE", 10f, Color.LTGRAY))
        header.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(text("LOCAL SESSION", 11f, Color.rgb(185, 229, 200), true))
        root.addView(header)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(54), 0, dp(54))
        }
        content.addView(text("Your desktop display", 34f, Color.WHITE))
        val description = text(
            "NASAKI is rendering on an Android presentation display.",
            15f,
            Color.LTGRAY
        )
        description.setPadding(0, dp(12), 0, dp(24))
        content.addView(description)

        val tiles = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fun addTile(title: String, subtitle: String) {
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.rgb(23, 25, 31))
                setPadding(dp(18), dp(18), dp(18), dp(18))
                addView(text(title, 13f, Color.WHITE, true))
                val sub = text(subtitle, 11f, Color.LTGRAY)
                sub.setPadding(0, dp(8), 0, 0)
                addView(sub)
            }
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            params.setMargins(0, 0, dp(12), 0)
            tiles.addView(tile, params)
        }
        addTile("MY FILES", "Local workspace")
        addTile("RUNTIME", "Linux environment pending")
        addTile("BROWSER", "Android WebView")
        content.addView(tiles)
        root.addView(content, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        root.addView(text(
            "This is a secondary-display shell. A Linux desktop and PC games are not running yet.",
            11f,
            Color.GRAY
        ))
        setContentView(root)
    }
}
