package com.nexora.finance.presentation.screen

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexora.finance.ai.lifecycle.AssistantMascotState
import com.nexora.finance.presentation.components.mascot.NexiMascot
import com.nexora.finance.presentation.theme.FinanceAccent
import com.nexora.finance.presentation.theme.FinanceIncome
import com.nexora.finance.presentation.theme.FinanceWarning
import com.nexora.finance.presentation.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAssistant: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showAuthDialog by remember { mutableStateOf(false) }
    var showCloudConfigDialog by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var isSignUpMode by remember { mutableStateOf(false) }

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    var supabaseUrlInput by remember { mutableStateOf(uiState.supabaseUrl) }
    var supabaseKeyInput by remember { mutableStateOf(uiState.supabaseAnonKey) }

    var ollamaUrlInput by remember { mutableStateOf(uiState.ollamaBaseUrl) }
    var ollamaModelInput by remember { mutableStateOf(uiState.ollamaModelName) }
    var assistantNameInput by remember { mutableStateOf(uiState.assistantName) }
    var idleTimeoutInput by remember { mutableStateOf(uiState.assistantIdleTimeoutSeconds) }
    var autoUnloadInput by remember { mutableStateOf(uiState.assistantAutoUnloadEnabled) }

    var exportedTextDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.ollamaBaseUrl, uiState.ollamaModelName, uiState.assistantName, uiState.assistantIdleTimeoutSeconds, uiState.assistantAutoUnloadEnabled) {
        ollamaUrlInput = uiState.ollamaBaseUrl
        ollamaModelInput = uiState.ollamaModelName
        assistantNameInput = uiState.assistantName
        idleTimeoutInput = uiState.assistantIdleTimeoutSeconds
        autoUnloadInput = uiState.assistantAutoUnloadEnabled
    }

    LaunchedEffect(uiState.supabaseUrl, uiState.supabaseAnonKey) {
        supabaseUrlInput = uiState.supabaseUrl
        supabaseKeyInput = uiState.supabaseAnonKey
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatus()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearStatus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Settings & Cloud",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Notification Detection Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Transaction Detection",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Detects candidate transactions from UPI and bank notifications for your confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.isNotificationDetectionEnabled,
                                onCheckedChange = { viewModel.toggleNotificationDetection(it) }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open System Notification Access Settings")
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "🔒 Privacy Promise: Notifications are processed 100% locally in memory. OTPs, passwords, and statement alerts are strictly discarded.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Cloud Synchronization (Supabase)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cloud Synchronization",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            // Status Indicator
                            val (statusColor, statusLabel) = when {
                                uiState.isLoggedIn -> Pair(FinanceIncome, "Online Sync Active")
                                uiState.isCloudConfigured -> Pair(FinanceAccent, "Supabase Ready")
                                else -> Pair(FinanceWarning, "Local-Only Mode")
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (uiState.isLoggedIn) {
                                "Synchronizing with Supabase as ${uiState.userEmail}"
                            } else if (uiState.isCloudConfigured) {
                                "Connected to ${uiState.supabaseUrl}. Sign in or create an account to start syncing."
                            } else {
                                "Nexora runs locally offline by default. To save your finances online across devices, configure your free Supabase cloud URL and key."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        if (uiState.isLoggedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.triggerSync() },
                                    enabled = !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (uiState.isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text("Sync Now")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.signOut() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sign Out")
                                }
                            }

                            if (uiState.lastSyncedAt > 0L) {
                                val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                    .format(Date(uiState.lastSyncedAt))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Last synced: $dateStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )

                            // Background Auto-Sync Settings
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Automatic Background Sync",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Periodically syncs transactions silently in the background",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.isAutoSyncEnabled,
                                    onCheckedChange = { viewModel.toggleAutoSync(it) }
                                )
                            }

                            if (uiState.isAutoSyncEnabled) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Sync Frequency",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                val intervals = listOf(
                                    Pair(15L, "15 min"),
                                    Pair(30L, "30 min"),
                                    Pair(60L, "1 hour"),
                                    Pair(360L, "6 hours"),
                                    Pair(1440L, "24 hours")
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(intervals) { (minutes, label) ->
                                        FilterChip(
                                            selected = uiState.autoSyncIntervalMinutes == minutes,
                                            onClick = { viewModel.setAutoSyncInterval(minutes) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showCloudConfigDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isCloudConfigured) "Edit Cloud Config" else "Configure Cloud")
                                }

                                Button(
                                    onClick = {
                                        if (!uiState.isCloudConfigured) {
                                            showCloudConfigDialog = true
                                        } else {
                                            showAuthDialog = true
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sign In / Register")
                                }
                            }
                        }
                    }
                }
            }

            // 3. AI Financial Assistant (Nexi & Local Ollama)
            if (com.nexora.finance.BuildConfig.FEATURE_AI_ASSISTANT_ENABLED) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexiMascot(state = AssistantMascotState.IDLE, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${uiState.assistantName} AI Assistant",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Model: ${uiState.ollamaModelName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FinanceAccent
                                    )
                                }
                            }

                            Button(
                                onClick = onOpenAssistant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Chat")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Nexi runs 100% privately via Ollama on your development laptop (${uiState.ollamaBaseUrl}). Models automatically unload from GPU VRAM after inactivity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (uiState.ollamaConnectionStatus != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = uiState.ollamaConnectionStatus!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(8.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showAiConfigDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Configure AI")
                            }

                            OutlinedButton(
                                onClick = { viewModel.testOllamaConnection() },
                                enabled = !uiState.isTestingOllama,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (uiState.isTestingOllama) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Test Connection")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { viewModel.manualUnloadModel() },
                            enabled = !uiState.isUnloadingModel,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isUnloadingModel) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Unload Model from GPU VRAM Now")
                            }
                        }
                    }
                }
            }
        }

            // 4. Data Portability & Backups
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Data Portability & Backups",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                viewModel.exportTransactionsCsv { csv ->
                                    exportedTextDialog = "CSV Export Preview:\n\n$csv"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export Transactions to CSV")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = {
                                viewModel.exportDatabaseJson { json ->
                                    exportedTextDialog = "JSON Backup Preview:\n\n$json"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export Full JSON Backup")
                        }
                    }
                }
            }

            // 4. Product Philosophy & Info
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Nexora Finance v1.0.0",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Built strictly on a Local-First, Privacy-First, and Confirmation-First foundation. Your financial data belongs exclusively to you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    // 1. Cloud Credentials Config Dialog
    if (showCloudConfigDialog) {
        AlertDialog(
            onDismissRequest = { showCloudConfigDialog = false },
            title = { Text("Configure Supabase Cloud") },
            text = {
                Column {
                    Text(
                        text = "Enter your free Supabase project details. (Find these in Supabase Dashboard -> Project Settings -> API):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = supabaseUrlInput,
                        onValueChange = { supabaseUrlInput = it },
                        label = { Text("Project URL (https://xxxx.supabase.co)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supabaseKeyInput,
                        onValueChange = { supabaseKeyInput = it },
                        label = { Text("Anon / Public Key") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (supabaseUrlInput.isNotBlank() && supabaseKeyInput.isNotBlank()) {
                        viewModel.saveCloudConfig(supabaseUrlInput.trim(), supabaseKeyInput.trim())
                        showCloudConfigDialog = false
                        showAuthDialog = true
                    }
                }) {
                    Text("Save & Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloudConfigDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Auth Dialog (Sign In / Register)
    if (showAuthDialog) {
        AlertDialog(
            onDismissRequest = { showAuthDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isSignUpMode) {
                        Button(
                            onClick = { isSignUpMode = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign In")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isSignUpMode = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign In")
                        }
                    }

                    if (isSignUpMode) {
                        Button(
                            onClick = { isSignUpMode = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Register (New)")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isSignUpMode = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Register (New)")
                        }
                    }
                }
            },
            text = {
                Column {
                    Text(
                        text = if (isSignUpMode) {
                            "Create a new account in your Supabase project."
                        } else {
                            "Sign in to your Supabase account."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (isSignUpMode) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "💡 Supabase may send a confirmation link to your email. If confirmation is required, confirm it before signing in.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (emailInput.isNotBlank() && passwordInput.isNotBlank()) {
                        if (isSignUpMode) {
                            viewModel.signUp(emailInput.trim(), passwordInput.trim())
                        } else {
                            viewModel.signIn(emailInput.trim(), passwordInput.trim())
                        }
                        showAuthDialog = false
                    }
                }) {
                    Text(if (isSignUpMode) "Create Account" else "Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAuthDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Export Preview Dialog
    exportedTextDialog?.let { content ->
        AlertDialog(
            onDismissRequest = { exportedTextDialog = null },
            title = { Text("Data Export") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    item {
                        Text(text = content, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { exportedTextDialog = null }) {
                    Text("Done")
                }
            }
        )
    }

    // 3. AI Assistant Configuration Dialog
    if (com.nexora.finance.BuildConfig.FEATURE_AI_ASSISTANT_ENABLED && showAiConfigDialog) {
        AlertDialog(
            onDismissRequest = { showAiConfigDialog = false },
            title = { Text("Configure AI Assistant (Nexi)") },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        Text(
                            text = "Connects to your local Ollama server running on your laptop with an NVIDIA RTX 3050 GPU. No cloud APIs or subscriptions required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = assistantNameInput,
                            onValueChange = { assistantNameInput = it },
                            label = { Text("Assistant Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = ollamaUrlInput,
                            onValueChange = { ollamaUrlInput = it },
                            label = { Text("Ollama Base URL") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Quick URL Presets
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = ollamaUrlInput == "http://10.0.2.2:11434",
                                onClick = { ollamaUrlInput = "http://10.0.2.2:11434" },
                                label = { Text("Emulator (10.0.2.2)") }
                            )
                            FilterChip(
                                selected = ollamaUrlInput == "http://127.0.0.1:11434",
                                onClick = { ollamaUrlInput = "http://127.0.0.1:11434" },
                                label = { Text("Localhost") }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = ollamaModelInput,
                            onValueChange = { ollamaModelInput = it },
                            label = { Text("Ollama Model Name (e.g. qwen2.5:7b)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (uiState.availableOllamaModels.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Installed on your laptop (tap to select):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(uiState.availableOllamaModels) { model ->
                                    FilterChip(
                                        selected = ollamaModelInput == model,
                                        onClick = { ollamaModelInput = model },
                                        label = { Text(model) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(10.dp))

                        // GPU VRAM Auto-Sleep Inactivity Timeout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Sleep Inactivity Timeout",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Unloads model from GPU VRAM after idle period to keep RTX 3050 cool",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoUnloadInput,
                                onCheckedChange = { autoUnloadInput = it }
                            )
                        }

                        if (autoUnloadInput) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val timeoutOptions = listOf(
                                Pair(60, "1 min"),
                                Pair(180, "3 min (Default)"),
                                Pair(300, "5 min"),
                                Pair(600, "10 min")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(timeoutOptions) { (sec, label) ->
                                    FilterChip(
                                        selected = idleTimeoutInput == sec,
                                        onClick = { idleTimeoutInput = sec },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (ollamaUrlInput.isNotBlank() && ollamaModelInput.isNotBlank()) {
                        viewModel.saveAiConfig(
                            baseUrl = ollamaUrlInput.trim(),
                            modelName = ollamaModelInput.trim(),
                            assistantName = assistantNameInput.trim().ifBlank { "Nexi" },
                            idleTimeoutSeconds = idleTimeoutInput,
                            autoUnload = autoUnloadInput
                        )
                        showAiConfigDialog = false
                    }
                }) {
                    Text("Save Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiConfigDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
