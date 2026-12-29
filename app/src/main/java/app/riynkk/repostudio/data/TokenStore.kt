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
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        null
    }

    @Volatile
    private var memoryToken: String = ""

    fun isEncryptionAvailable(): Boolean = prefs != null

    fun saveToken(token: String, persist: Boolean) {
        val clean = token.trim()
        memoryToken = clean
        if (persist && prefs != null) {
            prefs.edit().putString(KEY_GH_TOKEN, clean).apply()
        } else {
            prefs?.edit()?.remove(KEY_GH_TOKEN)?.apply()
        }
    }

    fun getToken(): String {
        if (memoryToken.isNotBlank()) return memoryToken
        val saved = try {
            prefs?.getString(KEY_GH_TOKEN, "").orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (saved.isNotBlank()) memoryToken = saved
        return memoryToken
    }

    fun hasPersistedToken(): Boolean {
        return try {
            !prefs?.getString(KEY_GH_TOKEN, "").isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun clearToken() {
        memoryToken = ""
        try {
            prefs?.edit()?.remove(KEY_GH_TOKEN)?.apply()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val PREFS_NAME = "repostudio_secure_prefs"
        private const val KEY_GH_TOKEN = "github_pat"
    }
}
