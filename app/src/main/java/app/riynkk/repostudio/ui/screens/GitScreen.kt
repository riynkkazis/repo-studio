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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
    onRefreshActions: () -> Unit,
    onTriggerWorkflow: (WorkflowInfo) -> Unit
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
                                    .border(
                                        1.dp,
                                        if (active) StudioColors.Cyan else StudioColors.Border,
                                        RoundedCornerShape(12.dp)
                                    )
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
                            text = change.path.substringAfterLast('/'),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = change.path,
                            fontSize = 10.sp,
                            color = StudioColors.TextDim
                        )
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
                        IconButton(onClick = onRefreshActions, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Refresh, "Muat ulang Actions", tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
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
                        Spacer(Modifier.height(10.dp))
                        Text("Run Terbaru", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextMuted)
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
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${run.name} (${run.branch})",
                                    fontSize = 11.sp,
                                    color = StudioColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = run.conclusion ?: run.status,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
