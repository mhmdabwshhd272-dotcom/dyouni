package com.smartdebt.manager.ui.screens.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartdebt.manager.R
import com.smartdebt.manager.data.local.entities.TransactionType
import com.smartdebt.manager.domain.model.Transaction
import com.smartdebt.manager.ui.components.StatCard
import com.smartdebt.manager.utils.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onAddCustomer: () -> Unit = {},
    onAddDebt: () -> Unit = {},
    onAddPayment: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_dashboard)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        when {
            uiState.isLoading -> Box(
                Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            uiState.error != null -> Box(
                Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(uiState.error ?: "", color = MaterialTheme.colorScheme.error)
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.quick_actions),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = onAddDebt,
                            label = { Text(stringResource(R.string.add_debt)) },
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = onAddPayment,
                            label = { Text(stringResource(R.string.add_payment)) },
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = onAddCustomer,
                            label = { Text(stringResource(R.string.add_customer)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = stringResource(R.string.total_debts),
                            value = formatCurrency(uiState.totalDebts),
                            icon = Icons.Filled.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            title = stringResource(R.string.total_collected),
                            value = formatCurrency(uiState.totalCollected),
                            icon = Icons.Filled.AccountBalance,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = stringResource(R.string.remaining_balance),
                            value = formatCurrency(uiState.remainingBalance),
                            icon = Icons.Filled.MonetizationOn,
                            modifier = Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        StatCard(
                            title = stringResource(R.string.total_customers),
                            value = uiState.totalCustomers.toString(),
                            icon = Icons.Filled.People,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = stringResource(R.string.customers_with_debts),
                            value = uiState.customersWithDebts.toString(),
                            icon = Icons.Filled.Warning,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            title = stringResource(R.string.todays_debts),
                            value = formatCurrency(uiState.todayDebts),
                            icon = Icons.Filled.Add,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    StatCard(
                        title = stringResource(R.string.todays_payments),
                        value = formatCurrency(uiState.todayPayments),
                        icon = Icons.Filled.Payments,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.recent_transactions),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (uiState.recentTransactions.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.no_data),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(uiState.recentTransactions, key = { it.id }) { transaction ->
                    TransactionItem(
                        transaction = transaction,
                        customerName = uiState.customerNames[transaction.customerId]
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionItem(transaction: Transaction, customerName: String?) {
    val typeLabel = when (transaction.transactionType) {
        TransactionType.DEBT -> "دين"
        TransactionType.PAYMENT -> "دفعة"
        TransactionType.REVERSAL -> "عكس"
        TransactionType.ADJUSTMENT -> "تسوية"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customerName ?: transaction.receiptNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$typeLabel • ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ENGLISH).format(Date(transaction.transactionDate))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = formatCurrency(transaction.amount),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = when (transaction.transactionType) {
                    TransactionType.DEBT -> MaterialTheme.colorScheme.error
                    TransactionType.PAYMENT -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
