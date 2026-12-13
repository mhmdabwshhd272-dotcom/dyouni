package com.smartdebt.manager.utils.pdf

import com.smartdebt.manager.data.local.entities.TransactionType
import com.smartdebt.manager.domain.repository.DebtRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReportService @Inject constructor(
    private val generator: ReportPdfGenerator,
    private val repository: DebtRepository
) {

    suspend fun generateReport(type: ReportType, periodDays: Int = 30): File = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val start = now - (periodDays.toLong() * 24 * 60 * 60 * 1000)
        val dateStr = SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(now))

        val data = when (type) {
            ReportType.ALL_CUSTOMERS -> {
                val customers = repository.getCustomersWithBalances().first()
                val totalRemaining = customers.sumOf { it.remainingBalance }
                val rows = customers.map { c ->
                    ReportRow(
                        col1 = formatMoney(c.remainingBalance),
                        col2 = formatMoney(c.totalPaid),
                        col3 = formatMoney(c.totalDebt),
                        col4 = c.customerName
                    )
                }
                ReportData(
                    title = ReportType.ALL_CUSTOMERS.title,
                    subtitle = "تاريخ التقرير: $dateStr",
                    headers = listOf("المتبقي", "المدفوع", "الإجمالي", "العميل"),
                    rows = rows,
                    summaryLabels = listOf(
                        "إجمالي العملاء" to customers.size.toString(),
                        "إجمالي الديون المتبقية" to formatMoney(totalRemaining)
                    )
                )
            }
            ReportType.PAYMENTS -> {
                val txs = repository.getTransactionsInRange(start, now).first()
                    .filter { it.transactionType == TransactionType.PAYMENT && !it.isReversed }
                val total = txs.sumOf { it.amount }
                val customersMap = repository.getAllCustomers().first().associateBy { it.id }
                val rows = txs.map { t ->
                    ReportRow(
                        col1 = SimpleDateFormat("MM/dd", Locale.ENGLISH).format(Date(t.transactionDate)),
                        col2 = formatMoney(t.amount),
                        col3 = t.paymentMethod?.name ?: "-",
                        col4 = customersMap[t.customerId]?.name ?: "عميل"
                    )
                }
                ReportData(
                    title = ReportType.PAYMENTS.title,
                    subtitle = "خلال آخر $periodDays يوم",
                    headers = listOf("التاريخ", "المبلغ", "الطريقة", "العميل"),
                    rows = rows,
                    summaryLabels = listOf("إجمالي المدفوعات" to formatMoney(total))
                )
            }
            ReportType.DEBTS -> {
                val txs = repository.getTransactionsInRange(start, now).first()
                    .filter { it.transactionType == TransactionType.DEBT && !it.isReversed }
                val total = txs.sumOf { it.amount }
                val customersMap = repository.getAllCustomers().first().associateBy { it.id }
                val rows = txs.map { t ->
                    ReportRow(
                        col1 = SimpleDateFormat("MM/dd", Locale.ENGLISH).format(Date(t.transactionDate)),
                        col2 = formatMoney(t.amount),
                        col3 = t.description.ifBlank { "-" },
                        col4 = customersMap[t.customerId]?.name ?: "عميل"
                    )
                }
                ReportData(
                    title = ReportType.DEBTS.title,
                    subtitle = "خلال آخر $periodDays يوم",
                    headers = listOf("التاريخ", "المبلغ", "الوصف", "العميل"),
                    rows = rows,
                    summaryLabels = listOf("إجمالي الديون الجديدة" to formatMoney(total))
                )
            }
            ReportType.OVERDUE -> {
                val txs = repository.getOverdueDebts().first()
                val total = txs.sumOf { it.amount }
                val customersMap = repository.getAllCustomers().first().associateBy { it.id }
                val rows = txs.map { t ->
                    ReportRow(
                        col1 = t.dueDate?.let { SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(it)) } ?: "-",
                        col2 = formatMoney(t.amount),
                        col3 = t.description.ifBlank { "-" },
                        col4 = customersMap[t.customerId]?.name ?: "عميل"
                    )
                }
                ReportData(
                    title = ReportType.OVERDUE.title,
                    subtitle = "الديون المتأخرة المستحقة",
                    headers = listOf("استحقاق", "المبلغ", "الوصف", "العميل"),
                    rows = rows,
                    summaryLabels = listOf("إجمالي المتأخرات" to formatMoney(total))
                )
            }
            else -> {
                ReportData(type.title, dateStr, emptyList(), emptyList(), emptyList())
            }
        }
        return generator.generate(data)
    }

    private fun formatMoney(amount: Long) = String.format(Locale.US, "%,d", amount)
}
