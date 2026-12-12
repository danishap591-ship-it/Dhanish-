package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object PaymentMethod {
    const val CASH = "CASH"
    const val DIGITAL = "DIGITAL"
    const val CREDIT = "CREDIT"
    const val MIXED = "MIXED"
}

object PaymentStatus {
    const val PAID = "PAID"
    const val PARTIAL = "PARTIAL"
    const val UNPAID = "UNPAID"
}

object InvoiceTheme {
    const val EMERALD = "EMERALD"
    const val AMBER = "AMBER"
    const val SLATE = "SLATE"
    const val CLASSIC = "CLASSIC"
}

@Keep
@IgnoreExtraProperties
data class ShopProfileEntity(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val businessName: String = "My Local Shop",
    val tagline: String = "Quality Goods & Fair Prices",
    val address: String = "",
    val phone: String = "",
    val taxIdLabel: String = "Tax / GST ID",
    val taxIdValue: String = "",
    val currencySymbol: String = "₹",
    val defaultTaxRate: Double = 0.0,
    val invoicePrefix: String = "INV-",
    val nextInvoiceSequence: Int = 101,
    val footerNote: String = "Thank you for supporting our local business!",
    val accentTemplate: String = InvoiceTheme.EMERALD,
    val showTaxBreakdown: Boolean = true,
    val showDigitalPayHint: Boolean = true,
    val digitalPayHandle: String = "",
    val accessPinHash: String = "",
    val accessPinSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasAccessPin: Boolean get() = accessPinHash.isNotBlank() && accessPinSalt.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class CatalogItemEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val name: String = "",
    val sku: String = "",
    val unitPrice: Double = 0.0,
    val unitLabel: String = "pcs",
    val category: String = "General",
    val stockQty: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val updatedAtMillis: Long get() = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class InvoiceEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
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
    val createdAtMillis: Long = System.currentTimeMillis(),
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceItemEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val invoiceId: String = "",
    val catalogItemId: String? = null,
    val name: String = "",
    val quantity: Double = 1.0,
    val unitLabel: String = "pcs",
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val invoiceId: String = "",
    val amount: Double = 0.0,
    val method: String = PaymentMethod.CASH,
    val digitalChannel: String = "",
    val referenceCode: String = "",
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class InvoiceWithDetails(
    val invoice: InvoiceEntity,
    val items: List<InvoiceItemEntity>,
    val payments: List<PaymentEntity>
)

object SalaryType {
    const val DAILY = "DAILY"
    const val MONTHLY = "MONTHLY"
}

object StaffPaymentMode {
    const val CASH = "CASH"
    const val UPI = "UPI"
}

@Keep
@IgnoreExtraProperties
data class StaffMemberEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val name: String = "",
    val role: String = "Staff",
    val salaryType: String = SalaryType.MONTHLY,
    val salaryAmount: Double = 0.0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffSalaryPaymentEntity(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val staffId: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = StaffPaymentMode.CASH,
    val note: String = "",
    val periodKey: String = "",
    val paidAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class StaffWithPayments(
    val staff: StaffMemberEntity,
    val payments: List<StaffSalaryPaymentEntity>
)
