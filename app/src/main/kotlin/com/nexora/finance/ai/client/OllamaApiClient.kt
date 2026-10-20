package com.nexora.finance.ai.client

import com.nexora.finance.ai.model.OllamaChatRequest
import com.nexora.finance.ai.model.OllamaChatResponse
import com.nexora.finance.ai.model.OllamaGenerateRequest
import com.nexora.finance.ai.model.OllamaRunningModelItem
import com.nexora.finance.ai.model.OllamaRunningModelsResponse
import com.nexora.finance.ai.model.OllamaTagsResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

open class OllamaApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun normalizeUrl(baseUrl: String): String {
        return baseUrl.trimEnd('/')
    }

    /**
     * Checks whether the Ollama server is reachable and running.
     */
    open suspend fun checkHealth(baseUrl: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val root = normalizeUrl(baseUrl)
        val request = Request.Builder()
            .url("$root/api/tags")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    Result.failure(IOException("Ollama responded with HTTP ${response.code}"))
                }
            }
        } catch (e: ConnectException) {
            Result.failure(IOException("Cannot connect to Ollama at $baseUrl. Ensure Ollama is running and host IP is reachable.", e))
        } catch (e: SocketTimeoutException) {
            Result.failure(IOException("Connection to Ollama timed out.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves the list of available local models installed in Ollama.
     */
    open suspend fun getAvailableModels(baseUrl: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val root = normalizeUrl(baseUrl)
        val request = Request.Builder()
            .url("$root/api/tags")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Failed to list models: HTTP ${response.code}"))
                }
                val body = response.body?.string() ?: ""
                val tagsResponse = json.decodeFromString<OllamaTagsResponse>(body)
                val modelNames = tagsResponse.models.map { it.name }
                Result.success(modelNames)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Checks which models are currently loaded in GPU/system VRAM.
     */
    open suspend fun getRunningModels(baseUrl: String): Result<List<OllamaRunningModelItem>> = withContext(Dispatchers.IO) {
        val root = normalizeUrl(baseUrl)
        val request = Request.Builder()
            .url("$root/api/ps")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Failed to query running models: HTTP ${response.code}"))
                }
                val body = response.body?.string() ?: ""
                val psResponse = json.decodeFromString<OllamaRunningModelsResponse>(body)
                Result.success(psResponse.models)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sends a chat prompt to Ollama.
     */
    open suspend fun chat(baseUrl: String, request: OllamaChatRequest): Result<OllamaChatResponse> = withContext(Dispatchers.IO) {
        val root = normalizeUrl(baseUrl)
        val payload = json.encodeToString(request)
        val httpRequest = Request.Builder()
            .url("$root/api/chat")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string()
                    return@withContext Result.failure(IOException("Ollama error (${response.code}): $errBody"))
                }
                val body = response.body?.string() ?: ""
                val chatResponse = json.decodeFromString<OllamaChatResponse>(body)
                Result.success(chatResponse)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Explicitly unloads the model from GPU/system memory by requesting keep_alive: 0.
     * This immediately frees the VRAM on the laptop's RTX 3050.
     */
    open suspend fun unloadModel(baseUrl: String, modelName: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val root = normalizeUrl(baseUrl)
        // Ollama unloads the model when a request is made with keep_alive: "0" or 0
        val unloadRequest = OllamaGenerateRequest(
            model = modelName,
            prompt = "",
            keepAlive = "0"
        )
        val payload = json.encodeToString(unloadRequest)
        val httpRequest = Request.Builder()
            .url("$root/api/generate")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(httpRequest).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    // Try chat endpoint as fallback for keep_alive: 0
                    val chatPayload = json.encodeToString(
                        OllamaChatRequest(
                            model = modelName,
                            messages = emptyList(),
                            keepAlive = "0"
                        )
                    )
                    val chatRequest = Request.Builder()
                        .url("$root/api/chat")
                        .post(chatPayload.toRequestBody(jsonMediaType))
                        .build()

                    client.newCall(chatRequest).execute().use { chatResp ->
                        if (chatResp.isSuccessful) {
                            Result.success(true)
                        } else {
                            Result.failure(IOException("Failed to unload model: HTTP ${response.code}"))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
