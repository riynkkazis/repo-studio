package app.riynkk.repostudio.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.riynkk.repostudio.data.AppScreen
import app.riynkk.repostudio.data.DiffUtils
import app.riynkk.repostudio.data.GitHubApi
import app.riynkk.repostudio.data.ProjectSource
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.data.StagedChange
import app.riynkk.repostudio.data.TokenStore
import app.riynkk.repostudio.data.WorkflowInfo
import app.riynkk.repostudio.data.WorkflowRunInfo
import app.riynkk.repostudio.data.ZipProjectManager
import kotlinx.coroutines.launch

data class StudioUiState(
    val showSplash: Boolean = true,
    val currentScreen: AppScreen = AppScreen.HOME,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,

    // Connection & Project
    val source: ProjectSource = ProjectSource.NONE,
    val repoUrlInput: String = "https://github.com/riynkkazis/repo-studio",
    val branchInput: String = "main",
    val tokenInput: String = "",
    val rememberToken: Boolean = true,
    val hasSavedToken: Boolean = false,
    val owner: String = "",
    val repoName: String = "",
    val activeBranch: String = "main",
    val branches: List<String> = emptyList(),
    val projectLabel: String = "Belum ada proyek",
    val files: List<RepoFile> = emptyList(),
    val searchQuery: String = "",

    // Editor
    val openTabs: List<String> = emptyList(),
    val activeFilePath: String? = null,
    val buffers: Map<String, String> = emptyMap(),
    val originals: Map<String, String> = emptyMap(),
    val editorFontSizeSp: Int = 12,
    val wordWrap: Boolean = false,
    val showFindBar: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val useRegex: Boolean = false,

    // Git & Actions
    val stagedChanges: Map<String, StagedChange> = emptyMap(),
    val commitMessage: String = "feat: update files via RepoStudio Android",
    val workflows: List<WorkflowInfo> = emptyList(),
    val workflowRuns: List<WorkflowRunInfo> = emptyList()
) {
    val activeFileContent: String
        get() = activeFilePath?.let { buffers[it] }.orEmpty()

    val isActiveFileDirty: Boolean
        get() {
            val path = activeFilePath ?: return false
            return buffers[path] != originals[path]
        }

    val filteredFiles: List<RepoFile>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return files
            return files.filter {
                it.path.lowercase().contains(q) || it.language.lowercase().contains(q)
            }
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val githubApi = GitHubApi()
    private val zipManager = ZipProjectManager(application.applicationContext)
    private val tokenStore = TokenStore(application.applicationContext)

    private var zipBinaryCache: Map<String, ByteArray> = emptyMap()

    var uiState by mutableStateOf(
        StudioUiState(
            tokenInput = tokenStore.getToken(),
            hasSavedToken = tokenStore.hasPersistedToken()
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

    fun clearSavedToken() {
        tokenStore.clearToken()
        uiState = uiState.copy(
            tokenInput = "",
            hasSavedToken = false,
            statusMessage = "Token GitHub dihapus dari penyimpanan terenkripsi."
        )
    }

    fun updateSearchQuery(q: String) {
        uiState = uiState.copy(searchQuery = q)
    }

    fun openGitHubRepository() {
        val parsed = githubApi.parseRepoUrl(uiState.repoUrlInput)
        if (parsed == null) {
            uiState = uiState.copy(errorMessage = "Format alamat repository tidak valid. Gunakan owner/repo atau URL GitHub.")
            return
        }
        val (owner, repo) = parsed
        val token = uiState.tokenInput.trim()
        if (token.isNotBlank()) {
            tokenStore.saveToken(token, uiState.rememberToken)
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null, statusMessage = null)
            try {
                val meta = githubApi.getRepoMeta(owner, repo, token)
                val targetBranch = uiState.branchInput.trim().ifBlank { meta.defaultBranch }
                val branches = try {
                    githubApi.getBranches(owner, repo, token)
                } catch (_: Exception) {
                    listOf(targetBranch)
                }
                val tree = githubApi.getTreeFiles(owner, repo, targetBranch, token)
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

                zipBinaryCache = emptyMap()
                uiState = uiState.copy(
                    isLoading = false,
                    source = ProjectSource.GITHUB,
                    owner = owner,
                    repoName = repo,
                    activeBranch = targetBranch,
                    branches = if (branches.contains(targetBranch)) branches else listOf(targetBranch) + branches,
                    projectLabel = "$owner/$repo",
                    files = tree,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = emptyMap(),
                    originals = emptyMap(),
                    stagedChanges = emptyMap(),
                    workflows = workflows,
                    workflowRuns = runs,
                    hasSavedToken = tokenStore.hasPersistedToken(),
                    statusMessage = "Repository $owner/$repo dibuka (${tree.size} file)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal membuka repository GitHub."
                )
            }
        }
    }

    fun switchBranch(newBranch: String) {
        if (uiState.source != ProjectSource.GITHUB || newBranch == uiState.activeBranch) return
        val token = tokenStore.getToken().ifBlank { uiState.tokenInput.trim() }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                val tree = githubApi.getTreeFiles(uiState.owner, uiState.repoName, newBranch, token)
                uiState = uiState.copy(
                    isLoading = false,
                    activeBranch = newBranch,
                    branchInput = newBranch,
                    files = tree,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = emptyMap(),
                    originals = emptyMap(),
                    stagedChanges = emptyMap(),
                    statusMessage = "Berpindah ke branch $newBranch (${tree.size} file)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal berpindah branch."
                )
            }
        }
    }

    fun importZip(uri: Uri) {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                val imported = zipManager.importZip(uri)
                zipBinaryCache = imported.binaryEntries
                val displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Proyek ZIP"
                uiState = uiState.copy(
                    isLoading = false,
                    source = ProjectSource.ZIP,
                    owner = "",
                    repoName = "",
                    activeBranch = "lokal",
                    branches = listOf("lokal"),
                    projectLabel = displayName,
                    files = imported.files,
                    openTabs = emptyList(),
                    activeFilePath = null,
                    buffers = imported.textContents,
                    originals = imported.textContents,
                    stagedChanges = emptyMap(),
                    workflows = emptyList(),
                    workflowRuns = emptyList(),
                    statusMessage = "Arsip ZIP dimuat (${imported.files.size} file)."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal membaca file ZIP."
                )
            }
        }
    }

    fun exportZip(targetUri: Uri) {
        if (uiState.source != ProjectSource.ZIP && uiState.buffers.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Belum ada isi proyek untuk diekspor.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                zipManager.exportZip(targetUri, uiState.buffers, zipBinaryCache)
                uiState = uiState.copy(
                    isLoading = false,
                    statusMessage = "Arsip ZIP berhasil diekspor."
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal mengekspor ZIP."
                )
            }
        }
    }

    fun openFile(file: RepoFile) {
        if (file.isBinary) {
            uiState = uiState.copy(errorMessage = "${file.name} adalah file biner (tidak bisa diedit sebagai teks).")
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

        val token = tokenStore.getToken().ifBlank { uiState.tokenInput.trim() }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                val content = githubApi.getFileContent(uiState.owner, uiState.repoName, uiState.activeBranch, file.path, token)
                val tabs = if (file.path in uiState.openTabs) uiState.openTabs else uiState.openTabs + file.path
                uiState = uiState.copy(
                    isLoading = false,
                    openTabs = tabs,
                    activeFilePath = file.path,
                    buffers = uiState.buffers + (file.path to content),
                    originals = uiState.originals + (file.path to content),
                    currentScreen = AppScreen.EDITOR
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal mengambil isi ${file.name}."
                )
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
        uiState = uiState.copy(buffers = uiState.buffers + (path to newContent))
    }

    fun insertSymbol(symbol: String) {
        val path = uiState.activeFilePath ?: return
        val current = uiState.buffers[path].orEmpty()
        uiState = uiState.copy(buffers = uiState.buffers + (path to (current + symbol)))
    }

    fun discardActiveChanges() {
        val path = uiState.activeFilePath ?: return
        val original = uiState.originals[path] ?: return
        uiState = uiState.copy(
            buffers = uiState.buffers + (path to original),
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
                uiState = uiState.copy(
                    buffers = uiState.buffers + (path to updated),
                    statusMessage = "Teks berhasil diganti."
                )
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
            uiState = uiState.copy(errorMessage = "Commit Git hanya tersedia untuk proyek GitHub. Untuk ZIP, gunakan Ekspor ZIP.")
            return
        }
        val changes = uiState.stagedChanges.values.toList()
        if (changes.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Antrean commit masih kosong. Simpan perubahan di Editor dulu.")
            return
        }
        val token = tokenStore.getToken().ifBlank { uiState.tokenInput.trim() }
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Masukkan Personal Access Token GitHub di tab Home dulu.")
            return
        }

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                val sha = githubApi.commitMultipleFiles(
                    owner = uiState.owner,
                    repo = uiState.repoName,
                    branch = uiState.activeBranch,
                    message = uiState.commitMessage,
                    changes = changes,
                    token = token
                )
                val updatedOriginals = uiState.originals.toMutableMap()
                for (c in changes) {
                    updatedOriginals[c.path] = c.newContent
                }
                uiState = uiState.copy(
                    isLoading = false,
                    originals = updatedOriginals,
                    stagedChanges = emptyMap(),
                    statusMessage = "Commit $sha berhasil dikirim ke branch ${uiState.activeBranch}."
                )
                refreshActions()
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal mengirim commit ke GitHub."
                )
            }
        }
    }

    fun refreshActions() {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = tokenStore.getToken().ifBlank { uiState.tokenInput.trim() }
        viewModelScope.launch {
            try {
                val workflows = githubApi.getWorkflows(uiState.owner, uiState.repoName, token)
                val runs = githubApi.getWorkflowRuns(uiState.owner, uiState.repoName, token)
                uiState = uiState.copy(workflows = workflows, workflowRuns = runs)
            } catch (e: Exception) {
                uiState = uiState.copy(errorMessage = e.message ?: "Gagal memuat GitHub Actions.")
            }
        }
    }

    fun triggerWorkflow(workflow: WorkflowInfo) {
        if (uiState.source != ProjectSource.GITHUB) return
        val token = tokenStore.getToken().ifBlank { uiState.tokenInput.trim() }
        if (token.isBlank()) {
            uiState = uiState.copy(errorMessage = "Token GitHub diperlukan untuk memicu Actions.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                githubApi.triggerWorkflow(uiState.owner, uiState.repoName, workflow.id, uiState.activeBranch, token)
                uiState = uiState.copy(
                    isLoading = false,
                    statusMessage = "Workflow '${workflow.name}' dijalankan di ${uiState.activeBranch}."
                )
                refreshActions()
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Gagal memicu workflow."
                )
            }
        }
    }
}
