package com.example.util

import com.example.data.CatalogItemEntity
import com.example.data.InvoiceEntity
import com.example.data.InvoiceItemEntity
import com.example.data.InvoiceTheme
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentEntity
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalaryType
import com.example.data.ShopProfileEntity
import com.example.data.StaffMemberEntity
import com.example.data.StaffPaymentMode
import com.example.data.StaffSalaryPaymentEntity
import com.example.data.StaffWithPayments
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.util.Locale
import kotlin.math.max

data class TradeLedgerBackupData(
    val exportedAt: Long,
    val shopProfile: ShopProfileEntity,
    val catalogItems: List<CatalogItemEntity>,
    val invoices: List<InvoiceWithDetails>,
    val staffWithPayments: List<StaffWithPayments>
)

@JsonClass(generateAdapter = true)
internal data class BackupEnvelopeDto(
    val app: String = "",
    val schemaVersion: Int = 2,
    val exportedAt: Long = 0L,
    val shopProfile: BackupShopProfileDto = BackupShopProfileDto(),
    val catalogItems: List<BackupCatalogItemDto> = emptyList(),
    val invoices: List<BackupInvoiceDto> = emptyList(),
    val staffMembers: List<BackupStaffMemberDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class BackupShopProfileDto(
    val businessName: String = "My Local Shop",
    val tagline: String = "",
    val address: String = "",
    val phone: String = "",
    val taxIdLabel: String = "Tax / GST ID",
    val taxIdValue: String = "",
    val currencySymbol: String = "₹",
    val defaultTaxRate: Double = 0.0,
    val invoicePrefix: String = "INV-",
    val nextInvoiceSequence: Int = 101,
    val footerNote: String = "",
    val accentTemplate: String = InvoiceTheme.EMERALD,
    val showTaxBreakdown: Boolean = true,
    val showDigitalPayHint: Boolean = true,
    val digitalPayHandle: String = ""
)

@JsonClass(generateAdapter = true)
internal data class BackupCatalogItemDto(
    val id: String = "",
    val name: String = "",
    val sku: String = "",
    val unitPrice: Double = 0.0,
    val unitLabel: String = "pcs",
    val category: String = "General",
    val stockQty: Double = 0.0,
    val updatedAt: Long = 0L
)

@JsonClass(generateAdapter = true)
internal data class BackupInvoiceDto(
    val invoiceNumber: String = "",
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val discountIsPercent: Boolean = false,
    val discountInput: Double = 0.0,
    val taxRate: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID,
    val primaryMethod: String = PaymentMethod.CASH,
    val notes: String = "",
    val headerTitle: String = "INVOICE",
    val accentTheme: String = InvoiceTheme.EMERALD,
    val showBusinessPhone: Boolean = true,
    val showTaxId: Boolean = true,
    val createdAt: Long = 0L,
    val dayKey: String = "",
    val items: List<BackupInvoiceItemDto> = emptyList(),
    val payments: List<BackupPaymentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class BackupInvoiceItemDto(
    val catalogItemId: String? = null,
    val name: String = "",
    val quantity: Double = 1.0,
    val unitLabel: String = "pcs",
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0
)

@JsonClass(generateAdapter = true)
internal data class BackupPaymentDto(
    val amount: Double = 0.0,
    val method: String = PaymentMethod.CASH,
    val digitalChannel: String = "",
    val referenceCode: String = "",
    val recordedAt: Long = 0L,
    val dayKey: String = ""
)

@JsonClass(generateAdapter = true)
internal data class BackupStaffMemberDto(
    val name: String = "",
    val role: String = "Staff",
    val salaryType: String = SalaryType.MONTHLY,
    val salaryAmount: Double = 0.0,
    val createdAt: Long = 0L,
    val payments: List<BackupStaffPaymentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class BackupStaffPaymentDto(
    val amount: Double = 0.0,
    val paymentMode: String = StaffPaymentMode.CASH,
    val note: String = "",
    val periodKey: String = "",
    val paidAt: Long = 0L
)

object BackupSerializer {

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val envelopeAdapter by lazy {
        moshi.adapter(BackupEnvelopeDto::class.java).indent("  ")
    }

    fun toJsonString(backup: TradeLedgerBackupData): String {
        val p = backup.shopProfile
        val envelope = BackupEnvelopeDto(
            app = "TradeLedger",
            schemaVersion = 2,
            exportedAt = backup.exportedAt,
            shopProfile = BackupShopProfileDto(
                businessName = p.businessName,
                tagline = p.tagline,
                address = p.address,
                phone = p.phone,
                taxIdLabel = p.taxIdLabel,
                taxIdValue = p.taxIdValue,
                currencySymbol = p.currencySymbol,
                defaultTaxRate = p.defaultTaxRate,
                invoicePrefix = p.invoicePrefix,
                nextInvoiceSequence = p.nextInvoiceSequence,
                footerNote = p.footerNote,
                accentTemplate = p.accentTemplate,
                showTaxBreakdown = p.showTaxBreakdown,
                showDigitalPayHint = p.showDigitalPayHint,
                digitalPayHandle = p.digitalPayHandle
            ),
            catalogItems = backup.catalogItems.map { c ->
                BackupCatalogItemDto(
                    id = c.id,
                    name = c.name,
                    sku = c.sku,
                    unitPrice = c.unitPrice,
                    unitLabel = c.unitLabel,
                    category = c.category,
                    stockQty = c.stockQty,
                    updatedAt = c.updatedAtMillis
                )
            },
            invoices = backup.invoices.map { details ->
                val inv = details.invoice
                BackupInvoiceDto(
                    invoiceNumber = inv.invoiceNumber,
                    customerName = inv.customerName,
                    customerPhone = inv.customerPhone,
                    subtotal = inv.subtotal,
                    discountAmount = inv.discountAmount,
                    discountIsPercent = inv.discountIsPercent,
                    discountInput = inv.discountInput,
                    taxRate = inv.taxRate,
                    taxAmount = inv.taxAmount,
                    totalAmount = inv.totalAmount,
                    paidAmount = inv.paidAmount,
                    paymentStatus = inv.paymentStatus,
                    primaryMethod = inv.primaryMethod,
                    notes = inv.notes,
                    headerTitle = inv.headerTitle,
                    accentTheme = inv.accentTheme,
                    showBusinessPhone = inv.showBusinessPhone,
                    showTaxId = inv.showTaxId,
                    createdAt = inv.createdAtMillis,
                    dayKey = inv.dayKey,
                    items = details.items.map { item ->
                        BackupInvoiceItemDto(
                            catalogItemId = item.catalogItemId,
                            name = item.name,
                            quantity = item.quantity,
                            unitLabel = item.unitLabel,
                            unitPrice = item.unitPrice,
                            lineTotal = item.lineTotal
                        )
                    },
                    payments = details.payments.map { pay ->
                        BackupPaymentDto(
                            amount = pay.amount,
                            method = pay.method,
                            digitalChannel = pay.digitalChannel,
                            referenceCode = pay.referenceCode,
                            recordedAt = pay.recordedAtMillis,
                            dayKey = pay.dayKey
                        )
                    }
                )
            },
            staffMembers = backup.staffWithPayments.map { st ->
                val s = st.staff
                BackupStaffMemberDto(
                    name = s.name,
                    role = s.role,
                    salaryType = s.salaryType,
                    salaryAmount = s.salaryAmount,
                    createdAt = s.createdAtMillis,
                    payments = st.payments.map { sp ->
                        BackupStaffPaymentDto(
                            amount = sp.amount,
                            paymentMode = sp.paymentMode,
                            note = sp.note,
                            periodKey = sp.periodKey,
                            paidAt = sp.paidAtMillis
                        )
                    }
                )
            }
        )
        return envelopeAdapter.toJson(envelope)
    }

    fun parseJsonString(jsonText: String): TradeLedgerBackupData {
        val dto = envelopeAdapter.fromJson(jsonText)
            ?: throw IllegalArgumentException("This file is not a valid TradeLedger backup.")
        if (dto.app != "TradeLedger") {
            throw IllegalArgumentException("This file is not a valid TradeLedger backup.")
        }

        val now = System.currentTimeMillis()
        val p = dto.shopProfile
        val shopProfile = ShopProfileEntity(
            businessName = p.businessName.ifBlank { "My Local Shop" },
            tagline = p.tagline,
            address = p.address,
            phone = p.phone,
            taxIdLabel = p.taxIdLabel.ifBlank { "Tax / GST ID" },
            taxIdValue = p.taxIdValue,
            currencySymbol = p.currencySymbol.ifBlank { "₹" },
            defaultTaxRate = p.defaultTaxRate,
            invoicePrefix = p.invoicePrefix.ifBlank { "INV-" },
            nextInvoiceSequence = p.nextInvoiceSequence.coerceAtLeast(1),
            footerNote = p.footerNote,
            accentTemplate = p.accentTemplate,
            showTaxBreakdown = p.showTaxBreakdown,
            showDigitalPayHint = p.showDigitalPayHint,
            digitalPayHandle = p.digitalPayHandle
        )

        val catalogItems = dto.catalogItems.mapNotNull { c ->
            val name = c.name.trim()
            if (name.isEmpty()) null
            else CatalogItemEntity(
                id = c.id,
                name = name,
                sku = c.sku,
                unitPrice = c.unitPrice,
                unitLabel = c.unitLabel.ifBlank { "pcs" },
                category = c.category.ifBlank { "General" },
                stockQty = c.stockQty
            )
        }

        val invoices = dto.invoices.mapIndexed { idx, invDto ->
            val createdAtMillis = if (invDto.createdAt > 0L) invDto.createdAt else now
            val dayKey = invDto.dayKey.ifBlank { DateFormats.dayKeyFromMillis(createdAtMillis) }
            val invoice = InvoiceEntity(
                invoiceNumber = invDto.invoiceNumber.ifBlank { "INV-${100 + idx}" },
                customerName = invDto.customerName.ifBlank { "Walk-in Customer" },
                customerPhone = invDto.customerPhone,
                subtotal = invDto.subtotal,
                discountAmount = invDto.discountAmount,
                discountIsPercent = invDto.discountIsPercent,
                discountInput = invDto.discountInput,
                taxRate = invDto.taxRate,
                taxAmount = invDto.taxAmount,
                totalAmount = invDto.totalAmount,
                paidAmount = invDto.paidAmount,
                paymentStatus = invDto.paymentStatus,
                primaryMethod = invDto.primaryMethod,
                notes = invDto.notes,
                headerTitle = invDto.headerTitle.ifBlank { "INVOICE" },
                accentTheme = invDto.accentTheme,
                showBusinessPhone = invDto.showBusinessPhone,
                showTaxId = invDto.showTaxId,
                createdAtMillis = createdAtMillis,
                dayKey = dayKey
            )
            val items = invDto.items.map { itDto ->
                InvoiceItemEntity(
                    invoiceId = "",
                    catalogItemId = itDto.catalogItemId?.takeIf { it.isNotBlank() },
                    name = itDto.name.ifBlank { "Item" },
                    quantity = itDto.quantity,
                    unitLabel = itDto.unitLabel.ifBlank { "pcs" },
                    unitPrice = itDto.unitPrice,
                    lineTotal = itDto.lineTotal
                )
            }
            val payments = invDto.payments.map { pDto ->
                val recordedAtMillis = if (pDto.recordedAt > 0L) pDto.recordedAt else createdAtMillis
                PaymentEntity(
                    invoiceId = "",
                    amount = pDto.amount,
                    method = pDto.method,
                    digitalChannel = pDto.digitalChannel,
                    referenceCode = pDto.referenceCode,
                    recordedAtMillis = recordedAtMillis,
                    dayKey = pDto.dayKey.ifBlank { DateFormats.dayKeyFromMillis(recordedAtMillis) }
                )
            }
            InvoiceWithDetails(invoice = invoice, items = items, payments = payments)
        }

        val staffList = dto.staffMembers.mapNotNull { stDto ->
            val name = stDto.name.trim()
            if (name.isEmpty()) null
            else {
                val staff = StaffMemberEntity(
                    name = name,
                    role = stDto.role.ifBlank { "Staff" },
                    salaryType = stDto.salaryType,
                    salaryAmount = stDto.salaryAmount,
                    createdAtMillis = if (stDto.createdAt > 0L) stDto.createdAt else now
                )
                val payments = stDto.payments.map { spDto ->
                    val paidAtMillis = if (spDto.paidAt > 0L) spDto.paidAt else now
                    val fallbackPeriod = if (staff.salaryType == SalaryType.DAILY) {
                        DateFormats.dayKeyFromMillis(paidAtMillis)
                    } else {
                        DateFormats.monthKeyFromMillis(paidAtMillis)
                    }
                    StaffSalaryPaymentEntity(
                        staffId = "",
                        amount = spDto.amount,
                        paymentMode = spDto.paymentMode,
                        note = spDto.note,
                        periodKey = spDto.periodKey.ifBlank { fallbackPeriod },
                        paidAtMillis = paidAtMillis
                    )
                }
                StaffWithPayments(staff = staff, payments = payments)
            }
        }

        return TradeLedgerBackupData(
            exportedAt = if (dto.exportedAt > 0L) dto.exportedAt else now,
            shopProfile = shopProfile,
            catalogItems = catalogItems,
            invoices = invoices,
            staffWithPayments = staffList
        )
    }

    fun toSalesCsv(invoices: List<InvoiceWithDetails>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Invoice Number,Date,Customer Name,Customer Phone,Items Summary,Subtotal,Discount,Tax,Total Amount,Paid Amount,Balance Due,Payment Status,Payment Method,Notes"
        )
        invoices.forEach { details ->
            val inv = details.invoice
            val balance = max(0.0, inv.totalAmount - inv.paidAmount)
            val itemsSummary = details.items.joinToString(" | ") { item ->
                "${item.name} (${MoneyFormat.formatQuantity(item.quantity)} ${item.unitLabel})"
            }
            sb.appendLine(
                listOf(
                    inv.invoiceNumber,
                    DateFormats.formatDateTime(inv.createdAtMillis),
                    inv.customerName,
                    inv.customerPhone,
                    itemsSummary,
                    String.format(Locale.US, "%.2f", inv.subtotal),
                    String.format(Locale.US, "%.2f", inv.discountAmount),
                    String.format(Locale.US, "%.2f", inv.taxAmount),
                    String.format(Locale.US, "%.2f", inv.totalAmount),
                    String.format(Locale.US, "%.2f", inv.paidAmount),
                    String.format(Locale.US, "%.2f", balance),
                    inv.paymentStatus,
                    inv.primaryMethod,
                    inv.notes
                ).joinToString(",") { csvCell(it) }
            )
        }
        return sb.toString()
    }

    fun toStaffSalaryCsv(staffWithPayments: List<StaffWithPayments>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Staff Name,Role,Salary Type,Base Salary,Period,Amount Paid,Payment Mode,Payment Date,Note"
        )
        staffWithPayments.forEach { entry ->
            val s = entry.staff
            val baseStr = String.format(Locale.US, "%.2f", s.salaryAmount)
            if (entry.payments.isEmpty()) {
                sb.appendLine(
                    listOf(
                        s.name,
                        s.role,
                        s.salaryType,
                        baseStr,
                        if (s.salaryType == SalaryType.DAILY) DateFormats.todayKey() else DateFormats.currentMonthKey(),
                        "0.00",
                        "PENDING",
                        "",
                        "No payments recorded"
                    ).joinToString(",") { csvCell(it) }
                )
            } else {
                entry.payments.sortedByDescending { it.paidAtMillis }.forEach { pay ->
                    sb.appendLine(
                        listOf(
                            s.name,
                            s.role,
                            s.salaryType,
                            baseStr,
                            pay.periodKey,
                            String.format(Locale.US, "%.2f", pay.amount),
                            pay.paymentMode,
                            DateFormats.formatDateTime(pay.paidAtMillis),
                            pay.note
                        ).joinToString(",") { csvCell(it) }
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
