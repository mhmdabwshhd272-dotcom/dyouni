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
        val dateStr = date(now)

        val data = when (type) {
            ReportType.ALL_CUSTOMERS -> {
                val customers = repository.getCustomersWithBalances().first()
                val totalRemaining = customers.sumOf { it.remainingBalance }
                ReportData(
                    title = type.title,
                    subtitle = "تاريخ التقرير: $dateStr",
                    headers = listOf("المتبقي", "المدفوع", "الإجمالي", "العميل"),
                    rows = customers.map { c ->
                        ReportRow(
                            col1 = money(c.remainingBalance),
                            col2 = money(c.totalPaid),
                            col3 = money(c.totalDebt),
                            col4 = c.customerName
                        )
                    },
                    summaryLabels = listOf(
                        "إجمالي العملاء" to customers.size.toString(),
                        "إجمالي الديون المتبقية" to money(totalRemaining)
                    )
                )
            }

            ReportType.PAYMENTS -> {
                val txs = repository.getTransactionsInRange(start, now).first()
                    .filter { it.transactionType == TransactionType.PAYMENT && !it.isReversed }
                val names = customerNames()
                ReportData(
                    title = type.title,
                    subtitle = "خلال آخر $periodDays يوم — حتى $dateStr",
                    headers = listOf("التاريخ", "المبلغ", "الطريقة", "العميل"),
                    rows = txs.map { t ->
                        ReportRow(
                            col1 = date(t.transactionDate),
                            col2 = money(t.amount),
                            col3 = t.paymentMethod?.label() ?: "-",
                            col4 = names[t.customerId] ?: "عميل"
                        )
                    },
                    summaryLabels = listOf("إجمالي المدفوعات" to money(txs.sumOf { it.amount }))
                )
            }

            ReportType.DEBTS -> {
                val txs = repository.getTransactionsInRange(start, now).first()
                    .filter { it.transactionType == TransactionType.DEBT && !it.isReversed }
                val names = customerNames()
                ReportData(
                    title = type.title,
                    subtitle = "خلال آخر $periodDays يوم — حتى $dateStr",
                    headers = listOf("التاريخ", "المبلغ", "الوصف", "العميل"),
                    rows = txs.map { t ->
                        ReportRow(
                            col1 = date(t.transactionDate),
                            col2 = money(t.amount),
                            col3 = t.description.ifBlank { "-" },
                            col4 = names[t.customerId] ?: "عميل"
                        )
                    },
                    summaryLabels = listOf("إجمالي الديون الجديدة" to money(txs.sumOf { it.amount }))
                )
            }

            ReportType.OVERDUE -> {
                val txs = repository.getOverdueDebts().first()
                val names = customerNames()
                ReportData(
                    title = type.title,
                    subtitle = "الديون المتأخرة المستحقة حتى $dateStr",
                    headers = listOf("الاستحقاق", "المبلغ", "الوصف", "العميل"),
                    rows = txs.map { t ->
                        ReportRow(
                            col1 = t.dueDate?.let { date(it) } ?: "-",
                            col2 = money(t.amount),
                            col3 = t.description.ifBlank { "-" },
                            col4 = names[t.customerId] ?: "عميل"
                        )
                    },
                    summaryLabels = listOf("إجمالي المتأخرات" to money(txs.sumOf { it.amount }))
                )
            }

            ReportType.CUSTOMER_STATEMENT ->
                error("Use generateCustomerStatement() for customer statements")
        }
        generator.generate(type, data)
    }

    suspend fun generateCustomerStatement(customerId: Long): File = withContext(Dispatchers.IO) {
        val customer = repository.getCustomerById(customerId).first()
            ?: error("Customer not found")
        val balance = repository.getCustomerBalance(customerId).first()
        val txs = repository.getCustomerTransactions(customerId).first()
            .sortedBy { it.transactionDate }

        val data = ReportData(
            title = ReportType.CUSTOMER_STATEMENT.title,
            subtitle = "${customer.name} — ${customer.phoneNumber}",
            headers = listOf("الرصيد", "المبلغ", "النوع", "التاريخ"),
            rows = txs.map { t ->
                ReportRow(
                    col1 = money(t.newBalance),
                    col2 = money(t.amount),
                    col3 = when (t.transactionType) {
                        TransactionType.DEBT -> "دين"
                        TransactionType.PAYMENT -> "دفعة"
                        TransactionType.REVERSAL -> "عكس"
                        TransactionType.ADJUSTMENT -> "تسوية"
                    } + if (t.isReversed) " (ملغى)" else "",
                    col4 = date(t.transactionDate)
                )
            },
            summaryLabels = listOf(
                "العميل" to customer.name,
                "الهاتف" to customer.phoneNumber,
                "إجمالي الديون" to money(balance?.totalDebt ?: 0),
                "إجمالي المدفوعات" to money(balance?.totalPaid ?: 0),
                "الرصيد المتبقي" to money(balance?.remainingBalance ?: 0)
            )
        )
        generator.generate(ReportType.CUSTOMER_STATEMENT, data)
    }

    private suspend fun customerNames(): Map<Long, String> =
        repository.getAllCustomers().first().associate { it.id to it.name }

    private fun money(amount: Long) = String.format(Locale.US, "%,d", amount)

    private fun date(millis: Long) =
        SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(millis))

    private fun com.smartdebt.manager.data.local.entities.PaymentMethod.label() = when (this) {
        com.smartdebt.manager.data.local.entities.PaymentMethod.CASH -> "نقد"
        com.smartdebt.manager.data.local.entities.PaymentMethod.BANK_TRANSFER -> "تحويل بنكي"
        com.smartdebt.manager.data.local.entities.PaymentMethod.CHECK -> "شيك"
        com.smartdebt.manager.data.local.entities.PaymentMethod.ONLINE -> "دفع إلكتروني"
        com.smartdebt.manager.data.local.entities.PaymentMethod.OTHER -> "أخرى"
    }
}
