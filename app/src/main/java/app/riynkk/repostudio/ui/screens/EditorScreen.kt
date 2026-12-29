package app.riynkk.repostudio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.SyntaxHighlighter
import app.riynkk.repostudio.data.KtAnimationEngine
import app.riynkk.repostudio.ui.components.GlassCard
import app.riynkk.repostudio.ui.components.KtAnimationPreviewPanel
import app.riynkk.repostudio.ui.components.GradientActionButton
import app.riynkk.repostudio.ui.theme.StudioColors
import app.riynkk.repostudio.viewmodel.StudioUiState

@Composable
fun EditorScreen(
    state: StudioUiState,
    onSwitchTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTogglePreview: () -> Unit,
    onStageFile: () -> Unit,
    onDiscardFile: () -> Unit,
    onDeleteActiveFile: (String) -> Unit,
    onToggleFind: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onToggleRegex: () -> Unit,
    onApplyReplace: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onChangeFontSize: (Int) -> Unit,
    onGoHome: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var showReplaceRow by remember { mutableStateOf(false) }
    var activeMatchIndex by remember { mutableIntStateOf(0) }
    val scrollScope = rememberCoroutineScope()

    val activePath = state.activeFilePath
    if (activePath == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Code, null, tint = StudioColors.Cyan, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Belum ada file terbuka", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Pilih file teks dari tab Home untuk mulai mengedit dengan Undo/Redo, Find & Replace regex, dan Preview.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                    Spacer(Modifier.height(14.dp))
                    GradientActionButton(text = "Buka Daftar File", onClick = onGoHome)
                }
            }
        }
        return
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = StudioColors.Surface,
            title = { Text("Hapus File?", color = StudioColors.TextPrimary) },
            text = { Text("Hapus '$activePath' dari proyek?", color = StudioColors.TextMuted, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteActiveFile(activePath)
                }) { Text("Hapus", color = StudioColors.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal", color = StudioColors.TextMuted) }
            }
        )
    }

    val content = state.activeFileContent
    val lineCount = content.count { it == '\n' } + 1
    val dirty = state.isActiveFileDirty
    val activeMeta = state.files.find { it.path == activePath }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val findComputation = remember(content, state.findQuery, state.useRegex) {
        val q = state.findQuery
        if (q.isEmpty()) {
            emptyList<IntRange>() to false
        } else {
            try {
                val regex = if (state.useRegex) {
                    Regex(q, RegexOption.IGNORE_CASE)
                } else {
                    Regex(Regex.escape(q), RegexOption.IGNORE_CASE)
                }
                regex.findAll(content).map { it.range }.take(500).toList() to false
            } catch (_: Exception) {
                emptyList<IntRange>() to true
            }
        }
    }
    val findMatches = findComputation.first
    val regexInvalid = findComputation.second
    LaunchedEffect(findMatches.size, state.findQuery) {
        activeMatchIndex = 0
    }
    fun jumpToMatch(index: Int) {
        if (findMatches.isEmpty()) return
        val wrapped = ((index % findMatches.size) + findMatches.size) % findMatches.size
        activeMatchIndex = wrapped
        val matchStart = findMatches[wrapped].first.coerceIn(0, content.length)
        val matchedLine = content.substring(0, matchStart).count { it == '\n' }
        val ratio = (matchedLine.toFloat() / lineCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val target = (vScroll.maxValue * ratio).toInt()
        scrollScope.launch { vScroll.animateScrollTo(target) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 94.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Open File Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.openTabs.forEach { tabPath ->
                val active = tabPath == activePath
                val tabDirty = state.buffers[tabPath] != state.originals[tabPath]
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) Color(0x3338BDF8) else StudioColors.Surface)
                        .border(
                            1.dp,
                            if (active) StudioColors.Cyan else StudioColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSwitchTab(tabPath) }
                        .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tabDirty) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(StudioColors.Amber)
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = tabPath.substringAfterLast('/'),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) StudioColors.TextPrimary else StudioColors.TextMuted
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup tab",
                        tint = StudioColors.TextDim,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onCloseTab(tabPath) }
                    )
                }
            }
        }

        // Toolbar (Scrollable so it fits small screens cleanly)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.Surface)
                .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                IconButton(onClick = onUndo, enabled = state.canUndo, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = if (state.canUndo) StudioColors.Cyan else StudioColors.TextDim, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onRedo, enabled = state.canRedo, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, "Redo", tint = if (state.canRedo) StudioColors.Cyan else StudioColors.TextDim, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onToggleFind, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Search, "Find & Replace", tint = if (state.showFindBar) StudioColors.Cyan else StudioColors.TextMuted, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onTogglePreview, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Visibility, "Preview", tint = if (state.showPreviewMode) StudioColors.Violet else StudioColors.TextMuted, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onToggleWordWrap, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.WrapText, "Word Wrap", tint = if (state.wordWrap) StudioColors.Cyan else StudioColors.TextMuted, modifier = Modifier.size(17.dp))
                }
                Text(
                    text = "A-",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onChangeFontSize(-1) }
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                )
                Text(
                    text = "A+",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onChangeFontSize(1) }
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                )
                if (dirty) {
                    IconButton(onClick = onDiscardFile, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Restore, "Batal ubah", tint = StudioColors.Amber, modifier = Modifier.size(17.dp))
                    }
                }
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, "Hapus file", tint = StudioColors.Rose, modifier = Modifier.size(17.dp))
                }
            }

            Spacer(Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (dirty) StudioColors.Cyan else StudioColors.SurfaceElevated)
                    .clickable(onClick = onStageFile)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (dirty) StudioColors.DarkOnAccent else StudioColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (dirty) "Stage" else "Aman",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (dirty) StudioColors.DarkOnAccent else StudioColors.TextMuted
                )
            }
        }

        // Find & Replace Bar
        if (state.showFindBar) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioColors.Cyan,
                unfocusedBorderColor = StudioColors.Border,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary,
                focusedContainerColor = Color(0xFF0A0D14),
                unfocusedContainerColor = Color(0xFF0A0D14)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.Surface)
                    .border(1.dp, StudioColors.Border, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = state.findQuery,
                        onValueChange = onFindQueryChange,
                        placeholder = { Text("Cari teks atau regex...", fontSize = 11.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.useRegex) Color(0x3338BDF8) else StudioColors.SurfaceElevated)
                            .border(1.dp, if (state.useRegex) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleRegex)
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = ".*",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (state.useRegex) StudioColors.Cyan else StudioColors.TextMuted
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val statusLabel = when {
                        state.findQuery.isEmpty() -> "Ketik kata kunci untuk mencari"
                        regexInvalid -> "Regex tidak valid"
                        findMatches.isEmpty() -> "0 hasil ditemukan"
                        else -> "${activeMatchIndex + 1} / ${findMatches.size} hasil"
                    }
                    val statusColor = when {
                        regexInvalid -> StudioColors.Rose
                        findMatches.isNotEmpty() -> StudioColors.Emerald
                        else -> StudioColors.TextMuted
                    }
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { jumpToMatch(activeMatchIndex - 1) },
                            enabled = findMatches.isNotEmpty(),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                "Hasil sebelumnya",
                                tint = if (findMatches.isNotEmpty()) StudioColors.Cyan else StudioColors.TextDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { jumpToMatch(activeMatchIndex + 1) },
                            enabled = findMatches.isNotEmpty(),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                "Hasil berikutnya",
                                tint = if (findMatches.isNotEmpty()) StudioColors.Cyan else StudioColors.TextDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (showReplaceRow) Color(0x3338BDF8) else StudioColors.SurfaceElevated)
                                .border(1.dp, if (showReplaceRow) StudioColors.Cyan else StudioColors.Border, RoundedCornerShape(8.dp))
                                .clickable { showReplaceRow = !showReplaceRow }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (showReplaceRow) "Tutup Ganti" else "Ganti",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (showReplaceRow) StudioColors.Cyan else StudioColors.TextMuted
                            )
                        }
                    }
                }
                if (findMatches.isNotEmpty() && !regexInvalid) {
                    val safeIdx = activeMatchIndex.coerceIn(0, findMatches.lastIndex)
                    val mStart = findMatches[safeIdx].first.coerceIn(0, content.length)
                    val lineIdx = content.substring(0, mStart).count { it == '\n' } + 1
                    val lineStart = content.lastIndexOf('\n', (mStart - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
                    val lineEnd = content.indexOf('\n', mStart).let { if (it == -1) content.length else it }
                    val snippet = content.substring(lineStart, lineEnd).trim().take(80)
                    Text(
                        text = "Baris $lineIdx: $snippet",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.Cyan,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A0D14))
                            .clickable { jumpToMatch(safeIdx) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                if (showReplaceRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = state.replaceQuery,
                            onValueChange = onReplaceQueryChange,
                            placeholder = { Text("Ganti dengan...", fontSize = 11.sp) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.Cyan)
                                .clickable(onClick = onApplyReplace)
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Text("Terapkan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioColors.DarkOnAccent)
                        }
                    }
                }
            }
        }

        // Main Code Editor / Preview Surface

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A0D14))
                .border(1.dp, StudioColors.Border, RoundedCornerShape(16.dp))
        ) {
            if (state.showPreviewMode) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(vScroll)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "PREVIEW · ${activeMeta?.name ?: activePath}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.Violet
                    )
                    val ktAnims = remember(activePath, content) {
                        if (activePath.endsWith(".kt", ignoreCase = true)) {
                            KtAnimationEngine.analyze(content)
                        } else emptyList()
                    }
                    if (ktAnims.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        KtAnimationPreviewPanel(specs = ktAnims)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = SyntaxHighlighter.highlight(content, activeMeta?.language ?: "Text"),
                        fontSize = state.editorFontSizeSp.sp,
                        lineHeight = (state.editorFontSizeSp * 1.6f).sp,
                        fontFamily = if (activeMeta?.language == "Markdown") FontFamily.SansSerif else FontFamily.Monospace,
                        color = StudioColors.TextPrimary
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(vScroll)
                ) {
                    Column(
                        modifier = Modifier
                            .background(Color(0xFF070A10))
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        val lineNumStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = state.editorFontSizeSp.sp,
                            lineHeight = (state.editorFontSizeSp * 1.55f).sp,
                            color = StudioColors.TextDim
                        )
                        for (i in 1..lineCount) {
                            Text(text = i.toString(), style = lineNumStyle)
                        }
                    }

                    val codeMod = if (state.wordWrap) {
                        Modifier.weight(1f).padding(12.dp)
                    } else {
                        Modifier.weight(1f).horizontalScroll(hScroll).padding(12.dp)
                    }
                    BasicTextField(
                        value = content,
                        onValueChange = onContentChange,
                        cursorBrush = SolidColor(StudioColors.Cyan),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = state.editorFontSizeSp.sp,
                            lineHeight = (state.editorFontSizeSp * 1.55f).sp,
                            color = StudioColors.TextPrimary
                        ),
                        modifier = codeMod
                    )
                }
            }

            // Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070A10))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${activeMeta?.language ?: "Text"} · UTF-8 · ${if (state.showPreviewMode) "Preview" else "Edit"}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = StudioColors.TextMuted
                )
                Text(
                    text = "$lineCount baris · ${content.length} kar",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = StudioColors.TextMuted
                )
            }
        }

        // Quick Coding Symbol Bar
        val symbols = listOf("TAB" to "    ", "{ }" to "{}", "( )" to "()", "->" to " -> ", "val " to "val ", "fun " to "fun ", "::" to "::", "\"\"" to "\"\"")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            symbols.forEach { (label, payload) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.SurfaceElevated)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                        .clickable { onInsertSymbol(payload) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(text = label, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = StudioColors.Cyan)
                }
            }
        }
    }
}
