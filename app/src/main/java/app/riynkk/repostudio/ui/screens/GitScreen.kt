package app.riynkk.repostudio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.riynkk.repostudio.data.WorkflowRunInfo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.ProjectSource
import app.riynkk.repostudio.data.SyncConflictMode
import app.riynkk.repostudio.data.WorkflowInfo
import app.riynkk.repostudio.ui.components.DiffBlock
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.components.GradientActionButton
import app.riynkk.repostudio.ui.theme.StudioColors
import app.riynkk.repostudio.viewmodel.StudioUiState

@Composable
fun GitScreen(
    state: StudioUiState,
    onSwitchBranch: (String) -> Unit,
    onRemoveStaged: (String) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onCommitPush: () -> Unit,
    onToggleConfirmDelete: (String) -> Unit,
    onConfirmAllDeletes: (Boolean) -> Unit,
    onConflictModeChange: (SyncConflictMode) -> Unit,
    onOverwriteConfirmedChange: (Boolean) -> Unit,
    onToggleSelectSyncPath: (String) -> Unit,
    onPushSyncPlan: () -> Unit,
    onRefreshActions: () -> Unit,
    onTriggerWorkflow: (WorkflowInfo) -> Unit,
    onCancelWorkflowRun: (WorkflowRunInfo) -> Unit,
    onDeleteWorkflowRun: (WorkflowRunInfo) -> Unit,
    onDeleteAllWorkflowRuns: () -> Unit
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = StudioColors.Cyan,
        unfocusedBorderColor = StudioColors.Border,
        focusedTextColor = StudioColors.TextPrimary,
        unfocusedTextColor = StudioColors.TextPrimary,
        focusedContainerColor = Color(0xFF0E131E),
        unfocusedContainerColor = Color(0xFF0E131E)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ZIP-to-GitHub Sync Plan (Blob SHA Comparison)
        state.syncPlan?.let { plan ->
            item {
                GlassCard {
                    Text(
                        text = "Sinkronisasi ZIP -> GitHub (${state.owner}/${state.repoName})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "+${plan.added.size} baru · ~${plan.modified.size} ubah · R${plan.renamed.size} rename · -${plan.deleted.size} hilang · =${plan.unchangedCount} sama",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.Cyan
                    )

                    if (!plan.warningMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x26FBBF24))
                                .border(1.dp, StudioColors.Amber, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Warning, null, tint = StudioColors.Amber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(plan.warningMessage, fontSize = 11.sp, color = StudioColors.TextPrimary)
                        }
                    }

                    if (plan.conflictingPaths.isNotEmpty() || plan.hasRemoteConflict) {
                        Spacer(Modifier.height(8.dp))
                        Text("Resolusi Konflik:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.Amber)
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SyncConflictMode.entries.forEach { mode ->
                                val active = state.conflictMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) StudioColors.Amber else StudioColors.SurfaceElevated)
                                        .clickable { onConflictModeChange(mode) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(mode.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted)
                                }
                            }
                        }
                        if (state.conflictMode == SyncConflictMode.OVERWRITE_CONFLICTS && plan.conflictingPaths.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("File yang akan ditimpa:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StudioColors.Rose)
                            plan.conflictingPaths.forEach { cp ->
                                Text("• $cp", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.Rose)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOverwriteConfirmedChange(!state.overwriteConfirmed) }
                            ) {
                                Checkbox(
                                    checked = state.overwriteConfirmed,
                                    onCheckedChange = onOverwriteConfirmedChange,
                                    colors = CheckboxDefaults.colors(checkedColor = StudioColors.Rose)
                                )
                                Text(
                                    "Saya mengerti dan menyetujui penimpaan file konflik di atas",
                                    fontSize = 10.sp,
                                    color = StudioColors.Rose
                                )
                            }
                        }
                    }

                    val selectable = plan.added + plan.modified + plan.renamed
                    if (selectable.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Pilih Perubahan (${state.selectedSyncPaths.size}/${selectable.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextMuted)
                        selectable.take(10).forEach { entry ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleSelectSyncPath(entry.path) }
                            ) {
                                Checkbox(
                                    checked = entry.path in state.selectedSyncPaths,
                                    onCheckedChange = { onToggleSelectSyncPath(entry.path) },
                                    colors = CheckboxDefaults.colors(checkedColor = StudioColors.Cyan)
                                )
                                val tag = when (entry.type) {
                                    app.riynkk.repostudio.data.SyncChangeType.ADDED -> "+ ${entry.path}"
                                    app.riynkk.repostudio.data.SyncChangeType.MODIFIED -> "~ ${entry.path}"
                                    app.riynkk.repostudio.data.SyncChangeType.RENAMED -> "R ${entry.previousPath} -> ${entry.path}"
                                    else -> entry.path
                                }
                                Text(tag, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
                            }
                        }
                    }

                    if (plan.deleted.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Konfirmasi Hapus Remote (${state.confirmedDeletePaths.size}/${plan.deleted.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.Rose)
                            Text(
                                text = if (state.confirmedDeletePaths.size == plan.deleted.size) "Batal semua" else "Pilih semua",
                                fontSize = 11.sp,
                                color = StudioColors.Cyan,
                                modifier = Modifier.clickable {
                                    onConfirmAllDeletes(state.confirmedDeletePaths.size != plan.deleted.size)
                                }
                            )
                        }
                        plan.deleted.forEach { del ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleConfirmDelete(del.path) }
                            ) {
                                Checkbox(
                                    checked = del.path in state.confirmedDeletePaths,
                                    onCheckedChange = { onToggleConfirmDelete(del.path) },
                                    colors = CheckboxDefaults.colors(checkedColor = StudioColors.Rose)
                                )
                                Text(del.path, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = StudioColors.TextMuted)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = state.commitMessage,
                        onValueChange = onCommitMessageChange,
                        label = { Text("Pesan satu commit sinkronisasi", fontSize = 11.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    val canPushPlan = !state.isLoading &&
                        !plan.isTreeTruncated &&
                        !(state.conflictMode == SyncConflictMode.OVERWRITE_CONFLICTS && plan.conflictingPaths.isNotEmpty() && !state.overwriteConfirmed)
                    GradientActionButton(
                        text = when {
                            plan.isTreeTruncated -> "Diblokir (Tree Terpotong)"
                            state.isLoading -> "Mengirim..."
                            else -> "Kirim 1 Commit Sinkronisasi"
                        },
                        icon = Icons.Rounded.CloudUpload,
                        enabled = canPushPlan,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onPushSyncPlan
                    )
                }
            }
        }

        // Branch Picker
        if (state.branches.isNotEmpty()) {
            item {
                GlassCard {
                    Text("Branch Aktif", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.branches.forEach { branch ->
                            val active = branch == state.activeBranch
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) Color(0x3338BDF8) else StudioColors.SurfaceElevated)
                                    .border(1.dp, if (active) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(12.dp))
                                    .clickable { onSwitchBranch(branch) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = branch,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) StudioColors.Cyan else StudioColors.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Staged Changes & Commit
        item {
            GlassCard {
                Text(
                    text = "Antrean Commit (${state.stagedChanges.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.commitMessage,
                    onValueChange = onCommitMessageChange,
                    label = { Text("Pesan commit", fontSize = 11.sp) },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                GradientActionButton(
                    text = if (state.isLoading) "Mengirim..." else "Commit & Push (${state.stagedChanges.size})",
                    icon = Icons.Rounded.CloudUpload,
                    enabled = !state.isLoading && state.stagedChanges.isNotEmpty() && state.source == ProjectSource.GITHUB,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCommitPush
                )
            }
        }

        items(state.stagedChanges.values.toList(), key = { it.path }) { change ->
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${change.path.substringAfterLast('/')}${if (change.isDeleted) " [HAPUS]" else if (change.isBinary) " [BINER]" else ""}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (change.isDeleted) StudioColors.Rose else StudioColors.TextPrimary
                        )
                        Text(change.path, fontSize = 10.sp, color = StudioColors.TextDim)
                    }
                    IconButton(onClick = { onRemoveStaged(change.path) }) {
                        Icon(Icons.Rounded.Close, "Hapus dari antrean", tint = StudioColors.Rose, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                DiffBlock(change.diffLines)
            }
        }

        // GitHub Actions Section
        if (state.source == ProjectSource.GITHUB) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GitHub Actions", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        val spinTransition = rememberInfiniteTransition(label = "actionsRefresh")
                        val spinAngle by spinTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                            label = "spinAngle"
                        )
                        IconButton(onClick = onRefreshActions, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.Refresh,
                                "Muat ulang Actions",
                                tint = StudioColors.Cyan,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (state.isRefreshingActions) spinAngle else 0f)
                            )
                        }
                    }

                    if (state.workflows.isEmpty()) {
                        Text(
                            text = "Belum ada workflow ditemukan atau memerlukan token dengan izin actions:read.",
                            fontSize = 11.sp,
                            color = StudioColors.TextMuted
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                        state.workflows.forEach { wf ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0E131E))
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wf.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(wf.path, fontSize = 10.sp, color = StudioColors.TextDim, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(StudioColors.Cyan)
                                        .clickable { onTriggerWorkflow(wf) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = StudioColors.DarkOnAccent, modifier = Modifier.size(14.dp))
                                    Text("Run", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.DarkOnAccent)
                                }
                            }
                        }
                    }

                    if (state.workflowRuns.isNotEmpty()) {
                        val uriHandler = LocalUriHandler.current
                        val clipboard = LocalClipboardManager.current
                        val ctx = LocalContext.current
                        var confirmDeleteAll by remember { mutableStateOf(false) }
                        if (confirmDeleteAll) {
                            AlertDialog(
                                onDismissRequest = { confirmDeleteAll = false },
                                title = { Text("Hapus Semua Run Selesai?") },
                                text = { Text("Seluruh riwayat run GitHub Actions yang berstatus selesai pada daftar ini akan dihapus permanen.") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        confirmDeleteAll = false
                                        onDeleteAllWorkflowRuns()
                                    }) { Text("Hapus Semua", color = StudioColors.Rose) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { confirmDeleteAll = false }) { Text("Batal") }
                                }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Run Terbaru", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextMuted)
                            if (state.workflowRuns.any { it.status == "completed" }) {
                                Text(
                                    text = "Hapus Semua",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioColors.Rose,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { confirmDeleteAll = true }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        state.workflowRuns.forEach { run ->
                            val statusColor = when (run.conclusion ?: run.status) {
                                "success" -> StudioColors.Emerald
                                "failure" -> StudioColors.Rose
                                else -> StudioColors.Amber
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = run.htmlUrl.isNotBlank()) {
                                        runCatching { uriHandler.openUri(run.htmlUrl) }
                                            .onFailure {
                                                clipboard.setText(AnnotatedString(run.htmlUrl))
                                                Toast.makeText(ctx, "URL disalin ke clipboard", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                    .padding(vertical = 5.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${run.name} (${run.branch})", fontSize = 11.sp, color = StudioColors.TextPrimary, modifier = Modifier.weight(1f))
                                Text(run.conclusion ?: run.status, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = statusColor)
                                if (run.htmlUrl.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    if ((run.conclusion ?: run.status) == "failure") {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "Bagikan error run",
                                            tint = StudioColors.Rose,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    val share = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, "Build gagal: ${run.name} (${run.branch})\n${run.htmlUrl}")
                                                    }
                                                    ctx.startActivity(Intent.createChooser(share, "Bagikan log kegagalan"))
                                                }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin URL run",
                                        tint = StudioColors.TextMuted,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                clipboard.setText(AnnotatedString(run.htmlUrl))
                                                Toast.makeText(ctx, "URL run disalin", Toast.LENGTH_SHORT).show()
                                            }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Buka run di browser",
                                        tint = StudioColors.Cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                if (run.status != "completed") {
                                    Icon(
                                        Icons.Rounded.Stop,
                                        contentDescription = "Batalkan workflow",
                                        tint = StudioColors.Amber,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onCancelWorkflowRun(run) }
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Hapus run workflow",
                                        tint = StudioColors.Rose,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteWorkflowRun(run) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
