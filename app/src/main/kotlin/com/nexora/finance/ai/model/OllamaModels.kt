package com.nexora.finance.ai.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class OllamaChatMessage(
    val role: String,
    val content: String
)

@Serializable
data class OllamaChatRequest(
    val model: String,
    val messages: List<OllamaChatMessage>,
    val stream: Boolean = false,
    @SerialName("keep_alive")
    val keepAlive: String? = null,
    val options: Map<String, JsonElement>? = null
)

@Serializable
data class OllamaChatResponse(
    val model: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val message: OllamaChatMessage? = null,
    val done: Boolean = false,
    @SerialName("total_duration")
    val totalDuration: Long? = null,
    @SerialName("load_duration")
    val loadDuration: Long? = null,
    @SerialName("eval_count")
    val evalCount: Int? = null
)

@Serializable
data class OllamaTagsResponse(
    val models: List<OllamaModelItem> = emptyList()
)

@Serializable
data class OllamaModelItem(
    val name: String,
    val model: String? = null,
    val size: Long? = null,
    val details: OllamaModelDetails? = null
)

@Serializable
data class OllamaModelDetails(
    @SerialName("parameter_size")
    val parameterSize: String? = null,
    @SerialName("quantization_level")
    val quantizationLevel: String? = null,
    val family: String? = null
)

@Serializable
data class OllamaGenerateRequest(
    val model: String,
    val prompt: String = "",
    @SerialName("keep_alive")
    val keepAlive: String = "0"
)

@Serializable
data class OllamaRunningModelsResponse(
    val models: List<OllamaRunningModelItem> = emptyList()
)

@Serializable
data class OllamaRunningModelItem(
    val name: String,
    val model: String? = null,
    val size: Long? = null,
    @SerialName("size_vram")
    val sizeVram: Long? = null,
    @SerialName("expires_at")
    val expiresAt: String? = null
)

