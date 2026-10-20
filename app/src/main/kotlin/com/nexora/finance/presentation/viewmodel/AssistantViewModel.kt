package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.ai.client.OllamaApiClient
import com.nexora.finance.ai.domain.FinancialDataRetriever
import com.nexora.finance.ai.domain.FinancialInsightCard
import com.nexora.finance.ai.domain.FinancialIntent
import com.nexora.finance.ai.lifecycle.AssistantLifecycleUiState
import com.nexora.finance.ai.lifecycle.AssistantMascotState
import com.nexora.finance.ai.lifecycle.ModelLifecycleCoordinator
import com.nexora.finance.ai.model.OllamaChatMessage
import com.nexora.finance.ai.model.OllamaChatRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val financialCard: FinancialInsightCard? = null,
    val isError: Boolean = false
)

data class AssistantScreenUiState(
    val assistantName: String = "Nexi",
    val messages: List<ChatMessageItem> = emptyList(),
    val inputText: String = "",
    val isGenerating: Boolean = false,
    val availableModels: List<String> = emptyList(),
    val suggestedPrompts: List<String> = listOf(
        "How much did I spend this month?",
        "Can I afford to buy a ₹15,000 item?",
        "Am I within my budgets?",
        "Where does most of my money go?",
        "How are my savings goals progressing?",
        "Show my recent transactions"
    ),
    val lastError: String? = null
)

class AssistantViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val database = app.database
    private val appSettingsDao = database.appSettingsDao()

    val apiClient = OllamaApiClient()
    val coordinator = ModelLifecycleCoordinator(apiClient)
    val financialRetriever = FinancialDataRetriever(database)

    private val _screenState = MutableStateFlow(AssistantScreenUiState())
    val screenState: StateFlow<AssistantScreenUiState> = _screenState.asStateFlow()

    val lifecycleState: StateFlow<AssistantLifecycleUiState> = coordinator.uiState

    init {
        loadSettingsAndInitialize()
    }

    fun loadSettingsAndInitialize() {
        viewModelScope.launch {
            val name = appSettingsDao.getSetting("assistant_name") ?: "Nexi"
            val url = appSettingsDao.getSetting("ollama_base_url") ?: "http://10.0.2.2:11434"
            val model = appSettingsDao.getSetting("ollama_model_name") ?: "qwen2.5:7b"
            val timeoutStr = appSettingsDao.getSetting("assistant_idle_timeout_seconds") ?: "180"
            val autoUnload = appSettingsDao.getSetting("assistant_auto_unload_enabled")?.toBooleanStrictOrNull() ?: true

            val timeoutSec = timeoutStr.toIntOrNull() ?: 180

            _screenState.value = _screenState.value.copy(assistantName = name)
            coordinator.updateConfig(
                baseUrl = url,
                modelName = model,
                timeoutSeconds = timeoutSec,
                autoUnload = autoUnload
            )

            // Check connectivity and model VRAM status
            coordinator.checkHealthAndResidency()

            // If chat history is empty, greet the user
            if (_screenState.value.messages.isEmpty()) {
                val greeting = ChatMessageItem(
                    isUser = false,
                    text = "Hi! I'm $name, your personal financial companion. Ask me about your spending, budgets, savings goals, or whether you can afford a new purchase!"
                )
                _screenState.value = _screenState.value.copy(messages = listOf(greeting))
            }
        }
    }

    fun onInputTextChanged(text: String) {
        _screenState.value = _screenState.value.copy(inputText = text)
    }

    fun sendMessage(query: String = _screenState.value.inputText) {
        val trimmed = query.trim()
        if (trimmed.isBlank() || _screenState.value.isGenerating) return

        val userMsg = ChatMessageItem(isUser = true, text = trimmed)
        val currentList = _screenState.value.messages + userMsg

        _screenState.value = _screenState.value.copy(
            messages = currentList,
            inputText = "",
            isGenerating = true,
            lastError = null
        )

        viewModelScope.launch {
            // 1. Notify coordinator that request started (resets idle timers, marks active)
            coordinator.onInteractionStart()

            // 2. Query local database for deterministic financial facts
            val groundedContext = financialRetriever.retrieveContext(trimmed)

            // Set mascot reaction according to intent context
            when (groundedContext.intent) {
                is FinancialIntent.BudgetStatus -> {
                    val card = groundedContext.card as? FinancialInsightCard.BudgetStatusCard
                    val hasOverBudget = card?.items?.any { it.isOverBudget } == true
                    coordinator.setMascotState(if (hasOverBudget) AssistantMascotState.CONCERNED else AssistantMascotState.HAPPY)
                }
                is FinancialIntent.SavingsGoals -> {
                    coordinator.setMascotState(AssistantMascotState.HAPPY)
                }
                is FinancialIntent.AffordabilityCheck -> {
                    val card = groundedContext.card as? FinancialInsightCard.AffordabilityCard
                    val canAfford = card?.isAffordable == true
                    coordinator.setMascotState(if (canAfford) AssistantMascotState.HAPPY else AssistantMascotState.CONCERNED)
                }
                else -> {
                    coordinator.setMascotState(AssistantMascotState.THINKING)
                }
            }

            // 3. Build system prompt and conversation messages
            val name = _screenState.value.assistantName
            val systemPrompt = """
                You are $name, a friendly, intelligent, and supportive personal financial companion in the Nexora Finance app.
                Style Guidelines:
                - Friendly, concise (2-4 sentences max), clear, and encouraging.
                - Never judgmental about spending.
                - When amounts are discussed, always use ₹ (INR) format.
                - DO NOT invent or assume any figures. Base your answer strictly on the factual summary provided below.
                
                ${groundedContext.factualSummary}
            """.trimIndent()

            // Bounded conversation history (last 4 turns)
            val history = _screenState.value.messages.takeLast(4).map {
                OllamaChatMessage(
                    role = if (it.isUser) "user" else "assistant",
                    content = it.text
                )
            }

            val chatRequest = OllamaChatRequest(
                model = appSettingsDao.getSetting("ollama_model_name") ?: "qwen2.5:7b",
                messages = listOf(OllamaChatMessage("system", systemPrompt)) + history + listOf(OllamaChatMessage("user", trimmed)),
                stream = false
            )

            val url = appSettingsDao.getSetting("ollama_base_url") ?: "http://10.0.2.2:11434"

            coordinator.onResponseStreaming()

            val result = apiClient.chat(url, chatRequest)

            if (result.isSuccess) {
                val replyText = result.getOrNull()?.message?.content?.trim()
                    ?: "Here are your financial figures based on your records."

                val assistantMsg = ChatMessageItem(
                    isUser = false,
                    text = replyText,
                    financialCard = groundedContext.card
                )

                _screenState.value = _screenState.value.copy(
                    messages = _screenState.value.messages + assistantMsg,
                    isGenerating = false
                )

                coordinator.onInteractionEnd(isSuccess = true)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Unable to contact Ollama on laptop"
                val installedModels = apiClient.getAvailableModels(url).getOrDefault(emptyList())
                val configuredModel = appSettingsDao.getSetting("ollama_model_name") ?: "qwen2.5:7b"

                val errorText = if (err.contains("not found", ignoreCase = true) || err.contains("404")) {
                    if (installedModels.isNotEmpty()) {
                        "The model '$configuredModel' was not found in your Ollama installation. Found ${installedModels.size} other installed model(s): ${installedModels.joinToString(", ")}. Tap a model below to switch immediately, or run 'ollama pull $configuredModel' in your laptop terminal."
                    } else {
                        "Ollama is connected, but the model '$configuredModel' is not downloaded yet. Please open a terminal on your laptop and run:\n\nollama pull $configuredModel"
                    }
                } else {
                    "I couldn't reach the local Ollama server on your laptop ($err). Please check that Ollama is running and configured correctly in Settings."
                }

                val errorMsg = ChatMessageItem(
                    isUser = false,
                    text = errorText,
                    financialCard = groundedContext.card, // Still present the exact factual card even if LLM failed!
                    isError = true
                )

                _screenState.value = _screenState.value.copy(
                    messages = _screenState.value.messages + errorMsg,
                    availableModels = installedModels,
                    isGenerating = false,
                    lastError = err
                )

                coordinator.onInteractionEnd(isSuccess = false, errorMessage = err)
            }
        }
    }

    fun switchModelAndRetry(newModelName: String) {
        viewModelScope.launch {
            appSettingsDao.setSetting(com.nexora.finance.data.local.entity.AppSettingsEntity("ollama_model_name", newModelName))
            val url = appSettingsDao.getSetting("ollama_base_url") ?: "http://10.0.2.2:11434"
            val timeoutStr = appSettingsDao.getSetting("assistant_idle_timeout_seconds") ?: "180"
            val autoUnload = appSettingsDao.getSetting("assistant_auto_unload_enabled")?.toBooleanStrictOrNull() ?: true
            coordinator.updateConfig(
                baseUrl = url,
                modelName = newModelName,
                timeoutSeconds = timeoutStr.toIntOrNull() ?: 180,
                autoUnload = autoUnload
            )
            retryLastMessage()
        }
    }

    fun unloadModelNow() {
        viewModelScope.launch {
            coordinator.unloadNow()
        }
    }

    fun clearConversation() {
        val name = _screenState.value.assistantName
        val greeting = ChatMessageItem(
            isUser = false,
            text = "Conversation cleared. How can I assist you with your finances today?"
        )
        _screenState.value = _screenState.value.copy(
            messages = listOf(greeting),
            lastError = null
        )
    }

    fun retryLastMessage() {
        val lastUserMessage = _screenState.value.messages.lastOrNull { it.isUser }
        if (lastUserMessage != null) {
            sendMessage(lastUserMessage.text)
        }
    }
}

