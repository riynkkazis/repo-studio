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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import app.riynkk.repostudio.data.AssetItem
import app.riynkk.repostudio.data.AssetKind
import app.riynkk.repostudio.data.BulkReplacePlan
import app.riynkk.repostudio.data.CategorySummary
import app.riynkk.repostudio.data.MultiRebrandPlan
import app.riynkk.repostudio.data.ProjectCategoryId
import app.riynkk.repostudio.data.ProjectInsightsEngine
import app.riynkk.repostudio.data.RebrandMapping
import app.riynkk.repostudio.data.RebrandMappingType
import app.riynkk.repostudio.ui.components.AssetMiniThumbnail
import app.riynkk.repostudio.ui.components.AssetPreviewDialog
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
    onApplyMultiRebrand: (MultiRebrandPlan) -> Unit,
    onApplyBulkReplace: (BulkReplacePlan) -> Unit,
    onOpenFileInEditor: (String) -> Unit,
    onRequestAssetPreview: (String) -> Unit,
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
            StudioTab.CATEGORIES -> CategoriesTab(
                state = state,
                onOpenFile = onOpenFileInEditor,
                onJumpToTab = onSelectTab
            )
            StudioTab.IDENTITY -> IdentityAndRebrandTab(
                state = state,
                onPreview = onPreviewRebrand,
                onApply = onApplyRebrand,
                onApplyMultiRebrand = onApplyMultiRebrand,
                onRollback = onRollbackRebrand
            )
            StudioTab.ASSETS -> AssetsTab(
                state = state,
                onReplace = onReplaceAsset,
                onDelete = onDeleteAsset,
                onOpenInEditor = onOpenFileInEditor,
                onRequestAssetPreview = onRequestAssetPreview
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
            StudioTab.URLS -> UrlsAndBulkTextTab(
                state = state,
                onApplyBulkReplace = onApplyBulkReplace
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
    onApplyMultiRebrand: (MultiRebrandPlan) -> Unit,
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

        item {
            MultiMappingRebrandCard(
                state = state,
                onApplyMultiRebrand = onApplyMultiRebrand
            )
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
    onDelete: (String) -> Unit,
    onOpenInEditor: (String) -> Unit,
    onRequestAssetPreview: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Semua") }
    var previewAsset by remember { mutableStateOf<AssetItem?>(null) }

    val allAssets = remember(state.files, state.binaryEntries, state.buffers) {
        AssetEngine.listAssets(state.files, state.binaryEntries, state.buffers)
    }
    val filtered = remember(allAssets, query, filterMode) {
        allAssets.filter { asset ->
            val matchQuery = query.isBlank() || asset.path.contains(query, ignoreCase = true)
            val matchFilter = when (filterMode) {
                "Gambar" -> asset.kind in setOf(AssetKind.PNG, AssetKind.JPEG, AssetKind.WEBP, AssetKind.SVG)
                "GIF" -> asset.kind == AssetKind.GIF
                "Vector/XML" -> asset.kind in setOf(AssetKind.VECTOR_XML, AssetKind.SHAPE_XML, AssetKind.XML_DRAWABLE)
                "Animasi/Splash" -> asset.kind in setOf(AssetKind.ANIMATION_XML, AssetKind.SPLASH_XML, AssetKind.LOTTIE_JSON)
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari PNG, JPG, WebP, GIF, Vector, Splash, Lottie...", fontSize = 12.sp) },
                singleLine = true,
                colors = studioFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Semua", "Gambar", "GIF", "Vector/XML", "Animasi/Splash").forEach { mode ->
                    val active = filterMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) StudioColors.Cyan else StudioColors.Surface)
                            .border(1.dp, if (active) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(999.dp))
                            .clickable { filterMode = mode }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(mode, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("${filtered.size} aset terdeteksi · Ketuk untuk pratinjau", fontSize = 11.sp, color = StudioColors.TextMuted)
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        "Belum ada aset gambar/drawable/animasi ditemukan pada filter ini.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }
        }

        items(filtered, key = { it.path }) { asset ->
            LaunchedEffect(asset.path) {
                if (asset.sizeBytes in 1..2_000_000 &&
                    !state.binaryEntries.containsKey(asset.path) &&
                    !state.buffers.containsKey(asset.path)
                ) {
                    onRequestAssetPreview(asset.path)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Surface)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .clickable { previewAsset = asset; onRequestAssetPreview(asset.path) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssetMiniThumbnail(
                    asset = asset,
                    binaryBytes = state.binaryEntries[asset.path],
                    textContent = state.buffers[asset.path]
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(asset.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val dim = if (asset.widthPx != null && asset.heightPx != null) " · ${asset.widthPx}×${asset.heightPx}" else ""
                    Text("${asset.format} · ${asset.sizeBytes} B$dim", fontSize = 10.sp, color = StudioColors.Cyan, fontFamily = FontFamily.Monospace)
                    Text(asset.path, fontSize = 9.sp, color = StudioColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { previewAsset = asset; onRequestAssetPreview(asset.path) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Visibility, "Pratinjau aset", tint = StudioColors.Emerald, modifier = Modifier.size(16.dp))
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

    previewAsset?.let { asset ->
        val textContent = state.buffers[asset.path]
        val refs = remember(asset.path, state.buffers) {
            AssetEngine.findResourceReferences(asset.path, state.buffers)
        }
        AssetPreviewDialog(
            asset = asset,
            binaryBytes = state.binaryEntries[asset.path],
            textContent = textContent,
            references = refs,
            projectBuffers = state.buffers,
            isLoading = asset.path in state.loadingAssetPaths,
            errorMessage = state.failedAssetPaths[asset.path],
            onRetry = { onRequestAssetPreview(asset.path) },
            onDismiss = { previewAsset = null },
            onReplace = {
                previewAsset = null
                onReplace(asset.path)
            },
            onOpenInEditor = if (textContent != null) {
                {
                    previewAsset = null
                    onOpenInEditor(asset.path)
                }
            } else null
        )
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


@Composable
private fun CategoriesTab(
    state: StudioUiState,
    onOpenFile: (String) -> Unit,
    onJumpToTab: (StudioTab) -> Unit
) {
    val categories = remember(state.files, state.buffers) {
        ProjectInsightsEngine.categorizeFiles(state.files, state.buffers)
    }
    var selectedCat by remember { mutableStateOf<CategorySummary?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Apa yang ingin diubah?", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = StudioColors.TextPrimary)
                Text("${state.files.count { !it.isFolderPlaceholder }} file", fontSize = 11.sp, color = StudioColors.Cyan, fontFamily = FontFamily.Monospace)
            }
        }

        if (selectedCat != null) {
            val cat = selectedCat ?: return@LazyColumn
            item {
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.id.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                            Text("${cat.count} file cocok", fontSize = 11.sp, color = StudioColors.Cyan)
                        }
                        IconButton(onClick = { selectedCat = null }) {
                            Icon(Icons.Rounded.Close, "Tutup kategori", tint = StudioColors.TextMuted)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    cat.paths.take(40).forEach { p ->
                        Text(
                            text = "• $p",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFile(p) }
                                .padding(vertical = 5.dp)
                        )
                    }
                }
            }
        }

        items(categories, key = { it.id.name }) { cat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Surface)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .clickable {
                        when (cat.id) {
                            ProjectCategoryId.IDENTITY -> onJumpToTab(StudioTab.IDENTITY)
                            ProjectCategoryId.THEME -> onJumpToTab(StudioTab.APPEARANCE)
                            ProjectCategoryId.LANGUAGE -> onJumpToTab(StudioTab.LANGUAGE)
                            ProjectCategoryId.URLS -> onJumpToTab(StudioTab.URLS)
                            ProjectCategoryId.ICONS, ProjectCategoryId.SPLASH, ProjectCategoryId.ANIMATION, ProjectCategoryId.MEDIA -> onJumpToTab(StudioTab.ASSETS)
                            else -> selectedCat = cat
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(cat.id.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                    Text(cat.id.subtitle, fontSize = 10.sp, color = StudioColors.TextMuted)
                }
                Text(
                    "${cat.count}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (cat.count > 0) StudioColors.Cyan else StudioColors.TextDim
                )
            }
        }
    }
}

@Composable
private fun MultiMappingRebrandCard(
    state: StudioUiState,
    onApplyMultiRebrand: (MultiRebrandPlan) -> Unit
) {
    var nextId by remember { mutableStateOf(2) }
    var mappings by remember { mutableStateOf(listOf(RebrandMapping(id = 1, type = RebrandMappingType.PACKAGE))) }
    var replaceText by remember { mutableStateOf(true) }
    var renamePaths by remember { mutableStateOf(true) }
    var previewPlan by remember { mutableStateOf<MultiRebrandPlan?>(null) }

    GlassCard {
        Text("Rebranding Proyek (Multi-Pemetaan)", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = StudioColors.TextPrimary)
        Text(
            "Tambahkan satu atau beberapa pemetaan lama → baru. Mendukung Package/namespace dan Nama/identifier.",
            fontSize = 11.sp,
            color = StudioColors.TextMuted
        )
        Spacer(Modifier.height(10.dp))

        mappings.forEachIndexed { index, item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.SurfaceElevated)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RebrandMappingType.entries.forEach { t ->
                            val active = item.type == t
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) StudioColors.Cyan else StudioColors.Surface)
                                    .clickable {
                                        mappings = mappings.toMutableList().also { it[index] = item.copy(type = t) }
                                        previewPlan = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(t.label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) StudioColors.DarkOnAccent else StudioColors.TextMuted)
                            }
                        }
                    }
                    if (mappings.size > 1) {
                        IconButton(onClick = {
                            mappings = mappings.filterNot { it.id == item.id }
                            previewPlan = null
                        }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, "Hapus pemetaan", tint = StudioColors.Rose, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = item.oldValue,
                        onValueChange = { v ->
                            mappings = mappings.toMutableList().also { it[index] = item.copy(oldValue = v) }
                            previewPlan = null
                        },
                        label = { Text("Nilai lama", fontSize = 10.sp) },
                        singleLine = true,
                        colors = studioFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = item.newValue,
                        onValueChange = { v ->
                            mappings = mappings.toMutableList().also { it[index] = item.copy(newValue = v) }
                            previewPlan = null
                        },
                        label = { Text("Nilai baru", fontSize = 10.sp) },
                        singleLine = true,
                        colors = studioFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(StudioColors.SurfaceElevated)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                .clickable {
                    mappings = mappings + RebrandMapping(id = nextId++, type = RebrandMappingType.IDENTIFIER)
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Add, null, tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Tambah pemetaan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.Cyan)
        }

        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { replaceText = !replaceText; previewPlan = null }) {
            Checkbox(checked = replaceText, onCheckedChange = { replaceText = it; previewPlan = null }, colors = CheckboxDefaults.colors(checkedColor = StudioColors.Cyan))
            Text("Ganti isi file teks yang cocok", fontSize = 11.sp, color = StudioColors.TextPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { renamePaths = !renamePaths; previewPlan = null }) {
            Checkbox(checked = renamePaths, onCheckedChange = { renamePaths = it; previewPlan = null }, colors = CheckboxDefaults.colors(checkedColor = StudioColors.Cyan))
            Text("Ganti nama file dan direktori yang cocok", fontSize = 11.sp, color = StudioColors.TextPrimary)
        }

        Spacer(Modifier.height(6.dp))
        GradientActionButton(
            text = "Analisis dan pratinjau",
            icon = Icons.Rounded.Visibility,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                previewPlan = ProjectInsightsEngine.buildMultiRebrandPlan(
                    allPaths = state.files.map { it.path },
                    textContents = state.buffers,
                    mappings = mappings,
                    replaceTextContent = replaceText,
                    renamePaths = renamePaths
                )
            }
        )

        previewPlan?.let { plan ->
            Spacer(Modifier.height(8.dp))
            if (plan.error != null) {
                Text(plan.error, fontSize = 11.sp, color = StudioColors.Rose)
            } else {
                Text(
                    "Pratinjau: ${plan.textChanges.size} file teks berubah, ${plan.renames.size} path di-rename.",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.Emerald
                )
                plan.renames.take(5).forEach { r ->
                    Text("R ${r.oldPath} → ${r.newPath}", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = StudioColors.Amber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                plan.warnings.forEach { w ->
                    Text("⚠ $w", fontSize = 9.sp, color = StudioColors.Amber)
                }
                if (plan.textChanges.isNotEmpty() || plan.renames.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    GradientActionButton(
                        text = "Masukkan rebranding ke antrean",
                        icon = Icons.Rounded.SwapHoriz,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onApplyMultiRebrand(plan)
                            previewPlan = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun UrlsAndBulkTextTab(
    state: StudioUiState,
    onApplyBulkReplace: (BulkReplacePlan) -> Unit
) {
    val detectedUrls = remember(state.buffers) { ProjectInsightsEngine.extractAllUrls(state.buffers) }
    var findQuery by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(true) }
    var previewPlan by remember { mutableStateOf<BulkReplacePlan?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard {
                Text("Ganti URL / Teks Massal", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = StudioColors.TextPrimary)
                Text(
                    "Pilih URL hasil pemindaian atau ketik teks manual. Kosongkan kolom pengganti untuk menghapus.",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it; previewPlan = null },
                    label = { Text("URL / teks yang ditemukan", fontSize = 11.sp) },
                    colors = studioFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it; previewPlan = null },
                    label = { Text("Ganti menjadi (kosongkan untuk hapus)", fontSize = 11.sp) },
                    colors = studioFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { caseSensitive = !caseSensitive; previewPlan = null }
                ) {
                    Checkbox(
                        checked = caseSensitive,
                        onCheckedChange = { caseSensitive = it; previewPlan = null },
                        colors = CheckboxDefaults.colors(checkedColor = StudioColors.Cyan)
                    )
                    Text("Peka huruf besar/kecil", fontSize = 11.sp, color = StudioColors.TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                GradientActionButton(
                    text = "Cari dan pratinjau",
                    icon = Icons.Rounded.Visibility,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        previewPlan = ProjectInsightsEngine.buildBulkReplacePlan(
                            textContents = state.buffers,
                            query = findQuery,
                            replacement = replacement,
                            caseSensitive = caseSensitive
                        )
                    }
                )
                previewPlan?.let { plan ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${plan.totalOccurrences} kecocokan di ${plan.matches.size} file.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (plan.totalOccurrences > 0) StudioColors.Emerald else StudioColors.Amber
                    )
                    plan.matches.take(8).forEach { m ->
                        Text("• ${m.path} (${m.matchCount}×)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (plan.matches.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        GradientActionButton(
                            text = "Tambahkan ke antrean GitHub",
                            icon = Icons.Rounded.SwapHoriz,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onApplyBulkReplace(plan)
                                previewPlan = null
                            }
                        )
                    }
                }
            }
        }

        item {
            Text("URL Terdeteksi (${detectedUrls.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
        }

        items(detectedUrls.take(40), key = { it }) { url ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.Surface)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp))
                    .clickable {
                        findQuery = url
                        previewPlan = null
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(url, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.Cyan, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
