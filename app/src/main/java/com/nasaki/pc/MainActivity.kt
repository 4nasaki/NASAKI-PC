package com.nasaki.pc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                NasakiHomeScreen()
            }
        }
    }
}

@Composable
private fun NasakiHomeScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = NasakiBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NASAKI",
                        fontSize = 13.sp,
                        letterSpacing = 4.sp,
                        color = Color(0xFF9A9AA3),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "PC",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Text(
                    text = "LOCAL RUNTIME",
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = Color(0xFF9A9AA3)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NasakiSurface, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "YOUR PC LIBRARY",
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    color = Color(0xFF9A9AA3)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Your games.\nOn your device.",
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "The local gaming environment is being built. No cloud streaming.",
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = Color(0xFFB7B7C0)
                )
            }

            Text(
                text = "SYSTEM STATUS",
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                color = Color(0xFF9A9AA3)
            )

            StatusRow("Android interface", "READY")
            StatusRow("Device diagnostics", "NEXT")
            StatusRow("Compatibility runtime", "NOT INSTALLED")
            StatusRow("Game library", "COMING SOON")

            Spacer(Modifier.weight(1f))

            Text(
                text = "NASAKI PC  •  EXPERIMENTAL BUILD 0.1.0",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = Color(0xFF686872)
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NasakiSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFFD5D5DC))
        Text(
            status,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold,
            color = if (status == "READY") Color(0xFFB9E5C8) else Color(0xFF9999A3)
        )
    }
}
