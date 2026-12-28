package app.riynkk.repostudio.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val prefs: SharedPreferences? = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "repostudio_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        null
    }

    private var memoryToken: String = ""

    fun saveToken(token: String, persist: Boolean) {
        memoryToken = token.trim()
        if (persist) {
            prefs?.edit()?.putString(KEY_GH_TOKEN, memoryToken)?.apply()
        } else {
            prefs?.edit()?.remove(KEY_GH_TOKEN)?.apply()
        }
    }

    fun getToken(): String {
        if (memoryToken.isNotBlank()) return memoryToken
        val saved = prefs?.getString(KEY_GH_TOKEN, "").orEmpty()
        if (saved.isNotBlank()) memoryToken = saved
        return memoryToken
    }

    fun hasPersistedToken(): Boolean {
        return !prefs?.getString(KEY_GH_TOKEN, "").isNullOrBlank()
    }

    fun clearToken() {
        memoryToken = ""
        prefs?.edit()?.remove(KEY_GH_TOKEN)?.apply()
    }

    companion object {
        private const val KEY_GH_TOKEN = "github_pat"
    }
}
