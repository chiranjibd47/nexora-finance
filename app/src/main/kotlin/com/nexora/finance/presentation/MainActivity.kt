package com.nexora.finance.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexora.finance.presentation.components.AddTransactionBottomSheet
import com.nexora.finance.presentation.screen.AnalyticsScreen
import com.nexora.finance.presentation.screen.AssistantScreen
import com.nexora.finance.presentation.screen.BudgetsScreen
import com.nexora.finance.presentation.screen.HomeScreen
import com.nexora.finance.presentation.screen.SettingsScreen
import com.nexora.finance.presentation.screen.TransactionsScreen
import com.nexora.finance.presentation.theme.FinanceAccent
import com.nexora.finance.presentation.theme.NexoraTheme
import com.nexora.finance.presentation.viewmodel.AnalyticsViewModel
import com.nexora.finance.presentation.viewmodel.AssistantViewModel
import com.nexora.finance.presentation.viewmodel.BudgetsViewModel
import com.nexora.finance.presentation.viewmodel.HomeViewModel
import com.nexora.finance.presentation.viewmodel.SettingsViewModel
import com.nexora.finance.presentation.viewmodel.TransactionsViewModel

import com.nexora.finance.presentation.screen.ObligationsScreen
import com.nexora.finance.presentation.viewmodel.ObligationsViewModel

enum class NavigationDestination(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    TRANSACTIONS("Transactions", Icons.Default.Receipt),
    ANALYTICS("Analytics", Icons.Default.PieChart),
    BUDGETS("Budgets", Icons.Default.AccountBalanceWallet),
    SETTINGS("Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val navigateTo = intent?.getStringExtra("navigate_to")
        setContent {
            NexoraTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NexoraMainApp(initialNavigateTo = navigateTo)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexoraMainApp(initialNavigateTo: String? = null) {
    var currentDestination by remember { mutableStateOf(NavigationDestination.HOME) }
    var isAssistantOpen by remember { mutableStateOf(false) }
    var isObligationsOpen by remember { mutableStateOf(initialNavigateTo == "obligations") }
    var showAddTransactionSheet by remember { mutableStateOf(false) }
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val homeViewModel: HomeViewModel = viewModel()
    val transactionsViewModel: TransactionsViewModel = viewModel()
    val budgetsViewModel: BudgetsViewModel = viewModel()
    val analyticsViewModel: AnalyticsViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val assistantViewModel: AssistantViewModel = viewModel()
    val obligationsViewModel: ObligationsViewModel = viewModel()

    val homeUiState by homeViewModel.uiState.collectAsState()

    if (com.nexora.finance.BuildConfig.FEATURE_AI_ASSISTANT_ENABLED && isAssistantOpen) {
        AssistantScreen(
            viewModel = assistantViewModel,
            onBackClick = { isAssistantOpen = false }
        )
        return
    }

    if (isObligationsOpen) {
        ObligationsScreen(
            viewModel = obligationsViewModel,
            onBackClick = { isObligationsOpen = false }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentDestination == dest,
                        onClick = { currentDestination = dest },
                        icon = { Icon(imageVector = dest.icon, contentDescription = dest.title) },
                        label = { Text(dest.title) }
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTransactionSheet = true },
                containerColor = FinanceAccent,
                contentColor = MaterialTheme.colorScheme.surface
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Transaction")
            }
        }
    ) { paddingValues ->
        Surface(modifier = Modifier.padding(paddingValues)) {
            when (currentDestination) {
                NavigationDestination.HOME -> HomeScreen(
                    viewModel = homeViewModel,
                    onOpenAssistant = { isAssistantOpen = true },
                    onOpenObligations = { isObligationsOpen = true }
                )
                NavigationDestination.TRANSACTIONS -> TransactionsScreen(viewModel = transactionsViewModel)
                NavigationDestination.ANALYTICS -> AnalyticsScreen(viewModel = analyticsViewModel)
                NavigationDestination.BUDGETS -> BudgetsScreen(viewModel = budgetsViewModel)
                NavigationDestination.SETTINGS -> SettingsScreen(
                    viewModel = settingsViewModel,
                    onOpenAssistant = { isAssistantOpen = true }
                )
            }
        }

        if (showAddTransactionSheet) {
            AddTransactionBottomSheet(
                accounts = homeUiState.accounts,
                categories = homeUiState.categories,
                sheetState = addSheetState,
                onDismiss = { showAddTransactionSheet = false },
                onSave = { accId, catId, amt, merch, type, notes ->
                    homeViewModel.createQuickTransaction(
                        accountId = accId,
                        categoryId = catId,
                        amountPaise = amt,
                        merchant = merch,
                        type = type,
                        description = notes
                    )
                    showAddTransactionSheet = false
                }
            )
        }
    }
}

