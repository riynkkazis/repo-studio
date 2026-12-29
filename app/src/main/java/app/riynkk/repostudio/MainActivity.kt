package app.riynkk.repostudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.riynkk.repostudio.data.AppLogStore
import app.riynkk.repostudio.data.AppScreen
import app.riynkk.repostudio.ui.components.FloatingBottomNav
import app.riynkk.repostudio.ui.components.StatusToastBanner
import app.riynkk.repostudio.ui.screens.MoreScreen
import app.riynkk.repostudio.ui.screens.StudiosScreen
import app.riynkk.repostudio.ui.screens.EditorScreen
import app.riynkk.repostudio.ui.screens.GitScreen
import app.riynkk.repostudio.ui.screens.HomeScreen
import app.riynkk.repostudio.ui.screens.SplashScreen
import app.riynkk.repostudio.ui.theme.RepoStudioTheme
import app.riynkk.repostudio.ui.theme.StudioColors
import app.riynkk.repostudio.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogStore.installCrashHandler(applicationContext)
        enableEdgeToEdge()
        setContent {
            RepoStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StudioColors.ObsidianBg
                ) {
                    RepoStudioRoot()
                }
            }
        }
    }
}

@Composable
private fun RepoStudioRoot(vm: StudioViewModel = viewModel()) {
    val state = vm.uiState
    var pendingReplacePath by remember { mutableStateOf<String?>(null) }

    val openZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importZip(uri)
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportZip(uri)
    }

    val replaceAssetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val path = pendingReplacePath
        pendingReplacePath = null
        if (uri != null && path != null) {
            vm.replaceAsset(path, uri)
        }
    }

    if (state.showSplash) {
        SplashScreen(onFinished = { vm.finishSplash() })
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBg)
            .safeDrawingPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val headerIcon = when (state.currentScreen) {
                    AppScreen.HOME -> Icons.Rounded.Home
                    AppScreen.EDITOR -> Icons.Rounded.Code
                    AppScreen.STUDIOS -> Icons.Rounded.AutoAwesome
                    AppScreen.GIT -> Icons.Rounded.Source
                    AppScreen.MORE -> Icons.Rounded.Person
                }
                val headerColors = when (state.currentScreen) {
                    AppScreen.HOME -> listOf(StudioColors.Cyan, StudioColors.Indigo)
                    AppScreen.EDITOR -> listOf(StudioColors.Violet, StudioColors.Indigo)
                    AppScreen.STUDIOS -> listOf(StudioColors.Cyan, StudioColors.Violet)
                    AppScreen.GIT -> listOf(StudioColors.Emerald, StudioColors.Cyan)
                    AppScreen.MORE -> listOf(StudioColors.Indigo, StudioColors.Violet)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(headerColors)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = headerIcon,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.78f, animationSpec = tween(180))) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f, animationSpec = tween(120)))
                        },
                        label = "headerIconAnim"
                    ) { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = StudioColors.DarkOnAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (state.currentScreen) {
                            AppScreen.HOME -> "RepoStudio"
                            AppScreen.EDITOR -> state.activeFilePath?.substringAfterLast('/') ?: "Editor"
                            AppScreen.GIT -> "Git & Sync"
                            AppScreen.STUDIOS -> "RepoStudio Hub"
                            AppScreen.MORE -> "About & Developer"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (state.projectLabel == "Belum ada proyek") "Kotlin Mobile Workspace" else "${state.projectLabel} · ${state.activeBranch}",
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }

            StatusToastBanner(
                statusMessage = state.statusMessage,
                errorMessage = state.errorMessage,
                onDismiss = { vm.clearBanner() }
            )

            AnimatedContent(
                targetState = state.currentScreen,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 14 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 14 })
                },
                label = "screenTransition",
                modifier = Modifier.weight(1f)
            ) { screen ->
                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        state = state,
                        onRepoUrlChange = vm::updateRepoUrl,
                        onBranchChange = vm::updateBranchInput,
                        onTokenChange = vm::updateTokenInput,
                        onRememberTokenChange = vm::toggleRememberToken,
                        onLoadUserRepos = vm::toggleRepoPicker,
                        onSelectUserRepo = vm::selectUserRepository,
                        onOpenGitHub = vm::openGitHubRepository,
                        onImportZip = { openZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        onExportZip = { createZipLauncher.launch("repostudio-export.zip") },
                        onCompareZipWithRemote = vm::compareZipWithRemote,
                        onSearchChange = vm::updateSearchQuery,
                        onFilterChange = vm::updateFileFilter,
                        onCreateFile = vm::createNewFile,
                        onCreateFolder = vm::createNewFolder,
                        onDeleteFile = vm::deleteFile,
                        onReplaceAsset = { path ->
                            pendingReplacePath = path
                            replaceAssetLauncher.launch(arrayOf("*/*"))
                        },
                        onOpenFile = vm::openFile
                    )

                    AppScreen.EDITOR -> EditorScreen(
                        state = state,
                        onSwitchTab = vm::switchEditorTab,
                        onCloseTab = vm::closeEditorTab,
                        onContentChange = vm::updateActiveBuffer,
                        onInsertSymbol = vm::insertSymbol,
                        onUndo = vm::undoActiveBuffer,
                        onRedo = vm::redoActiveBuffer,
                        onTogglePreview = vm::togglePreviewMode,
                        onStageFile = vm::stageActiveFile,
                        onDiscardFile = vm::discardActiveChanges,
                        onDeleteActiveFile = vm::deleteFile,
                        onToggleFind = vm::toggleFindBar,
                        onFindQueryChange = vm::updateFindQuery,
                        onReplaceQueryChange = vm::updateReplaceQuery,
                        onToggleRegex = vm::toggleRegex,
                        onApplyReplace = vm::applyReplaceInActiveFile,
                        onToggleWordWrap = vm::toggleWordWrap,
                        onChangeFontSize = vm::changeFontSize,
                        onGoHome = { vm.navigate(AppScreen.HOME) }
                    )

                    AppScreen.GIT -> GitScreen(
                        state = state,
                        onSwitchBranch = vm::switchBranch,
                        onRemoveStaged = vm::removeStagedChange,
                        onCommitMessageChange = vm::updateCommitMessage,
                        onCommitPush = vm::commitAndPushToGitHub,
                        onToggleConfirmDelete = vm::toggleConfirmDeletePath,
                        onConfirmAllDeletes = vm::confirmAllDeletes,
                        onConflictModeChange = vm::setConflictMode,
                                    onOverwriteConfirmedChange = vm::setOverwriteConfirmed,
                        onToggleSelectSyncPath = vm::toggleSelectedSyncPath,
                        onPushSyncPlan = vm::pushSyncPlanToGitHub,
                        onRefreshActions = vm::refreshActions,
                        onTriggerWorkflow = vm::triggerWorkflow,
                        onCancelWorkflowRun = vm::cancelWorkflowRun,
                        onDeleteWorkflowRun = vm::deleteWorkflowRun,
                        onDeleteAllWorkflowRuns = vm::deleteAllWorkflowRuns
                    )

                    AppScreen.STUDIOS -> StudiosScreen(
                        state = state,
                        onSelectTab = vm::selectStudioTab,
                        onPreviewRebrand = vm::previewRebrand,
                        onApplyRebrand = vm::applyRebrand,
                        onApplyMultiRebrand = vm::applyMultiRebrand,
                        onApplyBulkReplace = vm::applyBulkReplace,
                        onOpenFileInEditor = { path -> state.files.firstOrNull { it.path == path }?.let(vm::openFile) },
                        onRequestAssetPreview = { path -> vm.loadAssetPreview(path, forceRetry = false) },
                        onRollbackRebrand = vm::rollbackLastRebrand,
                        onReplaceAsset = { path ->
                            pendingReplacePath = path
                            replaceAssetLauncher.launch(arrayOf("*/*"))
                        },
                        onDeleteAsset = vm::deleteFile,
                        onApplyPalette = vm::applyAppearancePalette,
                        onSelectLocale = vm::selectLocalePath,
                        onAddLocale = vm::addNewLocale,
                        onSaveStringEntry = vm::saveStringResource
                    )

                    AppScreen.MORE -> MoreScreen(
                        hasSavedToken = state.hasSavedToken,
                        onReplaySplash = vm::replaySplash,
                        onClearToken = vm::clearSavedToken,
                        onSaveOAuthToken = vm::saveOAuthToken
                    )
                }
            }
        }

        FloatingBottomNav(
            currentScreen = state.currentScreen,
            stagedCount = state.stagedChanges.size + (state.syncPlan?.entries?.size ?: 0),
            onSelect = vm::navigate,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
