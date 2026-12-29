package app.riynkk.repostudio.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.AppLogEntry
import app.riynkk.repostudio.data.AppLogStore
import app.riynkk.repostudio.data.LogLevel
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.theme.StudioColors
import java.net.URLEncoder

@Composable
fun BugReportScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var noteInput by remember { mutableStateOf("") }
    var filterIdx by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var expandedId by remember { mutableStateOf<Long?>(null) }

    val allLogs = remember(refreshTick) { AppLogStore.getEntries() }
    val errorCount = allLogs.count { it.level == LogLevel.ERROR || it.level == LogLevel.CRASH }
    val filtered = remember(allLogs, filterIdx) {
        when (filterIdx) {
            1 -> allLogs.filter { it.level == LogLevel.ERROR || it.level == LogLevel.CRASH }
            2 -> allLogs.filter { it.level == LogLevel.INFO || it.level == LogLevel.WARN }
            else -> allLogs
        }
    }

    fun openIssueWithReport() {
        val report = AppLogStore.buildReportText(customNote = noteInput)
        val title = URLEncoder.encode("[Bug] Laporan dari RepoStudio Android", "UTF-8")
        val body = URLEncoder.encode(report.take(2800), "UTF-8")
        val url = "https://github.com/riynkkazis/repo-studio/issues/new?title=$title&body=$body"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak dapat membuka browser", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BugReport, null, tint = StudioColors.Amber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Log & Laporan Bug", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                    }
                    Text(
                        text = "${allLogs.size} log · $errorCount error",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (errorCount > 0) StudioColors.Rose else StudioColors.Emerald
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Jelaskan bug yang terjadi (opsional)", fontSize = 11.sp) },
                    minLines = 2,
                    maxLines = 4,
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
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(StudioColors.Cyan, StudioColors.Indigo)))
                        .clickable { openIssueWithReport() }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Kirim ke GitHub Issues",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.DarkOnAccent
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionPill(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Salin",
                        tint = StudioColors.Cyan,
                        modifier = Modifier.weight(1f)
                    ) {
                        val report = AppLogStore.buildReportText(customNote = noteInput)
                        clipboard.setText(AnnotatedString(report))
                        Toast.makeText(context, "Laporan bug disalin", Toast.LENGTH_SHORT).show()
                    }
                    ActionPill(
                        icon = Icons.Rounded.Share,
                        label = "Bagikan",
                        tint = StudioColors.Emerald,
                        modifier = Modifier.weight(1f)
                    ) {
                        val report = AppLogStore.buildReportText(customNote = noteInput)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(share, "Bagikan Laporan Bug"))
                    }
                    ActionPill(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Bersih",
                        tint = StudioColors.Rose,
                        modifier = Modifier.weight(1f)
                    ) {
                        AppLogStore.clear(context)
                        expandedId = null
                        refreshTick++
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Semua", "Error/Crash", "Info/Warn").forEachIndexed { idx, label ->
                    val active = filterIdx == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) StudioColors.Cyan else StudioColors.Surface)
                            .border(1.dp, if (active) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(999.dp))
                            .clickable { filterIdx = idx }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "Belum ada catatan log pada filter ini.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                LogEntryCard(
                    entry = entry,
                    expanded = expandedId == entry.id,
                    onClick = { expandedId = if (expandedId == entry.id) null else entry.id },
                    onCopy = {
                        val txt = buildString {
                            append("[${entry.timestamp}] ${entry.level.label}/${entry.tag}: ${entry.message}")
                            if (!entry.details.isNullOrBlank()) append("\n${entry.details}")
                        }
                        clipboard.setText(AnnotatedString(txt))
                        Toast.makeText(context, "Log disalin", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0E131E))
            .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
    }
}

@Composable
private fun LogEntryCard(
    entry: AppLogEntry,
    expanded: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit
) {
    val badgeColor = when (entry.level) {
        LogLevel.CRASH, LogLevel.ERROR -> StudioColors.Rose
        LogLevel.WARN -> StudioColors.Amber
        LogLevel.INFO -> StudioColors.Cyan
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.Surface)
            .border(1.dp, if (entry.level == LogLevel.CRASH) StudioColors.Rose.copy(alpha = 0.6f) else StudioColors.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.level.label, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = badgeColor, fontFamily = FontFamily.Monospace)
                Text("${entry.tag} · ${entry.timestamp}", fontSize = 10.sp, color = StudioColors.TextMuted, fontFamily = FontFamily.Monospace)
            }
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Salin log",
                tint = StudioColors.TextMuted,
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onCopy)
            )
        }
        Text(entry.message, fontSize = 12.sp, color = StudioColors.TextPrimary)
        if (expanded && !entry.details.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.details,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = StudioColors.TextMuted,
                lineHeight = 14.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF070A10))
                    .padding(8.dp)
            )
        }
    }
}
