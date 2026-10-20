package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.ai.client.OllamaApiClient
import com.nexora.finance.data.export.CsvExporter
import com.nexora.finance.data.export.JsonBackupManager
import com.nexora.finance.data.local.entity.AppSettingsEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isNotificationDetectionEnabled: Boolean = true,
    val isCloudConfigured: Boolean = false,
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val isLoggedIn: Boolean = false,
    val userEmail: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val isAutoSyncEnabled: Boolean = true,
    val autoSyncIntervalMinutes: Long = 60L,
    // AI Assistant Settings
    val ollamaBaseUrl: String = "http://10.0.2.2:11434",
    val ollamaModelName: String = "qwen2.5:7b",
    val assistantName: String = "Nexi",
    val assistantIdleTimeoutSeconds: Int = 180,
    val assistantAutoUnloadEnabled: Boolean = true,
    val ollamaConnectionStatus: String? = null,
    val availableOllamaModels: List<String> = emptyList(),
    val isTestingOllama: Boolean = false,
    val isUnloadingModel: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val authService = app.authService
    private val syncEngine = app.syncEngine
    private val appSettingsDao = app.database.appSettingsDao()
    private val csvExporter = CsvExporter(app.database)
    private val jsonBackupManager = JsonBackupManager(app.database)
    private val ollamaClient = OllamaApiClient()

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            authService.initialize()
            val isDetectionOn = appSettingsDao.getSetting("notification_detection_enabled") ?: "true"
            val lastSync = appSettingsDao.getSetting("last_synced_at")?.toLongOrNull() ?: 0L
            val isAutoSyncOn = appSettingsDao.getSetting("auto_sync_enabled")?.toBooleanStrictOrNull() ?: true
            val syncInterval = appSettingsDao.getSetting("auto_sync_interval_minutes")?.toLongOrNull() ?: 60L
            val currentUrl = authService.getSupabaseUrl().let { if (it.contains("placeholder")) "" else it }
            val currentKey = authService.getAnonKey().let { if (it.contains("placeholder")) "" else it }

            // AI settings
            val ollamaUrl = appSettingsDao.getSetting("ollama_base_url") ?: "http://10.0.2.2:11434"
            val ollamaModel = appSettingsDao.getSetting("ollama_model_name") ?: "qwen2.5:7b"
            val asstName = appSettingsDao.getSetting("assistant_name") ?: "Nexi"
            val idleTimeout = appSettingsDao.getSetting("assistant_idle_timeout_seconds")?.toIntOrNull() ?: 180
            val autoUnload = appSettingsDao.getSetting("assistant_auto_unload_enabled")?.toBooleanStrictOrNull() ?: true

            _uiState.value = SettingsUiState(
                isNotificationDetectionEnabled = isDetectionOn == "true",
                isCloudConfigured = authService.isConfigured(),
                supabaseUrl = currentUrl,
                supabaseAnonKey = currentKey,
                isLoggedIn = authService.isLoggedIn(),
                userEmail = authService.getUserEmail(),
                lastSyncedAt = lastSync,
                isAutoSyncEnabled = isAutoSyncOn,
                autoSyncIntervalMinutes = syncInterval,
                ollamaBaseUrl = ollamaUrl,
                ollamaModelName = ollamaModel,
                assistantName = asstName,
                assistantIdleTimeoutSeconds = idleTimeout,
                assistantAutoUnloadEnabled = autoUnload
            )
        }
    }

    fun saveAiConfig(
        baseUrl: String,
        modelName: String,
        assistantName: String,
        idleTimeoutSeconds: Int,
        autoUnload: Boolean
    ) {
        viewModelScope.launch {
            appSettingsDao.setSetting(AppSettingsEntity("ollama_base_url", baseUrl.trim()))
            appSettingsDao.setSetting(AppSettingsEntity("ollama_model_name", modelName.trim()))
            appSettingsDao.setSetting(AppSettingsEntity("assistant_name", assistantName.trim()))
            appSettingsDao.setSetting(AppSettingsEntity("assistant_idle_timeout_seconds", idleTimeoutSeconds.toString()))
            appSettingsDao.setSetting(AppSettingsEntity("assistant_auto_unload_enabled", autoUnload.toString()))

            _uiState.value = _uiState.value.copy(
                ollamaBaseUrl = baseUrl.trim(),
                ollamaModelName = modelName.trim(),
                assistantName = assistantName.trim(),
                assistantIdleTimeoutSeconds = idleTimeoutSeconds,
                assistantAutoUnloadEnabled = autoUnload,
                statusMessage = "AI Assistant settings saved!"
            )
        }
    }

    fun testOllamaConnection(baseUrl: String = _uiState.value.ollamaBaseUrl) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTestingOllama = true, ollamaConnectionStatus = null)
            val healthResult = ollamaClient.checkHealth(baseUrl)
            if (healthResult.isSuccess) {
                val modelsResult = ollamaClient.getAvailableModels(baseUrl)
                val models = modelsResult.getOrDefault(emptyList())
                val status = if (models.isNotEmpty()) {
                    "Connected successfully! Found ${models.size} model(s): ${models.joinToString(", ")}"
                } else {
                    "Connected to Ollama! (No models found; run 'ollama pull qwen2.5:7b')"
                }
                _uiState.value = _uiState.value.copy(
                    isTestingOllama = false,
                    ollamaConnectionStatus = status,
                    availableOllamaModels = models,
                    statusMessage = "Ollama connection verified!"
                )
            } else {
                val err = healthResult.exceptionOrNull()?.message ?: "Connection failed"
                _uiState.value = _uiState.value.copy(
                    isTestingOllama = false,
                    ollamaConnectionStatus = "Connection error: $err",
                    errorMessage = "Cannot reach Ollama at $baseUrl. Check host address and verify Ollama is running."
                )
            }
        }
    }

    fun manualUnloadModel() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUnloadingModel = true)
            val result = ollamaClient.unloadModel(_uiState.value.ollamaBaseUrl, _uiState.value.ollamaModelName)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    isUnloadingModel = false,
                    statusMessage = "Model '${_uiState.value.ollamaModelName}' successfully unloaded. GPU VRAM released!"
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isUnloadingModel = false,
                    errorMessage = "Failed to unload model: ${result.exceptionOrNull()?.message}"
                )
            }
        }
    }

    fun saveCloudConfig(url: String, key: String) {
        viewModelScope.launch {
            authService.saveCloudConfig(url, key)
            val configured = authService.isConfigured()
            _uiState.value = _uiState.value.copy(
                supabaseUrl = url,
                supabaseAnonKey = key,
                isCloudConfigured = configured,
                statusMessage = if (configured) "Supabase credentials saved successfully!" else "Configuration updated.",
                errorMessage = null
            )
        }
    }

    fun toggleNotificationDetection(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsDao.setSetting(
                AppSettingsEntity("notification_detection_enabled", enabled.toString())
            )
            _uiState.value = _uiState.value.copy(isNotificationDetectionEnabled = enabled)
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsDao.setSetting(AppSettingsEntity("auto_sync_enabled", enabled.toString()))
            _uiState.value = _uiState.value.copy(isAutoSyncEnabled = enabled)
            app.schedulePeriodicSync(_uiState.value.autoSyncIntervalMinutes, enabled)
        }
    }

    fun setAutoSyncInterval(minutes: Long) {
        viewModelScope.launch {
            val safeMinutes = minutes.coerceAtLeast(15L)
            appSettingsDao.setSetting(AppSettingsEntity("auto_sync_interval_minutes", safeMinutes.toString()))
            _uiState.value = _uiState.value.copy(autoSyncIntervalMinutes = safeMinutes)
            app.schedulePeriodicSync(safeMinutes, _uiState.value.isAutoSyncEnabled)
        }
    }

    fun signIn(email: String, pass: String) {
        viewModelScope.launch {
            val result = authService.signIn(email, pass)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = true,
                    userEmail = result.getOrNull()?.email,
                    statusMessage = "Signed in successfully!",
                    errorMessage = null
                )
                triggerSync()
            } else {
                _uiState.value = _uiState.value.copy(
                    errorMessage = result.exceptionOrNull()?.message ?: "Sign in failed"
                )
            }
        }
    }

    fun signUp(email: String, pass: String) {
        viewModelScope.launch {
            val result = authService.signUp(email, pass)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = true,
                    userEmail = result.getOrNull()?.email,
                    statusMessage = "Account created and signed in successfully!",
                    errorMessage = null
                )
                triggerSync()
            } else {
                val rawMsg = result.exceptionOrNull()?.message ?: "Sign up failed"
                if (rawMsg.startsWith("CONFIRMATION_REQUIRED:")) {
                    val cleanMsg = rawMsg.removePrefix("CONFIRMATION_REQUIRED:")
                    _uiState.value = _uiState.value.copy(
                        statusMessage = cleanMsg,
                        errorMessage = null
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = rawMsg
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authService.signOut()
            _uiState.value = _uiState.value.copy(
                isLoggedIn = false,
                userEmail = null,
                statusMessage = "Signed out"
            )
        }
    }

    fun triggerSync() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            val result = syncEngine.synchronize()
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                lastSyncedAt = System.currentTimeMillis(),
                statusMessage = if (result.isSuccess) "Sync completed successfully!" else "Sync failed: ${result.exceptionOrNull()?.message}"
            )
        }
    }

    fun exportTransactionsCsv(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val csv = csvExporter.exportTransactionsToCsv()
            onResult(csv)
        }
    }

    fun exportDatabaseJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val json = jsonBackupManager.createBackupJson()
            onResult(json)
        }
    }

    fun restoreDatabaseJson(json: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = jsonBackupManager.restoreBackupJson(json)
            if (result.isSuccess) {
                onResult(true, "Successfully restored ${result.getOrNull()} transactions")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "Restore failed")
            }
        }
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
    }
}
