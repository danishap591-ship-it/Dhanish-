package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentStatus
import com.example.data.ShopProfileEntity
import com.example.ui.DailyReportUiState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonoAmountText
import com.example.ui.components.PaymentMethodChip
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.RecordPaymentSheet
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DigitalBlue
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.util.DateFormats
import com.example.util.MoneyFormat
import kotlin.math.max

@Composable
fun DashboardScreen(
    shopProfile: ShopProfileEntity,
    todayReport: DailyReportUiState,
    invoices: List<InvoiceWithDetails>,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (String) -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecordPayment: (invoiceId: String, amount: Double, method: String, channel: String, ref: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = shopProfile.currencySymbol
    val openReceivables = remember(invoices) {
        invoices.filter { it.invoice.paymentStatus != PaymentStatus.PAID }
    }
    val todayInvoices = remember(invoices, todayReport.dayKey) {
        val todayKey = DateFormats.todayKey()
        invoices.filter { it.invoice.dayKey == todayKey }.take(6)
    }

    var paymentTarget by remember { mutableStateOf<InvoiceWithDetails?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Shop Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Column {
                        Text(
                            text = shopProfile.businessName,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = DateFormats.displayDateForDayKey(DateFormats.todayKey()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("shop_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Shop settings"
                    )
                }
            }
        }

        // Hero Sales Ledger Card with Illustrated Header Strip
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_market_banner),
                            contentDescription = "Local shop sales counter",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                        Text(
                            text = "TODAY'S REGISTER",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                MonoAmountText(
                                    text = MoneyFormat.format(todayReport.totalInvoicedSales, currency),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 30.sp
                                )
                                Text(
                                    text = "${todayReport.invoiceCount} invoice${if (todayReport.invoiceCount == 1) "" else "s"} issued today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenReports,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("dashboard_view_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assessment,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reports", maxLines = 1, softWrap = false)
                            }
                        }

                        // Cash vs Digital vs Receivables strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMetricChip(
                                label = "Cash",
                                value = MoneyFormat.format(todayReport.cashCollected, currency),
                                icon = Icons.Rounded.Payments,
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricChip(
                                label = "Digital",
                                value = MoneyFormat.format(todayReport.digitalCollected, currency),
                                icon = Icons.Rounded.QrCode2,
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricChip(
                                label = "Credit Due",
                                value = MoneyFormat.format(todayReport.totalAllTimeReceivables, currency),
                                icon = Icons.Rounded.ReceiptLong,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNewInvoice,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("dashboard_new_invoice_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Create Invoice",
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center
                    )
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("dashboard_customize_button")
                ) {
                    Text(
                        text = "Customize Shop",
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Pending / Unpaid Credit Balances to Collect
        if (openReceivables.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pending Payments (${openReceivables.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = MoneyFormat.format(todayReport.totalAllTimeReceivables, currency) + " open",
                        style = MaterialTheme.typography.labelMedium,
                        color = PendingAmber
                    )
                }
            }

            items(openReceivables.take(4), key = { "open_${it.invoice.id}" }) { details ->
                val inv = details.invoice
                val balance = max(0.0, inv.totalAmount - inv.paidAmount)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenInvoice(inv.id) },
                    color = PendingAmberBg.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inv.customerName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${inv.invoiceNumber} • Due ${MoneyFormat.format(balance, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PendingAmber
                            )
                        }
                        FilledTonalButton(
                            onClick = { paymentTarget = details },
                            modifier = Modifier.testTag("collect_payment_${inv.id}")
                        ) {
                            Text("Collect")
                        }
                    }
                }
            }
        }

        // Today's Recent Activity or Empty State
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Invoices",
                    style = MaterialTheme.typography.titleMedium
                )
                if (invoices.isNotEmpty()) {
                    Text(
                        text = "${todayInvoices.size} today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (invoices.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "Ready for your first sale",
                    subtitle = "Create a customizable invoice, accept cash or digital payments, and track today's sales automatically.",
                    actionLabel = "Create First Invoice",
                    onAction = onNewInvoice
                )
            }
        } else if (todayInvoices.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No sales logged today yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tap Create Invoice to start today's register.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onNewInvoice) {
                            Icon(Icons.Rounded.ArrowForward, contentDescription = "Create invoice")
                        }
                    }
                }
            }
        } else {
            items(todayInvoices, key = { "today_${it.invoice.id}" }) { details ->
                InvoiceSummaryRow(
                    details = details,
                    currency = currency,
                    onClick = { onOpenInvoice(details.invoice.id) },
                    onCollectClick = { paymentTarget = details }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    paymentTarget?.let { target ->
        val balance = max(0.0, target.invoice.totalAmount - target.invoice.paidAmount)
        RecordPaymentSheet(
            invoiceNumber = target.invoice.invoiceNumber,
            customerName = target.invoice.customerName,
            balanceDue = balance,
            currencySymbol = currency,
            onDismiss = { paymentTarget = null },
            onConfirmPayment = { amt, method, channel, ref ->
                onRecordPayment(target.invoice.id, amt, method, channel, ref)
                paymentTarget = null
            }
        )
    }
}

@Composable
private fun HeroMetricChip(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.13f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
            MonoAmountText(
                text = value,
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun InvoiceSummaryRow(
    details: InvoiceWithDetails,
    currency: String,
    onClick: () -> Unit,
    onCollectClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val inv = details.invoice
    val balance = max(0.0, inv.totalAmount - inv.paidAmount)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("invoice_card_${inv.id}"),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = inv.invoiceNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• ${DateFormats.formatTime(inv.createdAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = inv.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${details.items.size} item${if (details.items.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    MonoAmountText(
                        text = MoneyFormat.format(inv.totalAmount, currency),
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PaymentStatusBadge(status = inv.paymentStatus)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaymentMethodChip(method = inv.primaryMethod)
                if (balance > 0.005 && onCollectClick != null) {
                    FilledTonalButton(
                        onClick = onCollectClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Pay ${MoneyFormat.format(balance, currency)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Text(
                        text = DateFormats.shortDateForDayKey(inv.dayKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
