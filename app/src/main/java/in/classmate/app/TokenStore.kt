package `in`.classmate.app

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "classmate_secure_session",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
    fun read(): String? = prefs.getString("access_token", null)
    fun readRole(): String? = prefs.getString("role", null)
    fun write(token: String, role: String) { prefs.edit().putString("access_token", token).putString("role", role).apply() }
    fun clear() { prefs.edit().remove("access_token").remove("role").apply() }
}
