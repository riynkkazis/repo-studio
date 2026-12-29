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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.AppIdentityInfo
import app.riynkk.repostudio.data.AssetEngine
import app.riynkk.repostudio.data.LanguageEngine
import app.riynkk.repostudio.data.StudioTab
import app.riynkk.repostudio.data.ThemePalette
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.components.GradientActionButton
import app.riynkk.repostudio.ui.theme.StudioColors
import app.riynkk.repostudio.viewmodel.StudioUiState

@Composable
fun StudiosScreen(
    state: StudioUiState,
    onSelectTab: (StudioTab) -> Unit,
    onPreviewRebrand: (AppIdentityInfo, String) -> Unit,
    onApplyRebrand: () -> Unit,
    onRollbackRebrand: () -> Unit,
    onReplaceAsset: (String) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onApplyPalette: (ThemePalette) -> Unit,
    onSelectLocale: (String) -> Unit,
    onAddLocale: (String) -> Unit,
    onSaveStringEntry: (String, String, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioTab.entries.forEach { tab ->
                val active = state.activeStudioTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) StudioColors.Cyan else StudioColors.Surface)
                        .border(1.dp, if (active) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(999.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted
                    )
                }
            }
        }

        when (state.activeStudioTab) {
            StudioTab.IDENTITY -> IdentityAndRebrandTab(
                state = state,
                onPreview = onPreviewRebrand,
                onApply = onApplyRebrand,
                onRollback = onRollbackRebrand
            )
            StudioTab.ASSETS -> AssetsTab(
                state = state,
                onReplace = onReplaceAsset,
                onDelete = onDeleteAsset
            )
            StudioTab.APPEARANCE -> AppearanceTab(
                state = state,
                onApplyPalette = onApplyPalette
            )
            StudioTab.LANGUAGE -> LanguageTab(
                state = state,
                onSelectLocale = onSelectLocale,
                onAddLocale = onAddLocale,
                onSaveString = onSaveStringEntry
            )
        }
    }
}

@Composable
private fun studioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StudioColors.Cyan,
    unfocusedBorderColor = StudioColors.Border,
    focusedTextColor = StudioColors.TextPrimary,
    unfocusedTextColor = StudioColors.TextPrimary,
    focusedContainerColor = Color(0xFF0E131E),
    unfocusedContainerColor = Color(0xFF0E131E),
    cursorColor = StudioColors.Cyan
)

@Composable
private fun IdentityAndRebrandTab(
    state: StudioUiState,
    onPreview: (AppIdentityInfo, String) -> Unit,
    onApply: () -> Unit,
    onRollback: () -> Unit
) {
    var appName by remember(state.identityInfo.appName) { mutableStateOf(state.identityInfo.appName) }
    var appId by remember(state.identityInfo.applicationId) { mutableStateOf(state.identityInfo.applicationId) }
    var namespace by remember(state.identityInfo.namespace) { mutableStateOf(state.identityInfo.namespace) }
    var versionName by remember(state.identityInfo.versionName) { mutableStateOf(state.identityInfo.versionName) }
    var versionCode by remember(state.identityInfo.versionCode) { mutableStateOf(state.identityInfo.versionCode) }
    var oldDev by remember { mutableStateOf("") }
    var newDev by remember { mutableStateOf("") }
    val colors = studioFieldColors()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("App Identity & Rebranding Studio", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Deteksi otomatis dari strings.xml dan build.gradle.kts. Hanya file teks relevan yang diubah (file biner dilewati).",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(appName, { appName = it }, label = { Text("Nama Aplikasi", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(appId, { appId = it }, label = { Text("Application ID", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(namespace, { namespace = it }, label = { Text("Namespace / Package", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(versionName, { versionName = it }, label = { Text("Version Name", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(versionCode, { versionCode = it }, label = { Text("Version Code", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(oldDev, { oldDev = it }, label = { Text("Dev Lama (ops.)", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(newDev, { newDev = it }, label = { Text("Dev Baru (ops.)", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                GradientActionButton(
                    text = "Pratinjau File Terdampak",
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onPreview(
                            AppIdentityInfo(appName, appId, namespace, versionName, versionCode, newDev),
                            oldDev
                        )
                    }
                )
            }
        }

        state.rebrandPlan?.let { plan ->
            item {
                GlassCard {
                    Text(
                        text = "Pratinjau Rebranding (${plan.changes.size} file terdampak)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (plan.validationError != null) {
                        Text(plan.validationError, fontSize = 11.sp, color = StudioColors.Rose)
                    } else if (plan.changes.isEmpty()) {
                        Text("Tidak ada perubahan terdeteksi.", fontSize = 11.sp, color = StudioColors.TextMuted)
                    } else {
                        Spacer(Modifier.height(6.dp))
                        plan.changes.take(12).forEach { ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ch.path, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ch.matchCount} ubah", fontSize = 10.sp, color = StudioColors.Cyan, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        GradientActionButton(
                            text = "Terapkan Rebranding ke Antrean",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onApply
                        )
                    }
                }
            }
        }

        if (state.canRollbackRebrand) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.SurfaceElevated)
                        .border(1.dp, StudioColors.Amber, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRollback)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Restore, null, tint = StudioColors.Amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rollback Rebranding Terakhir", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.Amber)
                }
            }
        }
    }
}

