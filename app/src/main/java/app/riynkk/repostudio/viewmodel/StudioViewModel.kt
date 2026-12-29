package app.riynkk.repostudio.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.riynkk.repostudio.data.AppIdentityEngine
import app.riynkk.repostudio.data.AppIdentityInfo
import app.riynkk.repostudio.data.AppScreen
import app.riynkk.repostudio.data.AppearanceEngine
import app.riynkk.repostudio.data.BulkReplacePlan
import app.riynkk.repostudio.data.MultiRebrandPlan
import app.riynkk.repostudio.data.LanguageEngine
import app.riynkk.repostudio.data.RebrandPlan
import app.riynkk.repostudio.data.StudioTab
import app.riynkk.repostudio.data.ThemePalette
import app.riynkk.repostudio.data.DiffLine
import app.riynkk.repostudio.data.DiffType
import app.riynkk.repostudio.data.DiffUtils
import app.riynkk.repostudio.data.EditorHistory
import app.riynkk.repostudio.data.FileFilter
import app.riynkk.repostudio.data.GitBlobUtils
import app.riynkk.repostudio.data.GitHubApi
import app.riynkk.repostudio.data.GitHubRepoMeta
import app.riynkk.repostudio.data.GitSyncEngine
import app.riynkk.repostudio.data.ProjectSource
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.data.StagedChange
import app.riynkk.repostudio.data.SyncChangeType
import app.riynkk.repostudio.data.SyncConflictMode
import app.riynkk.repostudio.data.SyncPlan
import app.riynkk.repostudio.data.TokenStore
import app.riynkk.repostudio.data.WorkflowInfo
import app.riynkk.repostudio.data.WorkflowRunInfo
import app.riynkk.repostudio.data.ZipCore
import app.riynkk.repostudio.data.ZipProjectManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class StudioUiState(
    val showSplash: Boolean = true,
    val currentScreen: AppScreen = AppScreen.HOME,
    val isLoading: Boolean = false,
    val loadingLabel: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,

    // Connection & Project
    val source: ProjectSource = ProjectSource.NONE,
    val repoUrlInput: String = "",
    val branchInput: String = "",
    val tokenInput: String = "",
    val rememberToken: Boolean = true,
    val hasSavedToken: Boolean = false,
    val encryptionAvailable: Boolean = true,
    val userRepos: List<GitHubRepoMeta> = emptyList(),
    val showRepoPicker: Boolean = false,
    val isRefreshingActions: Boolean = false,
    val loadingAssetPaths: Set<String> = emptySet(),
    val failedAssetPaths: Map<String, String> = emptyMap(),
    val owner: String = "",
    val repoName: String = "",
    val activeBranch: String = "main",
    val baseCommitSha: String? = null,
    val baseFileBlobs: Map<String, String> = emptyMap(),
    val branches: List<String> = emptyList(),
    val projectLabel: String = "Belum ada proyek",
    val files: List<RepoFile> = emptyList(),
    val searchQuery: String = "",
    val fileFilter: FileFilter = FileFilter.ALL,
    val strippedRootPrefix: String? = null,

    // Editor
    val openTabs: List<String> = emptyList(),
    val activeFilePath: String? = null,
    val buffers: Map<String, String> = emptyMap(),
    val originals: Map<String, String> = emptyMap(),
    val binaryEntries: Map<String, ByteArray> = emptyMap(),
    val histories: Map<String, EditorHistory> = emptyMap(),
    val editorFontSizeSp: Int = 12,
    val wordWrap: Boolean = false,
    val showFindBar: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val useRegex: Boolean = false,
    val showPreviewMode: Boolean = false,

    // Git, Sync & Actions
    val stagedChanges: Map<String, StagedChange> = emptyMap(),
    val commitMessage: String = "feat: update files via RepoStudio Android",
    val syncPlan: SyncPlan? = null,
    val confirmedDeletePaths: Set<String> = emptySet(),
    val selectedSyncPaths: Set<String> = emptySet(),
    val conflictMode: SyncConflictMode = SyncConflictMode.SKIP_CONFLICTS,
    val overwriteConfirmed: Boolean = false,
    val workflows: List<WorkflowInfo> = emptyList(),
    val workflowRuns: List<WorkflowRunInfo> = emptyList(),

    // Studios
    val activeStudioTab: StudioTab = StudioTab.IDENTITY,
    val identityInfo: AppIdentityInfo = AppIdentityInfo(),
    val rebrandPlan: RebrandPlan? = null,
    val lastRebrandSnapshot: Map<String, String> = emptyMap(),
    val appearancePalette: ThemePalette = ThemePalette(),
    val selectedLocalePath: String? = null
) {
    val canRollbackRebrand: Boolean get() = lastRebrandSnapshot.isNotEmpty()

    val activeFileContent: String
        get() = activeFilePath?.let { buffers[it] }.orEmpty()

    val isActiveFileDirty: Boolean
        get() {
            val path = activeFilePath ?: return false
            return buffers[path] != originals[path]
        }

    val canUndo: Boolean
        get() = activeFilePath?.let { histories[it]?.undoStack?.isNotEmpty() } == true

    val canRedo: Boolean
        get() = activeFilePath?.let { histories[it]?.redoStack?.isNotEmpty() } == true

    val filteredFiles: List<RepoFile>
        get() {
            val q = searchQuery.trim().lowercase()
            return files.filter { file ->
                val matchesFilter = when (fileFilter) {
                    FileFilter.ALL -> true
                    FileFilter.TEXT -> !file.isBinary && !file.isFolderPlaceholder
                    FileFilter.BINARY -> file.isBinary
                    FileFilter.MODIFIED -> stagedChanges.containsKey(file.path) || (buffers.containsKey(file.path) && buffers[file.path] != originals[file.path])
                }
                val matchesQuery = q.isEmpty() ||
                    file.path.lowercase().contains(q) ||
                    file.language.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val githubApi = GitHubApi()
    private val zipManager = ZipProjectManager(application.applicationContext)
    private val tokenStore = TokenStore(application.applicationContext)

    var uiState by mutableStateOf(
        StudioUiState(
            tokenInput = tokenStore.getToken(),
            hasSavedToken = tokenStore.hasPersistedToken(),
            encryptionAvailable = tokenStore.isEncryptionAvailable()
        )
    )
        private set

    fun finishSplash() {
        uiState = uiState.copy(showSplash = false)
    }

    fun replaySplash() {
        uiState = uiState.copy(showSplash = true)
    }

    fun navigate(screen: AppScreen) {
        uiState = uiState.copy(currentScreen = screen)
    }

    fun clearBanner() {
        uiState = uiState.copy(statusMessage = null, errorMessage = null)
    }

    fun updateRepoUrl(value: String) {
        uiState = uiState.copy(repoUrlInput = value)
    }

    fun updateBranchInput(value: String) {
        uiState = uiState.copy(branchInput = value)
    }

    fun updateTokenInput(value: String) {
        uiState = uiState.copy(tokenInput = value)
    }

    fun toggleRememberToken(remember: Boolean) {
        uiState = uiState.copy(rememberToken = remember)
    }

    fun saveOAuthToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        tokenStore.saveToken(clean, uiState.rememberToken)
        uiState = uiState.copy(
            tokenInput = clean,
            hasSavedToken = true,
            statusMessage = "Login GitHub berhasil! Akses disimpan terenkripsi."
        )
    }

    fun clearSavedToken() {
        tokenStore.clearToken()
        uiState = uiState.copy(
            tokenInput = "",
            hasSavedToken = false,
            userRepos = emptyList(),
            statusMessage = "Token GitHub dihapus dari penyimpanan terenkripsi."
        )
    }

    fun updateSearchQuery(q: String) {
        uiState = uiState.copy(searchQuery = q)
    }

    fun updateFileFilter(filter: FileFilter) {
        uiState = uiState.copy(fileFilter = filter)
    }

    private fun resolveActiveToken(): String {
        val typed = uiState.tokenInput.trim()
        return if (typed.isNotBlank()) typed else tokenStore.getToken()
    }

    fun loadUserRepositories() {
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Masukkan token GitHub terlebih dahulu untuk memuat daftar repository.")
            return
        }
        tokenStore.saveToken(token, uiState.rememberToken)
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Memuat daftar repository...", errorMessage = null)
            try {
                val repos = githubApi.listUserRepositories(token)
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    userRepos = repos,
                    showRepoPicker = true,
                    hasSavedToken = tokenStore.hasPersistedToken(),
                    statusMessage = "${repos.size} repository ditemukan."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal memuat daftar repository."
                )
            }
        }
    }

    fun selectUserRepository(meta: GitHubRepoMeta) {
        uiState = uiState.copy(
            repoUrlInput = "https://github.com/${meta.owner}/${meta.repo}",
            branchInput = meta.defaultBranch,
            showRepoPicker = false
        )
        openGitHubRepository()
    }

    fun openGitHubRepository() {
        val parsed = githubApi.parseRepoUrl(uiState.repoUrlInput)
        if (parsed == null) {
            uiState = uiState.copy(errorMessage = "Format alamat repository tidak valid. Gunakan owner/repo atau URL GitHub.")
            return
        }
        val (owner, repo) = parsed
        val token = resolveActiveToken()
        if (token.isNotBlank()) {
            tokenStore.saveToken(token, uiState.rememberToken)
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Membuka $owner/$repo...", errorMessage = null, statusMessage = null)
            try {
                val meta = githubApi.getRepoMeta(owner, repo, token)
                val targetBranch = uiState.branchInput.trim().ifBlank { meta.defaultBranch }
                val branches = try {
                    githubApi.getBranches(owner, repo, token)
                } catch (_: Exception) {
                    listOf(targetBranch)
                }
                val treeResult = githubApi.getTreeFiles(owner, repo, targetBranch, token)
                val workflows = try {
                    githubApi.getWorkflows(owner, repo, token)
                } catch (_: Exception) {
                    emptyList()
                }
                val runs = try {
                    githubApi.getWorkflowRuns(owner, repo, token)
                } catch (_: Exception) {
                    emptyList()
                }

                val truncNote = if (treeResult.truncated) " (peringatan: tree terlalu besar/terpotong)." else "."
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    source = ProjectSource.GITHUB,
                    owner = owner,
                    repoName = repo,
                    activeBranch = targetBranch,
                    baseCommitSha = treeResult.headCommitSha,
                    baseFileBlobs = treeResult.files.associate { it.path to it.blobSha },
                    branches = if (branches.contains(targetBranch)) branches else listOf(targetBranch) + branches,
                    projectLabel = "$owner/$repo",
                    files = treeResult.files,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = emptyMap(),
                    originals = emptyMap(),
                    binaryEntries = emptyMap(),
                    histories = emptyMap(),
                    stagedChanges = emptyMap(),
                    syncPlan = null,
                    confirmedDeletePaths = emptySet(),
                    workflows = workflows,
                    workflowRuns = runs,
                    hasSavedToken = tokenStore.hasPersistedToken(),
                    statusMessage = "Repository $owner/$repo dibuka (${treeResult.files.size} file)$truncNote"
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal membuka repository GitHub."
                )
            }
        }
    }

    fun switchBranch(newBranch: String) {
        if (uiState.source != ProjectSource.GITHUB || newBranch == uiState.activeBranch) return
        val token = resolveActiveToken()
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Pindah ke branch $newBranch...", errorMessage = null)
            try {
                val treeResult = githubApi.getTreeFiles(uiState.owner, uiState.repoName, newBranch, token)
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    activeBranch = newBranch,
                    branchInput = newBranch,
                    baseCommitSha = treeResult.headCommitSha,
                    baseFileBlobs = treeResult.files.associate { it.path to it.blobSha },
                    files = treeResult.files,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = emptyMap(),
                    originals = emptyMap(),
                    binaryEntries = emptyMap(),
                    histories = emptyMap(),
                    stagedChanges = emptyMap(),
                    syncPlan = null,
                    confirmedDeletePaths = emptySet(),
                    statusMessage = "Berpindah ke branch $newBranch (${treeResult.files.size} file)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal berpindah branch."
                )
            }
        }
    }

    fun importZip(uri: Uri) {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Membaca & memvalidasi ZIP...", errorMessage = null)
            try {
                val imported = zipManager.importZip(uri)
                val displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Proyek ZIP"
                val warnNote = if (imported.warnings.isNotEmpty()) {
                    " (${imported.warnings.size} peringatan: duplikat ditangani)."
                } else ""
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    source = ProjectSource.ZIP,
                    projectLabel = displayName,
                    files = imported.files,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = imported.textContents,
                    originals = imported.textContents,
                    binaryEntries = imported.binaryEntries,
                    histories = emptyMap(),
                    stagedChanges = emptyMap(),
                    syncPlan = null,
                    confirmedDeletePaths = emptySet(),
                    strippedRootPrefix = imported.strippedRootPrefix,
                    statusMessage = "Arsip ZIP dimuat (${imported.files.size} file)$warnNote"
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal membaca file ZIP."
                )
            }
        }
    }

    fun exportZip(targetUri: Uri) {
        if (uiState.buffers.isEmpty() && uiState.binaryEntries.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Belum ada isi proyek untuk diekspor.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Mengekspor arsip ZIP...", errorMessage = null)
            try {
                zipManager.exportZip(
                    targetUri = targetUri,
                    textContents = uiState.buffers,
                    binaryEntries = uiState.binaryEntries,
                    rootPrefix = uiState.strippedRootPrefix
                )
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    statusMessage = "Arsip ZIP berhasil diekspor (${uiState.buffers.size + uiState.binaryEntries.size} file)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal mengekspor ZIP."
                )
            }
        }
    }

    fun compareZipWithRemote() {
        if (uiState.buffers.isEmpty() && uiState.binaryEntries.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Impor file ZIP lokal terlebih dahulu sebelum membandingkan dengan GitHub.")
            return
        }
        val parsed = githubApi.parseRepoUrl(uiState.repoUrlInput)
        if (parsed == null) {
            uiState = uiState.copy(errorMessage = "Isi URL atau owner/repo GitHub target terlebih dahulu.")
            return
        }
        val (owner, repo) = parsed
        val token = resolveActiveToken()
        if (token.isNotBlank()) {
            tokenStore.saveToken(token, uiState.rememberToken)
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Membandingkan Git Blob SHA dengan remote...", errorMessage = null)
            try {
                val meta = githubApi.getRepoMeta(owner, repo, token)
                val branch = uiState.branchInput.trim().ifBlank { meta.defaultBranch }
                val remoteTree = githubApi.getTreeFiles(owner, repo, branch, token)
                val plan = GitSyncEngine.buildSyncPlan(
                    localTextContents = uiState.buffers,
                    localBinaryEntries = uiState.binaryEntries,
                    remoteTree = remoteTree.files,
                    baseCommitSha = uiState.baseCommitSha,
                    remoteHeadSha = remoteTree.headCommitSha,
                    baseFileBlobs = uiState.baseFileBlobs,
                    isTreeTruncated = remoteTree.truncated
                )
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    owner = owner,
                    repoName = repo,
                    activeBranch = branch,
                    syncPlan = plan,
                    confirmedDeletePaths = emptySet(),
                    selectedSyncPaths = (plan.added + plan.modified + plan.renamed).map { it.path }.toSet(),
                    conflictMode = if (plan.conflictingPaths.isNotEmpty() || plan.isTreeTruncated) SyncConflictMode.CANCEL else SyncConflictMode.SKIP_CONFLICTS,
                    overwriteConfirmed = false,
                    currentScreen = AppScreen.GIT,
                    statusMessage = if (plan.isTreeTruncated) {
                        "Sinkronisasi diblokir: Git Tree remote terpotong (truncated=true)."
                    } else {
                        "Perbandingan selesai: +${plan.added.size} baru, ~${plan.modified.size} ubah, R${plan.renamed.size} rename, -${plan.deleted.size} hilang."
                    }
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal membandingkan ZIP dengan repository remote."
                )
            }
        }
    }

    fun toggleConfirmDeletePath(path: String) {
        val next = if (path in uiState.confirmedDeletePaths) {
            uiState.confirmedDeletePaths - path
        } else {
            uiState.confirmedDeletePaths + path
        }
        uiState = uiState.copy(confirmedDeletePaths = next)
    }

    fun confirmAllDeletes(confirm: Boolean) {
        val all = uiState.syncPlan?.deleted?.map { it.path }?.toSet().orEmpty()
        uiState = uiState.copy(confirmedDeletePaths = if (confirm) all else emptySet())
    }

    fun setConflictMode(mode: SyncConflictMode) {
        uiState = uiState.copy(conflictMode = mode, overwriteConfirmed = false)
    }

    fun setOverwriteConfirmed(confirmed: Boolean) {
        uiState = uiState.copy(overwriteConfirmed = confirmed)
    }

    fun pushSyncPlanToGitHub() {
        val plan = uiState.syncPlan ?: return
        if (plan.isTreeTruncated) {
            uiState = uiState.copy(errorMessage = "Sinkronisasi diblokir karena Git Tree remote terpotong (truncated=true). Muat ulang tree lengkap atau batalkan.")
            return
        }
        if (plan.conflictingPaths.isNotEmpty() && uiState.conflictMode == SyncConflictMode.CANCEL) {
            uiState = uiState.copy(errorMessage = "Sinkronisasi dibatalkan karena terdapat konflik. Pilih 'Lewati file konflik' atau 'Timpa file konflik' untuk melanjutkan.")
            return
        }
        if (uiState.conflictMode == SyncConflictMode.OVERWRITE_CONFLICTS && plan.conflictingPaths.isNotEmpty() && !uiState.overwriteConfirmed) {
            uiState = uiState.copy(errorMessage = "Centang konfirmasi overwrite terlebih dahulu sebelum menimpa file konflik.")
            return
        }
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Masukkan token GitHub terlebih dahulu untuk mengirim sinkronisasi.")
            return
        }
        val changes = GitSyncEngine.materializeChanges(
            plan = plan,
            selectedPaths = uiState.selectedSyncPaths,
            confirmedDeletePaths = uiState.confirmedDeletePaths,
            conflictMode = uiState.conflictMode,
            overwriteConfirmed = uiState.overwriteConfirmed
        )
        if (changes.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Tidak ada perubahan yang dipilih untuk dikirim.")
            return
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Memvalidasi & mengirim commit sinkronisasi...", errorMessage = null)
            try {
                // Always verify remote head SHA against the reviewed snapshot (even when overwriting conflicts)
                val expectedSha = plan.remoteHeadSha
                val sha = githubApi.commitMultipleFiles(
                    owner = uiState.owner,
                    repo = uiState.repoName,
                    branch = uiState.activeBranch,
                    message = uiState.commitMessage,
                    changes = changes,
                    token = token,
                    expectedHeadSha = expectedSha
                )
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    baseCommitSha = sha,
                    syncPlan = null,
                    confirmedDeletePaths = emptySet(),
                    selectedSyncPaths = emptySet(),
                    statusMessage = "Sinkronisasi berhasil dikirim sebagai commit ${sha.take(7)} (${changes.size} operasi)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal mengirim sinkronisasi ke GitHub."
                )
            }
        }
    }

    fun openFile(file: RepoFile) {
        if (file.isFolderPlaceholder) return
        if (file.isBinary) {
            uiState = uiState.copy(errorMessage = "${file.name} adalah file biner (${file.size} byte). Gunakan tombol Ganti Aset untuk mengganti byte aslinya.")
            return
        }
        val alreadyLoaded = uiState.buffers.containsKey(file.path)
        if (alreadyLoaded) {
            val tabs = if (file.path in uiState.openTabs) uiState.openTabs else uiState.openTabs + file.path
            uiState = uiState.copy(
                openTabs = tabs,
                activeFilePath = file.path,
                currentScreen = AppScreen.EDITOR
            )
            return
        }

        if (uiState.source != ProjectSource.GITHUB) {
            uiState = uiState.copy(errorMessage = "Isi file tidak ditemukan.")
            return
        }

        val token = resolveActiveToken()
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Membuka ${file.name}...", errorMessage = null)
            try {
                val bytes = githubApi.getFileContentBytes(uiState.owner, uiState.repoName, uiState.activeBranch, file.path, token)
                if (GitBlobUtils.isBinaryContent(bytes)) {
                    uiState = uiState.copy(
                        isLoading = false,
                        loadingLabel = "",
                        binaryEntries = uiState.binaryEntries + (file.path to bytes),
                        files = uiState.files.map { if (it.path == file.path) it.copy(isBinary = true) else it },
                        errorMessage = "${file.name} terdeteksi sebagai file biner berdasarkan isi byte."
                    )
                    return@launch
                }
                val content = String(bytes, Charsets.UTF_8)
                val tabs = if (file.path in uiState.openTabs) uiState.openTabs else uiState.openTabs + file.path
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    openTabs = tabs,
                    activeFilePath = file.path,
                    buffers = uiState.buffers + (file.path to content),
                    originals = uiState.originals + (file.path to content),
                    currentScreen = AppScreen.EDITOR
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal mengambil isi ${file.name}."
                )
            }
        }
    }

    fun createNewFile(rawPath: String) {
        val safePath = try {
            ZipCore.sanitizeEntryPath(rawPath)
        } catch (e: Exception) {
            uiState = uiState.copy(errorMessage = e.message ?: "Path file tidak valid.")
            return
        }
        if (uiState.files.any { it.path == safePath }) {
            uiState = uiState.copy(errorMessage = "File '$safePath' sudah ada.")
            return
        }
        val newFile = RepoFile(path = safePath, size = 0L, isBinary = false)
        val change = StagedChange(
            path = safePath,
            oldContent = "",
            newContent = "",
            diffLines = listOf(DiffLine(DiffType.ADDED, "(file baru)", 1))
        )
        uiState = uiState.copy(
            files = (uiState.files + newFile).sortedBy { it.path.lowercase() },
            buffers = uiState.buffers + (safePath to ""),
            originals = uiState.originals + (safePath to ""),
            openTabs = uiState.openTabs + safePath,
            activeFilePath = safePath,
            stagedChanges = uiState.stagedChanges + (safePath to change),
            currentScreen = AppScreen.EDITOR,
            statusMessage = "File '$safePath' dibuat."
        )
    }

    fun createNewFolder(rawFolder: String) {
        val clean = try {
            ZipCore.sanitizeEntryPath("$rawFolder/.gitkeep")
        } catch (e: Exception) {
            uiState = uiState.copy(errorMessage = e.message ?: "Nama folder tidak valid.")
            return
        }
        if (uiState.files.any { it.path == clean }) {
            uiState = uiState.copy(errorMessage = "Folder '$rawFolder' sudah ada.")
            return
        }
        val file = RepoFile(path = clean, size = 0L, isBinary = false)
        val change = StagedChange(
            path = clean,
            oldContent = "",
            newContent = "",
            diffLines = listOf(DiffLine(DiffType.ADDED, "(folder baru)", 1))
        )
        uiState = uiState.copy(
            files = (uiState.files + file).sortedBy { it.path.lowercase() },
            buffers = uiState.buffers + (clean to ""),
            originals = uiState.originals + (clean to ""),
            stagedChanges = uiState.stagedChanges + (clean to change),
            statusMessage = "Folder '$rawFolder' dibuat (dengan .gitkeep)."
        )
    }

    fun deleteFile(path: String) {
        val change = StagedChange(
            path = path,
            oldContent = uiState.originals[path].orEmpty(),
            newContent = "",
            diffLines = listOf(DiffLine(DiffType.REMOVED, "(file dihapus)", 1)),
            isDeleted = true
        )
        val nextTabs = uiState.openTabs.filterNot { it == path }
        uiState = uiState.copy(
            files = uiState.files.filterNot { it.path == path },
            buffers = uiState.buffers - path,
            binaryEntries = uiState.binaryEntries - path,
            openTabs = nextTabs,
            activeFilePath = if (uiState.activeFilePath == path) nextTabs.lastOrNull() else uiState.activeFilePath,
            stagedChanges = uiState.stagedChanges + (path to change),
            statusMessage = "'${path.substringAfterLast('/')}' dihapus dan ditandai pada antrean commit."
        )
    }

    fun replaceAsset(path: String, uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        input.copyTo(out)
                        out.toByteArray()
                    } ?: throw IllegalStateException("Tidak dapat membaca file aset.")
                }
                val isBin = GitBlobUtils.isBinaryContent(bytes)
                val sha = GitBlobUtils.computeBlobSha(bytes)
                val change = StagedChange(
                    path = path,
                    oldContent = "",
                    newContent = if (isBin) "" else String(bytes, Charsets.UTF_8),
                    diffLines = listOf(DiffLine(DiffType.ADDED, "Aset diganti (${bytes.size} byte, sha ${sha.take(7)})", 1)),
                    isBinary = isBin,
                    binaryBytes = if (isBin) bytes else null
                )
                uiState = uiState.copy(
                    binaryEntries = if (isBin) uiState.binaryEntries + (path to bytes) else uiState.binaryEntries - path,
                    buffers = if (!isBin) uiState.buffers + (path to String(bytes, Charsets.UTF_8)) else uiState.buffers - path,
                    files = uiState.files.map {
                        if (it.path == path) it.copy(size = bytes.size.toLong(), isBinary = isBin, blobSha = sha) else it
                    },
                    stagedChanges = uiState.stagedChanges + (path to change),
                    statusMessage = "Aset '${path.substringAfterLast('/')}' berhasil diganti (${bytes.size} byte)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(errorMessage = e.message ?: "Gagal mengganti aset.")
            }
        }
    }

    fun switchEditorTab(path: String) {
        uiState = uiState.copy(activeFilePath = path)
    }

    fun closeEditorTab(path: String) {
        val nextTabs = uiState.openTabs.filterNot { it == path }
        val nextActive = if (uiState.activeFilePath == path) nextTabs.lastOrNull() else uiState.activeFilePath
        uiState = uiState.copy(openTabs = nextTabs, activeFilePath = nextActive)
    }

    fun updateActiveBuffer(newContent: String) {
        val path = uiState.activeFilePath ?: return
        val prevContent = uiState.buffers[path].orEmpty()
        if (newContent == prevContent) return
        val prevHistory = uiState.histories[path] ?: EditorHistory()
        val nextUndo = (prevHistory.undoStack + prevContent).takeLast(50)
        uiState = uiState.copy(
            buffers = uiState.buffers + (path to newContent),
            histories = uiState.histories + (path to EditorHistory(undoStack = nextUndo, redoStack = emptyList()))
        )
    }

    fun undoActiveBuffer() {
        val path = uiState.activeFilePath ?: return
        val history = uiState.histories[path] ?: return
        if (history.undoStack.isEmpty()) return
        val current = uiState.buffers[path].orEmpty()
        val restored = history.undoStack.last()
        uiState = uiState.copy(
            buffers = uiState.buffers + (path to restored),
            histories = uiState.histories + (
                path to EditorHistory(
                    undoStack = history.undoStack.dropLast(1),
                    redoStack = (history.redoStack + current).takeLast(50)
                )
                )
        )
    }

    fun redoActiveBuffer() {
        val path = uiState.activeFilePath ?: return
        val history = uiState.histories[path] ?: return
        if (history.redoStack.isEmpty()) return
        val current = uiState.buffers[path].orEmpty()
        val next = history.redoStack.last()
        uiState = uiState.copy(
            buffers = uiState.buffers + (path to next),
            histories = uiState.histories + (
                path to EditorHistory(
                    undoStack = (history.undoStack + current).takeLast(50),
                    redoStack = history.redoStack.dropLast(1)
                )
                )
        )
    }

    fun insertSymbol(symbol: String) {
        val path = uiState.activeFilePath ?: return
        updateActiveBuffer(uiState.buffers[path].orEmpty() + symbol)
    }

    fun discardActiveChanges() {
        val path = uiState.activeFilePath ?: return
        val original = uiState.originals[path] ?: return
        uiState = uiState.copy(
            buffers = uiState.buffers + (path to original),
            histories = uiState.histories - path,
            stagedChanges = uiState.stagedChanges - path,
            statusMessage = "Perubahan pada ${path.substringAfterLast('/')} dibatalkan."
        )
    }

    fun stageActiveFile() {
        val path = uiState.activeFilePath ?: return
        val oldText = uiState.originals[path].orEmpty()
        val newText = uiState.buffers[path].orEmpty()
        if (oldText == newText) {
            uiState = uiState.copy(statusMessage = "Tidak ada perubahan pada file ini.")
            return
        }
        val diff = DiffUtils.computeCompactDiff(oldText, newText)
        val change = StagedChange(path = path, oldContent = oldText, newContent = newText, diffLines = diff)
        uiState = uiState.copy(
            stagedChanges = uiState.stagedChanges + (path to change),
            statusMessage = "${path.substringAfterLast('/')} masuk ke antrean Git Diff."
        )
    }

    fun removeStagedChange(path: String) {
        uiState = uiState.copy(stagedChanges = uiState.stagedChanges - path)
    }

    fun toggleFindBar() {
        uiState = uiState.copy(showFindBar = !uiState.showFindBar)
    }

    fun togglePreviewMode() {
        uiState = uiState.copy(showPreviewMode = !uiState.showPreviewMode)
    }

    fun updateFindQuery(q: String) {
        uiState = uiState.copy(findQuery = q)
    }

    fun updateReplaceQuery(q: String) {
        uiState = uiState.copy(replaceQuery = q)
    }

    fun toggleRegex() {
        uiState = uiState.copy(useRegex = !uiState.useRegex)
    }

    fun toggleWordWrap() {
        uiState = uiState.copy(wordWrap = !uiState.wordWrap)
    }

    fun changeFontSize(delta: Int) {
        val next = (uiState.editorFontSizeSp + delta).coerceIn(10, 20)
        uiState = uiState.copy(editorFontSizeSp = next)
    }

    fun applyReplaceInActiveFile() {
        val path = uiState.activeFilePath ?: return
        val q = uiState.findQuery
        if (q.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Masukkan kata yang ingin dicari.")
            return
        }
        val current = uiState.buffers[path].orEmpty()
        try {
            val updated = if (uiState.useRegex) {
                current.replace(Regex(q), uiState.replaceQuery)
            } else {
                current.replace(q, uiState.replaceQuery)
            }
            if (updated == current) {
                uiState = uiState.copy(statusMessage = "Tidak ada teks yang cocok.")
            } else {
                updateActiveBuffer(updated)
                uiState = uiState.copy(statusMessage = "Teks berhasil diganti.")
            }
        } catch (e: Exception) {
            uiState = uiState.copy(errorMessage = "Regex tidak valid: ${e.message}")
        }
    }

    fun updateCommitMessage(msg: String) {
        uiState = uiState.copy(commitMessage = msg)
    }

    fun commitAndPushToGitHub() {
        if (uiState.source != ProjectSource.GITHUB) {
            uiState = uiState.copy(errorMessage = "Untuk ZIP lokal, gunakan tombol 'Bandingkan dengan GitHub' atau 'Ekspor ZIP'.")
            return
        }
        val changes = uiState.stagedChanges.values.toList()
        if (changes.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Antrean commit masih kosong. Simpan perubahan di Editor dulu.")
            return
        }
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Masukkan Personal Access Token GitHub di tab Home dulu.")
            return
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Mengirim ${changes.size} perubahan...", errorMessage = null)
            try {
                val sha = githubApi.commitMultipleFiles(
                    owner = uiState.owner,
                    repo = uiState.repoName,
                    branch = uiState.activeBranch,
                    message = uiState.commitMessage,
                    changes = changes,
                    token = token,
                    expectedHeadSha = uiState.baseCommitSha
                )
                val updatedOriginals = uiState.originals.toMutableMap()
                for (c in changes) {
                    if (c.isDeleted) updatedOriginals.remove(c.path)
                    else if (!c.isBinary) updatedOriginals[c.path] = c.newContent
                }
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    baseCommitSha = sha,
                    originals = updatedOriginals,
                    stagedChanges = emptyMap(),
                    statusMessage = "Commit ${sha.take(7)} berhasil dikirim ke branch ${uiState.activeBranch}."
                )
                refreshActions()
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal mengirim commit ke GitHub."
                )
            }
        }
    }

    fun toggleRepoPicker() {
        if (uiState.userRepos.isEmpty()) {
            loadUserRepositories()
        } else {
            uiState = uiState.copy(showRepoPicker = !uiState.showRepoPicker)
        }
    }

    fun loadAssetPreview(path: String, forceRetry: Boolean = false) {
        if (uiState.source != ProjectSource.GITHUB) return
        if (!forceRetry && (uiState.binaryEntries.containsKey(path) || uiState.buffers.containsKey(path))) return
        if (path in uiState.loadingAssetPaths) return

        val token = resolveActiveToken()
        val owner = uiState.owner
        val repo = uiState.repoName
        val branch = uiState.activeBranch.ifBlank { "main" }
        val ext = path.substringAfterLast('.', "").lowercase()
        val isTextAsset = ext in setOf("xml", "svg", "json", "kt", "kts", "java", "txt", "md")
        val isBinaryImage = ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "ico")

        viewModelScope.launch {
            uiState = uiState.copy(
                loadingAssetPaths = uiState.loadingAssetPaths + path,
                failedAssetPaths = uiState.failedAssetPaths - path
            )
            try {
                val bytes = githubApi.getFileContentBytes(owner, repo, branch, path, token)
                if (bytes.isEmpty()) {
                    throw IllegalStateException("File kosong (0 byte).")
                }
                if (isBinaryImage || (!isTextAsset && GitBlobUtils.isBinaryContent(bytes))) {
                    uiState = uiState.copy(
                        binaryEntries = uiState.binaryEntries + (path to bytes),
                        loadingAssetPaths = uiState.loadingAssetPaths - path,
                        failedAssetPaths = uiState.failedAssetPaths - path
                    )
                } else {
                    val text = String(bytes, Charsets.UTF_8)
                    uiState = uiState.copy(
                        buffers = uiState.buffers + (path to text),
                        loadingAssetPaths = uiState.loadingAssetPaths - path,
                        failedAssetPaths = uiState.failedAssetPaths - path
                    )
                }
            } catch (e: Exception) {
                app.riynkk.repostudio.data.AppLogStore.record(
                    app.riynkk.repostudio.data.LogLevel.ERROR,
                    "Asset",
                    "Gagal memuat $path: ${e.message ?: "unknown"}",
                    e
                )
                uiState = uiState.copy(
                    loadingAssetPaths = uiState.loadingAssetPaths - path,
                    failedAssetPaths = uiState.failedAssetPaths + (path to (e.message ?: "Gagal memuat aset"))
                )
            }
        }
    }

    fun refreshActions() {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = resolveActiveToken()
        viewModelScope.launch {
            uiState = uiState.copy(isRefreshingActions = true)
            try {
                val workflows = githubApi.getWorkflows(uiState.owner, uiState.repoName, token)
                val runs = githubApi.getWorkflowRuns(uiState.owner, uiState.repoName, token)
                uiState = uiState.copy(workflows = workflows, workflowRuns = runs, isRefreshingActions = false)
            } catch (e: Exception) {
                uiState = uiState.copy(isRefreshingActions = false, errorMessage = e.message ?: "Gagal memuat GitHub Actions.")
            }
        }
    }

    fun cancelWorkflowRun(run: WorkflowRunInfo) {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Token GitHub diperlukan untuk membatalkan workflow.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isRefreshingActions = true, errorMessage = null)
            try {
                githubApi.cancelWorkflowRun(uiState.owner, uiState.repoName, run.id, token)
                uiState = uiState.copy(statusMessage = "Permintaan batal dikirim untuk ${run.name}.")
                refreshActions()
            } catch (e: Exception) {
                uiState = uiState.copy(isRefreshingActions = false, errorMessage = e.message ?: "Gagal membatalkan workflow.")
            }
        }
    }

    fun deleteWorkflowRun(run: WorkflowRunInfo) {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Token GitHub diperlukan untuk menghapus log run.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isRefreshingActions = true, errorMessage = null)
            try {
                githubApi.deleteWorkflowRun(uiState.owner, uiState.repoName, run.id, token)
                uiState = uiState.copy(
                    workflowRuns = uiState.workflowRuns.filterNot { it.id == run.id },
                    isRefreshingActions = false,
                    statusMessage = "Run ${run.name} berhasil dihapus."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(isRefreshingActions = false, errorMessage = e.message ?: "Gagal menghapus run workflow.")
            }
        }
    }

    fun deleteAllWorkflowRuns() {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Token GitHub diperlukan untuk menghapus seluruh run.")
            return
        }
        val deletable = uiState.workflowRuns.filter { it.status == "completed" }
        if (deletable.isEmpty()) {
            uiState = uiState.copy(statusMessage = "Tidak ada run selesai yang dapat dihapus.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isRefreshingActions = true, errorMessage = null)
            var deletedCount = 0
            var failedCount = 0
            for (run in deletable) {
                try {
                    githubApi.deleteWorkflowRun(uiState.owner, uiState.repoName, run.id, token)
                    deletedCount++
                } catch (_: Exception) {
                    failedCount++
                }
            }
            val runs = try {
                githubApi.getWorkflowRuns(uiState.owner, uiState.repoName, token)
            } catch (_: Exception) {
                uiState.workflowRuns.filterNot { it.status == "completed" }
            }
            uiState = uiState.copy(
                workflowRuns = runs,
                isRefreshingActions = false,
                statusMessage = "$deletedCount run dihapus" + if (failedCount > 0) ", $failedCount gagal." else "."
            )
        }
    }

    fun triggerWorkflow(workflow: WorkflowInfo) {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = resolveActiveToken()
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Token GitHub diperlukan untuk memicu Actions.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, loadingLabel = "Memicu ${workflow.name}...", errorMessage = null)
            try {
                githubApi.triggerWorkflow(uiState.owner, uiState.repoName, workflow.id, uiState.activeBranch, token)
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    statusMessage = "Workflow '${workflow.name}' dijalankan di ${uiState.activeBranch}."
                )
                refreshActions()
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    loadingLabel = "",
                    errorMessage = e.message ?: "Gagal memicu workflow."
                )
            }
        }
    }

    // ---------- Studios ----------
    fun selectStudioTab(tab: StudioTab) {
        if (tab == StudioTab.IDENTITY) {
            uiState = uiState.copy(activeStudioTab = tab, identityInfo = AppIdentityEngine.readIdentity(uiState.buffers))
        } else if (tab == StudioTab.APPEARANCE) {
            uiState = uiState.copy(activeStudioTab = tab, appearancePalette = AppearanceEngine.detectPalette(uiState.buffers))
        } else {
            uiState = uiState.copy(activeStudioTab = tab)
        }
    }

    fun toggleSelectedSyncPath(path: String) {
        val next = if (path in uiState.selectedSyncPaths) uiState.selectedSyncPaths - path else uiState.selectedSyncPaths + path
        uiState = uiState.copy(selectedSyncPaths = next)
    }

    fun previewRebrand(target: AppIdentityInfo, oldDeveloperName: String) {
        val plan = AppIdentityEngine.buildRebrandPlan(
            textContents = uiState.buffers,
            current = uiState.identityInfo,
            target = target,
            oldDeveloperName = oldDeveloperName
        )
        uiState = uiState.copy(
            rebrandPlan = plan,
            errorMessage = plan.validationError,
            statusMessage = if (plan.validationError == null) "Pratinjau selesai: ${plan.changes.size} file terdampak." else null
        )
    }

    fun applyRebrand() {
        val plan = uiState.rebrandPlan ?: return
        if (plan.validationError != null || plan.changes.isEmpty()) return
        val snapshot = plan.changes.associate { it.path to it.oldContent }
        val nextBuffers = uiState.buffers.toMutableMap()
        val nextStaged = uiState.stagedChanges.toMutableMap()
        for (ch in plan.changes) {
            nextBuffers[ch.path] = ch.newContent
            nextStaged[ch.path] = StagedChange(
                path = ch.path,
                oldContent = ch.oldContent,
                newContent = ch.newContent,
                diffLines = DiffUtils.computeCompactDiff(ch.oldContent, ch.newContent)
            )
        }
        uiState = uiState.copy(
            buffers = nextBuffers,
            stagedChanges = nextStaged,
            lastRebrandSnapshot = snapshot,
            identityInfo = plan.targetIdentity,
            rebrandPlan = null,
            statusMessage = "Rebranding diterapkan ke ${plan.changes.size} file (bisa di-rollback)."
        )
    }


    fun applyMultiRebrand(plan: MultiRebrandPlan) {
        if (plan.textChanges.isEmpty() && plan.renames.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Tidak ada perubahan rebranding untuk dimasukkan ke antrean.")
            return
        }
        val nextBuffers = uiState.buffers.toMutableMap()
        val nextBinary = uiState.binaryEntries.toMutableMap()
        val nextFiles = uiState.files.toMutableList()
        val stagedMap = uiState.stagedChanges.toMutableMap()

        for (change in plan.textChanges) {
            nextBuffers[change.path] = change.newContent
            stagedMap[change.path] = StagedChange(
                path = change.path,
                oldContent = change.oldContent,
                newContent = change.newContent,
                diffLines = DiffUtils.computeCompactDiff(change.oldContent, change.newContent)
            )
        }

        for (rename in plan.renames) {
            val textContent = nextBuffers.remove(rename.oldPath)
            val binContent = nextBinary.remove(rename.oldPath)
            if (textContent != null) {
                nextBuffers[rename.newPath] = textContent
                stagedMap[rename.oldPath] = StagedChange(rename.oldPath, textContent, "", emptyList(), isDeleted = true)
                stagedMap[rename.newPath] = StagedChange(rename.newPath, "", textContent, emptyList())
            } else if (binContent != null) {
                nextBinary[rename.newPath] = binContent
                stagedMap[rename.oldPath] = StagedChange(rename.oldPath, "", "", emptyList(), isDeleted = true, isBinary = true)
                stagedMap[rename.newPath] = StagedChange(rename.newPath, "", "", emptyList(), isBinary = true, binaryBytes = binContent)
            }
            val idx = nextFiles.indexOfFirst { it.path == rename.oldPath }
            if (idx != -1) {
                nextFiles[idx] = nextFiles[idx].copy(path = rename.newPath)
            }
        }

        uiState = uiState.copy(
            buffers = nextBuffers,
            binaryEntries = nextBinary,
            files = nextFiles.sortedBy { it.path.lowercase() },
            stagedChanges = stagedMap,
            statusMessage = "Rebranding masuk antrean: ${plan.textChanges.size} file teks, ${plan.renames.size} rename."
        )
    }

    fun applyBulkReplace(plan: BulkReplacePlan) {
        if (plan.matches.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Tidak ada kecocokan untuk diterapkan.")
            return
        }
        val nextBuffers = uiState.buffers.toMutableMap()
        val stagedMap = uiState.stagedChanges.toMutableMap()
        for (m in plan.matches) {
            nextBuffers[m.path] = m.newContent
            stagedMap[m.path] = StagedChange(
                path = m.path,
                oldContent = m.oldContent,
                newContent = m.newContent,
                diffLines = DiffUtils.computeCompactDiff(m.oldContent, m.newContent)
            )
        }
        uiState = uiState.copy(
            buffers = nextBuffers,
            stagedChanges = stagedMap,
            statusMessage = "Penggantian massal diterapkan pada ${plan.matches.size} file (${plan.totalOccurrences} kecocokan)."
        )
    }

    fun rollbackLastRebrand() {
        if (uiState.lastRebrandSnapshot.isEmpty()) return
        val nextBuffers = uiState.buffers.toMutableMap()
        val nextStaged = uiState.stagedChanges.toMutableMap()
        for ((path, oldContent) in uiState.lastRebrandSnapshot) {
            nextBuffers[path] = oldContent
            nextStaged.remove(path)
        }
        uiState = uiState.copy(
            buffers = nextBuffers,
            stagedChanges = nextStaged,
            lastRebrandSnapshot = emptyMap(),
            identityInfo = AppIdentityEngine.readIdentity(nextBuffers),
            statusMessage = "Rebranding terakhir berhasil di-rollback."
        )
    }

    fun applyAppearancePalette(palette: ThemePalette) {
        try {
            val res = AppearanceEngine.applyPalette(uiState.buffers, palette)
            val nextBuffers = uiState.buffers.toMutableMap()
            val nextFiles = uiState.files.toMutableList()
            val nextStaged = uiState.stagedChanges.toMutableMap()
            for ((path, content) in res.updatedFiles) {
                val old = uiState.originals[path].orEmpty()
                nextBuffers[path] = content
                if (nextFiles.none { it.path == path }) {
                    nextFiles.add(RepoFile(path = path, size = content.length.toLong(), isBinary = false))
                }
                nextStaged[path] = StagedChange(path, old, content, DiffUtils.computeCompactDiff(old, content))
            }
            uiState = uiState.copy(
                buffers = nextBuffers,
                files = nextFiles.sortedBy { it.path.lowercase() },
                stagedChanges = nextStaged,
                appearancePalette = palette,
                statusMessage = res.summary
            )
        } catch (e: Exception) {
            uiState = uiState.copy(errorMessage = e.message ?: "Gagal menerapkan tema.")
        }
    }

    fun selectLocalePath(path: String) {
        uiState = uiState.copy(selectedLocalePath = path)
    }

    fun addNewLocale(langCode: String) {
        val clean = langCode.trim().lowercase()
        if (!clean.matches(Regex("^[a-z]{2,3}(-[r]?[a-zA-Z0-9]{2,4})?$"))) {
            uiState = uiState.copy(errorMessage = "Kode bahasa tidak valid (contoh: en, id, ja).")
            return
        }
        val basePath = LanguageEngine.findStringResourcePaths(uiState.buffers.keys)
            .firstOrNull { it.endsWith("values/strings.xml") }
        val newPath = if (basePath != null && basePath.contains("res/values/strings.xml")) {
            basePath.replace("res/values/strings.xml", "res/values-$clean/strings.xml")
        } else {
            "app/src/main/res/values-$clean/strings.xml"
        }
        val baseEntries = if (basePath != null) LanguageEngine.parseStrings(uiState.buffers[basePath].orEmpty()) else emptyList()
        val xml = LanguageEngine.createNewLocaleXml(baseEntries)
        uiState = uiState.copy(
            buffers = uiState.buffers + (newPath to xml),
            files = (uiState.files + RepoFile(newPath, xml.length.toLong())).distinctBy { it.path }.sortedBy { it.path.lowercase() },
            stagedChanges = uiState.stagedChanges + (newPath to StagedChange(newPath, "", xml, listOf(DiffLine(DiffType.ADDED, "Locale baru: $clean", 1)))),
            selectedLocalePath = newPath,
            statusMessage = "Bahasa '$clean' dibuat di $newPath."
        )
    }

    fun saveStringResource(targetPath: String, key: String, value: String) {
        val basePath = LanguageEngine.findStringResourcePaths(uiState.buffers.keys)
            .firstOrNull { it.endsWith("values/strings.xml") }
        if (basePath != null && targetPath != basePath) {
            val baseEntry = LanguageEngine.parseStrings(uiState.buffers[basePath].orEmpty()).find { it.key == key }
            if (baseEntry != null) {
                val phErr = LanguageEngine.validatePlaceholders(baseEntry.value, value)
                if (phErr != null) {
                    uiState = uiState.copy(errorMessage = phErr)
                    return
                }
            }
        }
        try {
            val oldXml = uiState.buffers[targetPath].orEmpty()
            val newXml = LanguageEngine.upsertStringEntry(oldXml, key, value)
            uiState = uiState.copy(
                buffers = uiState.buffers + (targetPath to newXml),
                stagedChanges = uiState.stagedChanges + (targetPath to StagedChange(targetPath, oldXml, newXml, DiffUtils.computeCompactDiff(oldXml, newXml))),
                statusMessage = "String '$key' disimpan ke ${targetPath.substringAfterLast("res/")}."
            )
        } catch (e: Exception) {
            uiState = uiState.copy(errorMessage = e.message ?: "Gagal menyimpan string resource.")
        }
    }
}
