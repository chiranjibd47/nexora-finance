package com.nexora.finance.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexora.finance.core.model.Money
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.domain.obligation.calculator.LoanCalculator
import com.nexora.finance.domain.obligation.model.LoanType
import com.nexora.finance.domain.obligation.model.ObligationType
import com.nexora.finance.domain.obligation.model.RecurrencePattern
import com.nexora.finance.presentation.theme.FinanceAccent
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddObligationBottomSheet(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    sheetState: SheetState,
    initialType: ObligationType = ObligationType.BILL,
    onDismiss: () -> Unit,
    onSave: (ObligationEntity) -> Unit
) {
    var obligationType by remember { mutableStateOf(initialType) }
    var name by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var dayOfMonthStr by remember { mutableStateOf("1") }
    var recurrence by remember { mutableStateOf(RecurrencePattern.MONTHLY) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var notes by remember { mutableStateOf("") }

    // Loan specific
    var loanType by remember { mutableStateOf(LoanType.PERSONAL) }
    var principalStr by remember { mutableStateOf("") }
    var interestRateStr by remember { mutableStateOf("10.5") }
    var tenureMonthsStr by remember { mutableStateOf("12") }

    // Credit card specific
    var creditLimitStr by remember { mutableStateOf("") }
    var statementBalanceStr by remember { mutableStateOf("") }
    var minimumDueStr by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(scrollState)
        ) {
            Text(
                text = "Add Financial Commitment",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Obligation Type Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ObligationType.entries.forEach { type ->
                    val label = when (type) {
                        ObligationType.LOAN_EMI -> "Loan"
                        ObligationType.CREDIT_CARD -> "Card"
                        ObligationType.BILL -> "Bill"
                        ObligationType.SUBSCRIPTION -> "Sub"
                    }
                    FilterChip(
                        selected = obligationType == type,
                        onClick = { obligationType = type },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Commitment Name (e.g. HDFC Home Loan, Netflix)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (obligationType) {
                ObligationType.LOAN_EMI -> {
                    // Loan Details
                    OutlinedTextField(
                        value = principalStr,
                        onValueChange = { principalStr = it },
                        label = { Text("Original Principal Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = interestRateStr,
                            onValueChange = { interestRateStr = it },
                            label = { Text("Annual Rate (%)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = tenureMonthsStr,
                            onValueChange = { tenureMonthsStr = it },
                            label = { Text("Tenure (Months)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }

                    // Auto-calculated EMI preview
                    val p = (principalStr.toDoubleOrNull() ?: 0.0) * 100.0
                    val r = interestRateStr.toDoubleOrNull() ?: 0.0
                    val t = tenureMonthsStr.toIntOrNull() ?: 0
                    if (p > 0 && t > 0) {
                        val computedEmi = LoanCalculator.calculateMonthlyEmi(p.toLong(), r, t)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Estimated Monthly EMI: ${computedEmi.format()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = FinanceAccent
                        )
                    }
                }

                ObligationType.CREDIT_CARD -> {
                    OutlinedTextField(
                        value = statementBalanceStr,
                        onValueChange = { statementBalanceStr = it },
                        label = { Text("Total Statement Balance (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = creditLimitStr,
                            onValueChange = { creditLimitStr = it },
                            label = { Text("Credit Limit (₹)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = minimumDueStr,
                            onValueChange = { minimumDueStr = it },
                            label = { Text("Minimum Due (₹)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                }

                ObligationType.BILL, ObligationType.SUBSCRIPTION -> {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount Due (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Day of month & Recurrence
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = dayOfMonthStr,
                    onValueChange = { dayOfMonthStr = it },
                    label = { Text("Due Day (1-31)") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )

                var recurrenceExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = recurrenceExpanded,
                    onExpandedChange = { recurrenceExpanded = !recurrenceExpanded },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = recurrence.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Recurrence") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = recurrenceExpanded) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = recurrenceExpanded,
                        onDismissRequest = { recurrenceExpanded = false }
                    ) {
                        RecurrencePattern.entries.forEach { pattern ->
                            DropdownMenuItem(
                                text = { Text(pattern.name) },
                                onClick = {
                                    recurrence = pattern
                                    recurrenceExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Account selection
            if (accounts.isNotEmpty()) {
                var accountExpanded by remember { mutableStateOf(false) }
                val selectedAccount = accounts.find { it.id == selectedAccountId }

                ExposedDropdownMenuBox(
                    expanded = accountExpanded,
                    onExpandedChange = { accountExpanded = !accountExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedAccount?.name ?: "Select Payment Account",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Payment Account") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = accountExpanded,
                        onDismissRequest = { accountExpanded = false }
                    ) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text("${acc.name} (${acc.accountType.name})") },
                                onClick = {
                                    selectedAccountId = acc.id
                                    accountExpanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val dayInt = dayOfMonthStr.toIntOrNull()?.coerceIn(1, 31) ?: 1
                        val now = LocalDate.now(ZoneId.systemDefault())
                        val targetLocalDate = if (dayInt >= now.dayOfMonth) {
                            now.withDayOfMonth(dayInt.coerceAtMost(now.lengthOfMonth()))
                        } else {
                            val nextM = now.plusMonths(1)
                            nextM.withDayOfMonth(dayInt.coerceAtMost(nextM.lengthOfMonth()))
                        }
                        val dueDateMillis = targetLocalDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

                        val entity = when (obligationType) {
                            ObligationType.LOAN_EMI -> {
                                val pPaise = Money.fromString(principalStr.ifBlank { "0" }).minorUnits
                                val rate = interestRateStr.toDoubleOrNull() ?: 0.0
                                val tenure = tenureMonthsStr.toIntOrNull() ?: 12
                                val emi = LoanCalculator.calculateMonthlyEmi(pPaise, rate, tenure)
                                ObligationEntity(
                                    id = UUID.randomUUID().toString(),
                                    name = name.ifBlank { "Loan EMI" },
                                    type = ObligationType.LOAN_EMI,
                                    amountMinorUnits = emi.minorUnits,
                                    categoryId = selectedCategoryId,
                                    accountId = selectedAccountId,
                                    dueDate = dueDateMillis,
                                    dayOfMonth = dayInt,
                                    recurrence = RecurrencePattern.MONTHLY,
                                    notes = notes,
                                    loanType = loanType,
                                    originalPrincipalMinorUnits = pPaise,
                                    outstandingPrincipalMinorUnits = pPaise,
                                    annualInterestRate = rate,
                                    totalTenureMonths = tenure,
                                    remainingTenureMonths = tenure,
                                    emiAmountMinorUnits = emi.minorUnits,
                                    loanStartDate = dueDateMillis
                                )
                            }
                            ObligationType.CREDIT_CARD -> {
                                val balPaise = Money.fromString(statementBalanceStr.ifBlank { "0" }).minorUnits
                                val limitPaise = Money.fromString(creditLimitStr.ifBlank { "0" }).minorUnits
                                val minDuePaise = Money.fromString(minimumDueStr.ifBlank { "0" }).minorUnits
                                ObligationEntity(
                                    id = UUID.randomUUID().toString(),
                                    name = name.ifBlank { "Credit Card Bill" },
                                    type = ObligationType.CREDIT_CARD,
                                    amountMinorUnits = balPaise,
                                    categoryId = selectedCategoryId,
                                    accountId = selectedAccountId,
                                    dueDate = dueDateMillis,
                                    dayOfMonth = dayInt,
                                    recurrence = recurrence,
                                    notes = notes,
                                    creditLimitMinorUnits = limitPaise,
                                    statementBalanceMinorUnits = balPaise,
                                    minimumDueMinorUnits = minDuePaise
                                )
                            }
                            ObligationType.BILL, ObligationType.SUBSCRIPTION -> {
                                val amtPaise = Money.fromString(amountStr.ifBlank { "0" }).minorUnits
                                ObligationEntity(
                                    id = UUID.randomUUID().toString(),
                                    name = name.ifBlank { if (obligationType == ObligationType.BILL) "Bill" else "Subscription" },
                                    type = obligationType,
                                    amountMinorUnits = amtPaise,
                                    categoryId = selectedCategoryId,
                                    accountId = selectedAccountId,
                                    dueDate = dueDateMillis,
                                    dayOfMonth = dayInt,
                                    recurrence = recurrence,
                                    notes = notes
                                )
                            }
                        }

                        onSave(entity)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FinanceAccent)
                ) {
                    Text("Save Commitment")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
