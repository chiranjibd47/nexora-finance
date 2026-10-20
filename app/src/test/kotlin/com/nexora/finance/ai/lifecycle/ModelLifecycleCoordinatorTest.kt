package com.nexora.finance.ai.lifecycle

import com.nexora.finance.ai.client.OllamaApiClient
import com.nexora.finance.ai.model.OllamaChatRequest
import com.nexora.finance.ai.model.OllamaChatResponse
import com.nexora.finance.ai.model.OllamaRunningModelItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ModelLifecycleCoordinatorTest {

    private lateinit var mockApiClient: FakeOllamaApiClient
    private lateinit var coordinator: ModelLifecycleCoordinator
    private val testScope = TestScope()

    class FakeOllamaApiClient : OllamaApiClient() {
        var isHealthy = true
        var runningModels = mutableListOf<OllamaRunningModelItem>()
        var unloadCount = 0

        override suspend fun checkHealth(baseUrl: String): Result<Boolean> {
            return if (isHealthy) Result.success(true) else Result.failure(Exception("Offline"))
        }

        override suspend fun getRunningModels(baseUrl: String): Result<List<OllamaRunningModelItem>> {
            return Result.success(runningModels)
        }

        override suspend fun unloadModel(baseUrl: String, modelName: String): Result<Boolean> {
            unloadCount++
            runningModels.removeAll { it.name.startsWith(modelName) }
            return Result.success(true)
        }

        override suspend fun chat(baseUrl: String, request: OllamaChatRequest): Result<OllamaChatResponse> {
            runningModels.add(OllamaRunningModelItem(name = request.model, sizeVram = 4000000000L))
            return Result.success(OllamaChatResponse(model = request.model, done = true))
        }
    }

    @Before
    fun setup() {
        mockApiClient = FakeOllamaApiClient()
        coordinator = ModelLifecycleCoordinator(
            apiClient = mockApiClient,
            scope = testScope
        )
        coordinator.updateConfig(
            baseUrl = "http://10.0.2.2:11434",
            modelName = "qwen2.5:7b",
            timeoutSeconds = 5, // 5 seconds for fast test
            autoUnload = true
        )
    }

    @Test
    fun testHealthCheck_WhenHostOffline_SetsDisconnected() = testScope.runTest {
        mockApiClient.isHealthy = false
        coordinator.checkHealthAndResidency()

        val state = coordinator.uiState.value
        assertEquals(ModelLifecycleState.DISCONNECTED, state.lifecycleState)
        assertEquals(AssistantMascotState.DISCONNECTED, state.mascotState)
    }

    @Test
    fun testHealthCheck_WhenHostOnline_ModelNotLoaded() = testScope.runTest {
        mockApiClient.isHealthy = true
        coordinator.checkHealthAndResidency()

        val state = coordinator.uiState.value
        assertEquals(ModelLifecycleState.AVAILABLE, state.lifecycleState)
        assertFalse(state.isModelLoadedInVram)
    }

    @Test
    fun testInteractionFlow_AndIdleTimeoutUnload() = testScope.runTest {
        mockApiClient.isHealthy = true
        coordinator.checkHealthAndResidency()

        // 1. Interaction starts
        coordinator.onInteractionStart()
        assertEquals(ModelLifecycleState.WAKING, coordinator.uiState.value.lifecycleState)
        assertEquals(AssistantMascotState.THINKING, coordinator.uiState.value.mascotState)

        // 2. Response streaming
        coordinator.onResponseStreaming()
        assertEquals(AssistantMascotState.SPEAKING, coordinator.uiState.value.mascotState)

        // 3. Interaction finishes successfully -> Starts 5s idle countdown
        coordinator.onInteractionEnd(isSuccess = true)
        assertEquals(ModelLifecycleState.AVAILABLE, coordinator.uiState.value.lifecycleState)
        assertEquals(AssistantMascotState.IDLE, coordinator.uiState.value.mascotState)
        assertTrue(coordinator.uiState.value.isModelLoadedInVram)
        assertEquals(0, mockApiClient.unloadCount)

        // Advance 3 seconds (less than 5s timeout)
        testScope.advanceTimeBy(3000L)
        assertEquals(0, mockApiClient.unloadCount)
        assertEquals(ModelLifecycleState.AVAILABLE, coordinator.uiState.value.lifecycleState)

        // Advance past 5s timeout -> triggers unload to free RTX 3050 VRAM
        testScope.advanceTimeBy(3000L)
        assertEquals(1, mockApiClient.unloadCount)
        assertEquals(ModelLifecycleState.SLEEPING, coordinator.uiState.value.lifecycleState)
        assertFalse(coordinator.uiState.value.isModelLoadedInVram)
    }

    @Test
    fun testNewInteraction_ResetsIdleTimer_PreventsUnload() = testScope.runTest {
        mockApiClient.isHealthy = true
        coordinator.onInteractionEnd(isSuccess = true)

        // Advance 3 seconds
        testScope.advanceTimeBy(3000L)
        assertEquals(0, mockApiClient.unloadCount)

        // New interaction arrives before 5s timeout!
        coordinator.onInteractionStart()
        assertEquals(ModelLifecycleState.PROCESSING, coordinator.uiState.value.lifecycleState)

        // Advance 4 more seconds (total 7s elapsed from original end)
        testScope.advanceTimeBy(4000L)
        // Must NOT have unloaded because a request was active!
        assertEquals(0, mockApiClient.unloadCount)
    }

    @Test
    fun testManualUnloadNow() = testScope.runTest {
        mockApiClient.isHealthy = true
        coordinator.onInteractionEnd(isSuccess = true)

        val result = coordinator.unloadNow()
        assertTrue(result.isSuccess)
        assertEquals(1, mockApiClient.unloadCount)
        assertEquals(ModelLifecycleState.SLEEPING, coordinator.uiState.value.lifecycleState)
    }
}

