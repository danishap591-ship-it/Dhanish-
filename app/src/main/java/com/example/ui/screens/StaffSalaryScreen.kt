package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SalaryType
import com.example.data.ShopProfileEntity
import com.example.data.StaffMemberEntity
import com.example.data.StaffPaymentMode
import com.example.ui.StaffSalaryRowUi
import com.example.ui.StaffSalaryStatus
import com.example.ui.StaffSalaryUiState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonoAmountText
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CashGreenBg
import com.example.ui.theme.DigitalBlue
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.util.DateFormats
import com.example.util.MoneyFormat
import java.util.Locale
import kotlin.math.max

private enum class StaffFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    PAID("Paid"),
    DAILY("Daily Wage"),
    MONTHLY("Monthly")
}

private val PendingBadgeRed = Color(0xFFB91C1C)
private val PendingBadgeBg = Color(0xFFFEE2E2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffSalaryScreen(
    shopProfile: ShopProfileEntity,
    salaryState: StaffSalaryUiState,
    onSaveStaff: (StaffMemberEntity) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onRecordSalaryPayment: (staffId: String, amount: Double?, paymentMode: String, note: String) -> Unit,
    onDeleteSalaryPayment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = shopProfile.currencySymbol
    var activeFilter by remember { mutableStateOf(StaffFilter.ALL) }
    var quickPayMode by remember { mutableStateOf(StaffPaymentMode.CASH) }

    var showStaffEditor by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffMemberEntity?>(null) }
    var paySheetTarget by remember { mutableStateOf<StaffSalaryRowUi?>(null) }
    var detailTargetId by remember { mutableStateOf<String?>(null) }
    var deleteStaffTarget by remember { mutableStateOf<StaffMemberEntity?>(null) }

    val detailTarget = remember(salaryState.staffRows, detailTargetId) {
        salaryState.staffRows.find { it.staff.id == detailTargetId }
    }

    val filteredRows = remember(salaryState.staffRows, activeFilter) {
        salaryState.staffRows.filter { row ->
            when (activeFilter) {
                StaffFilter.ALL -> true
                StaffFilter.PENDING -> row.status != StaffSalaryStatus.PAID
                StaffFilter.PAID -> row.status == StaffSalaryStatus.PAID
                StaffFilter.DAILY -> row.staff.salaryType == SalaryType.DAILY
                StaffFilter.MONTHLY -> row.staff.salaryType == SalaryType.MONTHLY
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStaff = null
                    showStaffEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_staff_fab")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add staff member")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Bilingual Title & Quick Mode Selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Staff Salary",
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = "സാലറി ട്രാക്കർ • ${DateFormats.displayCurrentMonth()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Quick 1-Tap Payment Mode Switch (Cash / UPI)
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            QuickModePill(
                                label = "Cash",
                                selected = quickPayMode == StaffPaymentMode.CASH,
                                onClick = { quickPayMode = StaffPaymentMode.CASH },
                                modifier = Modifier.testTag("staff_quick_mode_cash")
                            )
                            QuickModePill(
                                label = "UPI",
                                selected = quickPayMode == StaffPaymentMode.UPI,
                                onClick = { quickPayMode = StaffPaymentMode.UPI },
                                modifier = Modifier.testTag("staff_quick_mode_upi")
                            )
                        }
                    }
                }
            }

            // Summary Card: Total Salary Paid & Total Pending Salary
            item {
                val totalAll = max(0.01, salaryState.totalSalaryPaid + salaryState.totalPendingSalary)
                val paidFraction = (salaryState.totalSalaryPaid / totalAll).toFloat().coerceIn(0f, 1f)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = CashGreenBg.copy(alpha = 0.7f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Total Salary Paid",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CashGreen
                                    )
                                    MonoAmountText(
                                        text = MoneyFormat.format(salaryState.totalSalaryPaid, currency),
                                        color = CashGreen,
                                        fontSize = 20.sp,
                                        modifier = Modifier.testTag("staff_total_paid_text")
                                    )
                                    Text(
                                        text = "${salaryState.paidCount} staff paid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CashGreen.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = PendingBadgeBg.copy(alpha = 0.75f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Total Pending",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PendingBadgeRed
                                    )
                                    MonoAmountText(
                                        text = MoneyFormat.format(salaryState.totalPendingSalary, currency),
                                        color = PendingBadgeRed,
                                        fontSize = 20.sp,
                                        modifier = Modifier.testTag("staff_total_pending_text")
                                    )
                                    Text(
                                        text = "${salaryState.pendingCount} staff pending",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PendingBadgeRed.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        if (salaryState.staffRows.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(PendingBadgeBg)
                            ) {
                                if (paidFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(paidFraction)
                                            .fillMaxHeight()
                                            .background(CashGreen)
                                    )
                                }
                                if (paidFraction < 1f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f - paidFraction)
                                            .fillMaxHeight()
                                            .background(PendingBadgeRed.copy(alpha = 0.7f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StaffFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("staff_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (salaryState.staffRows.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "No staff added yet",
                        subtitle = "Add your shop helpers, delivery staff, or cashiers to track daily wages and monthly salaries.",
                        actionLabel = "Add Staff Member",
                        onAction = {
                            editingStaff = null
                            showStaffEditor = true
                        }
                    )
                }
            } else if (filteredRows.isEmpty()) {
                item {
                    Text(
                        text = "No staff match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                items(filteredRows, key = { it.staff.id }) { row ->
                    StaffSalaryCard(
                        row = row,
                        currency = currency,
                        quickPayMode = quickPayMode,
                        onOpenDetails = { detailTargetId = row.staff.id },
                        onOneTapMarkPaid = {
                            onRecordSalaryPayment(row.staff.id, null, quickPayMode, "")
                        },
                        onOpenPartialPay = { paySheetTarget = row }
                    )
                }
            }
        }
    }

    if (showStaffEditor) {
        AddEditStaffSheet(
            initial = editingStaff,
            currencySymbol = currency,
            onDismiss = { showStaffEditor = false },
            onSave = { staff ->
                onSaveStaff(staff)
                showStaffEditor = false
            }
        )
    }

    paySheetTarget?.let { target ->
        StaffSalaryPaymentSheet(
            row = target,
            currencySymbol = currency,
            defaultMode = quickPayMode,
            onDismiss = { paySheetTarget = null },
            onConfirmPayment = { amount, mode, note ->
                onRecordSalaryPayment(target.staff.id, amount, mode, note)
                paySheetTarget = null
            }
        )
    }

    detailTarget?.let { target ->
        StaffDetailHistorySheet(
            row = target,
            currencySymbol = currency,
            onDismiss = { detailTargetId = null },
            onEditStaff = {
                editingStaff = target.staff
                detailTargetId = null
                showStaffEditor = true
            },
            onDeleteStaff = {
                deleteStaffTarget = target.staff
                detailTargetId = null
            },
            onRecordPayment = {
                paySheetTarget = target
            },
            onDeletePayment = { paymentId ->
                onDeleteSalaryPayment(paymentId)
            }
        )
    }

    deleteStaffTarget?.let { staff ->
        AlertDialog(
            onDismissRequest = { deleteStaffTarget = null },
            title = { Text("Remove ${staff.name}?") },
            text = { Text("This will remove ${staff.name} and their salary payment history from your shop ledger.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteStaff(staff.id)
                        deleteStaffTarget = null
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteStaffTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(99.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun StaffSalaryCard(
    row: StaffSalaryRowUi,
    currency: String,
    quickPayMode: String,
    onOpenDetails: () -> Unit,
    onOneTapMarkPaid: () -> Unit,
    onOpenPartialPay: () -> Unit
) {
    val staff = row.staff
    val isDaily = staff.salaryType == SalaryType.DAILY

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("staff_card_${staff.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = staff.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = staff.role,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDaily) Icons.Rounded.Today else Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isDaily) "Daily Wage" else "Monthly",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                StaffStatusBadge(status = row.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${row.periodLabel} Salary",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MonoAmountText(
                        text = MoneyFormat.format(staff.salaryAmount, currency),
                        fontSize = 18.sp
                    )
                }

                if (row.paidAmount > 0.0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Paid: ${MoneyFormat.format(row.paidAmount, currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CashGreen
                        )
                        if (row.pendingAmount > 0.005) {
                            Text(
                                text = "Balance: ${MoneyFormat.format(row.pendingAmount, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PendingBadgeRed
                            )
                        }
                    }
                }
            }

            row.latestPeriodPayment?.let { lastPay ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (lastPay.paymentMode == StaffPaymentMode.UPI) Icons.Rounded.QrCode2 else Icons.Rounded.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (lastPay.paymentMode == StaffPaymentMode.UPI) DigitalBlue else CashGreen
                            )
                            Text(
                                text = "${lastPay.paymentMode} • ${DateFormats.formatDateTime(lastPay.paidAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (lastPay.note.isNotBlank()) {
                            Text(
                                text = lastPay.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (row.pendingAmount > 0.005) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPartialPay,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("partial_pay_staff_${staff.id}")
                    ) {
                        Text(
                            text = "Advance / Pay",
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = onOneTapMarkPaid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CashGreen,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("mark_paid_staff_${staff.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mark Paid ($quickPayMode)",
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onOpenPartialPay) {
                        Text("Add Bonus / Advance")
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffStatusBadge(status: StaffSalaryStatus) {
    val (bg, fg, label, icon) = when (status) {
        StaffSalaryStatus.PAID -> QuadBadge(CashGreenBg, CashGreen, "Paid • കൊടുത്തു", Icons.Rounded.CheckCircle)
        StaffSalaryStatus.PARTIAL -> QuadBadge(PendingAmberBg, PendingAmber, "Partial • ബാക്കിയുണ്ട്", Icons.Rounded.Schedule)
        StaffSalaryStatus.PENDING -> QuadBadge(PendingBadgeBg, PendingBadgeRed, "Pending • ബാക്കിയുണ്ട്", Icons.Rounded.Schedule)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private data class QuadBadge(
    val bg: Color,
    val fg: Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddEditStaffSheet(
    initial: StaffMemberEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (StaffMemberEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(initial?.role ?: "") }
    var salaryType by remember { mutableStateOf(initial?.salaryType ?: SalaryType.MONTHLY) }
    var amountText by remember {
        mutableStateOf(if (initial != null) MoneyFormat.formatQuantity(initial.salaryAmount) else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val quickRoles = listOf("Sales Helper", "Cashier", "Delivery", "Stock Clerk", "Cleaner")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add Staff Member" else "Edit Staff Member",
                style = MaterialTheme.typography.headlineMedium
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("Staff Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staff_name_input")
            )

            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Role / Position") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staff_role_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickRoles.forEach { r ->
                    FilterChip(
                        selected = role == r,
                        onClick = { role = r },
                        label = { Text(r) }
                    )
                }
            }

            Text("Salary Type", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = salaryType == SalaryType.DAILY,
                    onClick = { salaryType = SalaryType.DAILY },
                    label = { Text("Daily Wage", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Today, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("salary_type_daily")
                )
                FilterChip(
                    selected = salaryType == SalaryType.MONTHLY,
                    onClick = { salaryType = SalaryType.MONTHLY },
                    label = { Text("Monthly Salary", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("salary_type_monthly")
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = {
                    Text(
                        if (salaryType == SalaryType.DAILY) "Daily Wage Amount ($currencySymbol)"
                        else "Monthly Salary Amount ($currencySymbol)"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staff_salary_amount_input")
            )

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
                        val amt = amountText.toDoubleOrNull()
                        when {
                            name.isBlank() -> errorMsg = "Enter the staff member's name"
                            amt == null || amt <= 0.0 -> errorMsg = "Enter a valid positive salary amount"
                            else -> onSave(
                                StaffMemberEntity(
                                    id = initial?.id ?: "",
                                    name = name.trim(),
                                    role = role.trim().ifBlank { "Staff" },
                                    salaryType = salaryType,
                                    salaryAmount = amt
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("save_staff_button")
                ) {
                    Text(if (initial == null) "Save Staff" else "Update Staff")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffSalaryPaymentSheet(
    row: StaffSalaryRowUi,
    currencySymbol: String,
    defaultMode: String,
    onDismiss: () -> Unit,
    onConfirmPayment: (amount: Double, mode: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialAmount = if (row.pendingAmount > 0.005) row.pendingAmount else row.staff.salaryAmount
    var amountText by remember(row.staff.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialAmount))
    }
    var mode by remember { mutableStateOf(defaultMode) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pay Salary / Advance",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "${row.staff.name} (${row.staff.role}) • ${row.periodLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text("Payment Amount ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                trailingIcon = {
                    if (row.pendingAmount > 0.005) {
                        TextButton(onClick = {
                            amountText = String.format(Locale.US, "%.2f", row.pendingAmount)
                        }) {
                            Text("Full")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staff_pay_amount_input")
            )

            Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = mode == StaffPaymentMode.CASH,
                    onClick = { mode = StaffPaymentMode.CASH },
                    label = { Text("Cash") },
                    leadingIcon = { Icon(Icons.Rounded.Payments, null, Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = mode == StaffPaymentMode.UPI,
                    onClick = { mode = StaffPaymentMode.UPI },
                    label = { Text("UPI") },
                    leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (e.g. Advance, Bonus, Overtime)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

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
                        val amt = amountText.toDoubleOrNull()
                        if (amt == null || amt <= 0.0) {
                            errorMsg = "Enter a valid positive amount"
                        } else {
                            onConfirmPayment(amt, mode, note)
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("confirm_staff_pay_button")
                ) {
                    Text("Record Payment")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffDetailHistorySheet(
    row: StaffSalaryRowUi,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onEditStaff: () -> Unit,
    onDeleteStaff: () -> Unit,
    onRecordPayment: () -> Unit,
    onDeletePayment: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.staff.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${row.staff.role} • ${if (row.staff.salaryType == SalaryType.DAILY) "Daily Wage" else "Monthly"} (${MoneyFormat.format(row.staff.salaryAmount, currencySymbol)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEditStaff) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit staff")
                    }
                    IconButton(onClick = onDeleteStaff) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove staff", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Payment History (${row.allPayments.size})", style = MaterialTheme.typography.titleSmall)
                FilledTonalButton(onClick = onRecordPayment) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pay / Advance")
                }
            }

            if (row.allPayments.isEmpty()) {
                Text(
                    text = "No salary payments recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.allPayments.take(8).forEach { pay ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pay.paymentMode} • ${DateFormats.formatDateTime(pay.paidAtMillis)}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    val sub = if (pay.note.isNotBlank()) "${pay.periodKey} • ${pay.note}" else "Period: ${pay.periodKey}"
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MonoAmountText(
                                        text = MoneyFormat.format(pay.amount, currencySymbol),
                                        fontSize = 14.sp,
                                        color = CashGreen
                                    )
                                    IconButton(onClick = { onDeletePayment(pay.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete payment",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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
}
