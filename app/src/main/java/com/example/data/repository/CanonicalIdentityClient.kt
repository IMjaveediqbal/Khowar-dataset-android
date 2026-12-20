package com.example.data.repository

import com.example.BuildConfig
import com.example.security.CanonicalSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

data class CanonicalAccountSnapshot(
    val id: String,
    val role: String,
    val contributorLevel: Int
)

class CanonicalApiException(
    val statusCode: Int,
    val errorCode: String
) : IOException("Canonical identity request failed: $errorCode ($statusCode)")

class CanonicalIdentityClient(
    private val baseUrl: String = BuildConfig.KDA_CANONICAL_API_BASE_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") ||
            (BuildConfig.DEBUG && baseUrl.startsWith("http://10.0.2.2"))

    suspend fun exchangeFirebaseToken(
        idToken: String,
        firebaseUid: String
    ): CanonicalSession = withContext(Dispatchers.IO) {
        require(isConfigured) { "Canonical API URL is not configured for this build." }
        require(idToken.isNotBlank() && firebaseUid.isNotBlank())
        val body = JSONObject().put("id_token", idToken).toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(endpoint("auth/firebase/exchange"))
            .header("Accept", "application/json")
            .post(body)
            .build()
        val json = execute(request)
        val account = json.getJSONObject("account")
        CanonicalSession(
            firebaseUid = firebaseUid,
            accessToken = json.getString("access_token"),
            accountId = account.getString("id"),
            role = account.getString("role"),
            expiresAt = Instant.parse(json.getString("expires_at"))
        )
    }

    suspend fun getCurrentAccount(accessToken: String): CanonicalAccountSnapshot =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(endpoint("auth/me"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val account = execute(request).getJSONObject("account")
            CanonicalAccountSnapshot(
                id = account.getString("id"),
                role = account.getString("role"),
                contributorLevel = account.optInt("contributor_level", 0)
            )
        }

    suspend fun logout(accessToken: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpoint("auth/logout"))
            .header("Authorization", "Bearer $accessToken")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        execute(request, allowNoContent = true)
        Unit
    }

    private fun endpoint(path: String): String =
        "${baseUrl.trimEnd('/')}/api/v1/${path.trimStart('/')}"

    private fun execute(
        request: Request,
        allowNoContent: Boolean = false
    ): JSONObject {
        httpClient.newCall(request).execute().use { response ->
            if (allowNoContent && response.code == 204) return JSONObject()
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errorCode = runCatching {
                    JSONObject(responseText).getJSONObject("detail").optString("code")
                }.getOrDefault("request_rejected")
                throw CanonicalApiException(response.code, errorCode)
            }
            return JSONObject(responseText)
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
