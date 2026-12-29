package app.riynkk.repostudio

import app.riynkk.repostudio.data.DevicePollResult
import app.riynkk.repostudio.data.GitHubDeviceAuth
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubDeviceAuthTest {

    @Test
    fun parsesDeviceFlowResponsesAccurately() {
        val ok = JSONObject("""{"access_token":"gho_test123","scope":"repo,workflow"}""")
        val resOk = GitHubDeviceAuth.parsePollResponse(ok)
        assertTrue(resOk is DevicePollResult.Success)
        assertEquals("gho_test123", (resOk as DevicePollResult.Success).accessToken)

        val pending = JSONObject("""{"error":"authorization_pending"}""")
        assertEquals(DevicePollResult.Pending, GitHubDeviceAuth.parsePollResponse(pending))

        val slow = JSONObject("""{"error":"slow_down","interval":10}""")
        val resSlow = GitHubDeviceAuth.parsePollResponse(slow, 5)
        assertTrue(resSlow is DevicePollResult.SlowDown)
        assertEquals(10, (resSlow as DevicePollResult.SlowDown).newIntervalSec)

        val denied = JSONObject("""{"error":"access_denied"}""")
        assertTrue(GitHubDeviceAuth.parsePollResponse(denied) is DevicePollResult.Error)
    }
}
