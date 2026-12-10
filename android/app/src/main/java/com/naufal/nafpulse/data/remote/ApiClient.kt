package com.naufal.nafpulse.data.remote

import com.naufal.nafpulse.BuildConfig
import com.naufal.nafpulse.data.local.AppPreferences
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: NafPulseApi? = null

    fun getApi(appPreferences: AppPreferences): NafPulseApi {
        val currentBaseUrl = appPreferences.baseUrl
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == currentBaseUrl) {
            return existing
        }

        synchronized(this) {
            val recheck = cachedApi
            if (recheck != null && cachedBaseUrl == currentBaseUrl) {
                return recheck
            }

            val authInterceptor = Interceptor { chain ->
                val requestBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                val apiKey = appPreferences.apiKey
                if (apiKey.isNotBlank()) {
                    requestBuilder.header("X-API-Key", apiKey)
                }
                chain.proceed(requestBuilder.build())
            }

            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BODY
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }

            val okHttpClient = OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .addInterceptor(loggingInterceptor)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(currentBaseUrl)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            val created = retrofit.create(NafPulseApi::class.java)
            cachedBaseUrl = currentBaseUrl
            cachedApi = created
            return created
        }
    }

    fun invalidate() {
        cachedBaseUrl = null
        cachedApi = null
    }
}
