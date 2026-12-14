package com.nasaki.pc

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NasakiBrowserScreen(onBack: () -> Unit) {
    var address by remember { mutableStateOf("https://www.google.com") }
    var pageTitle by remember { mutableStateOf("NASAKI Browser") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B0B0F)) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onBack) { Text("Desktop") }
                Button(onClick = { webView?.goBack() }, enabled = webView?.canGoBack() == true) { Text("←") }
                Button(onClick = { webView?.goForward() }, enabled = webView?.canGoForward() == true) { Text("→") }
                Button(onClick = { webView?.reload() }) { Text("↻") }
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search or enter website") },
                trailingIcon = {
                    Button(onClick = {
                        val input = address.trim()
                        val url = when {
                            input.startsWith("https://") || input.startsWith("http://") -> input
                            input.contains(".") && !input.contains(" ") -> "https://$input"
                            else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(input, "UTF-8")
                        }
                        webView?.loadUrl(url)
                    }) { Text("Go") }
                }
            )
            Text(pageTitle, color = Color(0xFFB7B7C0))
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.White, RoundedCornerShape(12.dp)),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.safeBrowsingEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = false
                            override fun onPageFinished(view: WebView, url: String) {
                                address = url
                                pageTitle = view.title ?: url
                            }
                        }
                        webChromeClient = WebChromeClient()
                        loadUrl("https://www.google.com")
                        webView = this
                    }
                },
                update = { webView = it }
            )
        }
    }
}
