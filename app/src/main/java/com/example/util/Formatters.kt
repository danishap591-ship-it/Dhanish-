package com.example.util

import com.example.data.InvoiceWithDetails
import com.example.data.PaymentMethod
import com.example.data.ShopProfileEntity
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

object DateFormats {
    private val dayKeyFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val displayDateFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    }
    private val shortDateFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d", Locale.getDefault())
    }
    private val timeFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    }
    private val dateTimeFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    }
    private val weekdayShortFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("EEE", Locale.getDefault())
    }
    private val monthKeyFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM", Locale.US)
    }
    private val monthDisplayFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("MMM yyyy", Locale.getDefault())
    }

    fun dayKeyFromMillis(millis: Long): String =
        dayKeyFormatter.get()?.format(Date(millis)) ?: ""

    fun monthKeyFromMillis(millis: Long): String =
        monthKeyFormatter.get()?.format(Date(millis)) ?: ""

    fun todayKey(): String = dayKeyFromMillis(System.currentTimeMillis())

    fun currentMonthKey(): String = monthKeyFromMillis(System.currentTimeMillis())

    fun displayCurrentMonth(): String =
        monthDisplayFormatter.get()?.format(Date()) ?: currentMonthKey()

    fun dayKeyOffset(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return dayKeyFromMillis(cal.timeInMillis)
    }

    fun shortLabelForDayKey(dayKey: String): String {
        val date = dayKeyFormatter.get()?.parse(dayKey) ?: return dayKey
        return weekdayShortFormatter.get()?.format(date) ?: dayKey
    }

    fun displayDateForDayKey(dayKey: String): String {
        if (dayKey == todayKey()) return "Today"
        if (dayKey == dayKeyOffset(-1)) return "Yesterday"
        val date = dayKeyFormatter.get()?.parse(dayKey) ?: return dayKey
        return displayDateFormatter.get()?.format(date) ?: dayKey
    }

    fun shortDateForDayKey(dayKey: String): String {
        val date = dayKeyFormatter.get()?.parse(dayKey) ?: return dayKey
        return shortDateFormatter.get()?.format(date) ?: dayKey
    }

    fun formatDateTime(millis: Long): String =
        dateTimeFormatter.get()?.format(Date(millis)) ?: ""

    fun formatTime(millis: Long): String =
        timeFormatter.get()?.format(Date(millis)) ?: ""
}

object MoneyFormat {
    private val amountFormat = ThreadLocal.withInitial {
        DecimalFormat("#,##0.00")
    }
    private val qtyFormat = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##")
    }

    fun format(amount: Double, currencySymbol: String): String {
        val cleanSymbol = currencySymbol.ifBlank { "₹" }
        val formatted = amountFormat.get()?.format(amount) ?: String.format(Locale.US, "%.2f", amount)
        return "$cleanSymbol$formatted"
    }

    fun formatQuantity(qty: Double): String =
        qtyFormat.get()?.format(qty) ?: qty.toString()
}

object ReceiptShareFormatter {
    fun formatInvoiceText(
        details: InvoiceWithDetails,
        profile: ShopProfileEntity
    ): String {
        val inv = details.invoice
        val cur = profile.currencySymbol
        val sb = StringBuilder()
        sb.appendLine("================================")
        sb.appendLine(profile.businessName.uppercase())
        if (profile.tagline.isNotBlank()) sb.appendLine(profile.tagline)
        if (profile.address.isNotBlank()) sb.appendLine(profile.address)
        if (inv.showBusinessPhone && profile.phone.isNotBlank()) sb.appendLine("Tel: ${profile.phone}")
        if (inv.showTaxId && profile.taxIdValue.isNotBlank()) sb.appendLine("${profile.taxIdLabel}: ${profile.taxIdValue}")
        sb.appendLine("--------------------------------")
        sb.appendLine("${inv.headerTitle}: ${inv.invoiceNumber}")
        sb.appendLine("Date: ${DateFormats.formatDateTime(inv.createdAtMillis)}")
        sb.appendLine("Customer: ${inv.customerName}")
        if (inv.customerPhone.isNotBlank()) sb.appendLine("Phone: ${inv.customerPhone}")
        sb.appendLine("--------------------------------")
        details.items.forEach { item ->
            sb.appendLine("${item.name}")
            sb.appendLine("  ${MoneyFormat.formatQuantity(item.quantity)} ${item.unitLabel} x ${MoneyFormat.format(item.unitPrice, cur)} = ${MoneyFormat.format(item.lineTotal, cur)}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Subtotal: ${MoneyFormat.format(inv.subtotal, cur)}")
        if (inv.discountAmount > 0.0) {
            sb.appendLine("Discount: -${MoneyFormat.format(inv.discountAmount, cur)}")
        }
        if (inv.taxAmount > 0.0 && profile.showTaxBreakdown) {
            sb.appendLine("Tax (${MoneyFormat.formatQuantity(inv.taxRate)}%): ${MoneyFormat.format(inv.taxAmount, cur)}")
        }
        sb.appendLine("TOTAL: ${MoneyFormat.format(inv.totalAmount, cur)}")
        sb.appendLine("Paid: ${MoneyFormat.format(inv.paidAmount, cur)} (${inv.paymentStatus})")
        val balance = max(0.0, inv.totalAmount - inv.paidAmount)
        if (balance > 0.005) {
            sb.appendLine("Balance Due: ${MoneyFormat.format(balance, cur)}")
        }
        if (details.payments.isNotEmpty()) {
            sb.appendLine("Payments:")
            details.payments.forEach { p ->
                val ch = if (p.digitalChannel.isNotBlank()) " - ${p.digitalChannel}" else ""
                val ref = if (p.referenceCode.isNotBlank()) " [${p.referenceCode}]" else ""
                sb.appendLine("  • ${p.method}$ch: ${MoneyFormat.format(p.amount, cur)}$ref")
            }
        }
        if (profile.showDigitalPayHint && profile.digitalPayHandle.isNotBlank() && balance > 0.005) {
            sb.appendLine("Pay Digitally: ${profile.digitalPayHandle}")
        }
        if (inv.notes.isNotBlank()) {
            sb.appendLine("Note: ${inv.notes}")
        }
        sb.appendLine("--------------------------------")
        if (profile.footerNote.isNotBlank()) sb.appendLine(profile.footerNote)
        sb.appendLine("================================")
        return sb.toString()
    }

    fun formatDailyReportText(
        dayLabel: String,
        businessName: String,
        currency: String,
        totalSales: Double,
        cashCollected: Double,
        digitalCollected: Double,
        pendingCredit: Double,
        invoiceCount: Int,
        topItems: List<Pair<String, Double>>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("DAILY SALES REPORT — $dayLabel")
        sb.appendLine(businessName)
        sb.appendLine("--------------------------------")
        sb.appendLine("Invoices Issued: $invoiceCount")
        sb.appendLine("Gross Sales: ${MoneyFormat.format(totalSales, currency)}")
        sb.appendLine("Cash Collected: ${MoneyFormat.format(cashCollected, currency)}")
        sb.appendLine("Digital Collected: ${MoneyFormat.format(digitalCollected, currency)}")
        sb.appendLine("Outstanding Credit: ${MoneyFormat.format(pendingCredit, currency)}")
        if (topItems.isNotEmpty()) {
            sb.appendLine("--------------------------------")
            sb.appendLine("Top Items Sold:")
            topItems.forEach { (name, revenue) ->
                sb.appendLine("  • $name: ${MoneyFormat.format(revenue, currency)}")
            }
        }
        return sb.toString()
    }
}
