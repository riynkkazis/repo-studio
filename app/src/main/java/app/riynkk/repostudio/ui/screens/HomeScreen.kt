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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import app.riynkk.repostudio.data.FileFilter
import app.riynkk.repostudio.data.GitHubRepoMeta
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
    onLoadUserRepos: () -> Unit,
    onSelectUserRepo: (GitHubRepoMeta) -> Unit,
    onOpenGitHub: () -> Unit,
    onImportZip: () -> Unit,
    onExportZip: () -> Unit,
    onCompareZipWithRemote: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (FileFilter) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onReplaceAsset: (String) -> Unit,
    onOpenFile: (RepoFile) -> Unit
) {
    var showToken by remember { mutableStateOf(false) }
    var showPatField by remember { mutableStateOf(false) }
    var showAddFileDialog by remember { mutableStateOf(false) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var pendingDeletePath by remember { mutableStateOf<String?>(null) }
    var newPathInput by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = StudioColors.Cyan,
        unfocusedBorderColor = StudioColors.Border,
        focusedTextColor = StudioColors.TextPrimary,
        unfocusedTextColor = StudioColors.TextPrimary,
        focusedContainerColor = Color(0xFF0E131E),
        unfocusedContainerColor = Color(0xFF0E131E),
        cursorColor = StudioColors.Cyan
    )

    if (showAddFileDialog) {
        AlertDialog(
            onDismissRequest = { showAddFileDialog = false },
            containerColor = StudioColors.Surface,
            title = { Text("Tambah File Baru", color = StudioColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPathInput,
                        onValueChange = { newPathInput = it },
                        label = { Text("Path file (mis. app/src/NewFile.kt)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Kotlin" to "app/src/main/java/NewFile.kt",
                            "XML" to "app/src/main/res/drawable/new_shape.xml",
                            "JSON" to "config/settings.json",
                            "MD" to "docs/NOTES.md"
                        ).forEach { (label, tpl) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(StudioColors.SurfaceElevated)
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(999.dp))
                                    .clickable { newPathInput = tpl }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.Cyan)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = newPathInput.trim()
                    showAddFileDialog = false
                    newPathInput = ""
                    if (v.isNotBlank()) onCreateFile(v)
                }) { Text("Buat", color = StudioColors.Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAddFileDialog = false }) { Text("Batal", color = StudioColors.TextMuted) }
            }
        )
    }

    if (showAddFolderDialog) {
        AlertDialog(
            onDismissRequest = { showAddFolderDialog = false },
            containerColor = StudioColors.Surface,
            title = { Text("Tambah Folder Baru", color = StudioColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newPathInput,
                    onValueChange = { newPathInput = it },
                    label = { Text("Nama folder (mis. app/src/utils)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = newPathInput.trim()
                    showAddFolderDialog = false
                    newPathInput = ""
                    if (v.isNotBlank()) onCreateFolder(v)
                }) { Text("Buat", color = StudioColors.Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAddFolderDialog = false }) { Text("Batal", color = StudioColors.TextMuted) }
            }
        )
    }

    pendingDeletePath?.let { path ->
        AlertDialog(
            onDismissRequest = { pendingDeletePath = null },
            containerColor = StudioColors.Surface,
            title = { Text("Hapus File?", color = StudioColors.TextPrimary) },
            text = { Text("Hapus '$path' dari proyek dan tandai untuk dihapus pada commit berikutnya?", color = StudioColors.TextMuted, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeletePath = null
                    onDeleteFile(path)
                }) { Text("Hapus", color = StudioColors.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePath = null }) { Text("Batal", color = StudioColors.TextMuted) }
            }
        )
    }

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
                        "${state.files.size} file · ${state.stagedChanges.size} perubahan di antrean",
                    fontSize = 12.sp,
                    color = StudioColors.TextMuted
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GradientActionButton(
                        text = "Buka ZIP",
                        icon = Icons.Rounded.FolderZip,
                        modifier = Modifier.weight(1f),
                        onClick = onImportZip
                    )
                    if (state.buffers.isNotEmpty() || state.binaryEntries.isNotEmpty()) {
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

                if (state.source == ProjectSource.ZIP && (state.buffers.isNotEmpty() || state.binaryEntries.isNotEmpty())) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x2638BDF8))
                            .border(1.dp, StudioColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onCompareZipWithRemote),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Sync, null, tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Bandingkan ZIP dengan GitHub (SHA Diff)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioColors.Cyan
                        )
                    }
                }
            }
        }

        // Loading Progress Banner
        if (state.isLoading) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.Surface)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = StudioColors.Cyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = state.loadingLabel.ifBlank { "Memproses..." },
                        fontSize = 12.sp,
                        color = StudioColors.TextPrimary
                    )
                }
            }
        }

        // GitHub Connection Form
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Koneksi GitHub",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (state.showRepoPicker && state.userRepos.isNotEmpty()) "Tutup Daftar" else "Daftar Repo Saya",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.Cyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onLoadUserRepos)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoUrlInput,
                    onValueChange = onRepoUrlChange,
                    label = { Text("URL atau owner/repo", fontSize = 11.sp) },
                    placeholder = { Text("https://github.com/owner/repo", fontSize = 11.sp, color = StudioColors.TextDim) },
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
                    placeholder = { Text("main", fontSize = 11.sp, color = StudioColors.TextDim) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                val hasAnyToken = state.hasSavedToken || state.tokenInput.isNotBlank()
                if (!hasAnyToken) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E131E))
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                            .clickable { showPatField = !showPatField }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Token GitHub (opsional untuk commit / privat)",
                            fontSize = 11.sp,
                            color = StudioColors.TextMuted
                        )
                        Text(
                            text = if (showPatField) "Tutup" else "Tambah",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioColors.Cyan
                        )
                    }
                }

                if (showPatField) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.tokenInput,
                        onValueChange = onTokenChange,
                        label = { Text("GitHub PAT (untuk commit / repo privat)", fontSize = 11.sp) },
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
                            text = if (state.encryptionAvailable)
                                "Simpan terenkripsi (Android Keystore)"
                            else
                                "Simpan di memori sesi saja",
                            fontSize = 11.sp,
                            color = StudioColors.TextMuted
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                GradientActionButton(
                    text = if (state.isLoading) "Memuat..." else "Buka Repository",
                    icon = if (state.isLoading) null else Icons.Rounded.Code,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenGitHub
                )

                if (state.showRepoPicker && state.userRepos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Pilih Repository (${state.userRepos.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.userRepos.take(6).forEach { repo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0E131E))
                                    .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                                    .clickable { onSelectUserRepo(repo) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${repo.owner}/${repo.repo}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(if (repo.isPrivate) "PRIVAT" else "PUBLIK", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (repo.isPrivate) StudioColors.Amber else StudioColors.Emerald)
                            }
                        }
                    }
                }
            }
        }

        // File Explorer Search, Filter, Add File/Folder
        if (state.source != ProjectSource.NONE) {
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
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FileFilter.entries.forEach { filter ->
                        val active = state.fileFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) StudioColors.Cyan else StudioColors.Surface)
                                .border(1.dp, if (active) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(999.dp))
                                .clickable { onFilterChange(filter) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = filter.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted
                            )
                        }
                    }
                    IconButton(onClick = { showAddFileDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Add, "Tambah file", tint = StudioColors.Cyan, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showAddFolderDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.CreateNewFolder, "Tambah folder", tint = StudioColors.Violet, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${state.filteredFiles.size} file ditampilkan",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            if (state.filteredFiles.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "Tidak ada file yang cocok dengan filter atau pencarian saat ini.",
                            fontSize = 12.sp,
                            color = StudioColors.TextMuted
                        )
                    }
                }
            }

            items(state.filteredFiles, key = { it.path }) { file ->
                val isStaged = state.stagedChanges.containsKey(file.path)
                val badgeColor = when {
                    file.isBinary -> StudioColors.TextDim
                    file.language == "Kotlin" -> StudioColors.Violet
                    file.language in setOf("XML", "HTML") -> StudioColors.Cyan
                    file.language in setOf("JSON", "YAML") -> StudioColors.Amber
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
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val typeIcon = when {
                            file.name.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg") -> Icons.Rounded.Image
                            file.language in setOf("Kotlin", "Java", "XML", "HTML", "JavaScript", "TypeScript") -> Icons.Rounded.Code
                            file.language in setOf("JSON", "YAML", "TOML") -> Icons.Rounded.DataObject
                            file.language in setOf("Markdown", "Text") -> Icons.Rounded.Description
                            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                        }
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(16.dp)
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
                        Text(
                            text = "${file.parentDir}${if (file.isBinary) " · BIN" else " · ${file.language}"}",
                            fontSize = 10.sp,
                            color = StudioColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isStaged) {
                        Text("MOD", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = StudioColors.Amber, modifier = Modifier.padding(end = 4.dp))
                    }
                    IconButton(onClick = { onReplaceAsset(file.path) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, "Ganti aset", tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { pendingDeletePath = file.path }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, "Hapus file", tint = StudioColors.Rose, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
