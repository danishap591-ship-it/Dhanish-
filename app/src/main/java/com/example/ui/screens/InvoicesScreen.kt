package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.ShopProfileEntity
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.RecordPaymentSheet
import kotlin.math.max

private enum class InvoiceFilter(val label: String) {
    ALL("All"),
    PAID("Paid"),
    UNPAID("Unpaid / Partial"),
    CASH("Cash"),
    DIGITAL("Digital")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoicesScreen(
    shopProfile: ShopProfileEntity,
    invoices: List<InvoiceWithDetails>,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (String) -> Unit,
    onRecordPayment: (invoiceId: String, amount: Double, method: String, channel: String, ref: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(InvoiceFilter.ALL) }
    var paymentTarget by remember { mutableStateOf<InvoiceWithDetails?>(null) }

    val filteredInvoices = remember(invoices, searchQuery, activeFilter) {
        invoices.filter { details ->
            val inv = details.invoice
            val matchesQuery = searchQuery.isBlank() ||
                inv.customerName.contains(searchQuery, ignoreCase = true) ||
                inv.invoiceNumber.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (activeFilter) {
                InvoiceFilter.ALL -> true
                InvoiceFilter.PAID -> inv.paymentStatus == PaymentStatus.PAID
                InvoiceFilter.UNPAID -> inv.paymentStatus != PaymentStatus.PAID
                InvoiceFilter.CASH -> inv.primaryMethod == PaymentMethod.CASH ||
                    details.payments.any { it.method == PaymentMethod.CASH }
                InvoiceFilter.DIGITAL -> inv.primaryMethod == PaymentMethod.DIGITAL ||
                    details.payments.any { it.method == PaymentMethod.DIGITAL }
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewInvoice,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("invoices_fab_new")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create invoice")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Invoices",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "${filteredInvoices.size} shown",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search customer or invoice #") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InvoiceFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (invoices.isEmpty()) {
                EmptyLedgerState(
                    title = "No invoices yet",
                    subtitle = "Generate customizable digital invoices and record cash or digital payments in one place.",
                    actionLabel = "New Invoice",
                    onAction = onNewInvoice
                )
            } else if (filteredInvoices.isEmpty()) {
                Text(
                    text = "No matching invoices found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredInvoices, key = { it.invoice.id }) { details ->
                        InvoiceSummaryRow(
                            details = details,
                            currency = shopProfile.currencySymbol,
                            onClick = { onOpenInvoice(details.invoice.id) },
                            onCollectClick = { paymentTarget = details }
                        )
                    }
                }
            }
        }
    }

    paymentTarget?.let { target ->
        val balance = max(0.0, target.invoice.totalAmount - target.invoice.paidAmount)
        RecordPaymentSheet(
            invoiceNumber = target.invoice.invoiceNumber,
            customerName = target.invoice.customerName,
            balanceDue = balance,
            currencySymbol = shopProfile.currencySymbol,
            onDismiss = { paymentTarget = null },
            onConfirmPayment = { amt, method, channel, ref ->
                onRecordPayment(target.invoice.id, amt, method, channel, ref)
                paymentTarget = null
            }
        )
    }
}
