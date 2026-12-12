package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CatalogItemEntity
import com.example.data.InvoiceTheme
import com.example.data.ShopProfileEntity
import com.example.ui.components.BackupRestoreSection
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonoAmountText
import com.example.ui.components.ThemeColorSwatch
import com.example.ui.components.invoiceAccentColor
import com.example.util.MoneyFormat
import com.example.util.TradeLedgerBackupData

@Composable
fun CatalogScreen(
    shopProfile: ShopProfileEntity,
    catalogItems: List<CatalogItemEntity>,
    onSaveItem: (CatalogItemEntity) -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CatalogItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = remember(catalogItems, searchQuery) {
        catalogItems.filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true) ||
                it.sku.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("catalog_fab_add")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add catalog item")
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
                Column {
                    Text("Quick Catalog", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = "${catalogItems.size} product${if (catalogItems.size == 1) "" else "s"} & services",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search items, SKU, or category") },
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
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (catalogItems.isEmpty()) {
                EmptyLedgerState(
                    title = "Build your quick catalog",
                    subtitle = "Save frequently sold items and prices so creating an invoice takes just a few taps.",
                    actionLabel = "Add Catalog Item",
                    onAction = {
                        editingItem = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingItem = item
                                    showEditor = true
                                },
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
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Inventory2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val stockLabel = if (item.stockQty > 0.0) {
                                            " • ${MoneyFormat.formatQuantity(item.stockQty)} ${item.unitLabel} in stock"
                                        } else ""
                                        Text(
                                            text = "${item.category}$stockLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        MonoAmountText(
                                            text = MoneyFormat.format(item.unitPrice, shopProfile.currencySymbol),
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "per ${item.unitLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteItem(item.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete item",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CatalogItemEditorSheet(
            initial = editingItem,
            currencySymbol = shopProfile.currencySymbol,
            onDismiss = { showEditor = false },
            onSave = { item ->
                onSaveItem(item)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogItemEditorSheet(
    initial: CatalogItemEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (CatalogItemEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var priceText by remember {
        mutableStateOf(if (initial != null) MoneyFormat.formatQuantity(initial.unitPrice) else "")
    }
    var unitLabel by remember { mutableStateOf(initial?.unitLabel ?: "pcs") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var stockText by remember {
        mutableStateOf(
            if (initial != null && initial.stockQty > 0.0) MoneyFormat.formatQuantity(initial.stockQty) else ""
        )
    }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val units = listOf("pcs", "kg", "g", "L", "box", "bag", "hr")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "New Catalog Item" else "Edit Catalog Item",
                style = MaterialTheme.typography.headlineMedium
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("Item Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_item_name_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        errorMsg = null
                    },
                    label = { Text("Price ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("catalog_item_price_input")
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it },
                    label = { Text("Stock Qty (Opt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("SKU (Opt)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Unit", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                units.forEach { u ->
                    FilterChip(
                        selected = unitLabel == u,
                        onClick = { unitLabel = u },
                        label = { Text(u) }
                    )
                }
            }
            errorMsg?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull()
                        when {
                            name.isBlank() -> errorMsg = "Enter an item name"
                            price == null || price < 0.0 -> errorMsg = "Enter a valid unit price"
                            else -> onSave(
                                CatalogItemEntity(
                                    id = initial?.id ?: "",
                                    name = name.trim(),
                                    sku = sku.trim(),
                                    unitPrice = price,
                                    unitLabel = unitLabel,
                                    category = category.trim().ifBlank { "General" },
                                    stockQty = stockText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("save_catalog_item_button")
                ) {
                    Text("Save Item")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShopSettingsScreen(
    shopProfile: ShopProfileEntity,
    ownerEmail: String,
    onBack: () -> Unit,
    onSaveProfile: (ShopProfileEntity) -> Unit,
    onSetAccessPin: (String) -> Unit,
    onClearAccessPin: () -> Unit,
    onLockShopNow: () -> Unit,
    onSignOut: () -> Unit,
    onGenerateBackupJson: suspend () -> String,
    onGenerateSalesCsv: suspend () -> String,
    onGenerateStaffSalaryCsv: suspend () -> String,
    onRestoreBackup: (TradeLedgerBackupData, () -> Unit) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var businessName by remember(shopProfile) { mutableStateOf(shopProfile.businessName) }
    var tagline by remember(shopProfile) { mutableStateOf(shopProfile.tagline) }
    var address by remember(shopProfile) { mutableStateOf(shopProfile.address) }
    var phone by remember(shopProfile) { mutableStateOf(shopProfile.phone) }
    var taxIdLabel by remember(shopProfile) { mutableStateOf(shopProfile.taxIdLabel) }
    var taxIdValue by remember(shopProfile) { mutableStateOf(shopProfile.taxIdValue) }
    var currencySymbol by remember(shopProfile) { mutableStateOf(shopProfile.currencySymbol) }
    var defaultTaxText by remember(shopProfile) {
        mutableStateOf(
            if (shopProfile.defaultTaxRate > 0.0) MoneyFormat.formatQuantity(shopProfile.defaultTaxRate) else "0"
        )
    }
    var invoicePrefix by remember(shopProfile) { mutableStateOf(shopProfile.invoicePrefix) }
    var footerNote by remember(shopProfile) { mutableStateOf(shopProfile.footerNote) }
    var accentTemplate by remember(shopProfile) { mutableStateOf(shopProfile.accentTemplate) }
    var digitalPayHandle by remember(shopProfile) { mutableStateOf(shopProfile.digitalPayHandle) }
    var showTaxBreakdown by remember(shopProfile) { mutableStateOf(shopProfile.showTaxBreakdown) }
    var showDigitalPayHint by remember(shopProfile) { mutableStateOf(shopProfile.showDigitalPayHint) }

    val currencies = listOf("₹", "$", "€", "£", "AED", "SGD", "₦", "KSh")

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Shop & Invoice Branding") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Business Details",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = { Text("Business / Shop Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_business_name")
                )
            }
            item {
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Shop Tagline (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Shop Address / Stall Location") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Business Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Text("Currency & Tax", style = MaterialTheme.typography.titleMedium)
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencies.forEach { sym ->
                        FilterChip(
                            selected = currencySymbol == sym,
                            onClick = { currencySymbol = sym },
                            label = { Text(sym) }
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = currencySymbol,
                        onValueChange = { currencySymbol = it.take(4) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultTaxText,
                        onValueChange = { defaultTaxText = it },
                        label = { Text("Default Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = taxIdLabel,
                        onValueChange = { taxIdLabel = it },
                        label = { Text("Tax ID Label") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxIdValue,
                        onValueChange = { taxIdValue = it },
                        label = { Text("Tax / GST Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }

            item {
                Text("Invoice Customization", style = MaterialTheme.typography.titleMedium)
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.take(8) },
                        label = { Text("Invoice Prefix (e.g. INV-)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = digitalPayHandle,
                        onValueChange = { digitalPayHandle = it },
                        label = { Text("Digital Pay ID (UPI ID / Phone)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                }
            }
            item {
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
                            selected = accentTemplate == key,
                            onClick = { accentTemplate = key }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = footerNote,
                    onValueChange = { footerNote = it },
                    label = { Text("Receipt Footer Message") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show tax breakdown on receipts", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showTaxBreakdown, onCheckedChange = { showTaxBreakdown = it })
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show digital pay handle on unpaid bills", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showDigitalPayHint, onCheckedChange = { showDigitalPayHint = it })
                }
            }
            item {
                Button(
                    onClick = {
                        onSaveProfile(
                            shopProfile.copy(
                                businessName = businessName.trim().ifBlank { "My Local Shop" },
                                tagline = tagline.trim(),
                                address = address.trim(),
                                phone = phone.trim(),
                                taxIdLabel = taxIdLabel.trim().ifBlank { "Tax / GST ID" },
                                taxIdValue = taxIdValue.trim(),
                                currencySymbol = currencySymbol.trim().ifBlank { "₹" },
                                defaultTaxRate = defaultTaxText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
                                invoicePrefix = invoicePrefix.trim().ifBlank { "INV-" },
                                footerNote = footerNote.trim(),
                                accentTemplate = accentTemplate,
                                digitalPayHandle = digitalPayHandle.trim(),
                                showTaxBreakdown = showTaxBreakdown,
                                showDigitalPayHint = showDigitalPayHint
                            )
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("save_shop_settings_button")
                ) {
                    Text("Save Shop Profile", textAlign = TextAlign.Center)
                }
            }
            item {
                BackupRestoreSection(
                    onGenerateBackupJson = onGenerateBackupJson,
                    onGenerateSalesCsv = onGenerateSalesCsv,
                    onGenerateStaffSalaryCsv = onGenerateStaffSalaryCsv,
                    onRestoreBackup = onRestoreBackup,
                    onFeedbackMessage = onFeedbackMessage
                )
            }
            item {
                ShopAccountSecuritySection(
                    shopProfile = shopProfile,
                    ownerEmail = ownerEmail,
                    onSetAccessPin = onSetAccessPin,
                    onClearAccessPin = onClearAccessPin,
                    onLockShopNow = onLockShopNow,
                    onSignOut = onSignOut
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
