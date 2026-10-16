package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object SecurePreferences {
    private const val PREFS_FILE = "secure_app_prefs"
    private const val KEY_GEMINI_API_KEY = "user_gemini_api_key"
    private const val KEY_SELECTED_MODEL = "selected_gemini_model"

    private fun getPreferences(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            // Fallback for environments where AndroidKeyStore is unavailable (e.g. some test runners)
            context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        }
    }

    fun getApiKey(context: Context): String {
        return getPreferences(context).getString(KEY_GEMINI_API_KEY, "") ?: ""
    }

    fun setApiKey(context: Context, key: String) {
        getPreferences(context).edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
    }

    fun getSelectedModel(context: Context): String {
        return getPreferences(context).getString(KEY_SELECTED_MODEL, "") ?: ""
    }

    fun setSelectedModel(context: Context, model: String) {
        getPreferences(context).edit().putString(KEY_SELECTED_MODEL, model.trim()).apply()
    }
}
