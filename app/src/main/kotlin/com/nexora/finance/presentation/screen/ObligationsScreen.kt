package com.nexora.finance.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexora.finance.core.model.Money
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.data.local.entity.ObligationPaymentEntity
import com.nexora.finance.domain.obligation.calculator.ObligationDateHelper
import com.nexora.finance.domain.obligation.model.DueFilterPeriod
import com.nexora.finance.domain.obligation.model.ObligationStatus
import com.nexora.finance.domain.obligation.model.ObligationType
import com.nexora.finance.domain.obligation.model.PaymentStatus
import com.nexora.finance.presentation.components.AddObligationBottomSheet
import com.nexora.finance.presentation.components.AmortizationScheduleDialog
import com.nexora.finance.presentation.theme.FinanceAccent
import com.nexora.finance.presentation.theme.FinanceExpense
import com.nexora.finance.presentation.theme.FinanceIncome
import com.nexora.finance.presentation.theme.FinanceWarning
import com.nexora.finance.presentation.viewmodel.ObligationTab
import com.nexora.finance.presentation.viewmodel.ObligationsUiState
import com.nexora.finance.presentation.viewmodel.ObligationsViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObligationsScreen(
    viewModel: ObligationsViewModel,
    onBackClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var initialSheetType by remember { mutableStateOf(ObligationType.BILL) }
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    initialSheetType = when (uiState.selectedTab) {
                        ObligationTab.LOANS -> ObligationType.LOAN_EMI
                        ObligationTab.CREDIT_CARDS -> ObligationType.CREDIT_CARD
                        ObligationTab.BILLS -> ObligationType.BILL
                        else -> ObligationType.BILL
                    }
                    showAddSheet = true
                },
                containerColor = FinanceAccent,
                contentColor = MaterialTheme.colorScheme.surface
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Commitment")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Obligations & Bills",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "EMIs, Credit Cards, Bills & Reminders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Tabs
            ScrollableTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                edgePadding = 16.dp,
                divider = {}
            ) {
                ObligationTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.setSelectedTab(tab) },
                        text = { Text(tab.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (uiState.selectedTab) {
                ObligationTab.OVERVIEW -> OverviewTabContent(uiState, viewModel, dateFormat)
                ObligationTab.LOANS -> LoansTabContent(uiState, viewModel, dateFormat)
                ObligationTab.CREDIT_CARDS -> CreditCardsTabContent(uiState, viewModel, dateFormat)
                ObligationTab.BILLS -> BillsTabContent(uiState, viewModel, dateFormat)
                ObligationTab.CALENDAR -> CalendarTabContent(uiState, viewModel, dateFormat)
            }
        }
    }

    if (showAddSheet) {
        AddObligationBottomSheet(
            accounts = uiState.accounts,
            categories = uiState.categories,
            sheetState = addSheetState,
            initialType = initialSheetType,
            onDismiss = { showAddSheet = false },
            onSave = { obligation ->
                viewModel.createObligation(obligation)
                showAddSheet = false
            }
        )
    }

    if (uiState.selectedLoanForDetails != null) {
        AmortizationScheduleDialog(
            loan = uiState.selectedLoanForDetails!!,
            summary = uiState.activeAmortizationSummary,
            prepaymentResult = uiState.prepaymentSimulationResult,
            onSimulatePrepayment = { amt, reduceTenure ->
                viewModel.simulatePrepayment(amt, reduceTenure)
            },
            onDismiss = { viewModel.selectLoanForAmortization(null) }
        )
    }
}

