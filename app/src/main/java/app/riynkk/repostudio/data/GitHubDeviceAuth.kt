package app.riynkk.repostudio.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSec: Int,
    val intervalSec: Int
)

sealed class DevicePollResult {
    data class Success(val accessToken: String, val scope: String) : DevicePollResult()
    data object Pending : DevicePollResult()
    data class SlowDown(val newIntervalSec: Int) : DevicePollResult()
    data class Error(val message: String) : DevicePollResult()
}

/**
 * GitHub OAuth Device Authorization Flow (same mechanism used by GitHub CLI `gh auth login`).
 * Requires a GitHub OAuth App Client ID with "Enable Device Flow" turned on.
 * No Client Secret is required or stored on the device.
 */
object GitHubDeviceAuth {

    suspend fun requestDeviceCode(
        clientId: String,
        scope: String = "repo workflow"
    ): DeviceCodeResponse = withContext(Dispatchers.IO) {
        val cleanId = clientId.trim()
        require(cleanId.isNotEmpty()) { "Client ID OAuth App GitHub wajib diisi." }

        val form = "client_id=${enc(cleanId)}&scope=${enc(scope)}"
        val raw = postForm("https://github.com/login/device/code", form)
        val json = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalStateException("Respons GitHub bukan JSON valid.")
        }
        if (json.has("error")) {
            val desc = json.optString("error_description").ifBlank { json.optString("error") }
            throw IllegalStateException("Gagal meminta kode perangkat GitHub: $desc")
        }
        DeviceCodeResponse(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.optString("verification_uri", "https://github.com/login/device"),
            expiresInSec = json.optInt("expires_in", 900),
            intervalSec = json.optInt("interval", 5).coerceAtLeast(1)
        )
    }

    suspend fun pollAccessToken(
        clientId: String,
        deviceCode: String,
        currentIntervalSec: Int = 5
    ): DevicePollResult = withContext(Dispatchers.IO) {
        val form = "client_id=${enc(clientId.trim())}" +
            "&device_code=${enc(deviceCode)}" +
            "&grant_type=${enc("urn:ietf:params:oauth:grant-type:device_code")}"
        val raw = postForm("https://github.com/login/oauth/access_token", form)
        val json = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalStateException("Respons GitHub bukan JSON valid.")
        }
        parsePollResponse(json, currentIntervalSec)
    }

    fun parsePollResponse(json: JSONObject, currentIntervalSec: Int = 5): DevicePollResult {
        val token = json.optString("access_token", "")
        if (token.isNotBlank()) {
            return DevicePollResult.Success(
                accessToken = token,
                scope = json.optString("scope", "")
            )
        }
        return when (val err = json.optString("error", "")) {
            "authorization_pending" -> DevicePollResult.Pending
            "slow_down" -> {
                val next = json.optInt("interval", currentIntervalSec + 5).coerceAtLeast(currentIntervalSec + 1)
                DevicePollResult.SlowDown(next)
            }
            "expired_token" -> DevicePollResult.Error("Kode login kedaluwarsa. Minta kode baru.")
            "access_denied" -> DevicePollResult.Error("Akses ditolak di browser.")
            else -> DevicePollResult.Error(
                json.optString("error_description").ifBlank { err.ifBlank { "Respons GitHub tidak dikenal." } }
            )
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun postForm(urlString: String, formBody: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("User-Agent", "RepoStudio-Android")
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(formBody)
                writer.flush()
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }
}
