package com.foldworkout.app.data.ai

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class ApiKeyStore(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "fold_workout_secure_keys",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getGeminiKey(): String = prefs.getString(KEY_GEMINI, "").orEmpty()
    fun setGeminiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI, key.trim()).apply()
    }

    fun getClaudeKey(): String = prefs.getString(KEY_CLAUDE, "").orEmpty()
    fun setClaudeKey(key: String) {
        prefs.edit().putString(KEY_CLAUDE, key.trim()).apply()
    }

    fun getServerUrl(): String = prefs.getString(KEY_SERVER_URL, "").orEmpty()
    fun setServerUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url.trim().trimEnd('/')).apply()
    }

    fun getServerToken(): String = prefs.getString(KEY_SERVER_TOKEN, "").orEmpty()
    fun setServerToken(token: String) {
        prefs.edit().putString(KEY_SERVER_TOKEN, token.trim()).apply()
    }

    companion object {
        private const val KEY_GEMINI = "gemini_api_key"
        private const val KEY_CLAUDE = "claude_api_key"
        private const val KEY_SERVER_URL = "companion_server_url"
        private const val KEY_SERVER_TOKEN = "companion_server_token"
    }
}
