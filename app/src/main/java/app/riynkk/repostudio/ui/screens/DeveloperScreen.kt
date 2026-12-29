package app.riynkk.repostudio.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun DeveloperScreen() {
    val context = LocalContext.current
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) {
        avatarBitmap = withContext(Dispatchers.IO) {
            try {
                val conn = (URL("https://github.com/riynkkazis.png?size=240").openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("User-Agent", "RepoStudio-Android")
                }
                try {
                    conn.inputStream.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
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
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Violet)))
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0E131E)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = avatarBitmap,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "devAvatar"
                        ) { bmp ->
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Avatar GitHub riynkkazis",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Developer",
                                    tint = StudioColors.Cyan,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "riynkkazis",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StudioColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x2238BDF8))
                            .border(1.dp, StudioColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Developer",
                            fontSize = 11.sp,
                            color = StudioColors.Cyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Pengembang RepoStudio — workspace mobile untuk mengelola repository GitHub, kode, dan proyek Android langsung dari ponsel.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }

        item {
            GlassCard {
                Text("Kontak", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.AlternateEmail,
                    iconTint = StudioColors.Cyan,
                    title = "Email",
                    subtitle = "riynkkazis@gmail.com",
                    onClick = { openUrl("mailto:riynkkazis@gmail.com") }
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.PhotoCamera,
                    iconTint = StudioColors.Violet,
                    title = "Instagram",
                    subtitle = "@riynkk_",
                    onClick = { openUrl("https://instagram.com/riynkk_") }
                )
            }
        }

        item {
            GlassCard {
                Text("Tautan & Proyek", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.Person,
                    iconTint = StudioColors.Cyan,
                    title = "Profil GitHub (@riynkkazis)",
                    subtitle = "github.com/riynkkazis",
                    onClick = { openUrl("https://github.com/riynkkazis") }
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.Code,
                    iconTint = StudioColors.Indigo,
                    title = "Source Code RepoStudio",
                    subtitle = "github.com/riynkkazis/repo-studio",
                    onClick = { openUrl("https://github.com/riynkkazis/repo-studio") }
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.Language,
                    iconTint = StudioColors.Emerald,
                    title = "Repository Studio Web",
                    subtitle = "riynkkazis.github.io/repository-studio/",
                    onClick = { openUrl("https://riynkkazis.github.io/repository-studio/") }
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(
                    icon = Icons.Rounded.BugReport,
                    iconTint = StudioColors.Amber,
                    title = "Laporkan Bug / Saran Fitur",
                    subtitle = "github.com/riynkkazis/repo-studio/issues",
                    onClick = { openUrl("https://github.com/riynkkazis/repo-studio/issues") }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E131E))
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                        .clickable {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "RepoStudio Android: https://github.com/riynkkazis/repo-studio")
                            }
                            context.startActivity(Intent.createChooser(share, "Bagikan RepoStudio"))
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(StudioColors.Emerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = StudioColors.Emerald, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bagikan Aplikasi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
                        Text("Kirim tautan repository ke teman", fontSize = 10.sp, color = StudioColors.TextMuted)
                    }
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = StudioColors.Emerald, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E131E))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
            Text(subtitle, fontSize = 10.sp, color = StudioColors.TextMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = iconTint, modifier = Modifier.size(15.dp))
    }
}
