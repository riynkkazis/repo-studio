package app.riynkk.repostudio.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.ProjectSource
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.components.GradientActionButton
import app.riynkk.repostudio.ui.theme.StudioColors
import app.riynkk.repostudio.viewmodel.StudioUiState

@Composable
fun HomeScreen(
    state: StudioUiState,
    onRepoUrlChange: (String) -> Unit,
    onBranchChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onRememberTokenChange: (Boolean) -> Unit,
    onOpenGitHub: () -> Unit,
    onImportZip: () -> Unit,
    onExportZip: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenFile: (RepoFile) -> Unit
) {
    var showToken by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = StudioColors.Cyan,
        unfocusedBorderColor = StudioColors.Border,
        focusedTextColor = StudioColors.TextPrimary,
        unfocusedTextColor = StudioColors.TextPrimary,
        focusedContainerColor = Color(0xFF0E131E),
        unfocusedContainerColor = Color(0xFF0E131E),
        cursorColor = StudioColors.Cyan
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Project Hero Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0x3338BDF8), Color(0x266366F1), Color(0xFF131823))
                        )
                    )
                    .border(1.dp, Color(0x4038BDF8), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val active = state.source != ProjectSource.NONE
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) Color(0x2634D399) else Color(0x2294A3B8))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (active) StudioColors.Emerald else StudioColors.TextMuted)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when (state.source) {
                                ProjectSource.GITHUB -> "GitHub Aktif"
                                ProjectSource.ZIP -> "ZIP Lokal"
                                ProjectSource.NONE -> "Belum Terhubung"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) StudioColors.Emerald else StudioColors.TextMuted
                        )
                    }
                    if (active) {
                        Text(
                            text = state.activeBranch,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.Cyan
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.projectLabel,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.files.isEmpty())
                        "Buka repository GitHub atau arsip ZIP lokal untuk mulai mengedit."
                    else
                        "${state.files.size} file terindeks · ${state.stagedChanges.size} perubahan menunggu commit",
                    fontSize = 12.sp,
                    color = StudioColors.TextMuted
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GradientActionButton(
                        text = "Buka ZIP",
                        icon = Icons.Rounded.FolderZip,
                        modifier = Modifier.weight(1f),
                        onClick = onImportZip
                    )
                    if (state.buffers.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(StudioColors.SurfaceElevated)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp))
                                .clickable(onClick = onExportZip)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SaveAlt, null, tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
                        }
                    }
                }
            }
        }

        // GitHub Connection Form
        item {
            GlassCard {
                Text(
                    text = "Hubungkan Repository GitHub",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextPrimary
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoUrlInput,
                    onValueChange = onRepoUrlChange,
                    label = { Text("URL atau owner/repo", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.branchInput,
                    onValueChange = onBranchChange,
                    label = { Text("Branch (opsional)", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.tokenInput,
                    onValueChange = onTokenChange,
                    label = { Text("GitHub PAT (opsional untuk commit/privat)", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle token",
                                tint = StudioColors.TextMuted
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Checkbox(
                        checked = state.rememberToken,
                        onCheckedChange = onRememberTokenChange,
                        colors = CheckboxDefaults.colors(
                            checkedColor = StudioColors.Cyan,
                            checkmarkColor = StudioColors.DarkOnAccent
                        )
                    )
                    Text(
                        text = "Simpan token terenkripsi (Android Keystore)",
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted
                    )
                }

                Spacer(Modifier.height(8.dp))
                GradientActionButton(
                    text = if (state.isLoading) "Memuat..." else "Buka Repository",
                    icon = if (state.isLoading) null else Icons.Rounded.Code,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenGitHub
                )
            }
        }

        // File Explorer Search & List
        if (state.files.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Cari nama file, path, atau bahasa...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = StudioColors.TextMuted) },
                    trailingIcon = {
                        if (state.searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, "Hapus pencarian", tint = StudioColors.TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${state.filteredFiles.size} file ditampilkan",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            items(state.filteredFiles, key = { it.path }) { file ->
                val isStaged = state.stagedChanges.containsKey(file.path)
                val badgeColor = when (file.language) {
                    "Kotlin" -> StudioColors.Violet
                    "XML", "HTML" -> StudioColors.Cyan
                    "JSON", "YAML" -> StudioColors.Amber
                    else -> StudioColors.Emerald
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.Surface)
                        .border(
                            1.dp,
                            if (isStaged) StudioColors.Amber else StudioColors.Border,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenFile(file) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (file.parentDir.isNotBlank()) {
                            Text(
                                text = file.parentDir,
                                fontSize = 10.sp,
                                color = StudioColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (file.isBinary) "BIN" else file.language,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (file.isBinary) StudioColors.TextDim else badgeColor
                        )
                        if (isStaged) {
                            Text(
                                text = "MOD",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = StudioColors.Amber
                            )
                        }
                    }
                }
            }
        }

        if (state.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = StudioColors.Cyan, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}
