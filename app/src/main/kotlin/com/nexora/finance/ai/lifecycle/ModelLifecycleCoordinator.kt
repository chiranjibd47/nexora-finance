package com.nexora.finance.ai.lifecycle

import com.nexora.finance.ai.client.OllamaApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AssistantMascotState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    HAPPY,
    CONCERNED,
    DISCONNECTED
}

enum class ModelLifecycleState {
    DISCONNECTED, // Host unreachable
    AVAILABLE,    // Host reachable, model ready (not necessarily in VRAM)
    SLEEPING,     // Model unloaded to save GPU VRAM
    WAKING,       // Loading model into GPU memory
    PROCESSING,   // Inference in progress
    ERROR         // Error occurred
}

data class AssistantLifecycleUiState(
    val lifecycleState: ModelLifecycleState = ModelLifecycleState.DISCONNECTED,
    val mascotState: AssistantMascotState = AssistantMascotState.IDLE,
    val statusMessage: String = "Connecting to Ollama...",
    val isModelLoadedInVram: Boolean = false,
    val vramUsageMb: Long? = null,
    val idleRemainingSeconds: Int? = null,
    val isAutoUnloadEnabled: Boolean = true,
    val configuredTimeoutSeconds: Int = 180
)

class ModelLifecycleCoordinator(
    private val apiClient: OllamaApiClient,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val mutex = Mutex()
    private var idleJob: Job? = null
    private var isCurrentlyProcessing = false

    private val _uiState = MutableStateFlow(AssistantLifecycleUiState())
    val uiState: StateFlow<AssistantLifecycleUiState> = _uiState.asStateFlow()

    private var currentBaseUrl: String = "http://10.0.2.2:11434"
    private var currentModelName: String = "qwen2.5:7b"
    private var idleTimeoutSeconds: Int = 180
    private var autoUnloadEnabled: Boolean = true

    fun updateConfig(
        baseUrl: String,
        modelName: String,
        timeoutSeconds: Int = 180,
        autoUnload: Boolean = true
    ) {
        currentBaseUrl = baseUrl
        currentModelName = modelName
        idleTimeoutSeconds = timeoutSeconds
        autoUnloadEnabled = autoUnload
        _uiState.value = _uiState.value.copy(
            configuredTimeoutSeconds = timeoutSeconds,
            isAutoUnloadEnabled = autoUnload
        )
    }

    /**
     * Checks host availability and model VRAM residency without triggering a model load.
     */
    suspend fun checkHealthAndResidency() {
        val healthResult = apiClient.checkHealth(currentBaseUrl)
        if (healthResult.isFailure) {
            mutex.withLock {
                _uiState.value = _uiState.value.copy(
                    lifecycleState = ModelLifecycleState.DISCONNECTED,
                    mascotState = AssistantMascotState.DISCONNECTED,
                    statusMessage = "Ollama offline or unreachable",
                    isModelLoadedInVram = false
                )
            }
            return
        }

        // Check if model is resident in VRAM
        val runningResult = apiClient.getRunningModels(currentBaseUrl)
        val runningModels = runningResult.getOrDefault(emptyList())
        val matchedModel = runningModels.find { it.name.startsWith(currentModelName) || currentModelName.startsWith(it.name) }
        val isLoaded = matchedModel != null
        val vramMb = matchedModel?.sizeVram?.let { it / (1024 * 1024) }

        mutex.withLock {
            val nextState = when {
                isCurrentlyProcessing -> ModelLifecycleState.PROCESSING
                isLoaded -> ModelLifecycleState.AVAILABLE
                _uiState.value.lifecycleState == ModelLifecycleState.SLEEPING -> ModelLifecycleState.SLEEPING
                else -> ModelLifecycleState.AVAILABLE
            }

            val nextMascot = when {
                isCurrentlyProcessing -> AssistantMascotState.THINKING
                !isLoaded && nextState == ModelLifecycleState.SLEEPING -> AssistantMascotState.IDLE
                else -> AssistantMascotState.IDLE
            }

            _uiState.value = _uiState.value.copy(
                lifecycleState = nextState,
                mascotState = nextMascot,
                statusMessage = if (isLoaded) "Model active in VRAM (${vramMb ?: 0} MB)" else "Model sleeping (0 MB VRAM)",
                isModelLoadedInVram = isLoaded,
                vramUsageMb = vramMb
            )
        }
    }

    /**
     * Called immediately when a user message starts processing.
     * Cancels any pending idle unload timer and marks state as active.
     */
    suspend fun onInteractionStart() {
        mutex.withLock {
            idleJob?.cancel()
            idleJob = null
            isCurrentlyProcessing = true

            val isPreviouslySleeping = _uiState.value.lifecycleState == ModelLifecycleState.SLEEPING ||
                    !_uiState.value.isModelLoadedInVram

            _uiState.value = _uiState.value.copy(
                lifecycleState = if (isPreviouslySleeping) ModelLifecycleState.WAKING else ModelLifecycleState.PROCESSING,
                mascotState = AssistantMascotState.THINKING,
                statusMessage = if (isPreviouslySleeping) "Waking model on laptop..." else "Analyzing your finances...",
                idleRemainingSeconds = null
            )
        }
    }

    /**
     * Called when assistant begins presenting / speaking the response.
     */
    fun onResponseStreaming() {
        _uiState.value = _uiState.value.copy(
            lifecycleState = ModelLifecycleState.PROCESSING,
            mascotState = AssistantMascotState.SPEAKING,
            statusMessage = "Replying..."
        )
    }

    /**
     * Called when a response has completed.
     * Starts the idle countdown timer to release GPU VRAM if auto-unload is enabled.
     */
    suspend fun onInteractionEnd(isSuccess: Boolean, errorMessage: String? = null) {
        mutex.withLock {
            isCurrentlyProcessing = false
            idleJob?.cancel()

            if (!isSuccess) {
                _uiState.value = _uiState.value.copy(
                    lifecycleState = ModelLifecycleState.ERROR,
                    mascotState = AssistantMascotState.CONCERNED,
                    statusMessage = errorMessage ?: "Request failed"
                )
                return
            }

            _uiState.value = _uiState.value.copy(
                lifecycleState = ModelLifecycleState.AVAILABLE,
                mascotState = AssistantMascotState.IDLE,
                statusMessage = "Ready (${idleTimeoutSeconds}s idle timer active)",
                isModelLoadedInVram = true
            )

            if (autoUnloadEnabled && idleTimeoutSeconds > 0) {
                startIdleTimer(idleTimeoutSeconds)
            }
        }
    }

    /**
     * Explicit manual unload request (e.g. from Settings or Assistant screen).
     */
    suspend fun unloadNow(): Result<Boolean> {
        mutex.withLock {
            if (isCurrentlyProcessing) {
                return Result.failure(IllegalStateException("Cannot unload model while inference is in progress"))
            }
            idleJob?.cancel()
            idleJob = null
        }

        val result = apiClient.unloadModel(currentBaseUrl, currentModelName)
        mutex.withLock {
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    lifecycleState = ModelLifecycleState.SLEEPING,
                    mascotState = AssistantMascotState.IDLE,
                    statusMessage = "Model sleeping — VRAM released",
                    isModelLoadedInVram = false,
                    vramUsageMb = 0,
                    idleRemainingSeconds = null
                )
            }
        }
        return result
    }

    fun setMascotState(state: AssistantMascotState) {
        _uiState.value = _uiState.value.copy(mascotState = state)
    }

    private fun startIdleTimer(seconds: Int) {
        idleJob?.cancel()
        idleJob = scope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _uiState.value = _uiState.value.copy(idleRemainingSeconds = remaining)
                delay(1000L)
                remaining--
            }

            // Timeout expired — attempt unload
            mutex.withLock {
                if (isCurrentlyProcessing) {
                    // Do not unload if a new request started in the interim!
                    return@launch
                }
            }

            _uiState.value = _uiState.value.copy(
                statusMessage = "Idle timeout reached. Unloading model...",
                idleRemainingSeconds = 0
            )

            val unloadResult = apiClient.unloadModel(currentBaseUrl, currentModelName)
            mutex.withLock {
                if (unloadResult.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        lifecycleState = ModelLifecycleState.SLEEPING,
                        mascotState = AssistantMascotState.IDLE,
                        statusMessage = "Model sleeping — GPU VRAM freed (0 MB)",
                        isModelLoadedInVram = false,
                        vramUsageMb = 0,
                        idleRemainingSeconds = null
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        statusMessage = "Failed to unload model automatically",
                        idleRemainingSeconds = null
                    )
                }
            }
        }
    }
}

