package app.riynkk.repostudio

import app.riynkk.repostudio.data.DiffType
import app.riynkk.repostudio.data.DiffUtils
import app.riynkk.repostudio.data.GitHubApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubApiErrorTest {

    @Test
    fun parseRepoUrlHandlesMultipleFormats() {
        val api = GitHubApi()
        assertEquals("riynkkazis" to "repo-studio", api.parseRepoUrl("https://github.com/riynkkazis/repo-studio"))
        assertEquals("riynkkazis" to "repo-studio", api.parseRepoUrl("riynkkazis/repo-studio.git"))
        assertNull(api.parseRepoUrl("invalid"))
    }

    @Test
    fun formatsHttpErrorCodesClearly() {
        val e401 = GitHubApi.formatHttpError(401, """{"message":"Bad credentials"}""")
        assertEquals(401, e401.httpCode)
        assertTrue(e401.message.contains("401"))

        val eRate = GitHubApi.formatHttpError(403, """{"message":"API rate limit exceeded"}""", rateLimitRemaining = "0", rateLimitResetEpochSec = 1767000000L)
        assertTrue(eRate.isRateLimited)
        assertTrue(eRate.message.contains("rate limit", ignoreCase = true))

        val e403 = GitHubApi.formatHttpError(403, """{"message":"Resource not accessible"}""", rateLimitRemaining = "4999")
        assertFalse(e403.isRateLimited)

        val e404 = GitHubApi.formatHttpError(404, """{"message":"Not Found"}""")
        assertEquals(404, e404.httpCode)

        val e409 = GitHubApi.formatHttpError(409, """{"message":"Conflict"}""")
        assertEquals(409, e409.httpCode)

        val e422 = GitHubApi.formatHttpError(422, """{"message":"Invalid tree"}""")
        assertTrue(e422.message.contains("Invalid tree"))
    }

    @Test
    fun diffUtilsReportsAddedAndRemovedLines() {
        val diff = DiffUtils.computeCompactDiff("line1\nold", "line1\nnew")
        assertEquals(2, diff.size)
        assertEquals(DiffType.REMOVED, diff[0].type)
        assertEquals("old", diff[0].text)
        assertEquals(DiffType.ADDED, diff[1].type)
        assertEquals("new", diff[1].text)
    }
}
