package com.voiceflow.ai.ai

import com.voiceflow.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AiCleanupClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun cleanup(text: String): String = withContext(Dispatchers.IO) {
        val base = BuildConfig.AI_BACKEND_URL.trimEnd('/')
        require(!base.contains("YOUR_BACKEND_HOST")) { "Set AI_BACKEND_URL to your deployed HTTPS backend URL and rebuild." }
        val body = JSONObject().put("text", text).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(base + "/v1/cleanup").post(body).build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(JSONObject(payload).optString("error", "Backend returned HTTP " + response.code))
            JSONObject(payload).optString("text").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("AI backend returned an empty response")
        }
    }
}