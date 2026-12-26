package com.devsocio.devsocio.data

import com.devsocio.devsocio.core.ApiException
import com.devsocio.devsocio.core.apiExceptionFrom
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Shared HTTP plumbing for the Vercel API proxies. Every request carries the
 * signed-in user's Firebase ID token; the server verifies it, rate-limits, and
 * returns a `{ok:true,...}` or `{ok:false,error:{code,message}}` envelope.
 */
class HttpApi(val client: OkHttpClient, private val auth: FirebaseAuth) {

    suspend fun idToken(forceRefresh: Boolean = false): String {
        val user = auth.currentUser
            ?: throw ApiException(401, "unauthenticated", "Please sign in to continue.")
        val token = try {
            user.getIdToken(forceRefresh).await().token
        } catch (_: Exception) {
            throw ApiException(401, "unauthenticated", "Your session expired. Please sign in again.")
        }
        if (token.isNullOrEmpty()) {
            throw ApiException(401, "unauthenticated", "Your session expired. Please sign in again.")
        }
        return token
    }

    suspend fun postJson(
        url: String,
        body: JSONObject,
        timeoutSeconds: Long = 25,
        fallback: String = "Request failed. Please try again.",
        requireOkEnvelope: Boolean = true,
    ): JSONObject = withContext(Dispatchers.IO) {
        val token = idToken()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()
        val res = try {
            client.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build().newCall(request).execute()
        } catch (_: IOException) {
            throw ApiException(0, "network_error", "Network error - check your connection and try again.")
        } catch (_: Exception) {
            throw ApiException(0, "network_error", "Network error - check your connection and try again.")
        }
        res.use { response ->
            val raw = try {
                response.body?.string() ?: ""
            } catch (_: Exception) {
                ""
            }
            val json = try {
                JSONObject(raw)
            } catch (_: Exception) {
                null
            }
            val status = response.code
            if (status != 200 || json == null || (requireOkEnvelope && json.optBoolean("ok", true).not())) {
                throw apiExceptionFrom(if (status == 200) 500 else status, raw, fallback)
            }
            json
        }
    }

    companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
