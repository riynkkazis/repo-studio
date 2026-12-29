package app.riynkk.repostudio

import app.riynkk.repostudio.data.GitBlobUtils
import app.riynkk.repostudio.data.GitSyncEngine
import app.riynkk.repostudio.data.RepoFile
import app.riynkk.repostudio.data.SyncChangeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitBlobAndSyncTest {

    @Test
    fun gitBlobShaMatchesKnownEmptyAndTextVectors() {
        // Known Git SHA-1 for empty blob ""
        assertEquals(
            "e69de29bb2d1d6434b8b29ae775ad8c2e48c5391",
            GitBlobUtils.computeBlobSha(ByteArray(0))
        )
        // Known Git SHA-1 for "what is up, doc?" (16 bytes)
        assertEquals(
            "bd9dbf5aae1a3862dd1526723246b20206e5fc37",
            GitBlobUtils.computeBlobSha("what is up, doc?".toByteArray(Charsets.UTF_8))
        )
    }

    @Test
    fun syncPlanDetectsAddedModifiedRenamedAndDeleted() {
        val unchangedSha = GitBlobUtils.computeBlobSha("same".toByteArray())
        val oldModifiedSha = GitBlobUtils.computeBlobSha("old".toByteArray())
        val renamedSha = GitBlobUtils.computeBlobSha("moved-content".toByteArray())
        val deletedSha = GitBlobUtils.computeBlobSha("gone".toByteArray())

        val remoteTree = listOf(
            RepoFile(path = "same.txt", blobSha = unchangedSha),
            RepoFile(path = "mod.txt", blobSha = oldModifiedSha),
            RepoFile(path = "old_name.txt", blobSha = renamedSha),
            RepoFile(path = "deleted.txt", blobSha = deletedSha)
        )

        val localText = mapOf(
            "same.txt" to "same",
            "mod.txt" to "new",
            "new_name.txt" to "moved-content",
            "added.txt" to "brand-new"
        )

        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = localText,
            localBinaryEntries = emptyMap(),
            remoteTree = remoteTree,
            baseCommitSha = "aaa1111",
            remoteHeadSha = "aaa1111"
        )

        assertFalse(plan.hasRemoteConflict)
        assertEquals(1, plan.added.size)
        assertEquals("added.txt", plan.added.first().path)
        assertEquals(1, plan.modified.size)
        assertEquals("mod.txt", plan.modified.first().path)
        assertEquals(1, plan.renamed.size)
        assertEquals("old_name.txt", plan.renamed.first().previousPath)
        assertEquals("new_name.txt", plan.renamed.first().path)
        assertEquals(1, plan.deleted.size)
        assertEquals("deleted.txt", plan.deleted.first().path)
        assertNotNull(plan.warningMessage)
        assertTrue(plan.entries.any { it.type == SyncChangeType.RENAMED })
    }

    @Test
    fun syncPlanFlagsRemoteConflictWhenHeadShaChanged() {
        val plan = GitSyncEngine.buildSyncPlan(
            localTextContents = mapOf("a.txt" to "x"),
            localBinaryEntries = emptyMap(),
            remoteTree = emptyList(),
            baseCommitSha = "1111111",
            remoteHeadSha = "2222222"
        )
        assertTrue(plan.hasRemoteConflict)
        assertTrue(plan.warningMessage?.contains("berubah di remote", ignoreCase = true) == true || plan.warningMessage?.contains("berubah sejak", ignoreCase = true) == true)
    }

    @Test
    fun stripGitHubRootPrefixWorks() {
        val prefix = GitSyncEngine.stripGitHubRootPrefix(listOf("repo-studio-main/README.md", "repo-studio-main/app/build.gradle.kts"))
        assertEquals("repo-studio-main/", prefix)
    }
}
