package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.InvoiceTheme
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.ShopProfileEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ReceiptImageGenerator {

    private const val RECEIPT_WIDTH_PX = 1080
    private const val OUTER_MARGIN = 36f
    private const val CARD_PADDING = 48f

    fun paymentStatusLabel(status: String): String = when (status) {
        PaymentStatus.PAID -> "PAID"
        PaymentStatus.PARTIAL -> "PARTIAL"
        PaymentStatus.UNPAID -> "PENDING"
        else -> status.ifBlank { "PENDING" }
    }

    fun paymentModeSummary(details: InvoiceWithDetails): String {
        val inv = details.invoice
        if (details.payments.isNotEmpty()) {
            val modes = details.payments.map { payment ->
                when (payment.method) {
                    PaymentMethod.DIGITAL -> {
                        val ch = payment.digitalChannel.trim()
                        if (ch.isNotBlank()) ch else "UPI"
                    }
                    PaymentMethod.CASH -> "Cash"
                    else -> payment.method
                }
            }.distinct()
            return modes.joinToString(" + ")
        }
        return when (inv.primaryMethod) {
            PaymentMethod.CASH -> "Cash"
            PaymentMethod.DIGITAL -> "UPI"
            PaymentMethod.CREDIT -> "Credit (Pending)"
            PaymentMethod.MIXED -> "Cash + UPI"
            else -> inv.primaryMethod.ifBlank { "Cash" }
        }
    }

    fun suggestedFileName(invoiceNumber: String): String {
        val safeNumber = invoiceNumber
            .trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .ifBlank { "receipt" }
        return "TradeLedger_${safeNumber}.png"
    }

    fun renderReceiptBitmap(
        details: InvoiceWithDetails,
        profile: ShopProfileEntity
    ): Bitmap {
        val inv = details.invoice
        val currency = profile.currencySymbol.ifBlank { "₹" }
        val accentColor = accentColorInt(inv.accentTheme)
        val statusColor = statusBadgeColorInt(inv.paymentStatus)
        val statusBgColor = statusBadgeBgInt(inv.paymentStatus)

        val contentWidth = RECEIPT_WIDTH_PX - (OUTER_MARGIN * 2f) - (CARD_PADDING * 2f)
        val headerContentWidth = (RECEIPT_WIDTH_PX - (OUTER_MARGIN * 2f) - (CARD_PADDING * 2f)).toInt()

        // Paints
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFF2EE") }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8DFD8")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5CC")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        val solidDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3E8E2")
            strokeWidth = 2f
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F7F4")
        }
        val summaryHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F7F4")
        }
        val upiHintBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF5FF")
        }
        val statusPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusBgColor }

        val whiteLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val shopTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val statusTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = statusColor
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val sectionLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64746B")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18221D")
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A3630")
            textSize = 25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6860")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18221D")
            textSize = 25f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val monoBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18221D")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val grandTotalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val grandTotalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val duePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val upiHintTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E40AF")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6860")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        val brandStampPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A968E")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        // Pre-build wrapping StaticLayouts so height is exact
        val shopNameLayout = buildStaticLayout(profile.businessName.ifBlank { "My Shop" }, shopTitlePaint, headerContentWidth)
        val headerDetailsLines = buildList {
            if (profile.tagline.isNotBlank()) add(profile.tagline)
            if (profile.address.isNotBlank()) add(profile.address)
            if (inv.showBusinessPhone && profile.phone.isNotBlank()) add("Tel: ${profile.phone}")
            if (inv.showTaxId && profile.taxIdValue.isNotBlank()) add("${profile.taxIdLabel}: ${profile.taxIdValue}")
        }
        val headerDetailLayouts = headerDetailsLines.map { buildStaticLayout(it, headerSubPaint, headerContentWidth) }

        val customerBlockWidth = (contentWidth * 0.52f).toInt()
        val invoiceMetaWidth = (contentWidth * 0.44f).toInt()
        val customerNameLayout = buildStaticLayout(inv.customerName.ifBlank { "Walk-in Customer" }, bodyBoldPaint, customerBlockWidth)
        val customerPhoneLayout = if (inv.customerPhone.isNotBlank()) {
            buildStaticLayout(inv.customerPhone, mutedPaint, customerBlockWidth)
        } else null
        val invoiceDateText = DateFormats.formatDateTime(inv.createdAtMillis)
        val invoiceDateLayout = buildStaticLayout(invoiceDateText, mutedPaint, invoiceMetaWidth, Layout.Alignment.ALIGN_OPPOSITE)

        val itemColWidth = (contentWidth * 0.44f).toInt()
        val itemRowLayouts = details.items.map { item ->
            val nameLayout = buildStaticLayout(item.name, bodyBoldPaint, itemColWidth)
            val qtyStr = "${MoneyFormat.formatQuantity(item.quantity)} ${item.unitLabel}"
            val priceStr = MoneyFormat.format(item.unitPrice, currency)
            val totalStr = MoneyFormat.format(item.lineTotal, currency)
            ItemRenderRow(nameLayout, qtyStr, priceStr, totalStr)
        }

        val balanceDue = max(0.0, inv.totalAmount - inv.paidAmount)
        val paymentModeText = paymentModeSummary(details)
        val statusText = paymentStatusLabel(inv.paymentStatus)
        val modeLayout = buildStaticLayout("Mode: $paymentModeText", bodyPaint, contentWidth.toInt())

        val digitalHintText = if (profile.showDigitalPayHint && profile.digitalPayHandle.isNotBlank() && balanceDue > 0.005) {
            "Pay via UPI: ${profile.digitalPayHandle}"
        } else null
        val digitalHintLayout = digitalHintText?.let {
            buildStaticLayout(it, upiHintTextPaint, (contentWidth - 36f).toInt())
        }

        val notesLayout = if (inv.notes.isNotBlank()) {
            buildStaticLayout("Note: ${inv.notes}", mutedPaint, contentWidth.toInt())
        } else null
        val footerLayout = if (profile.footerNote.isNotBlank()) {
            buildStaticLayout(profile.footerNote, footerPaint, contentWidth.toInt(), Layout.Alignment.ALIGN_CENTER)
        } else null

        // Calculate exact height
        val headerHeight = 40f + 36f + 14f + shopNameLayout.height +
            headerDetailLayouts.sumOf { it.height + 6 } + 36f

        val metaBlockHeight = max(
            30f + customerNameLayout.height + (customerPhoneLayout?.let { it.height + 4 } ?: 0),
            42f + invoiceDateLayout.height
        )

        val itemsBlockHeight = if (itemRowLayouts.isEmpty()) {
            64f
        } else {
            itemRowLayouts.sumOf { row ->
                max(row.nameLayout.height, 36) + 26
            }.toFloat()
        }

        var totalsHeight = 44f // Subtotal
        if (inv.discountAmount > 0.0) totalsHeight += 42f
        if (inv.taxAmount > 0.0 && profile.showTaxBreakdown) totalsHeight += 42f
        totalsHeight += 20f + 78f + 18f // Grand Total highlighted row + spacing
        totalsHeight += 44f // Amount Paid
        if (balanceDue > 0.005) totalsHeight += 44f

        val paymentInfoHeight = 36f + modeLayout.height + 24f +
            (if (details.payments.isNotEmpty()) details.payments.size * 34f + 10f else 0f) +
            (digitalHintLayout?.let { it.height + 40f } ?: 0f)

        val footerHeight = (notesLayout?.let { it.height + 20f } ?: 0f) +
            (footerLayout?.let { it.height + 24f } ?: 0f) + 52f

        val cardHeight = headerHeight +
            30f + metaBlockHeight + 28f +
            24f + 50f + itemsBlockHeight + 24f +
            totalsHeight + 24f +
            paymentInfoHeight +
            footerHeight

        val totalHeight = (OUTER_MARGIN * 2f + cardHeight).roundToInt().coerceAtLeast(640)

        val bitmap = Bitmap.createBitmap(RECEIPT_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw outer background
        canvas.drawRect(0f, 0f, RECEIPT_WIDTH_PX.toFloat(), totalHeight.toFloat(), bgPaint)

        // Draw white receipt card
        val cardLeft = OUTER_MARGIN
        val cardRight = RECEIPT_WIDTH_PX - OUTER_MARGIN
        val cardTop = OUTER_MARGIN
        val cardBottom = totalHeight - OUTER_MARGIN
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardBorderPaint)

        val contentLeft = cardLeft + CARD_PADDING
        val contentRight = cardRight - CARD_PADDING

        // Draw header banner (rounded top corners matching card)
        canvas.save()
        val headerPath = android.graphics.Path().apply {
            val radii = floatArrayOf(28f, 28f, 28f, 28f, 0f, 0f, 0f, 0f)
            addRoundRect(RectF(cardLeft, cardTop, cardRight, cardTop + headerHeight), radii, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(headerPath)
        canvas.drawRect(cardLeft, cardTop, cardRight, cardTop + headerHeight, headerPaint)
        canvas.restore()

        // Header content
        var cursorY = cardTop + 36f
        canvas.drawText(inv.headerTitle.uppercase(), contentLeft, cursorY + 24f, whiteLabelPaint)

        // Status pill on top right of header
        val pillTextWidth = statusTextPaint.measureText(statusText)
        val pillWidth = pillTextWidth + 36f
        val pillHeight = 40f
        val pillRect = RectF(contentRight - pillWidth, cursorY - 4f, contentRight, cursorY + pillHeight - 4f)
        canvas.drawRoundRect(pillRect, 20f, 20f, statusPillPaint)
        canvas.drawText(
            statusText,
            pillRect.left + 18f,
            pillRect.top + 27f,
            statusTextPaint
        )

        cursorY += 46f
        drawStaticLayout(canvas, shopNameLayout, contentLeft, cursorY)
        cursorY += shopNameLayout.height + 10f

        headerDetailLayouts.forEach { layout ->
            drawStaticLayout(canvas, layout, contentLeft, cursorY)
            cursorY += layout.height + 6f
        }

        // Metadata section: BILL TO | INVOICE NO & DATE
        cursorY = cardTop + headerHeight + 30f
        val metaTop = cursorY
        canvas.drawText("BILL TO", contentLeft, cursorY + 18f, sectionLabelPaint)
        var leftMetaY = cursorY + 32f
        drawStaticLayout(canvas, customerNameLayout, contentLeft, leftMetaY)
        leftMetaY += customerNameLayout.height + 4f
        customerPhoneLayout?.let {
            drawStaticLayout(canvas, it, contentLeft, leftMetaY)
            leftMetaY += it.height
        }

        val invNumWidth = bodyBoldPaint.measureText(inv.invoiceNumber)
        canvas.drawText(inv.invoiceNumber, contentRight - invNumWidth, metaTop + 26f, bodyBoldPaint)
        drawStaticLayout(canvas, invoiceDateLayout, contentRight - invoiceMetaWidth, metaTop + 38f)

        cursorY = metaTop + metaBlockHeight + 24f
        canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, dividerPaint)
        cursorY += 24f

        // Itemized table header
        val tableHeaderRect = RectF(contentLeft - 10f, cursorY, contentRight + 10f, cursorY + 44f)
        canvas.drawRoundRect(tableHeaderRect, 10f, 10f, tableHeaderBgPaint)
        val colQtyRight = contentLeft + contentWidth * 0.62f
        val colPriceRight = contentLeft + contentWidth * 0.80f
        val colTotalRight = contentRight

        canvas.drawText("ITEM", contentLeft + 4f, cursorY + 29f, sectionLabelPaint)
        drawRightAlignedText(canvas, "QTY", colQtyRight, cursorY + 29f, sectionLabelPaint)
        drawRightAlignedText(canvas, "PRICE", colPriceRight, cursorY + 29f, sectionLabelPaint)
        drawRightAlignedText(canvas, "TOTAL", colTotalRight - 4f, cursorY + 29f, sectionLabelPaint)
        cursorY += 54f

        // Itemized rows
        if (itemRowLayouts.isEmpty()) {
            canvas.drawText("No line items", contentLeft, cursorY + 26f, mutedPaint)
            cursorY += 54f
        } else {
            itemRowLayouts.forEachIndexed { idx, row ->
                val rowTop = cursorY
                drawStaticLayout(canvas, row.nameLayout, contentLeft + 4f, rowTop)
                drawRightAlignedText(canvas, row.qtyText, colQtyRight, rowTop + 24f, mutedPaint)
                drawRightAlignedText(canvas, row.priceText, colPriceRight, rowTop + 24f, monoPaint)
                drawRightAlignedText(canvas, row.totalText, colTotalRight - 4f, rowTop + 24f, monoBoldPaint)

                val rowH = max(row.nameLayout.height.toFloat(), 36f)
                cursorY += rowH + 14f
                if (idx < itemRowLayouts.lastIndex) {
                    canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, solidDividerPaint)
                }
                cursorY += 12f
            }
        }

        cursorY += 8f
        canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, dividerPaint)
        cursorY += 26f

        // Subtotal / Discount / Tax
        cursorY = drawSummaryRow(
            canvas = canvas,
            label = "Subtotal",
            value = MoneyFormat.format(inv.subtotal, currency),
            left = contentLeft,
            right = contentRight,
            y = cursorY,
            labelPaint = bodyPaint,
            valuePaint = monoPaint
        )
        if (inv.discountAmount > 0.0) {
            cursorY = drawSummaryRow(
                canvas = canvas,
                label = "Discount",
                value = "-${MoneyFormat.format(inv.discountAmount, currency)}",
                left = contentLeft,
                right = contentRight,
                y = cursorY,
                labelPaint = bodyPaint,
                valuePaint = monoPaint
            )
        }
        if (inv.taxAmount > 0.0 && profile.showTaxBreakdown) {
            cursorY = drawSummaryRow(
                canvas = canvas,
                label = "Tax (${MoneyFormat.formatQuantity(inv.taxRate)}%)",
                value = MoneyFormat.format(inv.taxAmount, currency),
                left = contentLeft,
                right = contentRight,
                y = cursorY,
                labelPaint = bodyPaint,
                valuePaint = monoPaint
            )
        }

        cursorY += 8f
        // Highlighted Grand Total Box
        val grandRect = RectF(contentLeft - 10f, cursorY, contentRight + 10f, cursorY + 72f)
        canvas.drawRoundRect(grandRect, 14f, 14f, summaryHighlightPaint)
        canvas.drawText("GRAND TOTAL", contentLeft + 8f, cursorY + 47f, grandTotalLabelPaint)
        drawRightAlignedText(
            canvas,
            MoneyFormat.format(inv.totalAmount, currency),
            contentRight - 8f,
            cursorY + 48f,
            grandTotalValuePaint
        )
        cursorY += 88f

        cursorY = drawSummaryRow(
            canvas = canvas,
            label = "Amount Paid",
            value = MoneyFormat.format(inv.paidAmount, currency),
            left = contentLeft,
            right = contentRight,
            y = cursorY,
            labelPaint = bodyPaint,
            valuePaint = monoBoldPaint
        )
        if (balanceDue > 0.005) {
            cursorY = drawSummaryRow(
                canvas = canvas,
                label = "Balance Due",
                value = MoneyFormat.format(balanceDue, currency),
                left = contentLeft,
                right = contentRight,
                y = cursorY,
                labelPaint = bodyBoldPaint,
                valuePaint = duePaint
            )
        }

        cursorY += 10f
        canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, dividerPaint)
        cursorY += 24f

        // Payment Status & Mode Summary
        canvas.drawText("PAYMENT DETAILS", contentLeft, cursorY + 18f, sectionLabelPaint)
        // Right-aligned Status Pill text in section too
        val statusSummary = "Status: $statusText"
        drawRightAlignedText(canvas, statusSummary, contentRight, cursorY + 18f, statusTextPaint)
        cursorY += 34f

        drawStaticLayout(canvas, modeLayout, contentLeft, cursorY)
        cursorY += modeLayout.height + 10f

        details.payments.forEach { payment ->
            val modeLabel = if (payment.method == PaymentMethod.DIGITAL) {
                payment.digitalChannel.trim().ifBlank { "UPI" }
            } else {
                "Cash"
            }
            val refLabel = if (payment.referenceCode.isNotBlank()) " (${payment.referenceCode})" else ""
            canvas.drawText("• $modeLabel$refLabel", contentLeft + 6f, cursorY + 20f, mutedPaint)
            drawRightAlignedText(
                canvas,
                MoneyFormat.format(payment.amount, currency),
                contentRight,
                cursorY + 20f,
                monoPaint
            )
            cursorY += 34f
        }

        digitalHintLayout?.let { hintLayout ->
            cursorY += 8f
            val boxRect = RectF(contentLeft, cursorY, contentRight, cursorY + hintLayout.height + 24f)
            canvas.drawRoundRect(boxRect, 12f, 12f, upiHintBgPaint)
            drawStaticLayout(canvas, hintLayout, contentLeft + 18f, cursorY + 12f)
            cursorY += hintLayout.height + 34f
        }

        notesLayout?.let {
            cursorY += 8f
            drawStaticLayout(canvas, it, contentLeft, cursorY)
            cursorY += it.height + 16f
        }

        footerLayout?.let {
            cursorY += 8f
            drawStaticLayout(canvas, it, contentLeft, cursorY)
            cursorY += it.height + 18f
        }

        val stampText = "Generated by TradeLedger"
        val stampW = brandStampPaint.measureText(stampText)
        canvas.drawText(
            stampText,
            (RECEIPT_WIDTH_PX - stampW) / 2f,
            cardBottom - 22f,
            brandStampPaint
        )

        return bitmap
    }

    fun writeReceiptPngToCache(
        context: Context,
        details: InvoiceWithDetails,
        profile: ShopProfileEntity
    ): File {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        // Keep cache clean by removing stale receipt PNGs
        dir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile && oldFile.name.endsWith(".png")) {
                oldFile.delete()
            }
        }
        val fileName = suggestedFileName(details.invoice.invoiceNumber)
        val outFile = File(dir, fileName)
        val bitmap = renderReceiptBitmap(details, profile)
        try {
            FileOutputStream(outFile).use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    error("Failed to encode receipt image as PNG")
                }
            }
        } finally {
            bitmap.recycle()
        }
        return outFile
    }

    fun getShareUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun writeReceiptPngToStream(
        outputStream: OutputStream,
        details: InvoiceWithDetails,
        profile: ShopProfileEntity
    ) {
        val bitmap = renderReceiptBitmap(details, profile)
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)) {
                error("Failed to encode receipt image as PNG")
            }
        } finally {
            bitmap.recycle()
        }
    }

    private data class ItemRenderRow(
        val nameLayout: StaticLayout,
        val qtyText: String,
        val priceText: String,
        val totalText: String
    )

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(1)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setLineSpacing(4f, 1f)
            .setIncludePad(false)
            .build()
    }

    private fun drawStaticLayout(
        canvas: Canvas,
        layout: StaticLayout,
        x: Float,
        y: Float
    ) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawRightAlignedText(
        canvas: Canvas,
        text: String,
        rightX: Float,
        baselineY: Float,
        paint: Paint
    ) {
        val w = paint.measureText(text)
        canvas.drawText(text, rightX - w, baselineY, paint)
    }

    private fun drawSummaryRow(
        canvas: Canvas,
        label: String,
        value: String,
        left: Float,
        right: Float,
        y: Float,
        labelPaint: Paint,
        valuePaint: Paint
    ): Float {
        canvas.drawText(label, left, y + 26f, labelPaint)
        drawRightAlignedText(canvas, value, right, y + 26f, valuePaint)
        return y + 42f
    }

    private fun accentColorInt(theme: String): Int = when (theme) {
        InvoiceTheme.AMBER -> Color.parseColor("#B45309")
        InvoiceTheme.SLATE -> Color.parseColor("#0F4C5C")
        InvoiceTheme.CLASSIC -> Color.parseColor("#1E293B")
        else -> Color.parseColor("#135D43")
    }

    private fun statusBadgeColorInt(status: String): Int = when (status) {
        PaymentStatus.PAID -> Color.parseColor("#146C43")
        PaymentStatus.PARTIAL -> Color.parseColor("#B45309")
        else -> Color.parseColor("#B91C1C")
    }

    private fun statusBadgeBgInt(status: String): Int = when (status) {
        PaymentStatus.PAID -> Color.parseColor("#DCFCE7")
        PaymentStatus.PARTIAL -> Color.parseColor("#FEF3C7")
        else -> Color.parseColor("#FEE2E2")
    }
}
