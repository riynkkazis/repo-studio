package app.riynkk.repostudio.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
            val json = JSONObject(body)
            GitHubRepoMeta(
                owner = owner,
                repo = repo,
                defaultBranch = json.optString("default_branch", "main"),
                description = json.optString("description", ""),
                isPrivate = json.optBoolean("private", false)
            )
        }

    suspend fun getBranches(owner: String, repo: String, token: String): List<String> =
        withContext(Dispatchers.IO) {
            val body = request("GET", "/repos/$owner/$repo/branches?per_page=50", token)
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.getJSONObject(i).getString("name"))
                }
            }
        }

    suspend fun getTreeFiles(owner: String, repo: String, branch: String, token: String): List<RepoFile> =
        withContext(Dispatchers.IO) {
            val encodedBranch = URLEncoder.encode(branch, "UTF-8")
            val body = request("GET", "/repos/$owner/$repo/git/trees/$encodedBranch?recursive=1", token)
            val json = JSONObject(body)
            val tree = json.optJSONArray("tree") ?: JSONArray()
            buildList {
                for (i in 0 until tree.length()) {
                    val item = tree.getJSONObject(i)
                    if (item.optString("type") == "blob") {
                        val path = item.getString("path")
                        add(
                            RepoFile(
                                path = path,
                                size = item.optLong("size", 0L),
                                isBinary = isLikelyBinary(path)
                            )
                        )
                    }
                }
            }.sortedBy { it.path.lowercase() }
        }

    suspend fun getFileContent(owner: String, repo: String, branch: String, path: String, token: String): String =
        withContext(Dispatchers.IO) {
            val encodedPath = path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8") }
            val encodedRef = URLEncoder.encode(branch, "UTF-8")
            val body = request("GET", "/repos/$owner/$repo/contents/$encodedPath?ref=$encodedRef", token)
            val json = JSONObject(body)
            val rawBase64 = json.optString("content", "").replace("\n", "").replace("\r", "")
            val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
            String(bytes, Charsets.UTF_8)
        }

    suspend fun commitMultipleFiles(
        owner: String,
        repo: String,
        branch: String,
        message: String,
        changes: List<StagedChange>,
        token: String
    ): String = withContext(Dispatchers.IO) {
        require(token.isNotBlank()) { "Token GitHub wajib diisi untuk melakukan commit." }
        require(changes.isNotEmpty()) { "Belum ada perubahan untuk di-commit." }

        val encodedBranch = URLEncoder.encode(branch, "UTF-8")
        // 1. Get current branch ref SHA
        val refJson = JSONObject(request("GET", "/repos/$owner/$repo/git/ref/heads/$encodedBranch", token))
        val headCommitSha = refJson.getJSONObject("object").getString("sha")

        // 2. Get base tree SHA from head commit
        val commitJson = JSONObject(request("GET", "/repos/$owner/$repo/git/commits/$headCommitSha", token))
        val baseTreeSha = commitJson.getJSONObject("tree").getString("sha")

        // 3. Create blobs for each changed file
        val treeItems = JSONArray()
        for (change in changes) {
            val blobReq = JSONObject().apply {
                put("content", change.newContent)
                put("encoding", "utf-8")
            }
            val blobRes = JSONObject(request("POST", "/repos/$owner/$repo/git/blobs", token, blobReq.toString()))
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

        // 4. Create new tree
        val treeReq = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", treeItems)
        }
        val treeRes = JSONObject(request("POST", "/repos/$owner/$repo/git/trees", token, treeReq.toString()))
        val newTreeSha = treeRes.getString("sha")

        // 5. Create new commit
        val newCommitReq = JSONObject().apply {
            put("message", message.trim().ifBlank { "Update via RepoStudio Android" })
            put("tree", newTreeSha)
            put("parents", JSONArray().put(headCommitSha))
        }
        val newCommitRes = JSONObject(request("POST", "/repos/$owner/$repo/git/commits", token, newCommitReq.toString()))
        val newCommitSha = newCommitRes.getString("sha")

        // 6. Update branch ref
        val updateRefReq = JSONObject().apply {
            put("sha", newCommitSha)
            put("force", false)
        }
        request("PATCH", "/repos/$owner/$repo/git/refs/heads/$encodedBranch", token, updateRefReq.toString())

        newCommitSha.take(7)
    }

    suspend fun getWorkflows(owner: String, repo: String, token: String): List<WorkflowInfo> =
        withContext(Dispatchers.IO) {
            val body = request("GET", "/repos/$owner/$repo/actions/workflows", token)
            val arr = JSONObject(body).optJSONArray("workflows") ?: JSONArray()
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
            val body = request("GET", "/repos/$owner/$repo/actions/runs?per_page=5", token)
            val arr = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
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

    private fun request(method: String, endpoint: String, token: String, jsonBody: String? = null): String {
        val url = URL("https://api.github.com$endpoint")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "RepoStudio-Android/2.0")
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
        }

        if (jsonBody != null) {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val responseText = if (stream != null) {
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } else ""

        conn.disconnect()

        if (code !in 200..299) {
            val message = try {
                JSONObject(responseText).optString("message", responseText)
            } catch (_: Exception) {
                responseText.ifBlank { "HTTP $code" }
            }
            throw IllegalStateException("GitHub API ($code): $message")
        }
        return responseText
    }

    companion object {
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