@Composable
private fun AssetsTab(
    state: StudioUiState,
    onReplace: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allAssets = remember(state.files, state.binaryEntries) {
        AssetEngine.listAssets(state.files, state.binaryEntries)
    }
    val filtered = if (query.isBlank()) allAssets else allAssets.filter { it.path.contains(query, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari aset PNG, WebP, SVG, drawable...", fontSize = 12.sp) },
                singleLine = true,
                colors = studioFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text("${filtered.size} aset terdeteksi", fontSize = 11.sp, color = StudioColors.TextMuted)
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        "Belum ada aset gambar/drawable ditemukan. Buka repository Android atau ZIP proyek terlebih dahulu.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }
        }

        items(filtered, key = { it.path }) { asset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Surface)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x2238BDF8)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Image, null, tint = StudioColors.Cyan, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(asset.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val dim = if (asset.widthPx != null && asset.heightPx != null) " · ${asset.widthPx}×${asset.heightPx}" else ""
                    Text("${asset.format} · ${asset.sizeBytes} B$dim", fontSize = 10.sp, color = StudioColors.TextMuted, fontFamily = FontFamily.Monospace)
                    Text(asset.path, fontSize = 9.sp, color = StudioColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onReplace(asset.path) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, "Ganti aset", tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { onDelete(asset.path) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, "Hapus aset", tint = StudioColors.Rose, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AppearanceTab(
    state: StudioUiState,
    onApplyPalette: (ThemePalette) -> Unit
) {
    var primary by remember(state.appearancePalette.primaryHex) { mutableStateOf(state.appearancePalette.primaryHex) }
    var secondary by remember(state.appearancePalette.secondaryHex) { mutableStateOf(state.appearancePalette.secondaryHex) }
    var bg by remember(state.appearancePalette.backgroundHex) { mutableStateOf(state.appearancePalette.backgroundHex) }
    var surface by remember(state.appearancePalette.surfaceHex) { mutableStateOf(state.appearancePalette.surfaceHex) }
    var text by remember(state.appearancePalette.textHex) { mutableStateOf(state.appearancePalette.textHex) }
    val colors = studioFieldColors()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("Appearance Studio (Compose & XML)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Menulis langsung ke Theme.kt / Color.kt dan res/values/colors.xml proyek.",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted
                )
                Spacer(Modifier.height(10.dp))
                ColorInputRow("Primary", primary, { primary = it }, colors)
                Spacer(Modifier.height(6.dp))
                ColorInputRow("Secondary", secondary, { secondary = it }, colors)
                Spacer(Modifier.height(6.dp))
                ColorInputRow("Background", bg, { bg = it }, colors)
                Spacer(Modifier.height(6.dp))
                ColorInputRow("Surface", surface, { surface = it }, colors)
                Spacer(Modifier.height(6.dp))
                ColorInputRow("Text Primary", text, { text = it }, colors)
                Spacer(Modifier.height(12.dp))
                GradientActionButton(
                    text = "Terapkan Tema ke Proyek",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onApplyPalette(ThemePalette(primary, secondary, bg, surface, text)) }
                )
            }
        }
    }
}

