package com.ambra.orb.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ChatTurn(val fromUser: Boolean, val text: String)

/** An error whose message is safe and useful to show to the user. */
class AiException(message: String) : Exception(message)

@Singleton
class AiClient @Inject constructor(private val settings: BackendSettings) {
    private val api: BackendApi = Retrofit.Builder()
        .baseUrl("https://localhost/") // Every call passes a full @Url.
        .client(
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(false)
                .build()
        )
        .build()
        .create(BackendApi::class.java)

    fun stream(turns: List<ChatTurn>): Flow<String> = callbackFlow {
        val config = settings.load()
            ?: throw AiException("AI isn't set up yet. Open the Ambra Orb app and tap AI connection.")
        val messages = JSONArray()
        turns.forEach {
            messages.put(
                JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)
            )
        }
        val body = JSONObject().put("messages", messages).toString()
            .toRequestBody("application/json".toMediaType())
        val call = api.chat("${config.url}/v1/chat", "Bearer ${config.token}", body)

        launch(Dispatchers.IO) {
            try {
                val response = call.execute()
                if (!response.isSuccessful) throw AiException(describe(response.code()))
                val source = response.body()?.source() ?: throw AiException("The server sent no reply.")
                var finished = false
                source.use {
                    while (!finished) {
                        val line = it.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") finished = true
                        else trySend(JSONObject(data).getString("t"))
                    }
                }
                if (!finished) throw AiException("The reply was cut off.")
                close()
            } catch (e: AiException) {
                close(e)
            } catch (e: IOException) {
                close(AiException("Can't reach the server. Check your internet and the address."))
            } catch (e: Exception) {
                close(AiException("The server sent a reply I couldn't read."))
            }
        }
        awaitClose { call.cancel() }
    }.buffer(Channel.UNLIMITED)

    /** Returns null when the backend is reachable and accepts the token. */
    suspend fun testConnection(): String? = withContext(Dispatchers.IO) {
        val config = settings.load() ?: return@withContext "Save the address and token first."
        try {
            val response = api.health("${config.url}/v1/health", "Bearer ${config.token}").execute()
            val text = response.body()?.string()
            response.errorBody()?.close()
            when {
                !response.isSuccessful -> describe(response.code())
                text == null || !JSONObject(text).optBoolean("ok") -> "Add the Workers AI binding named AI."
                else -> null
            }
        } catch (e: IOException) {
            "Can't reach the server. Check your internet and the address."
        } catch (e: Exception) {
            "That address isn't an Ambra Orb backend."
        }
    }

    private fun describe(code: Int): String = when (code) {
        401 -> "The token doesn't match the one on the server."
        404 -> "Server not found. Check the address."
        429 -> "Today's free AI limit is used up. Try again tomorrow."
        400 -> "That message was too long. Tap New and try a shorter one."
        else -> "The AI is unavailable right now (error $code)."
    }
}
