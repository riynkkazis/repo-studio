package app.riynkk.repostudio.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GitHubApiException(
    val httpCode: Int,
    override val message: String,
    val isRateLimited: Boolean = false
) : IllegalStateException(message)

class GitHubApi {

    fun parseRepoUrl(rawInput: String): Pair<String, String>? {
        val cleaned = rawInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        return parts[0] to parts[1]
    }

    suspend fun getRepoMeta(owner: String, repo: String, token: String): GitHubRepoMeta =
        withContext(Dispatchers.IO) {
            val body = request("GET", "/repos/$owner/$repo", token)
            val json = parseJsonObject(body, "info repository")
            GitHubRepoMeta(
                owner = owner,
                repo = repo,
                defaultBranch = json.optString("default_branch", "main"),
                description = json.optString("description", ""),
                isPrivate = json.optBoolean("private", false)
            )
        }

    suspend fun listUserRepositories(token: String, maxPages: Int = 5): List<GitHubRepoMeta> =
        withContext(Dispatchers.IO) {
            require(token.isNotBlank()) { "Token GitHub wajib diisi untuk memuat daftar repository akun." }
            val result = mutableListOf<GitHubRepoMeta>()
            for (page in 1..maxPages) {
                val body = request("GET", "/user/repos?per_page=100&sort=updated&page=$page", token)
                val arr = parseJsonArray(body, "daftar repository")
                if (arr.length() == 0) break
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ownerLogin = obj.optJSONObject("owner")?.optString("login", "").orEmpty()
                    val name = obj.optString("name", "")
                    if (ownerLogin.isNotBlank() && name.isNotBlank()) {
                        result.add(
                            GitHubRepoMeta(
                                owner = ownerLogin,
                                repo = name,
                                defaultBranch = obj.optString("default_branch", "main"),
                                description = obj.optString("description", ""),
                                isPrivate = obj.optBoolean("private", false)
                            )
                        )
                    }
                }
                if (arr.length() < 100) break
            }
            result
        }

    suspend fun getBranches(owner: String, repo: String, token: String, maxPages: Int = 5): List<String> =
        withContext(Dispatchers.IO) {
            val branches = mutableListOf<String>()
            for (page in 1..maxPages) {
                val body = request("GET", "/repos/$owner/$repo/branches?per_page=100&page=$page", token)
                val arr = parseJsonArray(body, "daftar branch")
                if (arr.length() == 0) break
                for (i in 0 until arr.length()) {
                    branches.add(arr.getJSONObject(i).getString("name"))
                }
                if (arr.length() < 100) break
            }
            branches
        }

    suspend fun getHeadCommitSha(owner: String, repo: String, branch: String, token: String): String =
        withContext(Dispatchers.IO) {
            val encodedBranch = URLEncoder.encode(branch, "UTF-8")
            val body = request("GET", "/repos/$owner/$repo/git/ref/heads/$encodedBranch", token)
            val json = parseJsonObject(body, "reference branch")
            json.getJSONObject("object").getString("sha")
        }

    suspend fun getTreeFiles(owner: String, repo: String, branch: String, token: String): GitHubTreeResult =
        withContext(Dispatchers.IO) {
            val headSha = getHeadCommitSha(owner, repo, branch, token)
            val commitBody = request("GET", "/repos/$owner/$repo/git/commits/$headSha", token)
            val baseTreeSha = parseJsonObject(commitBody, "commit kepala").getJSONObject("tree").getString("sha")

            val body = request("GET", "/repos/$owner/$repo/git/trees/$baseTreeSha?recursive=1", token)
            val json = parseJsonObject(body, "Git Tree")
            val truncated = json.optBoolean("truncated", false)

            if (!truncated) {
                val tree = json.optJSONArray("tree") ?: JSONArray()
                val files = buildList {
                    for (i in 0 until tree.length()) {
                        val item = tree.getJSONObject(i)
                        if (item.optString("type") == "blob") {
                            val path = item.getString("path")
                            val sha = item.optString("sha", "")
                            add(
                                RepoFile(
                                    path = path,
                                    size = item.optLong("size", 0L),
                                    isBinary = isLikelyBinary(path),
                                    blobSha = sha
                                )
                            )
                        }
                    }
                }.sortedBy { it.path.lowercase() }
                return@withContext GitHubTreeResult(files = files, headCommitSha = headSha, truncated = false)
            }

            // Fallback: fetch complete tree iteratively (non-recursive BFS) when recursive=1 is truncated
            val fallback = fetchCompleteTreeNonRecursive(owner, repo, baseTreeSha, token)
            GitHubTreeResult(
                files = fallback.first.sortedBy { it.path.lowercase() },
                headCommitSha = headSha,
                truncated = fallback.second
            )
        }

    private fun fetchCompleteTreeNonRecursive(
        owner: String,
        repo: String,
        rootTreeSha: String,
        token: String,
        maxTreeRequests: Int = 400
    ): Pair<List<RepoFile>, Boolean> {
        val queue = ArrayDeque<Pair<String, String>>() // (treeSha, prefixPath)
        queue.add(rootTreeSha to "")
        val files = mutableListOf<RepoFile>()
        var requests = 0
        var stillTruncated = false

        while (queue.isNotEmpty()) {
            if (requests >= maxTreeRequests) {
                stillTruncated = true
                break
            }
            val (treeSha, prefix) = queue.removeFirst()
            requests++
            val body = request("GET", "/repos/$owner/$repo/git/trees/$treeSha", token)
            val json = parseJsonObject(body, "Git Subtree")
            if (json.optBoolean("truncated", false)) {
                stillTruncated = true
                break
            }
            val items = json.optJSONArray("tree") ?: JSONArray()
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val name = item.optString("path", "")
                val fullPath = if (prefix.isEmpty()) name else "$prefix/$name"
                when (item.optString("type")) {
                    "blob" -> files.add(
                        RepoFile(
                            path = fullPath,
                            size = item.optLong("size", 0L),
                            isBinary = isLikelyBinary(fullPath),
                            blobSha = item.optString("sha", "")
                        )
                    )
                    "tree" -> {
                        val subSha = item.optString("sha", "")
                        if (subSha.isNotBlank()) queue.add(subSha to fullPath)
                    }
                }
            }
        }
        return files to stillTruncated
    }

    suspend fun getFileContentBytes(
        owner: String,
        repo: String,
        branch: String,
        path: String,
        token: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val encodedPath = path.split('/').joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val encodedRef = URLEncoder.encode(branch, "UTF-8").replace("+", "%20")
        val body = request("GET", "/repos/$owner/$repo/contents/$encodedPath?ref=$encodedRef", token)
        val json = parseJsonObject(body, "isi file")
        val rawBase64 = json.optString("content", "").replace("\n", "").replace("\r", "")
        if (rawBase64.isNotBlank()) {
            val decoded = runCatching { Base64.decode(rawBase64, Base64.DEFAULT) }.getOrElse {
                throw IllegalStateException("Base64 isi file tidak valid ($path)")
            }
            if (decoded.isNotEmpty()) return@withContext decoded
        }
        // Fallback for files > 1 MB or encoding="none" via Git Blobs API
        val sha = json.optString("sha", "")
        if (sha.isNotBlank()) {
            val blobBody = request("GET", "/repos/$owner/$repo/git/blobs/$sha", token)
            val blobJson = parseJsonObject(blobBody, "blob file")
            val blobBase64 = blobJson.optString("content", "").replace("\n", "").replace("\r", "")
            if (blobBase64.isNotBlank()) {
                val decoded = runCatching { Base64.decode(blobBase64, Base64.DEFAULT) }.getOrElse {
                    throw IllegalStateException("Base64 blob file tidak valid ($path)")
                }
                if (decoded.isNotEmpty()) return@withContext decoded
            }
        }
        throw IllegalStateException("Isi file kosong atau tidak tersedia dari GitHub ($path)")
    }

    suspend fun getFileContent(owner: String, repo: String, branch: String, path: String, token: String): String {
        val bytes = getFileContentBytes(owner, repo, branch, path, token)
        return String(bytes, Charsets.UTF_8)
    }

    suspend fun commitMultipleFiles(
        owner: String,
        repo: String,
        branch: String,
        message: String,
        changes: List<StagedChange>,
        token: String,
        expectedHeadSha: String? = null
    ): String = withContext(Dispatchers.IO) {
        require(token.isNotBlank()) { "Token GitHub wajib diisi untuk melakukan commit." }
        require(changes.isNotEmpty()) { "Belum ada perubahan untuk di-commit." }

        val headCommitSha = getHeadCommitSha(owner, repo, branch, token)
        if (!expectedHeadSha.isNullOrBlank() && headCommitSha != expectedHeadSha) {
            throw GitHubApiException(
                httpCode = 409,
                message = "Konflik terdeteksi: branch '$branch' berubah di remote (${expectedHeadSha.take(7)} -> ${headCommitSha.take(7)}). Muat ulang sebelum commit agar perubahan remote tidak tertimpa."
            )
        }

        val commitJson = parseJsonObject(request("GET", "/repos/$owner/$repo/git/commits/$headCommitSha", token), "commit kepala")
        val baseTreeSha = commitJson.getJSONObject("tree").getString("sha")

        val treeItems = JSONArray()
        for (change in changes) {
            if (change.isDeleted) {
                treeItems.put(
                    JSONObject().apply {
                        put("path", change.path)
                        put("mode", "100644")
                        put("type", "blob")
                        put("sha", JSONObject.NULL)
                    }
                )
            } else {
                val blobReq = if (change.isBinary && change.binaryBytes != null) {
                    JSONObject().apply {
                        put("content", Base64.encodeToString(change.binaryBytes, Base64.NO_WRAP))
                        put("encoding", "base64")
                    }
                } else {
                    JSONObject().apply {
                        put("content", change.newContent)
                        put("encoding", "utf-8")
                    }
                }
                val blobRes = parseJsonObject(request("POST", "/repos/$owner/$repo/git/blobs", token, blobReq.toString()), "buat blob")
                val blobSha = blobRes.getString("sha")

                treeItems.put(
                    JSONObject().apply {
                        put("path", change.path)
                        put("mode", "100644")
                        put("type", "blob")
                        put("sha", blobSha)
                    }
                )
            }
        }

        val treeReq = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", treeItems)
        }
        val treeRes = parseJsonObject(request("POST", "/repos/$owner/$repo/git/trees", token, treeReq.toString()), "buat tree")
        val newTreeSha = treeRes.getString("sha")

        val newCommitReq = JSONObject().apply {
            put("message", message.trim().ifBlank { "Update via RepoStudio Android" })
            put("tree", newTreeSha)
            put("parents", JSONArray().put(headCommitSha))
        }
        val newCommitRes = parseJsonObject(request("POST", "/repos/$owner/$repo/git/commits", token, newCommitReq.toString()), "buat commit")
        val newCommitSha = newCommitRes.getString("sha")

        val encodedBranch = URLEncoder.encode(branch, "UTF-8")
        val updateRefReq = JSONObject().apply {
            put("sha", newCommitSha)
            put("force", false)
        }
        request("PATCH", "/repos/$owner/$repo/git/refs/heads/$encodedBranch", token, updateRefReq.toString())

        newCommitSha
    }

    suspend fun getWorkflows(owner: String, repo: String, token: String): List<WorkflowInfo> =
        withContext(Dispatchers.IO) {
            val body = request("GET", "/repos/$owner/$repo/actions/workflows", token)
            val arr = parseJsonObject(body, "workflows").optJSONArray("workflows") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    add(
                        WorkflowInfo(
                            id = w.getLong("id"),
                            name = w.optString("name", "Workflow"),
                            path = w.optString("path", ""),
                            state = w.optString("state", "active")
                        )
                    )
                }
            }
        }

    suspend fun getWorkflowRuns(owner: String, repo: String, token: String): List<WorkflowRunInfo> =
        withContext(Dispatchers.IO) {
            val body = request("GET", "/repos/$owner/$repo/actions/runs?per_page=8", token)
            val arr = parseJsonObject(body, "workflow runs").optJSONArray("workflow_runs") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    add(
                        WorkflowRunInfo(
                            id = r.getLong("id"),
                            name = r.optString("name", "Run"),
                            status = r.optString("status", "unknown"),
                            conclusion = if (r.isNull("conclusion")) null else r.optString("conclusion"),
                            branch = r.optString("head_branch", "main"),
                            htmlUrl = r.optString("html_url", "")
                        )
                    )
                }
            }
        }

    suspend fun triggerWorkflow(owner: String, repo: String, workflowId: Long, branch: String, token: String) =
        withContext(Dispatchers.IO) {
            require(token.isNotBlank()) { "Token GitHub wajib diisi untuk menjalankan Actions." }
            val payload = JSONObject().put("ref", branch).toString()
            request("POST", "/repos/$owner/$repo/actions/workflows/$workflowId/dispatches", token, payload)
        }

    suspend fun cancelWorkflowRun(owner: String, repo: String, runId: Long, token: String) =
        withContext(Dispatchers.IO) {
            request("POST", "/repos/$owner/$repo/actions/runs/$runId/cancel", token, "{}")
        }

    suspend fun deleteWorkflowRun(owner: String, repo: String, runId: Long, token: String) =
        withContext(Dispatchers.IO) {
            request("DELETE", "/repos/$owner/$repo/actions/runs/$runId", token)
        }

    private fun request(method: String, endpoint: String, token: String, jsonBody: String? = null): String {
        val conn = try {
            val url = URL("https://api.github.com$endpoint")
            (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 25_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "RepoStudio-Android/2.1")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
        } catch (e: IOException) {
            throw GitHubApiException(0, "Tidak dapat membuka koneksi ke GitHub: ${e.message ?: "kesalahan jaringan"}")
        }

        try {
            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                    writer.flush()
                }
            }

            val code = conn.responseCode
            val remaining = conn.getHeaderField("X-RateLimit-Remaining")
            val resetEpoch = conn.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()

            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else ""

            if (code !in 200..299) {
                throw formatHttpError(code, responseText, remaining, resetEpoch)
            }
            return responseText
        } catch (e: GitHubApiException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw GitHubApiException(0, "Koneksi ke GitHub timeout. Periksa internet lalu coba lagi.")
        } catch (_: UnknownHostException) {
            throw GitHubApiException(0, "Tidak ada koneksi internet atau server GitHub tidak terjangkau.")
        } catch (e: IOException) {
            throw GitHubApiException(0, "Koneksi terputus saat menghubungi GitHub: ${e.message ?: "IO error"}")
        } finally {
            conn.disconnect()
        }
    }

    private fun parseJsonObject(raw: String, label: String): JSONObject {
        return try {
            JSONObject(raw)
        } catch (_: JSONException) {
            throw GitHubApiException(0, "Respons GitHub tidak valid saat membaca $label.")
        }
    }

    private fun parseJsonArray(raw: String, label: String): JSONArray {
        return try {
            JSONArray(raw)
        } catch (_: JSONException) {
            throw GitHubApiException(0, "Respons GitHub tidak valid saat membaca $label.")
        }
    }

    companion object {
        fun formatHttpError(
            code: Int,
            responseBody: String,
            rateLimitRemaining: String? = null,
            rateLimitResetEpochSec: Long? = null
        ): GitHubApiException {
            val apiMsg = try {
                JSONObject(responseBody).optString("message", "").trim()
            } catch (_: Exception) {
                ""
            }

            val isRateLimited = code == 403 && (
                rateLimitRemaining == "0" || apiMsg.contains("rate limit", ignoreCase = true)
                )

            val friendly = when {
                code == 401 -> "Autentikasi gagal (401): Token GitHub tidak valid atau sudah kedaluwarsa."
                isRateLimited -> {
                    val resetInfo = rateLimitResetEpochSec?.let {
                        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it * 1000L))
                        " Coba lagi sekitar pukul $timeStr."
                    }.orEmpty()
                    "Batas permintaan GitHub tercapai (403 rate limit).$resetInfo"
                }
                code == 403 -> "Akses ditolak (403): Pastikan token memiliki izin Contents / Actions pada repository ini."
                code == 404 -> "Repository, branch, atau file tidak ditemukan (404). Periksa URL/nama branch dan izin token untuk repo privat."
                code == 409 -> "Konflik data Git (409): Branch mungkin berubah di remote. Muat ulang repository lalu coba lagi."
                code == 422 -> "Permintaan ditolak GitHub (422): ${apiMsg.ifBlank { "Data commit atau path tidak valid." }}"
                else -> "GitHub API ($code): ${apiMsg.ifBlank { "Terjadi kesalahan server." }}"
            }
            return GitHubApiException(httpCode = code, message = friendly, isRateLimited = isRateLimited)
        }

        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "ico", "bmp",
            "ttf", "otf", "woff", "woff2",
            "zip", "jar", "apk", "aab", "so", "dex", "class",
            "mp3", "wav", "ogg", "m4a", "mp4", "mkv", "pdf"
        )

        fun isLikelyBinary(path: String): Boolean {
            val ext = path.substringAfterLast('.', "").lowercase()
            return ext in BINARY_EXTENSIONS
        }
    }
}
