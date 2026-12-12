package com.example

import com.example.data.CatalogItemEntity
import com.example.data.DraftLineItem
import com.example.data.InvoiceEntity
import com.example.data.InvoiceItemEntity
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentEntity
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalaryType
import com.example.data.ShopPinHasher
import com.example.data.ShopProfileEntity
import com.example.data.StaffMemberEntity
import com.example.data.StaffPaymentMode
import com.example.data.StaffSalaryPaymentEntity
import com.example.data.StaffWithPayments
import com.example.data.roundMoney
import com.example.util.BackupSerializer
import com.example.util.DateFormats
import com.example.util.MoneyFormat
import com.example.util.ReceiptImageGenerator
import com.example.util.ReceiptShareFormatter
import com.example.util.TradeLedgerBackupData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun moneyFormat_and_roundMoney_workCorrectly() {
        assertEquals(12.35, roundMoney(12.345), 0.0001)
        assertEquals("₹1,250.50", MoneyFormat.format(1250.5, "₹"))
        assertEquals("₹1,250.50", MoneyFormat.format(1250.5, ""))
        assertEquals("2.5", MoneyFormat.formatQuantity(2.5))
        assertEquals("3", MoneyFormat.formatQuantity(3.0))
    }

    @Test
    fun draftLineItem_calculatesLineTotal() {
        val line = DraftLineItem(
            name = "Sugar",
            quantity = 2.5,
            unitLabel = "kg",
            unitPrice = 3.20
        )
        assertEquals(8.0, line.lineTotal, 0.0001)
    }

    @Test
    fun shopPinHasher_verifiesCorrectPin_andRejectsWrongPin() {
        val salt = ShopPinHasher.generateSaltHex()
        val hash = ShopPinHasher.hashPin("4829", salt)
        assertNotEquals("4829", hash)
        assertTrue(ShopPinHasher.verifyPin("4829", salt, hash))
        assertFalse(ShopPinHasher.verifyPin("1234", salt, hash))
        assertFalse(ShopPinHasher.verifyPin("4829", "", hash))
    }

    @Test
    fun receiptShareFormatter_includesShopBrandingAndPayments() {
        val profile = ShopProfileEntity(
            businessName = "Kochi Spice Mart",
            phone = "98470-12345",
            currencySymbol = "₹",
            footerNote = "See you soon!"
        )
        val details = InvoiceWithDetails(
            invoice = InvoiceEntity(
                id = "inv_1",
                invoiceNumber = "INV-0101",
                customerName = "Ananya Nair",
                subtotal = 500.0,
                discountAmount = 50.0,
                taxRate = 10.0,
                taxAmount = 45.0,
                totalAmount = 495.0,
                paidAmount = 495.0,
                paymentStatus = PaymentStatus.PAID,
                primaryMethod = PaymentMethod.DIGITAL,
                headerTitle = "CASH RECEIPT",
                dayKey = DateFormats.todayKey()
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = "inv_1",
                    name = "Cooking Oil 2L",
                    quantity = 1.0,
                    unitLabel = "bottle",
                    unitPrice = 500.0,
                    lineTotal = 500.0
                )
            ),
            payments = listOf(
                PaymentEntity(
                    invoiceId = "inv_1",
                    amount = 495.0,
                    method = PaymentMethod.DIGITAL,
                    digitalChannel = "UPI",
                    referenceCode = "UPI-4412",
                    dayKey = DateFormats.todayKey()
                )
            )
        )

        val receipt = ReceiptShareFormatter.formatInvoiceText(details, profile)
        assertTrue(receipt.contains("KOCHI SPICE MART"))
        assertTrue(receipt.contains("CASH RECEIPT: INV-0101"))
        assertTrue(receipt.contains("UPI"))
        assertTrue(receipt.contains("UPI-4412"))
        assertTrue(receipt.contains("₹495.00"))
        assertTrue(receipt.contains("See you soon!"))
    }

    @Test
    fun staffPeriodKeys_formatDayAndMonthConsistently() {
        val sampleMillis = 1797000000000L // Dec 2026
        val dayKey = DateFormats.dayKeyFromMillis(sampleMillis)
        val monthKey = DateFormats.monthKeyFromMillis(sampleMillis)
        assertEquals(10, dayKey.length)
        assertEquals(7, monthKey.length)
        assertTrue(dayKey.startsWith(monthKey))
    }

    @Test
    fun backupSerializer_jsonRoundTrip_and_csvExports_preserveData() {
        val today = DateFormats.todayKey()
        val month = DateFormats.currentMonthKey()
        val backup = TradeLedgerBackupData(
            exportedAt = 1797000000000L,
            shopProfile = ShopProfileEntity(
                businessName = "Malabar Traders",
                currencySymbol = "₹",
                digitalPayHandle = "malabar@upi"
            ),
            catalogItems = listOf(
                CatalogItemEntity(id = "cat_7", name = "Cardamom, Green", unitPrice = 420.0, unitLabel = "kg")
            ),
            invoices = listOf(
                InvoiceWithDetails(
                    invoice = InvoiceEntity(
                        id = "inv_3",
                        invoiceNumber = "INV-0105",
                        customerName = "Ravi \"Jr\"",
                        subtotal = 420.0,
                        totalAmount = 420.0,
                        paidAmount = 420.0,
                        paymentStatus = PaymentStatus.PAID,
                        primaryMethod = PaymentMethod.DIGITAL,
                        dayKey = today
                    ),
                    items = listOf(
                        InvoiceItemEntity(
                            invoiceId = "inv_3",
                            catalogItemId = "cat_7",
                            name = "Cardamom, Green",
                            quantity = 1.0,
                            unitLabel = "kg",
                            unitPrice = 420.0,
                            lineTotal = 420.0
                        )
                    ),
                    payments = listOf(
                        PaymentEntity(
                            invoiceId = "inv_3",
                            amount = 420.0,
                            method = PaymentMethod.DIGITAL,
                            digitalChannel = "UPI",
                            dayKey = today
                        )
                    )
                )
            ),
            staffWithPayments = listOf(
                StaffWithPayments(
                    staff = StaffMemberEntity(
                        id = "staff_2",
                        name = "Suresh",
                        role = "Helper",
                        salaryType = SalaryType.MONTHLY,
                        salaryAmount = 12000.0
                    ),
                    payments = listOf(
                        StaffSalaryPaymentEntity(
                            staffId = "staff_2",
                            amount = 6000.0,
                            paymentMode = StaffPaymentMode.UPI,
                            note = "Advance",
                            periodKey = month
                        )
                    )
                )
            )
        )

        val json = BackupSerializer.toJsonString(backup)
        val restored = BackupSerializer.parseJsonString(json)
        assertEquals("Malabar Traders", restored.shopProfile.businessName)
        assertEquals("₹", restored.shopProfile.currencySymbol)
        assertEquals(1, restored.catalogItems.size)
        assertEquals("cat_7", restored.catalogItems.first().id)
        assertEquals("Cardamom, Green", restored.catalogItems.first().name)
        assertEquals(1, restored.invoices.size)
        assertEquals("INV-0105", restored.invoices.first().invoice.invoiceNumber)
        assertEquals("cat_7", restored.invoices.first().items.first().catalogItemId)
        assertEquals(1, restored.staffWithPayments.size)
        assertEquals(6000.0, restored.staffWithPayments.first().payments.first().amount, 0.001)

        val salesCsv = BackupSerializer.toSalesCsv(backup.invoices)
        assertTrue(salesCsv.contains("Invoice Number,Date,Customer Name"))
        assertTrue(salesCsv.contains("\"Ravi \"\"Jr\"\"\""))
        assertTrue(salesCsv.contains("INV-0105"))

        val salaryCsv = BackupSerializer.toStaffSalaryCsv(backup.staffWithPayments)
        assertTrue(salaryCsv.contains("Staff Name,Role,Salary Type"))
        assertTrue(salaryCsv.contains("Suresh,Helper,MONTHLY,12000.00"))
        assertTrue(salaryCsv.contains("6000.00,UPI"))
    }

    @Test
    fun receiptImageGenerator_formatsStatusModeAndFilename() {
        assertEquals("PAID", ReceiptImageGenerator.paymentStatusLabel(PaymentStatus.PAID))
        assertEquals("PARTIAL", ReceiptImageGenerator.paymentStatusLabel(PaymentStatus.PARTIAL))
        assertEquals("PENDING", ReceiptImageGenerator.paymentStatusLabel(PaymentStatus.UNPAID))

        assertEquals("TradeLedger_INV-0205.png", ReceiptImageGenerator.suggestedFileName("INV-0205"))
        assertEquals("TradeLedger_INV_02_05.png", ReceiptImageGenerator.suggestedFileName("INV 02/05"))

        val cashDetails = InvoiceWithDetails(
            invoice = InvoiceEntity(
                id = "i1",
                invoiceNumber = "INV-1",
                primaryMethod = PaymentMethod.CASH,
                paymentStatus = PaymentStatus.PAID
            ),
            items = emptyList(),
            payments = listOf(
                PaymentEntity(invoiceId = "i1", amount = 100.0, method = PaymentMethod.CASH)
            )
        )
        assertEquals("Cash", ReceiptImageGenerator.paymentModeSummary(cashDetails))

        val mixedDetails = InvoiceWithDetails(
            invoice = InvoiceEntity(
                id = "i2",
                invoiceNumber = "INV-2",
                primaryMethod = PaymentMethod.MIXED,
                paymentStatus = PaymentStatus.PARTIAL
            ),
            items = emptyList(),
            payments = listOf(
                PaymentEntity(invoiceId = "i2", amount = 100.0, method = PaymentMethod.CASH),
                PaymentEntity(invoiceId = "i2", amount = 250.0, method = PaymentMethod.DIGITAL, digitalChannel = "UPI")
            )
        )
        assertEquals("Cash + UPI", ReceiptImageGenerator.paymentModeSummary(mixedDetails))

        val unpaidUpiDetails = InvoiceWithDetails(
            invoice = InvoiceEntity(
                id = "i3",
                invoiceNumber = "INV-3",
                primaryMethod = PaymentMethod.DIGITAL,
                paymentStatus = PaymentStatus.UNPAID
            ),
            items = emptyList(),
            payments = emptyList()
        )
        assertEquals("UPI", ReceiptImageGenerator.paymentModeSummary(unpaidUpiDetails))
    }
}
