package app.riynkk.repostudio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.components.GradientActionButton
import app.riynkk.repostudio.ui.theme.StudioColors

@Composable
fun AboutScreen(
    hasSavedToken: Boolean,
    onReplaySplash: () -> Unit,
    onClearToken: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Indigo))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Code, null, tint = StudioColors.DarkOnAccent, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("RepoStudio", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "v2.0.0 · Build Kotlin Native",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.Cyan
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Workspace mobile untuk membuka repository GitHub maupun arsip ZIP lokal, mengedit kode dengan nomor baris & regex find-replace, melihat diff, mengirim satu commit atomik, dan memicu GitHub Actions build APK.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }
        }

        item {
            GlassCard {
                Text("Spesifikasi Teknis", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                SpecRow("Bahasa", "Kotlin 2.0.21")
                SpecRow("UI Toolkit", "Jetpack Compose Material 3")
                SpecRow("Target SDK", "Android 15 (API 35) · Min API 24")
                SpecRow("Git Engine", "GitHub REST + Git Data API")
                SpecRow("Token Storage", "EncryptedSharedPreferences")
            }
        }

        item {
            GradientActionButton(
                text = "Putar Ulang Flash Screen",
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.fillMaxWidth(),
                onClick = onReplaySplash
            )
        }

        if (hasSavedToken) {
            item {
                GradientActionButton(
                    text = "Hapus Token Tersimpan",
                    icon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onClearToken
                )
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0E131E))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = StudioColors.TextMuted)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
    }
}