@Composable
private fun ColorInputRow(
    label: String,
    hex: String,
    onChange: (String) -> Unit,
    colors: androidx.compose.material3.TextFieldColors
) {
    val parsedColor = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        StudioColors.SurfaceElevated
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(parsedColor)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
        )
        OutlinedTextField(
            value = hex,
            onValueChange = onChange,
            label = { Text(label, fontSize = 11.sp) },
            singleLine = true,
            colors = colors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LanguageTab(
    state: StudioUiState,
    onSelectLocale: (String) -> Unit,
    onAddLocale: (String) -> Unit,
    onSaveString: (String, String, String) -> Unit
) {
    val localePaths = remember(state.buffers, state.files) {
        LanguageEngine.findStringResourcePaths((state.buffers.keys + state.files.map { it.path }).toSet())
    }
    val basePath = localePaths.firstOrNull { it.endsWith("values/strings.xml") } ?: localePaths.firstOrNull().orEmpty()
    val targetPath = state.selectedLocalePath?.takeIf { it in localePaths } ?: basePath
    val comparison = remember(basePath, targetPath, state.buffers) {
        if (basePath.isNotBlank() && targetPath.isNotBlank()) {
            LanguageEngine.compareLocale(basePath, targetPath, state.buffers)
        } else null
    }
    val baseEntries = remember(basePath, state.buffers) {
        if (basePath.isNotBlank()) LanguageEngine.parseStrings(state.buffers[basePath].orEmpty()) else emptyList()
    }

    var showAddLang by remember { mutableStateOf(false) }
    var newLangCode by remember { mutableStateOf("en") }
    var editKey by remember { mutableStateOf("") }
    var editValue by remember { mutableStateOf("") }
    val colors = studioFieldColors()

    if (showAddLang) {
        AlertDialog(
            onDismissRequest = { showAddLang = false },
            containerColor = StudioColors.Surface,
            title = { Text("Tambah Bahasa Baru", color = StudioColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newLangCode,
                    onValueChange = { newLangCode = it },
                    label = { Text("Kode bahasa (mis. en, id, ja, es)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = colors
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddLang = false
                    if (newLangCode.isNotBlank()) onAddLocale(newLangCode.trim())
                }) { Text("Buat", color = StudioColors.Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAddLang = false }) { Text("Batal", color = StudioColors.TextMuted) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Language Studio (strings.xml)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { showAddLang = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Add, "Tambah bahasa", tint = StudioColors.Cyan)
                    }
                }
                if (localePaths.isEmpty()) {
                    Text("Belum ada strings.xml termuat di buffer. Buka file strings.xml atau impor ZIP proyek.", fontSize = 11.sp, color = StudioColors.TextMuted)
                } else {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        localePaths.forEach { lp ->
                            val active = lp == targetPath
                            val label = lp.substringAfterLast("res/").ifBlank { lp }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) StudioColors.Cyan else StudioColors.SurfaceElevated)
                                    .clickable { onSelectLocale(lp) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(label, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted)
                            }
                        }
                    }
                    comparison?.let { cmp ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Total: ${cmp.entries.size} · Belum diterjemahkan: ${cmp.missingKeys.size} · Duplikat: ${cmp.duplicateKeys.size}",
                            fontSize = 11.sp,
                            color = if (cmp.missingKeys.isNotEmpty() || cmp.duplicateKeys.isNotEmpty()) StudioColors.Amber else StudioColors.Emerald
                        )
                    }
                }
            }
        }

        if (targetPath.isNotBlank()) {
            item {
                GlassCard {
                    Text("Tambah / Ubah String ($targetPath)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(editKey, { editKey = it }, label = { Text("Resource key (mis. app_name)", fontSize = 11.sp) }, singleLine = true, colors = colors, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(editValue, { editValue = it }, label = { Text("Nilai terjemahan", fontSize = 11.sp) }, colors = colors, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    GradientActionButton(
                        text = "Simpan String ke File",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (editKey.isNotBlank()) {
                                onSaveString(targetPath, editKey.trim(), editValue)
                            }
                        }
                    )
                }
            }

            items(baseEntries.take(25), key = { it.key }) { entry ->
                val translated = comparison?.entries?.get(entry.key)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.Surface)
                        .border(1.dp, if (translated == null) StudioColors.Amber else StudioColors.Border, RoundedCornerShape(12.dp))
                        .clickable {
                            editKey = entry.key
                            editValue = translated ?: entry.value
                        }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.key, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = StudioColors.Cyan)
                        Text(translated ?: "(belum diterjemahkan: ${entry.value})", fontSize = 11.sp, color = if (translated == null) StudioColors.Amber else StudioColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
