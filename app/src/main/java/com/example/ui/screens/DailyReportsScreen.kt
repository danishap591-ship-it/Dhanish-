package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PaymentMethod
import com.example.data.ShopProfileEntity
import com.example.ui.DailyBarPoint
import com.example.ui.DailyReportUiState
import com.example.ui.components.MonoAmountText
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DigitalBlue
import com.example.ui.theme.PendingAmber
import com.example.util.DateFormats
import com.example.util.MoneyFormat
import com.example.util.ReceiptShareFormatter
import kotlin.math.max

@Composable
fun DailyReportsScreen(
    shopProfile: ShopProfileEntity,
    report: DailyReportUiState,
    onStepDay: (Int) -> Unit,
    onSelectDay: (String) -> Unit,
    onOpenInvoice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = shopProfile.currencySymbol
    val isToday = report.dayKey == DateFormats.todayKey()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Share Report
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Sales Report",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "${report.invoiceCount} invoice${if (report.invoiceCount == 1) "" else "s"} • Avg ${MoneyFormat.format(report.averageTicket, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        val summaryText = ReceiptShareFormatter.formatDailyReportText(
                            dayLabel = "${report.dayLabel} (${report.dayKey})",
                            businessName = shopProfile.businessName,
                            currency = currency,
                            totalSales = report.totalInvoicedSales,
                            cashCollected = report.cashCollected,
                            digitalCollected = report.digitalCollected,
                            pendingCredit = report.pendingCreditToday,
                            invoiceCount = report.invoiceCount,
                            topItems = report.topItems.map { it.name to it.revenue }
                        )
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Daily Sales Report - ${report.dayKey}")
                            putExtra(Intent.EXTRA_TEXT, summaryText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Daily Report"))
                    },
                    modifier = Modifier.testTag("share_daily_report_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share daily report")
                }
            }
        }

        // Date Selector Strip
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onStepDay(-1) },
                        modifier = Modifier.testTag("report_prev_day")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = report.dayLabel,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = report.dayKey,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isToday) {
                            AssistChip(
                                onClick = { onSelectDay(DateFormats.todayKey()) },
                                label = { Text("Today") }
                            )
                        }
                    }

                    IconButton(
                        onClick = { onStepDay(1) },
                        enabled = !isToday,
                        modifier = Modifier.testTag("report_next_day")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day")
                    }
                }
            }
        }

        // 2x2 KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        title = "Invoiced Sales",
                        amount = MoneyFormat.format(report.totalInvoicedSales, currency),
                        subtitle = "${report.invoiceCount} bills",
                        icon = Icons.Rounded.ReceiptLong,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Cash Collected",
                        amount = MoneyFormat.format(report.cashCollected, currency),
                        subtitle = "In drawer",
                        icon = Icons.Rounded.Payments,
                        accent = CashGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        title = "Digital Collected",
                        amount = MoneyFormat.format(report.digitalCollected, currency),
                        subtitle = "UPI / Card / Bank",
                        icon = Icons.Rounded.QrCode2,
                        accent = DigitalBlue,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Unpaid Credit",
                        amount = MoneyFormat.format(report.pendingCreditToday, currency),
                        subtitle = "${report.unpaidCount + report.partialCount} open",
                        icon = Icons.Rounded.CreditScore,
                        accent = PendingAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Payment Collection Mix Bar
        item {
            val totalMix = max(
                0.01,
                report.cashCollected + report.digitalCollected + report.pendingCreditToday
            )
            val cashFrac = (report.cashCollected / totalMix).toFloat().coerceIn(0f, 1f)
            val digitalFrac = (report.digitalCollected / totalMix).toFloat().coerceIn(0f, 1f)
            val creditFrac = (report.pendingCreditToday / totalMix).toFloat().coerceIn(0f, 1f)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Payment Mix", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (cashFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(cashFrac)
                                    .fillMaxHeight()
                                    .background(CashGreen)
                            )
                        }
                        if (digitalFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(digitalFrac)
                                    .fillMaxHeight()
                                    .background(DigitalBlue)
                            )
                        }
                        if (creditFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(creditFrac)
                                    .fillMaxHeight()
                                    .background(PendingAmber)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot(color = CashGreen, label = "Cash ${(cashFrac * 100).toInt()}%")
                        LegendDot(color = DigitalBlue, label = "Digital ${(digitalFrac * 100).toInt()}%")
                        LegendDot(color = PendingAmber, label = "Credit ${(creditFrac * 100).toInt()}%")
                    }
                }
            }
        }

        // 7-Day Interactive Sales Bar Chart
        item {
            SevenDaySalesChart(
                points = report.sevenDayTrend,
                selectedDayKey = report.dayKey,
                currency = currency,
                onSelectDay = onSelectDay
            )
        }

        // Top Items Sold
        item {
            Text(
                text = "Top Items (${report.dayLabel})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (report.topItems.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "No items recorded for ${report.dayLabel.lowercase()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(report.topItems, key = { "${it.name}_${it.unitLabel}" }) { item ->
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${MoneyFormat.formatQuantity(item.quantity)} ${item.unitLabel} sold",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MonoAmountText(
                            text = MoneyFormat.format(item.revenue, currency),
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // Payments Collected Log
        item {
            Text(
                text = "Payments Received (${report.dayPayments.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (report.dayPayments.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "No cash or digital payments collected on ${report.dayLabel.lowercase()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(report.dayPayments, key = { it.paymentId }) { row ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenInvoice(row.invoiceId) },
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
                                imageVector = if (row.method == PaymentMethod.DIGITAL) Icons.Rounded.QrCode2 else Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = if (row.method == PaymentMethod.DIGITAL) DigitalBlue else CashGreen
                            )
                            Column {
                                Text(
                                    text = "${row.invoiceNumber} • ${row.customerName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val channel = if (row.digitalChannel.isNotBlank()) " (${row.digitalChannel})" else ""
                                Text(
                                    text = "${row.method}$channel • ${DateFormats.formatTime(row.recordedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        MonoAmountText(
                            text = MoneyFormat.format(row.amount, currency),
                            fontSize = 15.sp,
                            color = if (row.method == PaymentMethod.DIGITAL) DigitalBlue else CashGreen
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    amount: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            MonoAmountText(
                text = amount,
                fontSize = 19.sp,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SevenDaySalesChart(
    points: List<DailyBarPoint>,
    selectedDayKey: String,
    currency: String,
    onSelectDay: (String) -> Unit
) {
    val maxDayValue = max(1.0, points.maxOfOrNull { max(it.grossSales, it.cashCollected + it.digitalCollected) } ?: 1.0)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("7-Day Collections & Sales", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Peak ${MoneyFormat.format(maxDayValue, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEach { pt ->
                    val isSelected = pt.dayKey == selectedDayKey
                    val collected = pt.cashCollected + pt.digitalCollected
                    val barTotal = max(collected, pt.grossSales)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) primaryColor.copy(alpha = 0.08f) else Color.Transparent
                            )
                            .clickable { onSelectDay(pt.dayKey) }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            val barW = size.width
                            val maxH = size.height
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(0f, 0f),
                                size = Size(barW, maxH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )

                            val totalHeight = ((barTotal / maxDayValue) * maxH).toFloat().coerceIn(0f, maxH)
                            if (totalHeight > 0f) {
                                val cashH = if (barTotal > 0) (pt.cashCollected / barTotal).toFloat() * totalHeight else 0f
                                val digitalH = if (barTotal > 0) (pt.digitalCollected / barTotal).toFloat() * totalHeight else 0f
                                val creditH = (totalHeight - cashH - digitalH).coerceAtLeast(0f)

                                var cursorY = maxH
                                if (cashH > 0f) {
                                    cursorY -= cashH
                                    drawRect(
                                        color = CashGreen,
                                        topLeft = Offset(0f, cursorY),
                                        size = Size(barW, cashH)
                                    )
                                }
                                if (digitalH > 0f) {
                                    cursorY -= digitalH
                                    drawRect(
                                        color = DigitalBlue,
                                        topLeft = Offset(0f, cursorY),
                                        size = Size(barW, digitalH)
                                    )
                                }
                                if (creditH > 0f) {
                                    cursorY -= creditH
                                    drawRect(
                                        color = PendingAmber.copy(alpha = 0.7f),
                                        topLeft = Offset(0f, cursorY),
                                        size = Size(barW, creditH)
                                    )
                                }
                            }
                        }

                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
