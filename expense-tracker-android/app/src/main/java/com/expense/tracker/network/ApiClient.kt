package com.expense.tracker.network

import android.content.Context
import android.content.SharedPreferences
import com.expense.tracker.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * ApiClient — Singleton Retrofit client.
 *
 * Server URL is configurable at runtime via SharedPreferences
 * so the user can change it from the Settings screen.
 *
 * Default (emulator): http://10.0.2.2:8080
 * Real device: http://<PC-local-IP>:8080
 */
object ApiClient {

    private const val PREFS_NAME = "expense_tracker_prefs"
    private const val KEY_SERVER_URL = "server_base_url"

    @Volatile
    private var retrofit: Retrofit? = null

    @Volatile
    private var currentBaseUrl: String? = null

    /**
     * Returns the ApiService, creating a new Retrofit instance if the URL changed.
     */
    fun getService(context: Context): ApiService {
        val url = getServerUrl(context)
        if (retrofit == null || url != currentBaseUrl) {
            synchronized(this) {
                if (retrofit == null || url != currentBaseUrl) {
                    currentBaseUrl = url
                    retrofit = buildRetrofit(url)
                }
            }
        }
        return retrofit!!.create(ApiService::class.java)
    }

    fun getServerUrl(context: Context): String {
        return getPrefs(context).getString(KEY_SERVER_URL, BuildConfig.SERVER_BASE_URL)
            ?: BuildConfig.SERVER_BASE_URL
    }

    fun saveServerUrl(context: Context, url: String) {
        getPrefs(context).edit().putString(KEY_SERVER_URL, url).apply()
        // Reset Retrofit so next call rebuilds with new URL
        synchronized(this) { retrofit = null }
    }

    private fun buildRetrofit(baseUrl: String): Retrofit {
        // Ensure URL ends with /
        val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
}
