package com.naufal.nafpulse.data.local

import android.content.Context
import android.content.SharedPreferences
import com.naufal.nafpulse.BuildConfig

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var baseUrl: String
        get() = normalizeBaseUrl(prefs.getString(KEY_BASE_URL, BuildConfig.DEFAULT_BASE_URL) ?: BuildConfig.DEFAULT_BASE_URL)
        set(value) {
            prefs.edit().putString(KEY_BASE_URL, normalizeBaseUrl(value)).apply()
        }

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_API_KEY, value.trim()).apply()
        }

    var lastFcmToken: String?
        get() = prefs.getString(KEY_FCM_TOKEN, null)
        set(value) {
            prefs.edit().putString(KEY_FCM_TOKEN, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "nafpulse_prefs"
        private const val KEY_BASE_URL = "backend_base_url"
        private const val KEY_API_KEY = "backend_api_key"
        private const val KEY_FCM_TOKEN = "last_fcm_token"

        fun normalizeBaseUrl(raw: String): String {
            var cleaned = raw.trim()
            if (cleaned.isEmpty()) {
                return BuildConfig.DEFAULT_BASE_URL
            }
            if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
                cleaned = "http://$cleaned"
            }
            // Hilangkan suffix /api atau /api/ jika user tidak sengaja mengetiknya karena endpoint Retrofit sudah memakai prefix api/
            if (cleaned.endsWith("/api/")) {
                cleaned = cleaned.removeSuffix("api/")
            } else if (cleaned.endsWith("/api")) {
                cleaned = cleaned.removeSuffix("api")
            }
            if (!cleaned.endsWith("/")) {
                cleaned += "/"
            }
            return cleaned
        }
    }
}
