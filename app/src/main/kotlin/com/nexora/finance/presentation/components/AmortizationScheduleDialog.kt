package com.nexora.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexora.finance.core.model.Money
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.domain.obligation.model.AmortizationSummary
import com.nexora.finance.domain.obligation.model.PrepaymentResult
import com.nexora.finance.presentation.theme.FinanceAccent
import com.nexora.finance.presentation.theme.FinanceExpense
import com.nexora.finance.presentation.theme.FinanceIncome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AmortizationScheduleDialog(
    loan: ObligationEntity,
    summary: AmortizationSummary?,
    prepaymentResult: PrepaymentResult?,
    onSimulatePrepayment: (amountPaise: Long, reduceTenure: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var prepaymentAmountStr by remember { mutableStateOf("50000") }
    var reduceTenure by remember { mutableStateOf(true) }
    val dateFormat = remember { SimpleDateFormat("MMM yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        title = {
            Column {
                Text(
                    text = loan.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Amortization & Prepayment Analysis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(450.dp)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Schedule") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Prepayment") }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 0) {
                    // Schedule Overview
                    if (summary != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Monthly EMI", style = MaterialTheme.typography.labelSmall)
                                    Text(summary.monthlyEmi.format(), fontWeight = FontWeight.Bold, color = FinanceAccent)
                                }
                                Column {
                                    Text("Total Interest", style = MaterialTheme.typography.labelSmall)
                                    Text(summary.totalInterest.format(), fontWeight = FontWeight.Bold, color = FinanceExpense)
                                }
                                Column {
                                    Text("Total Payment", style = MaterialTheme.typography.labelSmall)
                                    Text(summary.totalPayment.format(), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(summary.schedule) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "#${item.monthIndex} • ${dateFormat.format(Date(item.dueDate))}",
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "Bal: ${item.closingBalance.format()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "EMI: ${item.emi.format()}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "P: ${item.principal.format()} | I: ${item.interest.format()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Loading schedule...")
                        }
                    }
                } else {
                    // Prepayment Simulator
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = prepaymentAmountStr,
                            onValueChange = { prepaymentAmountStr = it },
                            label = { Text("Lump-sum Prepayment Amount (₹)") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = reduceTenure,
                                onClick = { reduceTenure = true },
                                label = { Text("Reduce Tenure") }
                            )
                            FilterChip(
                                selected = !reduceTenure,
                                onClick = { reduceTenure = false },
                                label = { Text("Reduce EMI") }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                val amountPaise = Money.fromString(prepaymentAmountStr.ifBlank { "0" }).minorUnits
                                onSimulatePrepayment(amountPaise, reduceTenure)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = FinanceAccent)
                        ) {
                            Text("Calculate Savings")
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (prepaymentResult != null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = FinanceIncome.copy(alpha = 0.12f)),
                                border = CardDefaults.outlinedCardBorder()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Prepayment Impact Summary",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FinanceIncome
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Interest Saved: ${prepaymentResult.interestSaved.format()}", fontWeight = FontWeight.SemiBold)
                                    if (reduceTenure) {
                                        Text("Tenure Reduction: ${prepaymentResult.monthsSaved} months saved! (${prepaymentResult.originalTenureMonths} -> ${prepaymentResult.newTenureMonths} mos)")
                                    } else {
                                        Text("New Lower EMI: ${prepaymentResult.newEmi.format()} per month")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

