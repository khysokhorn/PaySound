package com.example.paysound.service

import android.util.Log
import com.example.paysound.model.VoiceLanguage
import com.example.paysound.model.VoiceType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CloudTTSService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun synthesize(
        amount: Double,
        currency: String,
        language: VoiceLanguage,
        voiceType: VoiceType,
        correlationId: String
    ): ByteArray? {
        val json = JSONObject().apply {
            put("amount", amount)
            put("ccy", currency.lowercase())
            put("lang", language.key)
            put("voice_type", voiceType.key)
            put("audio_format", "wav")
            put("sign", "")
        }

        Log.d(TAG, "Request: $json")

        val body = json.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(baseUrl)
            .header("Content-Type", "application/json")
            .post(body)
            .build()

        return try {
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val bytes = response.body?.bytes()
                Log.d(TAG, "Got ${bytes?.size ?: 0} bytes from $baseUrl")
                bytes
            } else {
                Log.w(TAG, "HTTP ${response.code}: ${response.body?.string()}")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reach $baseUrl: ${e.message}")
            null
        }
    }

    companion object {
        private const val TAG = "CloudTTS"
        private const val DEFAULT_URL = "http://10.199.149.202:8090/api/v1/playsound"

        var baseUrl: String = DEFAULT_URL

        private var configured = true

        fun setConfigured(enabled: Boolean) {
            configured = enabled
        }

        fun isConfigured(): Boolean = configured
    }
}
