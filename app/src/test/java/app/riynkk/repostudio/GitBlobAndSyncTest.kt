package app.riynkk.repostudio

import app.riynkk.repostudio.data.GitBlobUtils
import app.riynkk.repostudio.data.GitSyncEngine
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.data.SyncChangeType
import app.riynkk.repostudio.data.SyncConflictMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitBlobAndSyncTest {

    private fun sha(text: String): String = GitBlobUtils.computeBlobSha(text.toByteArray(Charsets.UTF_8))

    @Test
    fun gitBlobShaMatchesKnownEmptyAndTextVectors() {
        assertEquals("e69de29bb2d1d6434b8b29ae775ad8c2e48c5391", GitBlobUtils.computeBlobSha(ByteArray(0)))
        assertEquals("bd9dbf5aae1a3862dd1526723246b20206e5fc37", sha("what is up, doc?"))
    }

    @Test
    fun remoteOnlyAndLocalOnlyModifications() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("remote_only.txt" to "base", "local_only.txt" to "local-new"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "remote_only.txt", blobSha = sha("remote-new")),
                RepoFile(path = "local_only.txt", blobSha = sha("base"))
            ),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("remote_only.txt" to sha("base"), "local_only.txt" to sha("base"))
        )
        assertTrue(plan.hasRemoteConflict) // branch moved
        assertTrue(plan.conflictingPaths.isEmpty()) // no per-file conflict
        assertFalse(plan.modified.any { it.path == "remote_only.txt" }) // remote-only preserved
        assertEquals(listOf("local_only.txt"), plan.modified.map { it.path })
    }

    @Test
    fun bothSidesModifiedFlagsConflict() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("shared.txt" to "local-edit"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(RepoFile(path = "shared.txt", blobSha = sha("remote-edit"))),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("shared.txt" to sha("base"))
        )
        assertTrue(plan.conflictingPaths.contains("shared.txt"))
        assertTrue(plan.modified.any { it.path == "shared.txt" })
    }

    @Test
    fun remoteDeletionWithLocalModificationFlagsConflictWhileUnchangedIsRespected() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("mod.txt" to "local-edit", "same.txt" to "base"),
            localBinaryEntries = emptyMap(),
            remoteTree = emptyList(),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("mod.txt" to sha("base"), "same.txt" to sha("base"))
        )
        assertTrue(plan.conflictingPaths.contains("mod.txt"))
        assertTrue(plan.added.any { it.path == "mod.txt" })
        // Remote deleted same.txt and local didn't touch it -> do NOT resurrect
        assertFalse(plan.added.any { it.path == "same.txt" })
    }

    @Test
    fun localDeletionWithRemoteModificationFlagsConflict() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = emptyMap(),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(RepoFile(path = "gone.txt", blobSha = sha("remote-edit"))),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("gone.txt" to sha("base"))
        )
        assertTrue(plan.conflictingPaths.contains("gone.txt"))
        assertTrue(plan.deleted.any { it.path == "gone.txt" })
    }

    @Test
    fun newFileCollisionFlagsConflict() {
        // Neither side had "new.txt" in base, now both created it with different content
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("new.txt" to "local-version", "base.txt" to "ok"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "new.txt", blobSha = sha("remote-version")),
                RepoFile(path = "base.txt", blobSha = sha("ok"))
            ),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("base.txt" to sha("ok"))
        )
        assertTrue(plan.conflictingPaths.contains("new.txt"))
    }

    @Test
    fun renameCollisionDoesNotSilentlyOverwriteDestination() {
        val movedContent = "moved-content"
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("dest.txt" to movedContent, "base.txt" to "ok"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "old.txt", blobSha = sha(movedContent)),
                RepoFile(path = "dest.txt", blobSha = sha("remote-different")),
                RepoFile(path = "base.txt", blobSha = sha("ok"))
            ),
            baseCommitSha = "aaa",
            remoteHeadSha = "bbb",
            baseFileBlobs = mapOf("old.txt" to sha(movedContent), "base.txt" to sha("ok"))
        )
        assertTrue(plan.renamed.isEmpty())
        assertTrue(plan.conflictingPaths.contains("dest.txt"))
    }

    @Test
    fun selectiveRenameAndSelectiveDeletion() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("new_name.txt" to "moved"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "old_name.txt", blobSha = sha("moved")),
                RepoFile(path = "del_keep.txt", blobSha = sha("k")),
                RepoFile(path = "del_drop.txt", blobSha = sha("d"))
            ),
            baseCommitSha = "aaa",
            remoteHeadSha = "aaa"
        )
        assertEquals(1, plan.renamed.size)
        assertTrue(plan.entries.any { it.type == SyncChangeType.RENAMED })

        // Unselected rename emits neither delete nor add
        assertTrue(GitSyncEngine.materializeChanges(plan, emptySet(), emptySet(), SyncConflictMode.CANCEL).isEmpty())

        // Selected rename + single confirmed deletion emits atomic rename pair + only confirmed delete
        val applied = GitSyncEngine.materializeChanges(
            plan = plan,
            selectedPaths = setOf("new_name.txt"),
            confirmedDeletePaths = setOf("del_drop.txt"),
            conflictMode = SyncConflictMode.SKIP_CONFLICTS
        )
        assertTrue(applied.any { it.path == "old_name.txt" && it.isDeleted })
        assertTrue(applied.any { it.path == "new_name.txt" && !it.isDeleted })
        assertTrue(applied.any { it.path == "del_drop.txt" && it.isDeleted })
        assertFalse(applied.any { it.path == "del_keep.txt" })
    }

    @Test
    fun conflictModesCancelSkipAndConfirmedOverwrite() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("conflict.txt" to "local", "safe.txt" to "safe-new"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "conflict.txt", blobSha = sha("remote")),
                RepoFile(path = "safe.txt", blobSha = sha("safe-base"))
            ),
            baseCommitSha = "111",
            remoteHeadSha = "222",
            baseFileBlobs = mapOf("conflict.txt" to sha("base"), "safe.txt" to sha("safe-base"))
        )
        val selected = setOf("conflict.txt", "safe.txt")
        assertTrue(GitSyncEngine.materializeChanges(plan, selected, emptySet(), SyncConflictMode.CANCEL).isEmpty())

        val skipped = GitSyncEngine.materializeChanges(plan, selected, emptySet(), SyncConflictMode.SKIP_CONFLICTS)
        assertEquals(listOf("safe.txt"), skipped.map { it.path })

        // Overwrite without explicit confirmation MUST be blocked
        assertTrue(
            GitSyncEngine.materializeChanges(plan, selected, emptySet(), SyncConflictMode.OVERWRITE_CONFLICTS, overwriteConfirmed = false).isEmpty()
        )
        // Overwrite WITH explicit confirmation succeeds
        val overwritten = GitSyncEngine.materializeChanges(plan, selected, emptySet(), SyncConflictMode.OVERWRITE_CONFLICTS, overwriteConfirmed = true)
        assertEquals(setOf("conflict.txt", "safe.txt"), overwritten.map { it.path }.toSet())
    }

    @Test
    fun truncatedTreeBlocksAllSyncOperations() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("new.txt" to "a", "mod.txt" to "b"),
            localBinaryEntries = emptyMap(),
            remoteTree = listOf(
                RepoFile(path = "mod.txt", blobSha = sha("old")),
                RepoFile(path = "deleted.txt", blobSha = sha("gone"))
            ),
            baseCommitSha = "aaa",
            remoteHeadSha = "aaa",
            isTreeTruncated = true
        )
        assertTrue(plan.isTreeTruncated)
        assertTrue(plan.hasRemoteConflict)
        assertTrue(plan.entries.isEmpty())
        assertTrue(plan.added.isEmpty())
        assertTrue(plan.modified.isEmpty())
        assertTrue(plan.renamed.isEmpty())
        assertTrue(plan.deleted.isEmpty())
        assertNotNull(plan.warningMessage)

        assertTrue(
            GitSyncEngine.materializeChanges(
                plan = plan,
                selectedPaths = setOf("new.txt", "mod.txt"),
                confirmedDeletePaths = setOf("deleted.txt"),
                conflictMode = SyncConflictMode.OVERWRITE_CONFLICTS,
                overwriteConfirmed = true
            ).isEmpty()
        )
    }

    @Test
    fun branchMovedBeforeCommitIsFlagged() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("a.txt" to "x"),
            localBinaryEntries = emptyMap(),
            remoteTree = emptyList(),
            baseCommitSha = "1111111",
            remoteHeadSha = "2222222"
        )
        assertTrue(plan.hasRemoteConflict)
        assertTrue(plan.warningMessage?.contains("bergerak", ignoreCase = true) == true)
    }

    @Test
    fun stripGitHubRootPrefixWorks() {
        val prefix = GitSyncEngine.stripGitHubRootPrefix(listOf("repo-studio-main/README.md", "repo-studio-main/app/build.gradle.kts"))
        assertEquals("repo-studio-main/", prefix)
    }
}
