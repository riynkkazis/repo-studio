package app.riynkk.repostudio.data

object GitSyncEngine {

    /**
     * Compares local ZIP entries against the remote branch tree using Git Blob SHA-1.
     * Detects ADDED, MODIFIED, DELETED, and RENAMED files.
     * Also checks whether the remote branch moved since import (baseCommitSha != remoteHeadSha).
     */
    fun buildSyncPlan(
        localTextContents: Map<String, String>,
        localBinaryEntries: Map<String, ByteArray>,
        remoteTree: List<RepoFile>,
        baseCommitSha: String?,
        remoteHeadSha: String
    ): SyncPlan {
        val localBlobs = mutableMapOf<String, ByteArray>()
        val localIsBinary = mutableMapOf<String, Boolean>()
        val localShas = mutableMapOf<String, String>()

        for ((path, text) in localTextContents) {
            val bytes = text.toByteArray(Charsets.UTF_8)
            localBlobs[path] = bytes
            localIsBinary[path] = false
            localShas[path] = GitBlobUtils.computeBlobSha(bytes)
        }
        for ((path, bytes) in localBinaryEntries) {
            localBlobs[path] = bytes
            localIsBinary[path] = true
            localShas[path] = GitBlobUtils.computeBlobSha(bytes)
        }

        val remoteShas = remoteTree
            .filter { !it.isFolderPlaceholder && it.blobSha.isNotBlank() }
            .associate { it.path to it.blobSha }

        val candidateAdded = mutableListOf<String>()
        val candidateDeleted = mutableListOf<String>()
        val modified = mutableListOf<SyncEntry>()

        for ((path, sha) in localShas) {
            val remoteSha = remoteShas[path]
            when {
                remoteSha == null -> candidateAdded.add(path)
                remoteSha != sha -> {
                    val isBin = localIsBinary[path] == true
                    modified.add(
                        SyncEntry(
                            type = SyncChangeType.MODIFIED,
                            path = path,
                            localSha = sha,
                            remoteSha = remoteSha,
                            isBinary = isBin,
                            textContent = if (isBin) null else localTextContents[path],
                            binaryBytes = if (isBin) localBinaryEntries[path] else null
                        )
                    )
                }
            }
        }

        for ((path, _) in remoteShas) {
            if (!localShas.containsKey(path)) {
                candidateDeleted.add(path)
            }
        }

        // Detect renames by matching deleted remote SHA with added local SHA
        val deletedBySha = candidateDeleted
            .groupBy { remoteShas[it].orEmpty() }
            .mapValues { it.value.toMutableList() }

        val renamed = mutableListOf<SyncEntry>()
        val finalAdded = mutableListOf<SyncEntry>()
        val matchedDeletedPaths = mutableSetOf<String>()

        for (addedPath in candidateAdded.sorted()) {
            val sha = localShas[addedPath].orEmpty()
            val matchList = deletedBySha[sha]
            val isBin = localIsBinary[addedPath] == true
            if (!matchList.isNullOrEmpty()) {
                val oldPath = matchList.removeAt(0)
                matchedDeletedPaths.add(oldPath)
                renamed.add(
                    SyncEntry(
                        type = SyncChangeType.RENAMED,
                        path = addedPath,
                        previousPath = oldPath,
                        localSha = sha,
                        remoteSha = sha,
                        isBinary = isBin,
                        textContent = if (isBin) null else localTextContents[addedPath],
                        binaryBytes = if (isBin) localBinaryEntries[addedPath] else null
                    )
                )
            } else {
                finalAdded.add(
                    SyncEntry(
                        type = SyncChangeType.ADDED,
                        path = addedPath,
                        localSha = sha,
                        isBinary = isBin,
                        textContent = if (isBin) null else localTextContents[addedPath],
                        binaryBytes = if (isBin) localBinaryEntries[addedPath] else null
                    )
                )
            }
        }

        val finalDeleted = candidateDeleted
            .filter { it !in matchedDeletedPaths }
            .sorted()
            .map { path ->
                SyncEntry(
                    type = SyncChangeType.DELETED,
                    path = path,
                    remoteSha = remoteShas[path]
                )
            }

        val hasConflict = !baseCommitSha.isNullOrBlank() &&
            remoteHeadSha.isNotBlank() &&
            baseCommitSha != remoteHeadSha

        val warning = buildString {
            if (hasConflict) {
                append("Branch remote telah berubah sejak ZIP diimpor (base ${baseCommitSha?.take(7)} vs remote ${remoteHeadSha.take(7)}).")
            }
            if (finalDeleted.isNotEmpty()) {
                if (isNotEmpty()) append(" ")
                append("${finalDeleted.size} file remote tidak ada di ZIP dan tidak akan dihapus tanpa konfirmasi.")
            }
        }.ifBlank { null }

        return SyncPlan(
            entries = (renamed + finalAdded + modified + finalDeleted),
            remoteHeadSha = remoteHeadSha,
            hasRemoteConflict = hasConflict,
            warningMessage = warning
        )
    }

    /**
     * Strips a single common root folder prefix (e.g. "repo-studio-main/") that GitHub's
     * "Download ZIP" adds, while keeping single-level root files intact.
     */
    fun stripGitHubRootPrefix(paths: Collection<String>): String? {
        if (paths.isEmpty()) return null
        val firstSegments = paths.map { p ->
            val idx = p.indexOf('/')
            if (idx <= 0) return null
            p.substring(0, idx + 1)
        }.toSet()
        return if (firstSegments.size == 1) firstSegments.first() else null
    }
}
