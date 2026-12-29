package app.riynkk.repostudio.data

enum class SyncConflictMode(val label: String) {
    CANCEL("Batalkan sinkronisasi"),
    SKIP_CONFLICTS("Lewati file konflik"),
    OVERWRITE_CONFLICTS("Timpa file konflik")
}

object GitSyncEngine {

    /**
     * Compares local ZIP entries against the remote branch tree using Git Blob SHA-1.
     *
     * Safety guarantees:
     * - If [isTreeTruncated] is true, ALL sync operations are blocked (empty entries returned)
     *   because neither additions, modifications, renames, nor deletions can be verified safely
     *   against a partial remote tree.
     * - Supports per-file 3-way conflict detection when [baseFileBlobs] is available:
     *   1. Remote-only modification -> preserved silently (not overwritten).
     *   2. Local-only modification -> queued safely.
     *   3. Both sides modified -> flagged in [SyncPlan.conflictingPaths].
     *   4. Remote deleted & local unchanged -> remote deletion respected silently.
     *   5. Remote deleted & local modified -> flagged in [SyncPlan.conflictingPaths].
     *   6. Local deleted & remote modified -> flagged in [SyncPlan.conflictingPaths].
     *   7. New file collision (absent in base, differs on remote & local) -> flagged in [SyncPlan.conflictingPaths].
     */
    fun buildSyncPlan(
        localTextContents: Map<String, String>,
        localBinaryEntries: Map<String, ByteArray>,
        remoteTree: List<RepoFile>,
        baseCommitSha: String?,
        remoteHeadSha: String,
        baseFileBlobs: Map<String, String> = emptyMap(),
        isTreeTruncated: Boolean = false
    ): SyncPlan {
        if (isTreeTruncated) {
            return SyncPlan(
                entries = emptyList(),
                remoteHeadSha = remoteHeadSha,
                hasRemoteConflict = true,
                unchangedCount = 0,
                warningMessage = "Git Tree remote terpotong (truncated=true). Seluruh sinkronisasi diblokir karena kelengkapan repository remote tidak dapat dijamin. Muat ulang tree lengkap atau batalkan sinkronisasi.",
                conflictingPaths = emptySet(),
                isTreeTruncated = true
            )
        }

        val localIsBinary = mutableMapOf<String, Boolean>()
        val localShas = mutableMapOf<String, String>()

        for ((path, text) in localTextContents) {
            val bytes = text.toByteArray(Charsets.UTF_8)
            localIsBinary[path] = false
            localShas[path] = GitBlobUtils.computeBlobSha(bytes)
        }
        for ((path, bytes) in localBinaryEntries) {
            localIsBinary[path] = true
            localShas[path] = GitBlobUtils.computeBlobSha(bytes)
        }

        val remoteShas = remoteTree
            .filter { !it.isFolderPlaceholder && it.blobSha.isNotBlank() }
            .associate { it.path to it.blobSha }

        val candidateAdded = mutableListOf<String>()
        val candidateDeleted = mutableListOf<String>()
        val modified = mutableListOf<SyncEntry>()
        val conflicts = linkedSetOf<String>()
        var unchangedCount = 0

        val hasBaseSnapshot = baseFileBlobs.isNotEmpty()

        for ((path, localSha) in localShas) {
            val remoteSha = remoteShas[path]
            val baseSha = baseFileBlobs[path]

            when {
                remoteSha == null -> {
                    if (hasBaseSnapshot && baseSha != null) {
                        if (baseSha == localSha) {
                            // File deleted on remote, untouched locally -> respect remote deletion (do NOT resurrect)
                            unchangedCount++
                            continue
                        } else {
                            // File existed at import, deleted on remote, and modified locally -> conflict
                            conflicts.add(path)
                        }
                    }
                    candidateAdded.add(path)
                }
                remoteSha == localSha -> unchangedCount++
                else -> {
                    // Local and remote both exist and differ
                    val remoteChangedSinceBase = hasBaseSnapshot && baseSha != null && baseSha != remoteSha
                    val localUnchangedSinceBase = hasBaseSnapshot && baseSha != null && baseSha == localSha
                    val isNewFileCollision = hasBaseSnapshot && baseSha == null

                    if (localUnchangedSinceBase) {
                        // Only remote changed -> preserve remote change silently (do NOT overwrite)
                        unchangedCount++
                        continue
                    }

                    if (remoteChangedSinceBase || isNewFileCollision) {
                        // Both modified OR both independently created same path with different content
                        conflicts.add(path)
                    }

                    val isBin = localIsBinary[path] == true
                    modified.add(
                        SyncEntry(
                            type = SyncChangeType.MODIFIED,
                            path = path,
                            localSha = localSha,
                            remoteSha = remoteSha,
                            isBinary = isBin,
                            textContent = if (isBin) null else localTextContents[path],
                            binaryBytes = if (isBin) localBinaryEntries[path] else null
                        )
                    )
                }
            }
        }

        // Complete remote tree verified (isTreeTruncated == false above)
        for ((path, remoteSha) in remoteShas) {
            if (!localShas.containsKey(path)) {
                val baseSha = baseFileBlobs[path]
                if (hasBaseSnapshot && baseSha != null && baseSha != remoteSha) {
                    // Remote modified this file after import; local deletion is a conflict
                    conflicts.add(path)
                }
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

        val hasHeadDrift = !baseCommitSha.isNullOrBlank() &&
            remoteHeadSha.isNotBlank() &&
            baseCommitSha != remoteHeadSha

        val warning = buildString {
            if (hasHeadDrift) {
                append("Branch remote bergerak sejak impor (${baseCommitSha?.take(7)} -> ${remoteHeadSha.take(7)}).")
            }
            if (conflicts.isNotEmpty()) {
                if (isNotEmpty()) append(" ")
                append("${conflicts.size} file mengalami konflik lokal vs remote.")
            }
            if (finalDeleted.isNotEmpty()) {
                if (isNotEmpty()) append(" ")
                append("${finalDeleted.size} file remote tidak ada di ZIP dan tidak akan dihapus tanpa konfirmasi.")
            }
        }.ifBlank { null }

        return SyncPlan(
            entries = (renamed + finalAdded + modified + finalDeleted),
            remoteHeadSha = remoteHeadSha,
            hasRemoteConflict = hasHeadDrift || conflicts.isNotEmpty(),
            unchangedCount = unchangedCount,
            warningMessage = warning,
            conflictingPaths = conflicts,
            isTreeTruncated = false
        )
    }

    /**
     * Converts a [SyncPlan] into concrete [StagedChange] operations honoring:
     * - Hard block if [SyncPlan.isTreeTruncated] is true
     * - Selective sync ([selectedPaths] for add/modify/rename)
     * - Explicit deletion confirmation ([confirmedDeletePaths])
     * - Explicit 3-choice conflict resolution ([conflictMode]) + [overwriteConfirmed]
     */
    fun materializeChanges(
        plan: SyncPlan,
        selectedPaths: Set<String>,
        confirmedDeletePaths: Set<String>,
        conflictMode: SyncConflictMode,
        overwriteConfirmed: Boolean = true
    ): List<StagedChange> {
        if (plan.isTreeTruncated) {
            return emptyList()
        }
        if (conflictMode == SyncConflictMode.CANCEL && plan.conflictingPaths.isNotEmpty()) {
            return emptyList()
        }
        if (conflictMode == SyncConflictMode.OVERWRITE_CONFLICTS && plan.conflictingPaths.isNotEmpty() && !overwriteConfirmed) {
            return emptyList()
        }

        val result = mutableListOf<StagedChange>()
        for (entry in plan.entries) {
            when (entry.type) {
                SyncChangeType.ADDED, SyncChangeType.MODIFIED -> {
                    if (entry.path !in selectedPaths) continue
                    if (entry.path in plan.conflictingPaths && conflictMode == SyncConflictMode.SKIP_CONFLICTS) continue
                    result.add(
                        StagedChange(
                            path = entry.path,
                            oldContent = "",
                            newContent = entry.textContent.orEmpty(),
                            diffLines = emptyList(),
                            isBinary = entry.isBinary,
                            binaryBytes = entry.binaryBytes
                        )
                    )
                }
                SyncChangeType.RENAMED -> {
                    // Atomic logical unit: only apply BOTH delete(old) + add(new) if rename is selected
                    if (entry.path !in selectedPaths) continue
                    val prev = entry.previousPath
                    if ((entry.path in plan.conflictingPaths || (prev != null && prev in plan.conflictingPaths)) &&
                        conflictMode == SyncConflictMode.SKIP_CONFLICTS
                    ) continue
                    if (!prev.isNullOrBlank()) {
                        result.add(StagedChange(path = prev, oldContent = "", newContent = "", diffLines = emptyList(), isDeleted = true))
                    }
                    result.add(
                        StagedChange(
                            path = entry.path,
                            oldContent = "",
                            newContent = entry.textContent.orEmpty(),
                            diffLines = emptyList(),
                            isBinary = entry.isBinary,
                            binaryBytes = entry.binaryBytes
                        )
                    )
                }
                SyncChangeType.DELETED -> {
                    if (entry.path !in confirmedDeletePaths) continue
                    if (entry.path in plan.conflictingPaths && conflictMode == SyncConflictMode.SKIP_CONFLICTS) continue
                    result.add(StagedChange(path = entry.path, oldContent = "", newContent = "", diffLines = emptyList(), isDeleted = true))
                }
            }
        }
        return result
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
