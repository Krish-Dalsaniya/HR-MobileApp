package com.company.hr_mobile_app.data.network

import android.content.Context
import android.content.SharedPreferences
import com.company.hr_mobile_app.BuildConfig
import com.company.hr_mobile_app.config.ApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit

class ApiException(
    override val message: String,
    val statusCode: Int? = null,
) : Exception(message)

interface TokenStore {
    fun getBaseUrlRaw(): String?
    fun setBaseUrlRaw(url: String)
    fun getToken(): String?
    fun saveToken(token: String)
    fun getRefreshToken(): String?
    fun saveRefreshToken(token: String)
    fun clearTokens()
}

class PrefsTokenStore(context: Context) : TokenStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("hr_mobile_prefs", Context.MODE_PRIVATE)

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    override fun getBaseUrlRaw(): String? = prefs.getString(KEY_BASE_URL, null)

    override fun setBaseUrlRaw(url: String) {
        prefs.edit().putString(KEY_BASE_URL, url).apply()
    }

    override fun getToken(): String? {
        val cached = cachedToken
        if (!cached.isNullOrEmpty()) return cached
        val stored = prefs.getString(KEY_ACCESS_TOKEN, null)
        cachedToken = stored
        return stored
    }

    override fun saveToken(token: String) {
        cachedToken = token
        prefs.edit().putString(KEY_ACCESS_TOKEN, token).apply()
    }

    override fun getRefreshToken(): String? {
        val cached = cachedRefreshToken
        if (!cached.isNullOrEmpty()) return cached
        val stored = prefs.getString(KEY_REFRESH_TOKEN, null)
        cachedRefreshToken = stored
        return stored
    }

    override fun saveRefreshToken(token: String) {
        cachedRefreshToken = token
        prefs.edit().putString(KEY_REFRESH_TOKEN, token).apply()
    }

    override fun clearTokens() {
        cachedToken = null
        cachedRefreshToken = null
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "hr_access_token"
        private const val KEY_REFRESH_TOKEN = "hr_refresh_token"
        private const val KEY_BASE_URL = "hr_base_url"
    }
}

class InMemoryTokenStore(
    private var baseUrl: String? = null,
    private var accessToken: String? = null,
    private var refreshToken: String? = null,
) : TokenStore {
    override fun getBaseUrlRaw(): String? = baseUrl
    override fun setBaseUrlRaw(url: String) { baseUrl = url }
    override fun getToken(): String? = accessToken
    override fun saveToken(token: String) { accessToken = token }
    override fun getRefreshToken(): String? = refreshToken
    override fun saveRefreshToken(token: String) { refreshToken = token }
    override fun clearTokens() {
        accessToken = null
        refreshToken = null
    }
}

