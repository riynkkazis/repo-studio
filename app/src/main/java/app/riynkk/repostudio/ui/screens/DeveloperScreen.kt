package app.riynkk.repostudio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.theme.StudioColors

@Composable
fun DeveloperScreen() {
    val context = LocalContext.current

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
        }
    }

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
                            .size(82.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Violet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "RK",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = StudioColors.DarkOnAccent
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("riynkkazis", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Pemilik Repository · Android & Web",
                        fontSize = 12.sp,
                        color = StudioColors.Cyan,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Silakan sesuaikan biodata dan kontak developer di DeveloperScreen.kt sebelum rilis.",
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }
        }

        item {
            GlassCard {
                Text("Tautan Proyek", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    title = "Profil GitHub (@riynkkazis)",
                    subtitle = "github.com/riynkkazis",
                    onClick = { openUrl("https://github.com/riynkkazis") }
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    title = "Repository Studio Web",
                    subtitle = "riynkkazis.github.io/repository-studio/",
                    onClick = { openUrl("https://riynkkazis.github.io/repository-studio/") }
                )
            }
        }
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E131E))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
            Text(subtitle, fontSize = 10.sp, color = StudioColors.TextMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
    }
}
