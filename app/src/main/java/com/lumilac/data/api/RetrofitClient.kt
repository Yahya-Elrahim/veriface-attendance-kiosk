package com.lumilac.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    const val DEFAULT_BASE_URL = "https://api.example.com/"

    @Volatile
    private var currentBaseUrl: String = DEFAULT_BASE_URL

    @Volatile
    private var deviceApiKey: String? = null

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
        redactHeader("Authorization")
        redactHeader("X-Device-Key")
        redactHeader("Cookie")
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val devKey = deviceApiKey?.takeIf { it.isNotBlank() }

        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")

        val hasExplicitBearer = original.header("Authorization") != null
        if (!hasExplicitBearer && devKey != null && original.header("X-Device-Key") == null) {
            requestBuilder.header("X-Device-Key", devKey)
        }
        chain.proceed(requestBuilder.build())
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var apiInstance: EmployeeApi? = null

    val api: EmployeeApi
        get() {
            return apiInstance ?: synchronized(this) {
                apiInstance ?: buildRetrofit().also { apiInstance = it }
            }
        }

    fun setDeviceApiKey(key: String?) {
        deviceApiKey = key?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getDeviceApiKey(): String? = deviceApiKey

    fun normalizeBaseUrl(rawUrl: String): String {
        var formatted = rawUrl.trim()
        if (formatted.isEmpty()) return ""
        if (!formatted.startsWith("http://", ignoreCase = true) && !formatted.startsWith("https://", ignoreCase = true)) {
            formatted = "https://$formatted"
        }
        formatted = formatted.trimEnd('/')
        if (formatted.endsWith("/api/v1", ignoreCase = true)) {
            formatted = formatted.dropLast("/api/v1".length).trimEnd('/')
        } else if (formatted.endsWith("/api", ignoreCase = true)) {
            formatted = formatted.dropLast("/api".length).trimEnd('/')
        }
        return "$formatted/"
    }

    fun updateBaseUrl(newUrl: String) {
        val formattedUrl = normalizeBaseUrl(newUrl)
        if (formattedUrl.isNotEmpty()) {
            currentBaseUrl = formattedUrl
            synchronized(this) {
                apiInstance = buildRetrofit()
            }
        }
    }

    fun getBaseUrl(): String = currentBaseUrl

    fun downloadBytes(url: String): ByteArray? {
        return try {
            val resolvedUrl = if (url.startsWith("/")) {
                currentBaseUrl.trimEnd('/') + url
            } else {
                url
            }
            val request = Request.Builder()
                .url(resolvedUrl)
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.bytes()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildRetrofit(): EmployeeApi {
        val safeUrl = if (currentBaseUrl.endsWith("/")) currentBaseUrl else "$currentBaseUrl/"
        return Retrofit.Builder()
            .baseUrl(safeUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(EmployeeApi::class.java)
    }
}
