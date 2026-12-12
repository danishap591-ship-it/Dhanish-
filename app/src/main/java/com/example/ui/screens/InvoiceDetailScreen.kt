package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvoiceTheme
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentMethod
import com.example.data.ShopProfileEntity
import com.example.ui.components.MonoAmountText
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.RecordPaymentSheet
import com.example.ui.components.ShareReceiptSheet
import com.example.ui.components.ThemeColorSwatch
import com.example.ui.components.invoiceAccentColor
import com.example.util.DateFormats
import com.example.util.MoneyFormat
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
    details: InvoiceWithDetails?,
    shopProfile: ShopProfileEntity,
    onBack: () -> Unit,
    onRecordPayment: (amount: Double, method: String, channel: String, ref: String) -> Unit,
    onUpdateCustomization: (headerTitle: String, accentTheme: String, notes: String, showPhone: Boolean, showTaxId: Boolean) -> Unit,
    onDeleteInvoice: () -> Unit,
    onFeedbackMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currency = shopProfile.currencySymbol

    var showPaymentSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (details == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Invoice") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading invoice...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val inv = details.invoice
    val balanceDue = max(0.0, inv.totalAmount - inv.paidAmount)
    val accent = invoiceAccentColor(inv.accentTheme)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(inv.invoiceNumber, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCustomizeSheet = true },
                        modifier = Modifier.testTag("customize_invoice_button")
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Customize invoice")
                    }
                    IconButton(
                        onClick = { showShareSheet = true },
                        modifier = Modifier.testTag("share_invoice_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share invoice")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_invoice_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete invoice",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showShareSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_receipt_bottom_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    if (balanceDue > 0.005) {
                        Button(
                            onClick = { showPaymentSheet = true },
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("detail_record_payment_button")
                        ) {
                            Text("Record Payment")
                        }
                    } else {
                        Button(
                            onClick = { showCustomizeSheet = true },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Customize Layout")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Customizable Digital Invoice Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        // Branded Header Banner
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(accent)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = inv.headerTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.9f),
                                    letterSpacing = 1.4.sp
                                )
                                PaymentStatusBadge(status = inv.paymentStatus)
                            }
                            Text(
                                text = shopProfile.businessName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            if (shopProfile.tagline.isNotBlank()) {
                                Text(
                                    text = shopProfile.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            if (shopProfile.address.isNotBlank()) {
                                Text(
                                    text = shopProfile.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            if (inv.showBusinessPhone && shopProfile.phone.isNotBlank()) {
                                Text(
                                    text = "Tel: ${shopProfile.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            if (inv.showTaxId && shopProfile.taxIdValue.isNotBlank()) {
                                Text(
                                    text = "${shopProfile.taxIdLabel}: ${shopProfile.taxIdValue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        // Metadata & Customer Row
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "BILL TO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = inv.customerName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (inv.customerPhone.isNotBlank()) {
                                        Text(
                                            text = inv.customerPhone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = inv.invoiceNumber,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = accent
                                    )
                                    Text(
                                        text = DateFormats.formatDateTime(inv.createdAtMillis),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }

                            HorizontalDivider()

                            // Itemized Lines
                            details.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${MoneyFormat.formatQuantity(item.quantity)} ${item.unitLabel} × ${MoneyFormat.format(item.unitPrice, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MonoAmountText(
                                        text = MoneyFormat.format(item.lineTotal, currency),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            HorizontalDivider()

                            // Totals Breakdown
                            ReceiptLine("Subtotal", MoneyFormat.format(inv.subtotal, currency))
                            if (inv.discountAmount > 0.0) {
                                ReceiptLine("Discount", "-${MoneyFormat.format(inv.discountAmount, currency)}")
                            }
                            if (inv.taxAmount > 0.0 && shopProfile.showTaxBreakdown) {
                                ReceiptLine(
                                    "Tax (${MoneyFormat.formatQuantity(inv.taxRate)}%)",
                                    MoneyFormat.format(inv.taxAmount, currency)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL", style = MaterialTheme.typography.titleMedium)
                                MonoAmountText(
                                    text = MoneyFormat.format(inv.totalAmount, currency),
                                    fontSize = 20.sp,
                                    color = accent
                                )
                            }

                            ReceiptLine("Amount Paid", MoneyFormat.format(inv.paidAmount, currency))
                            if (balanceDue > 0.005) {
                                ReceiptLine(
                                    "Balance Due",
                                    MoneyFormat.format(balanceDue, currency),
                                    valueColor = MaterialTheme.colorScheme.error
                                )
                            }

                            if (shopProfile.showDigitalPayHint && shopProfile.digitalPayHandle.isNotBlank() && balanceDue > 0.005) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Pay Digitally: ${shopProfile.digitalPayHandle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (inv.notes.isNotBlank()) {
                                Text(
                                    text = "Note: ${inv.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (shopProfile.footerNote.isNotBlank()) {
                                Text(
                                    text = shopProfile.footerNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Payment History Section
            item {
                Text(
                    text = "Payment History (${details.payments.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (details.payments.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "No payments recorded yet. Tap Record Payment below when cash or digital payment is received.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(details.payments.size) { index ->
                    val p = details.payments[index]
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (p.method == PaymentMethod.DIGITAL) Icons.Rounded.QrCode2 else Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = accent
                                )
                                Column {
                                    val ch = if (p.digitalChannel.isNotBlank()) " • ${p.digitalChannel}" else ""
                                    Text(
                                        text = "${p.method}$ch",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    val refText = if (p.referenceCode.isNotBlank()) "Ref: ${p.referenceCode} • " else ""
                                    Text(
                                        text = "$refText${DateFormats.formatDateTime(p.recordedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            MonoAmountText(
                                text = MoneyFormat.format(p.amount, currency),
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showPaymentSheet) {
        RecordPaymentSheet(
            invoiceNumber = inv.invoiceNumber,
            customerName = inv.customerName,
            balanceDue = balanceDue,
            currencySymbol = currency,
            onDismiss = { showPaymentSheet = false },
            onConfirmPayment = { amt, method, channel, ref ->
                onRecordPayment(amt, method, channel, ref)
                showPaymentSheet = false
            }
        )
    }

    if (showCustomizeSheet) {
        CustomizeInvoiceSheet(
            initialTitle = inv.headerTitle,
            initialTheme = inv.accentTheme,
            initialNotes = inv.notes,
            initialShowPhone = inv.showBusinessPhone,
            initialShowTaxId = inv.showTaxId,
            onDismiss = { showCustomizeSheet = false },
            onSave = { title, theme, notes, showPhone, showTax ->
                onUpdateCustomization(title, theme, notes, showPhone, showTax)
                showCustomizeSheet = false
            }
        )
    }

    if (showShareSheet) {
        ShareReceiptSheet(
            details = details,
            shopProfile = shopProfile,
            onDismiss = { showShareSheet = false },
            onFeedbackMessage = onFeedbackMessage
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Invoice?") },
            text = { Text("This will remove ${inv.invoiceNumber} and its payment records from your shop ledger.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteInvoice()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ReceiptLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MonoAmountText(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CustomizeInvoiceSheet(
    initialTitle: String,
    initialTheme: String,
    initialNotes: String,
    initialShowPhone: Boolean,
    initialShowTaxId: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initialTitle) }
    var theme by remember { mutableStateOf(initialTheme) }
    var notes by remember { mutableStateOf(initialNotes) }
    var showPhone by remember { mutableStateOf(initialShowPhone) }
    var showTax by remember { mutableStateOf(initialShowTaxId) }

    val titles = listOf("INVOICE", "CASH RECEIPT", "BILL OF SALE", "PROFORMA")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Customize Invoice", style = MaterialTheme.typography.headlineMedium)

            Text("Header Label", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                titles.forEach { t ->
                    FilterChip(
                        selected = title == t,
                        onClick = { title = t },
                        label = { Text(t) }
                    )
                }
            }

            Text("Accent Style", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    InvoiceTheme.EMERALD to "Emerald",
                    InvoiceTheme.AMBER to "Amber",
                    InvoiceTheme.SLATE to "Teal",
                    InvoiceTheme.CLASSIC to "Classic"
                ).forEach { (key, label) ->
                    ThemeColorSwatch(
                        color = invoiceAccentColor(key),
                        label = label,
                        selected = theme == key,
                        onClick = { theme = key }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show shop phone", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = showPhone, onCheckedChange = { showPhone = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Tax / GST ID", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = showTax, onCheckedChange = { showTax = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Custom Note") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onSave(title, theme, notes, showPhone, showTax) },
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Apply Changes")
                }
            }
        }
    }
}