open class ApiClient(
    private val tokenStore: TokenStore,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val client: OkHttpClient = defaultOkHttpClient(),
) {
    private val refreshMutex = Mutex()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    open fun getBaseUrl(): String {
        val saved = tokenStore.getBaseUrlRaw()
        if (saved.isNullOrEmpty()) {
            return ApiConfig.defaultBaseUrl
        }
        val isLocalSaved = saved.contains("localhost") || saved.contains("10.0.2.2")
        if (isDebugBuild && !isLocalSaved) {
            return ApiConfig.defaultBaseUrl
        }
        if (!isDebugBuild && isLocalSaved) {
            return ApiConfig.defaultBaseUrl
        }
        if (saved.startsWith("http://internal.crudexcontrols.com")) {
            val upgraded = saved.replaceFirst("http://", "https://")
            tokenStore.setBaseUrlRaw(upgraded)
            return upgraded
        }
        return saved
    }

    open fun setBaseUrl(url: String) {
        var normalized = url.trim().trimEnd('/')
        if (normalized.startsWith("http://internal.crudexcontrols.com")) {
            normalized = normalized.replaceFirst("http://", "https://")
        }
        tokenStore.setBaseUrlRaw(normalized)
    }

    open fun getToken(): String? = tokenStore.getToken()

    open fun getRefreshToken(): String? = tokenStore.getRefreshToken()

    open fun saveToken(token: String) = tokenStore.saveToken(token)

    open fun saveRefreshToken(token: String) = tokenStore.saveRefreshToken(token)

    open fun clearToken() = tokenStore.clearTokens()

    private fun buildHeaders(builder: Request.Builder) {
        val token = getToken()
        val refreshToken = getRefreshToken()
        val cookies = buildList {
            if (!token.isNullOrEmpty()) add("accessToken=$token")
            if (!refreshToken.isNullOrEmpty()) add("refreshToken=$refreshToken")
        }
        builder.header("Content-Type", "application/json")
        builder.header("Accept", "application/json")
        if (!token.isNullOrEmpty()) {
            builder.header("Authorization", "Bearer $token")
        }
        if (cookies.isNotEmpty()) {
            builder.header("Cookie", cookies.joinToString("; "))
        }
    }

    private fun captureAuthTokens(setCookieHeaders: List<String>, decoded: Any?) {
        if (decoded is Map<*, *>) {
            val nested = decoded["data"] as? Map<*, *> ?: decoded
            val token = firstNonEmpty(
                listOf(
                    nested["accessToken"],
                    nested["token"],
                    nested["access_token"],
                ),
            )
            if (token.isNotEmpty()) {
                saveToken(token)
            }
        }

        val accessRegex = Regex("accessToken=([^;\\s,]+)")
        val refreshRegex = Regex("refreshToken=([^;\\s,]+)")
        for (header in setCookieHeaders) {
            accessRegex.find(header)?.groupValues?.getOrNull(1)?.let { value ->
                if (value.isNotEmpty()) saveToken(value)
            }
            refreshRegex.find(header)?.groupValues?.getOrNull(1)?.let { value ->
                if (value.isNotEmpty()) saveRefreshToken(value)
            }
        }
    }

    private suspend fun tryRefreshToken(): Boolean = refreshMutex.withLock {
        val refreshToken = getRefreshToken()
        if (refreshToken.isNullOrEmpty()) return@withLock false
        return@withLock withContext(Dispatchers.IO) {
            try {
                val url = "${getBaseUrl()}${ApiConfig.REFRESH}"
                val reqBuilder = Request.Builder()
                    .url(url)
                    .post(ByteArray(0).toRequestBody(jsonMediaType))
                buildHeaders(reqBuilder)
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code in 200..299) {
                        val rawBody = resp.body?.string().orEmpty()
                        val decoded = if (rawBody.isNotEmpty()) parseJsonDynamic(rawBody) else emptyMap<String, Any?>()
                        captureAuthTokens(resp.headers("Set-Cookie"), decoded)
                        true
                    } else {
                        false
                    }
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    private suspend fun sendWithRetry(
        endpoint: String,
        buildRequest: () -> Request,
    ): Any? {
        val firstResult = executeRequest(buildRequest())
        if (firstResult.code == 401 &&
            endpoint != ApiConfig.LOGIN &&
            endpoint != ApiConfig.REFRESH
        ) {
            val refreshed = tryRefreshToken()
            if (refreshed) {
                val retryResult = executeRequest(buildRequest())
                return handleResponse(retryResult)
            }
        }
        return handleResponse(firstResult)
    }

    private data class RawResponse(
        val code: Int,
        val body: String,
        val setCookies: List<String>,
    )

    private suspend fun executeRequest(request: Request): RawResponse = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { resp: Response ->
            RawResponse(
                code = resp.code,
                body = resp.body?.string().orEmpty(),
                setCookies = resp.headers("Set-Cookie"),
            )
        }
    }

    private fun handleResponse(resp: RawResponse): Any? {
        val decoded: Any? = if (resp.body.isNotEmpty()) {
            try {
                parseJsonDynamic(resp.body)
            } catch (_: Exception) {
                throw ApiException("Unexpected server response (${resp.code})", resp.code)
            }
        } else {
            emptyMap<String, Any?>()
        }

        if (resp.code in 200..299) {
            captureAuthTokens(resp.setCookies, decoded)
            if (decoded is Map<*, *> && decoded.containsKey("data")) {
                return decoded["data"]
            }
            return decoded
        }

        var message = "Request failed (${resp.code})"
        if (decoded is Map<*, *>) {
            val errObj = decoded["error"]
            val nestedMsg = if (errObj is Map<*, *>) {
                errObj["message"]?.toString()
            } else {
                errObj?.toString()
            }
            val msg = decoded["message"]?.toString()
            message = when {
                !msg.isNullOrEmpty() && msg != "null" -> msg
                !nestedMsg.isNullOrEmpty() && nestedMsg != "null" -> nestedMsg
                else -> message
            }
        }
        throw ApiException(message, resp.code)
    }

    open suspend fun get(
        endpoint: String,
        queryParams: Map<String, String>? = null,
    ): Any? {
        val base = "${getBaseUrl()}$endpoint"
        val urlBuilder = base.toHttpUrlOrNull()?.newBuilder()
            ?: throw ApiException("Invalid URL: $base")
        queryParams?.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val finalUrl = urlBuilder.build()

        return sendWithRetry(endpoint) {
            Request.Builder().url(finalUrl).get().apply { buildHeaders(this) }.build()
        }
    }

    open suspend fun post(
        endpoint: String,
        body: Map<String, Any?>? = null,
    ): Any? {
        val url = "${getBaseUrl()}$endpoint"
        val reqBody = (body?.toJsonObject()?.toString() ?: "").toRequestBody(jsonMediaType)
        return sendWithRetry(endpoint) {
            Request.Builder().url(url).post(reqBody).apply { buildHeaders(this) }.build()
        }
    }

    open suspend fun put(
        endpoint: String,
        body: Map<String, Any?>? = null,
    ): Any? {
        val url = "${getBaseUrl()}$endpoint"
        val reqBody = (body?.toJsonObject()?.toString() ?: "").toRequestBody(jsonMediaType)
        return sendWithRetry(endpoint) {
            Request.Builder().url(url).put(reqBody).apply { buildHeaders(this) }.build()
        }
    }

    open suspend fun patch(
        endpoint: String,
        body: Map<String, Any?>? = null,
    ): Any? {
        val url = "${getBaseUrl()}$endpoint"
        val reqBody = (body?.toJsonObject()?.toString() ?: "").toRequestBody(jsonMediaType)
        return sendWithRetry(endpoint) {
            Request.Builder().url(url).patch(reqBody).apply { buildHeaders(this) }.build()
        }
    }

    open suspend fun delete(endpoint: String): Any? {
        val url = "${getBaseUrl()}$endpoint"
        return sendWithRetry(endpoint) {
            Request.Builder().url(url).delete().apply { buildHeaders(this) }.build()
        }
    }

    companion object {
        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