@Composable
private fun OverviewTabContent(
    uiState: ObligationsUiState,
    viewModel: ObligationsViewModel,
    dateFormat: SimpleDateFormat
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Overdue Alert Banner (if any)
        if (uiState.overduePayments.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = FinanceExpense.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = FinanceExpense)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${uiState.overduePayments.size} Overdue Payment(s)",
                                fontWeight = FontWeight.Bold,
                                color = FinanceExpense,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Total overdue: ${uiState.totalOverdueAmount.format()}. Settle these immediately to prevent penalties and credit score impact.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // 2. Cash Flow Warning (if applicable)
        if (uiState.cashFlowWarning != null && uiState.cashFlowWarning.isWarning) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = FinanceWarning.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = FinanceWarning)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cash Flow Warning",
                                fontWeight = FontWeight.Bold,
                                color = FinanceWarning,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.cashFlowWarning.reason,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Projected Shortfall: ${uiState.cashFlowWarning.shortfall.format()}",
                            fontWeight = FontWeight.SemiBold,
                            color = FinanceExpense
                        )
                    }
                }
            }
        }

        // 3. Upcoming Filter Period & Total
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Upcoming Payments",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DueFilterPeriod.entries.forEach { period ->
                            FilterChip(
                                selected = uiState.selectedPeriod == period,
                                onClick = { viewModel.setSelectedPeriod(period) },
                                label = { Text(period.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Amount Due",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = uiState.totalDueInSelectedPeriod.format(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = FinanceAccent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Obligations",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${uiState.upcomingInSelectedPeriod.size} item(s)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 4. Monthly Commitments Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monthly Commitments",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.monthlyCommitmentsTotal.format(),
                            fontWeight = FontWeight.Bold,
                            color = FinanceAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    uiState.obligations.filter { it.status == ObligationStatus.ACTIVE }.take(4).forEach { obl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(obl.name, style = MaterialTheme.typography.bodyMedium)
                            Text(Money.fromPaise(obl.amountMinorUnits).format(), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 5. Payment Timeline Header
        item {
            Text(
                text = "Chronological Payment Timeline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (uiState.payments.isEmpty()) {
            item {
                Text(
                    text = "No commitments scheduled yet. Tap + to add loans, credit cards, or recurring bills.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.payments.sortedBy { it.dueDate }) { payment ->
                val parentObligation = uiState.obligations.find { it.id == payment.obligationId }
                PaymentItemCard(
                    payment = payment,
                    obligation = parentObligation,
                    dateFormat = dateFormat,
                    onMarkPaid = { viewModel.markPaymentPaid(payment.id, createExpense = true) },
                    onSkip = { viewModel.skipPayment(payment.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(60.dp)) }
    }
}

@Composable
private fun LoansTabContent(
    uiState: ObligationsUiState,
    viewModel: ObligationsViewModel,
    dateFormat: SimpleDateFormat
) {
    val loans = uiState.obligations.filter { it.type == ObligationType.LOAN_EMI }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (loans.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No Loans Tracked", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Track personal, home, vehicle or education loans with reducing-balance amortization schedules and prepayment simulators.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(loans) { loan ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(loan.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${loan.loanType?.name ?: "LOAN"} • ${loan.annualInterestRate ?: 0.0}% p.a.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Money.fromPaise(loan.amountMinorUnits).format() + "/mo",
                                fontWeight = FontWeight.Bold,
                                color = FinanceAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val principal = Money.fromPaise(loan.originalPrincipalMinorUnits ?: loan.amountMinorUnits)
                        val outstanding = Money.fromPaise(loan.outstandingPrincipalMinorUnits ?: loan.amountMinorUnits)
                        val tenure = loan.totalTenureMonths ?: 12
                        val remaining = loan.remainingTenureMonths ?: tenure

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Outstanding Balance", style = MaterialTheme.typography.labelSmall)
                                Text(outstanding.format(), fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Remaining Tenure", style = MaterialTheme.typography.labelSmall)
                                Text("$remaining / $tenure months", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.selectLoanForAmortization(loan) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = FinanceAccent)
                            ) {
                                Text("Schedule & Prepayment")
                            }
                            IconButton(onClick = { viewModel.deleteObligation(loan.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = FinanceExpense)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(60.dp)) }
    }
}

@Composable
private fun CreditCardsTabContent(
    uiState: ObligationsUiState,
    viewModel: ObligationsViewModel,
    dateFormat: SimpleDateFormat
) {
    val cards = uiState.obligations.filter { it.type == ObligationType.CREDIT_CARD }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Educational Recommendation Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "💡 Credit Utilization & Repayment Advice",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Keep credit utilization below 30% to maximize your credit score.\n• Always pay the full statement balance. Paying only the minimum due attracts high finance charges (36%–42% p.a.).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (cards.isEmpty()) {
            item {
                Text(
                    text = "No credit cards tracked. Tap + to add credit card statement balances and due dates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(cards) { card ->
                val balancePaise = card.statementBalanceMinorUnits ?: card.amountMinorUnits
                val limitPaise = card.creditLimitMinorUnits ?: (balancePaise * 2)
                val utilizationRatio = if (limitPaise > 0) (balancePaise.toFloat() / limitPaise.toFloat()) else 0f
                val utilizationPercent = (utilizationRatio * 100).toInt()

                val utilizationColor = when {
                    utilizationRatio <= 0.30f -> FinanceIncome
                    utilizationRatio <= 0.50f -> FinanceWarning
                    else -> FinanceExpense
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(card.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Due: ${dateFormat.format(Date(card.dueDate))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Statement Balance", style = MaterialTheme.typography.labelSmall)
                                Text(Money.fromPaise(balancePaise).format(), fontWeight = FontWeight.Bold, color = FinanceAccent)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Credit Limit", style = MaterialTheme.typography.labelSmall)
                                Text(Money.fromPaise(limitPaise).format(), fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Utilization bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Utilization", style = MaterialTheme.typography.labelSmall)
                            Text("$utilizationPercent%", fontWeight = FontWeight.Bold, color = utilizationColor, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { utilizationRatio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = utilizationColor
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val minDue = Money.fromPaise(card.minimumDueMinorUnits ?: (balancePaise / 20))
                        Text(
                            text = "Min Due: ${minDue.format()} (Pay full balance to avoid interest!)",
                            style = MaterialTheme.typography.labelSmall,
                            color = FinanceWarning
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = { viewModel.deleteObligation(card.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = FinanceExpense)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(60.dp)) }
    }
}

@Composable
private fun BillsTabContent(
    uiState: ObligationsUiState,
    viewModel: ObligationsViewModel,
    dateFormat: SimpleDateFormat
) {
    val billsAndSubs = uiState.obligations.filter { it.type == ObligationType.BILL || it.type == ObligationType.SUBSCRIPTION }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Recurring Suggestions from Transactions
        if (uiState.recurringSuggestions.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceAccent.copy(alpha = 0.12f)),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "✨ Detected Subscriptions from Past Transactions",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        uiState.recurringSuggestions.forEach { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(suggestion.merchant, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${suggestion.estimatedAmount.format()} around day ${suggestion.estimatedDayOfMonth}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { viewModel.acceptRecurringSuggestion(suggestion) },
                                    colors = ButtonDefaults.buttonColors(containerColor = FinanceAccent)
                                ) {
                                    Text("Track")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (billsAndSubs.isEmpty()) {
            item {
                Text(
                    text = "No bills or subscriptions tracked yet. Tap + to add utilities, rent, streaming or internet bills.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(billsAndSubs) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${item.recurrence.name} • Due on ${dateFormat.format(Date(item.dueDate))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.status == ObligationStatus.PAUSED) {
                                Text("PAUSED", color = FinanceWarning, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Money.fromPaise(item.amountMinorUnits).format(),
                                fontWeight = FontWeight.Bold,
                                color = FinanceAccent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row {
                                IconButton(onClick = { viewModel.togglePauseResume(item) }) {
                                    Icon(
                                        if (item.status == ObligationStatus.ACTIVE) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Toggle Pause"
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteObligation(item.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = FinanceExpense)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(60.dp)) }
    }
}

@Composable
private fun CalendarTabContent(
    uiState: ObligationsUiState,
    viewModel: ObligationsViewModel,
    dateFormat: SimpleDateFormat
) {
    val selectedLocalDate = Instant.ofEpochMilli(uiState.selectedCalendarDateMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()

    val daysInMonth = (1..selectedLocalDate.lengthOfMonth()).map { day ->
        selectedLocalDate.withDayOfMonth(day)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Month Selector Header
        Text(
            text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(uiState.selectedCalendarDateMillis)),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Horizontal Date Strip
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(daysInMonth) { date ->
                val dateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val isSelected = date.dayOfMonth == selectedLocalDate.dayOfMonth

                // Payments on this date
                val paymentsOnDay = uiState.payments.filter {
                    val pDate = Instant.ofEpochMilli(it.dueDate).atZone(ZoneId.systemDefault()).toLocalDate()
                    pDate.isEqual(date)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) FinanceAccent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { viewModel.setSelectedCalendarDate(dateMillis) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = date.dayOfWeek.name.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
                        )
                        if (paymentsOnDay.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) MaterialTheme.colorScheme.surface else FinanceExpense)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val paymentsForSelectedDate = uiState.payments.filter {
            val pDate = Instant.ofEpochMilli(it.dueDate).atZone(ZoneId.systemDefault()).toLocalDate()
            pDate.isEqual(selectedLocalDate)
        }

        Text(
            text = "Due on ${dateFormat.format(Date(uiState.selectedCalendarDateMillis))}",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (paymentsForSelectedDate.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No payments scheduled on this date.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(paymentsForSelectedDate) { payment ->
                    val obl = uiState.obligations.find { it.id == payment.obligationId }
                    PaymentItemCard(
                        payment = payment,
                        obligation = obl,
                        dateFormat = dateFormat,
                        onMarkPaid = { viewModel.markPaymentPaid(payment.id, createExpense = true) },
                        onSkip = { viewModel.skipPayment(payment.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentItemCard(
    payment: ObligationPaymentEntity,
    obligation: ObligationEntity?,
    dateFormat: SimpleDateFormat,
    onMarkPaid: () -> Unit,
    onSkip: () -> Unit
) {
    val statusColor = when (payment.status) {
        PaymentStatus.OVERDUE -> FinanceExpense
        PaymentStatus.DUE_TODAY -> FinanceWarning
        PaymentStatus.PAID -> FinanceIncome
        PaymentStatus.UPCOMING -> FinanceAccent
        PaymentStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = obligation?.name ?: "Obligation",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Due: ${dateFormat.format(Date(payment.dueDate))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Money.fromPaise(payment.amountDueMinorUnits).format(),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceAccent
                    )
                    Text(
                        text = payment.status.name.replace("_", " "),
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (payment.status != PaymentStatus.PAID && payment.status != PaymentStatus.SKIPPED) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onSkip) {
                        Text("Skip")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onMarkPaid,
                        colors = ButtonDefaults.buttonColors(containerColor = FinanceAccent)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mark Paid")
                    }
                }
            }
        }
    }
}

