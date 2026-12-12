package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CatalogItemEntity
import com.example.data.CreateInvoiceInput
import com.example.data.DraftLineItem
import com.example.data.InvoiceTheme
import com.example.data.PaymentMethod
import com.example.data.ShopProfileEntity
import com.example.data.roundMoney
import com.example.ui.components.MonoAmountText
import com.example.ui.components.ThemeColorSwatch
import com.example.ui.components.invoiceAccentColor
import com.example.util.MoneyFormat
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateInvoiceScreen(
    shopProfile: ShopProfileEntity,
    catalogItems: List<CatalogItemEntity>,
    onBack: () -> Unit,
    onCreateInvoice: (CreateInvoiceInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = shopProfile.currencySymbol
    val lineItems = remember { mutableStateListOf<DraftLineItem>() }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("") }
    var discountIsPercent by remember { mutableStateOf(false) }
    var taxRateText by remember(shopProfile.defaultTaxRate) {
        mutableStateOf(
            if (shopProfile.defaultTaxRate > 0.0) MoneyFormat.formatQuantity(shopProfile.defaultTaxRate) else ""
        )
    }

    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var digitalChannel by remember { mutableStateOf("UPI") }
    var referenceCode by remember { mutableStateOf("") }
    var customAmountPaidText by remember { mutableStateOf("") }
    var isPartialInitial by remember { mutableStateOf(false) }

    // Invoice customization controls
    var showCustomizeSection by remember { mutableStateOf(false) }
    var headerTitle by remember { mutableStateOf("INVOICE") }
    var accentTheme by remember(shopProfile.accentTemplate) { mutableStateOf(shopProfile.accentTemplate) }
    var showBusinessPhone by remember { mutableStateOf(true) }
    var showTaxId by remember { mutableStateOf(true) }
    var invoiceNotes by remember { mutableStateOf("") }

    var showAddCustomItemSheet by remember { mutableStateOf(false) }

    val subtotal = roundMoney(lineItems.sumOf { it.lineTotal })
    val discountInput = discountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rawDiscount = if (discountIsPercent) {
        subtotal * (discountInput.coerceIn(0.0, 100.0) / 100.0)
    } else {
        discountInput
    }
    val discountAmount = roundMoney(rawDiscount.coerceAtMost(subtotal))
    val taxableBase = max(0.0, subtotal - discountAmount)
    val taxRate = taxRateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val taxAmount = roundMoney(taxableBase * (taxRate / 100.0))
    val grandTotal = roundMoney(taxableBase + taxAmount)

    val paidAmount = when {
        paymentMethod == PaymentMethod.CREDIT -> 0.0
        isPartialInitial -> (customAmountPaidText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
        else -> grandTotal
    }

    val digitalChannels = listOf("UPI", "QR Scan", "Card", "Bank Transfer")
    val headerOptions = listOf("INVOICE", "CASH RECEIPT", "BILL OF SALE", "PROFORMA")

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("New Invoice", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${shopProfile.invoicePrefix}${shopProfile.nextInvoiceSequence.toString().padStart(4, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showAddCustomItemSheet = true },
                        modifier = Modifier.testTag("add_custom_item_top_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Item")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total (${lineItems.size} item${if (lineItems.size == 1) "" else "s"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MonoAmountText(
                            text = MoneyFormat.format(grandTotal, currency),
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            onCreateInvoice(
                                CreateInvoiceInput(
                                    customerName = customerName,
                                    customerPhone = customerPhone,
                                    items = lineItems.toList(),
                                    discountInput = discountInput,
                                    discountIsPercent = discountIsPercent,
                                    taxRate = taxRate,
                                    initialPaymentAmount = paidAmount,
                                    paymentMethod = paymentMethod,
                                    digitalChannel = digitalChannel,
                                    referenceCode = referenceCode,
                                    notes = invoiceNotes,
                                    headerTitle = headerTitle,
                                    accentTheme = accentTheme,
                                    showBusinessPhone = showBusinessPhone,
                                    showTaxId = showTaxId
                                )
                            )
                        },
                        enabled = lineItems.isNotEmpty(),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("issue_invoice_button")
                    ) {
                        Text("Issue Invoice")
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
            // Quick-Tap Catalog Strip
            if (catalogItems.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quick Add from Catalog",
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(catalogItems, key = { it.id }) { cat ->
                                Surface(
                                    onClick = {
                                        val existingIdx = lineItems.indexOfFirst { it.catalogItemId == cat.id }
                                        if (existingIdx >= 0) {
                                            val cur = lineItems[existingIdx]
                                            lineItems[existingIdx] = cur.copy(quantity = cur.quantity + 1.0)
                                        } else {
                                            lineItems.add(
                                                DraftLineItem(
                                                    catalogItemId = cat.id,
                                                    name = cat.name,
                                                    quantity = 1.0,
                                                    unitLabel = cat.unitLabel,
                                                    unitPrice = cat.unitPrice
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MoneyFormat.format(cat.unitPrice, currency)} / ${cat.unitLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Line Items Card
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Line Items",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = { showAddCustomItemSheet = true },
                        modifier = Modifier.testTag("add_line_item_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Line Item")
                    }
                }
            }

            if (lineItems.isEmpty()) {
                item {
                    Surface(
                        onClick = { showAddCustomItemSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No items added yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tap here to add a product or service line item.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(lineItems) { idx, item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MoneyFormat.format(item.unitPrice, currency)} / ${item.unitLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (item.quantity > 1.0) {
                                            lineItems[idx] = item.copy(quantity = item.quantity - 1.0)
                                        } else {
                                            lineItems.removeAt(idx)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                }
                                MonoAmountText(
                                    text = MoneyFormat.formatQuantity(item.quantity),
                                    fontSize = 15.sp
                                )
                                IconButton(
                                    onClick = {
                                        lineItems[idx] = item.copy(quantity = item.quantity + 1.0)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                }
                                MonoAmountText(
                                    text = MoneyFormat.format(item.lineTotal, currency),
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                                IconButton(onClick = { lineItems.removeAt(idx) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove item",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Customer Details
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Customer", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text("Customer Name (Default: Walk-in)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_name_input")
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("Phone Number (Optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Discount & Tax Adjustments
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Discount & Tax", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { discountText = it },
                                label = { Text(if (discountIsPercent) "Discount (%)" else "Discount ($currency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !discountIsPercent,
                                onClick = { discountIsPercent = false },
                                label = { Text(currency) }
                            )
                            FilterChip(
                                selected = discountIsPercent,
                                onClick = { discountIsPercent = true },
                                label = { Text("%") }
                            )
                        }
                        OutlinedTextField(
                            value = taxRateText,
                            onValueChange = { taxRateText = it },
                            label = { Text("Tax / VAT / GST (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        HorizontalDivider()
                        SummaryRow("Subtotal", MoneyFormat.format(subtotal, currency))
                        if (discountAmount > 0.0) {
                            SummaryRow("Discount", "-${MoneyFormat.format(discountAmount, currency)}")
                        }
                        if (taxAmount > 0.0) {
                            SummaryRow("Tax (${MoneyFormat.formatQuantity(taxRate)}%)", MoneyFormat.format(taxAmount, currency))
                        }
                        SummaryRow("Grand Total", MoneyFormat.format(grandTotal, currency), bold = true)
                    }
                }
            }

            // Payment Method & Recording
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Payment", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = paymentMethod == PaymentMethod.CASH,
                                onClick = { paymentMethod = PaymentMethod.CASH },
                                label = { Text("Cash") },
                                leadingIcon = { Icon(Icons.Rounded.Payments, null, Modifier.size(16.dp)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_pay_cash")
                            )
                            FilterChip(
                                selected = paymentMethod == PaymentMethod.DIGITAL,
                                onClick = { paymentMethod = PaymentMethod.DIGITAL },
                                label = { Text("Digital") },
                                leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(16.dp)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_pay_digital")
                            )
                            FilterChip(
                                selected = paymentMethod == PaymentMethod.CREDIT,
                                onClick = { paymentMethod = PaymentMethod.CREDIT },
                                label = { Text("Credit") },
                                leadingIcon = { Icon(Icons.Rounded.CreditScore, null, Modifier.size(16.dp)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_pay_credit")
                            )
                        }

                        if (paymentMethod != PaymentMethod.CREDIT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Partial payment now?",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = isPartialInitial,
                                    onCheckedChange = { isPartialInitial = it }
                                )
                            }
                            if (isPartialInitial) {
                                OutlinedTextField(
                                    value = customAmountPaidText,
                                    onValueChange = { customAmountPaidText = it },
                                    label = { Text("Amount Paid Now ($currency)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (paymentMethod == PaymentMethod.DIGITAL) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                digitalChannels.forEach { ch ->
                                    FilterChip(
                                        selected = digitalChannel == ch,
                                        onClick = { digitalChannel = ch },
                                        label = { Text(ch) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = referenceCode,
                                onValueChange = { referenceCode = it },
                                label = { Text("Transaction Reference (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Customize Invoice Appearance Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = invoiceAccentColor(accentTheme)
                                )
                                Text("Customize Invoice Layout", style = MaterialTheme.typography.titleSmall)
                            }
                            IconButton(onClick = { showCustomizeSection = !showCustomizeSection }) {
                                Icon(
                                    imageVector = if (showCustomizeSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle invoice customization"
                                )
                            }
                        }

                        AnimatedVisibility(visible = showCustomizeSection) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Document Title", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    headerOptions.forEach { titleOpt ->
                                        FilterChip(
                                            selected = headerTitle == titleOpt,
                                            onClick = { headerTitle = titleOpt },
                                            label = { Text(titleOpt) }
                                        )
                                    }
                                }

                                Text("Header Accent", style = MaterialTheme.typography.labelMedium)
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
                                            selected = accentTheme == key,
                                            onClick = { accentTheme = key }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show shop phone on invoice", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = showBusinessPhone, onCheckedChange = { showBusinessPhone = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show Tax / GST ID on invoice", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = showTaxId, onCheckedChange = { showTaxId = it })
                                }

                                OutlinedTextField(
                                    value = invoiceNotes,
                                    onValueChange = { invoiceNotes = it },
                                    label = { Text("Custom Invoice Note / Delivery Terms") },
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showAddCustomItemSheet) {
        AddLineItemBottomSheet(
            currencySymbol = currency,
            onDismiss = { showAddCustomItemSheet = false },
            onAddItem = { newItem ->
                lineItems.add(newItem)
                showAddCustomItemSheet = false
            }
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        MonoAmountText(
            text = value,
            fontSize = if (bold) 17.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddLineItemBottomSheet(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onAddItem: (DraftLineItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1") }
    var priceText by remember { mutableStateOf("") }
    var unitLabel by remember { mutableStateOf("pcs") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val units = listOf("pcs", "kg", "g", "L", "box", "bag", "hr")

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
            Text("Add Line Item", style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                label = { Text("Item or Service Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("line_item_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                        errorText = null
                    },
                    label = { Text("Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("line_item_qty_input")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        errorText = null
                    },
                    label = { Text("Unit Price ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("line_item_price_input")
                )
            }

            Text("Unit", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                units.forEach { unit ->
                    FilterChip(
                        selected = unitLabel == unit,
                        onClick = { unitLabel = unit },
                        label = { Text(unit) }
                    )
                }
            }

            errorText?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val qty = quantityText.toDoubleOrNull()
                        val price = priceText.toDoubleOrNull()
                        when {
                            name.isBlank() -> errorText = "Enter an item name"
                            qty == null || qty <= 0.0 -> errorText = "Enter a positive quantity"
                            price == null || price < 0.0 -> errorText = "Enter a valid price"
                            else -> onAddItem(
                                DraftLineItem(
                                    name = name.trim(),
                                    quantity = qty,
                                    unitLabel = unitLabel,
                                    unitPrice = price
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("confirm_add_line_item_button")
                ) {
                    Text("Add to Invoice")
                }
            }
        }
    }
}
