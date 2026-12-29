package app.riynkk.repostudio.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.riynkk.repostudio.data.DeviceCodeResponse
import app.riynkk.repostudio.data.DevicePollResult
import app.riynkk.repostudio.data.GitHubDeviceAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.theme.StudioColors

@Composable
fun AboutScreen(
    hasSavedToken: Boolean,
    onReplaySplash: () -> Unit, // kept for signature compatibility; button removed per UX feedback
    onClearToken: () -> Unit,
    onSaveOAuthToken: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var oauthClientId by remember { mutableStateOf("") }
    var deviceCode by remember { mutableStateOf<DeviceCodeResponse?>(null) }
    var authStatus by remember { mutableStateOf<String?>(null) }
    var isPollingAuth by remember { mutableStateOf(false) }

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
                            .size(74.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Indigo))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = StudioColors.DarkOnAccent,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("RepoStudio", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x2238BDF8))
                            .border(1.dp, StudioColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("v2.1.0 · Android Native", fontSize = 11.sp, color = StudioColors.Cyan, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Studio mobile untuk mengedit repository GitHub & arsip ZIP secara aman: pratinjau aset real-time, rebranding multi-pemetaan, editor kode, sinkronisasi Git Blob SHA, dan GitHub Actions.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        item {
            GlassCard {
                Text("Fitur Utama", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureTile(Icons.Rounded.Code, "Editor Kode", "Syntax, Find/Replace, Undo", Modifier.weight(1f))
                    FeatureTile(Icons.Rounded.Palette, "Asset & Studio", "Pratinjau PNG, GIF, XML", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureTile(Icons.Rounded.Sync, "Git Sync Aman", "Konflik per file & 1 commit", Modifier.weight(1f))
                    FeatureTile(Icons.Rounded.Lock, "ZIP & Token", "Zip Slip guard & Keystore", Modifier.weight(1f))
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
                SpecRow("Keamanan Token", "EncryptedSharedPreferences")
            }
        }

        item {
            GlassCard {
                Text("Login GitHub (Device Flow · seperti CLI)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Masuk lewat browser tanpa copy-paste PAT manual. Masukkan Client ID OAuth App GitHub milikmu (aktifkan Device Flow di github.com/settings/developers).",
                    fontSize = 10.sp,
                    color = StudioColors.TextMuted,
                    lineHeight = 14.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = oauthClientId,
                    onValueChange = { oauthClientId = it },
                    label = { Text("OAuth App Client ID", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioColors.Cyan,
                        unfocusedBorderColor = StudioColors.Border,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary,
                        focusedContainerColor = Color(0xFF0E131E),
                        unfocusedContainerColor = Color(0xFF0E131E)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(StudioColors.Cyan, StudioColors.Indigo)))
                        .clickable(enabled = !isPollingAuth) {
                            val cid = oauthClientId.trim()
                            if (cid.isEmpty()) {
                                authStatus = "Isi OAuth App Client ID terlebih dahulu."
                                return@clickable
                            }
                            scope.launch {
                                try {
                                    isPollingAuth = true
                                    authStatus = "Meminta kode login ke GitHub..."
                                    val dc = GitHubDeviceAuth.requestDeviceCode(cid)
                                    deviceCode = dc
                                    authStatus = "Buka browser, masukkan kode di bawah, lalu tunggu persetujuan."
                                    var interval = dc.intervalSec
                                    val deadline = System.currentTimeMillis() + (dc.expiresInSec * 1000L)
                                    while (System.currentTimeMillis() < deadline && isPollingAuth) {
                                        delay(interval * 1000L)
                                        when (val res = GitHubDeviceAuth.pollAccessToken(cid, dc.deviceCode, interval)) {
                                            is DevicePollResult.Success -> {
                                                onSaveOAuthToken(res.accessToken)
                                                authStatus = "Berhasil terhubung ke GitHub!"
                                                deviceCode = null
                                                isPollingAuth = false
                                                break
                                            }
                                            is DevicePollResult.Pending -> Unit
                                            is DevicePollResult.SlowDown -> interval = res.newIntervalSec
                                            is DevicePollResult.Error -> {
                                                authStatus = res.message
                                                isPollingAuth = false
                                                break
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    authStatus = e.message ?: "Gagal memulai login GitHub."
                                    isPollingAuth = false
                                }
                            }
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPollingAuth) "Menunggu Otorisasi Browser..." else "Minta Kode Login GitHub",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.DarkOnAccent
                    )
                }
                deviceCode?.let { dc ->
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E131E))
                            .border(1.dp, StudioColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("KODE PERANGKAT", fontSize = 9.sp, color = StudioColors.TextMuted)
                            Text(dc.userCode, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, color = StudioColors.Cyan)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.SurfaceElevated)
                                    .clickable {
                                        clipboard.setText(AnnotatedString(dc.userCode))
                                        Toast.makeText(ctx, "Kode disalin", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("Salin", fontSize = 11.sp, color = StudioColors.Cyan, fontWeight = FontWeight.Bold) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.Cyan)
                                    .clickable {
                                        try {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dc.verificationUri)))
                                        } catch (_: Exception) {
                                            Toast.makeText(ctx, "Tidak dapat membuka browser", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("Buka", fontSize = 11.sp, color = StudioColors.DarkOnAccent, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                authStatus?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(msg, fontSize = 10.sp, color = if (msg.startsWith("Berhasil")) StudioColors.Emerald else StudioColors.TextMuted)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.Surface)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                        .clickable {
                            val info = "RepoStudio v2.1.0 | Kotlin 2.0.21 | Compose M3 | API ${android.os.Build.VERSION.SDK_INT}"
                            clipboard.setText(AnnotatedString(info))
                            Toast.makeText(ctx, "Info versi disalin", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Info", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.Surface)
                        .border(1.dp, StudioColors.Rose.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onClearToken)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = StudioColors.Rose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hasSavedToken) "Hapus Token" else "Token Kosong", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (hasSavedToken) StudioColors.Rose else StudioColors.TextDim)
                }
            }
        }
    }
}

@Composable
private fun FeatureTile(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E131E))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Icon(icon, null, tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
        Text(subtitle, fontSize = 9.sp, color = StudioColors.TextMuted, lineHeight = 12.sp)
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 11.sp, color = StudioColors.TextMuted)
        Text(value, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
    }
}
