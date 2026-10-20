package com.nexora.finance.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import com.nexora.finance.presentation.theme.FinanceExpense
import com.nexora.finance.presentation.theme.FinanceIncome

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSuggestionBottomSheet(
    suggestion: TransactionSuggestionEntity,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onConfirm: (accountId: String, categoryId: String, amountPaise: Long, merchant: String, type: TransactionType) -> Unit,
    onDiscard: () -> Unit
) {
    var merchant by remember { mutableStateOf(suggestion.candidateMerchant) }
    var amountString by remember {
        mutableStateOf("%.2f".format(suggestion.candidateAmountMinorUnits / 100.0))
    }
    var selectedType by remember { mutableStateOf(suggestion.candidateType) }
    var selectedAccountId by remember {
        mutableStateOf(suggestion.candidateAccountId ?: accounts.firstOrNull()?.id ?: "")
    }
    var selectedCategoryId by remember {
        mutableStateOf(suggestion.candidateCategoryId ?: categories.firstOrNull()?.id ?: "")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp)
        ) {
            Text(
                text = "Review Detected Transaction",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Detected from ${suggestion.sourcePackage.substringAfterLast('.')}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Transaction Type Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedType == TransactionType.EXPENSE,
                    onClick = { selectedType = TransactionType.EXPENSE },
                    label = { Text("Expense") }
                )
                FilterChip(
                    selected = selectedType == TransactionType.INCOME,
                    onClick = { selectedType = TransactionType.INCOME },
                    label = { Text("Income") }
                )
                FilterChip(
                    selected = selectedType == TransactionType.TRANSFER,
                    onClick = { selectedType = TransactionType.TRANSFER },
                    label = { Text("Transfer") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Amount Field
            OutlinedTextField(
                value = amountString,
                onValueChange = { amountString = it },
                label = { Text("Amount (₹)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Merchant / Counterparty Field
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant / Description") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Category Selector Chips
            Text(text = "Category", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.take(4).forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Account Selector Chips
            Text(text = "Account", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text(acc.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Actions: Confirm & Dismiss
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = onDiscard) {
                    Text("Dismiss")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = {
                        val parsedMoney = Money.fromString(amountString)
                        val finalAccId = if (selectedAccountId.isNotBlank()) selectedAccountId else accounts.firstOrNull()?.id ?: ""
                        val finalCatId = if (selectedCategoryId.isNotBlank()) selectedCategoryId else categories.firstOrNull()?.id ?: ""

                        onConfirm(
                            finalAccId,
                            finalCatId,
                            parsedMoney.minorUnits,
                            merchant,
                            selectedType
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedType == TransactionType.INCOME) FinanceIncome else FinanceExpense
                    )
                ) {
                    Text("Confirm Transaction")
                }
            }
        }
    }
}

