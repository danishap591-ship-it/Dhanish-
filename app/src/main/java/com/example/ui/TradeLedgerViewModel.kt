package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CatalogItemEntity
import com.example.data.CreateInvoiceInput
import com.example.data.InvoiceWithDetails
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalaryType
import com.example.data.ShopPinHasher
import com.example.data.ShopProfileEntity
import com.example.data.StaffMemberEntity
import com.example.data.StaffPaymentMode
import com.example.data.StaffSalaryPaymentEntity
import com.example.data.TradeLedgerRepository
import com.example.data.roundMoney
import com.example.util.DateFormats
import com.example.util.TradeLedgerBackupData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max

data class TopItemStat(
    val name: String,
    val quantity: Double,
    val unitLabel: String,
    val revenue: Double
)

data class DailyBarPoint(
    val dayKey: String,
    val shortLabel: String,
    val dateLabel: String,
    val cashCollected: Double,
    val digitalCollected: Double,
    val creditPending: Double,
    val grossSales: Double
)

data class PaymentLedgerRow(
    val paymentId: String,
    val invoiceId: String,
    val invoiceNumber: String,
    val customerName: String,
    val amount: Double,
    val method: String,
    val digitalChannel: String,
    val referenceCode: String,
    val recordedAt: Long
)

data class DailyReportUiState(
    val dayKey: String = DateFormats.todayKey(),
    val dayLabel: String = "Today",
    val totalInvoicedSales: Double = 0.0,
    val cashCollected: Double = 0.0,
    val digitalCollected: Double = 0.0,
    val pendingCreditToday: Double = 0.0,
    val totalAllTimeReceivables: Double = 0.0,
    val invoiceCount: Int = 0,
    val paidCount: Int = 0,
    val partialCount: Int = 0,
    val unpaidCount: Int = 0,
    val averageTicket: Double = 0.0,
    val topItems: List<TopItemStat> = emptyList(),
    val sevenDayTrend: List<DailyBarPoint> = emptyList(),
    val dayPayments: List<PaymentLedgerRow> = emptyList()
) {
    val totalCollected: Double get() = roundMoney(cashCollected + digitalCollected)
}

enum class StaffSalaryStatus {
    PAID,
    PARTIAL,
    PENDING
}

data class StaffSalaryRowUi(
    val staff: StaffMemberEntity,
    val periodKey: String,
    val periodLabel: String,
    val paidAmount: Double,
    val pendingAmount: Double,
    val status: StaffSalaryStatus,
    val latestPeriodPayment: StaffSalaryPaymentEntity?,
    val periodPayments: List<StaffSalaryPaymentEntity>,
    val allPayments: List<StaffSalaryPaymentEntity>
)

data class StaffSalaryUiState(
    val staffRows: List<StaffSalaryRowUi> = emptyList(),
    val totalSalaryPaid: Double = 0.0,
    val totalPendingSalary: Double = 0.0,
    val paidCount: Int = 0,
    val pendingCount: Int = 0
)

class TradeLedgerViewModel(
    private val repository: TradeLedgerRepository,
    private val shopId: String
) : ViewModel() {

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _isShopLoaded = MutableStateFlow(false)
    val isShopLoaded: StateFlow<Boolean> = _isShopLoaded.asStateFlow()

    private val _isPinUnlocked = MutableStateFlow(false)
    val isPinUnlocked: StateFlow<Boolean> = _isPinUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureShopProfileInitialized()
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Unable to connect to your shop ledger."
                }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreStream(
        fallback: T,
        label: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label for shop $shopId", rootError)
        _syncError.value = rootError.localizedMessage ?: "Failed to sync $label"
        emit(fallback)
    }

    val shopProfile: StateFlow<ShopProfileEntity> = repository.shopProfile
        .map { profile ->
            _isShopLoaded.value = true
            profile
        }
        .unwrapFirestoreStream(ShopProfileEntity(id = shopId, ownerUid = shopId), "shop profile")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ShopProfileEntity(id = shopId, ownerUid = shopId)
        )

    val catalogItems: StateFlow<List<CatalogItemEntity>> = repository.catalogItems
        .unwrapFirestoreStream(emptyList(), "catalog")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val invoices: StateFlow<List<InvoiceWithDetails>> = repository.invoices
        .unwrapFirestoreStream(emptyList(), "invoices")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val staffSalaryState: StateFlow<StaffSalaryUiState> = repository.staffWithPayments
        .map { list ->
            val todayKey = DateFormats.todayKey()
            val monthKey = DateFormats.currentMonthKey()
            val monthLabel = DateFormats.displayCurrentMonth()

            val rows = list.map { entry ->
                val staff = entry.staff
                val isDaily = staff.salaryType == SalaryType.DAILY
                val periodKey = if (isDaily) todayKey else monthKey
                val periodLabel = if (isDaily) "Today" else monthLabel
                val periodPayments = entry.payments
                    .filter { it.periodKey == periodKey }
                    .sortedByDescending { it.paidAtMillis }
                val paid = roundMoney(periodPayments.sumOf { it.amount })
                val pending = roundMoney(max(0.0, staff.salaryAmount - paid))
                val status = when {
                    staff.salaryAmount <= 0.0 && paid <= 0.0 -> StaffSalaryStatus.PENDING
                    paid >= staff.salaryAmount - 0.005 -> StaffSalaryStatus.PAID
                    paid > 0.0 -> StaffSalaryStatus.PARTIAL
                    else -> StaffSalaryStatus.PENDING
                }
                StaffSalaryRowUi(
                    staff = staff,
                    periodKey = periodKey,
                    periodLabel = periodLabel,
                    paidAmount = paid,
                    pendingAmount = pending,
                    status = status,
                    latestPeriodPayment = periodPayments.firstOrNull(),
                    periodPayments = periodPayments,
                    allPayments = entry.payments.sortedByDescending { it.paidAtMillis }
                )
            }

            StaffSalaryUiState(
                staffRows = rows,
                totalSalaryPaid = roundMoney(rows.sumOf { it.paidAmount }),
                totalPendingSalary = roundMoney(rows.sumOf { it.pendingAmount }),
                paidCount = rows.count { it.status == StaffSalaryStatus.PAID },
                pendingCount = rows.count { it.status != StaffSalaryStatus.PAID }
            )
        }
        .unwrapFirestoreStream(StaffSalaryUiState(), "staff salary")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StaffSalaryUiState()
        )

    private val _selectedDayKey = MutableStateFlow(DateFormats.todayKey())
    val selectedDayKey: StateFlow<String> = _selectedDayKey.asStateFlow()

    val dailyReport: StateFlow<DailyReportUiState> = combine(
        repository.invoices.unwrapFirestoreStream(emptyList(), "report invoices"),
        repository.allPayments.unwrapFirestoreStream(emptyList(), "report payments"),
        _selectedDayKey
    ) { allInvoices, allPayments, dayKey ->
        val dayInvoices = allInvoices.filter { it.invoice.dayKey == dayKey }
        val invoiceMap = allInvoices.associateBy { it.invoice.id }

        val totalSales = roundMoney(dayInvoices.sumOf { it.invoice.totalAmount })
        val pendingToday = roundMoney(
            dayInvoices.sumOf { max(0.0, it.invoice.totalAmount - it.invoice.paidAmount) }
        )
        val totalAllTimeReceivables = roundMoney(
            allInvoices.sumOf { max(0.0, it.invoice.totalAmount - it.invoice.paidAmount) }
        )

        val dayPaymentEntities = allPayments.filter { it.dayKey == dayKey }
        val cashCollected = roundMoney(
            dayPaymentEntities.filter { it.method == PaymentMethod.CASH }.sumOf { it.amount }
        )
        val digitalCollected = roundMoney(
            dayPaymentEntities.filter { it.method == PaymentMethod.DIGITAL }.sumOf { it.amount }
        )

        val paidCount = dayInvoices.count { it.invoice.paymentStatus == PaymentStatus.PAID }
        val partialCount = dayInvoices.count { it.invoice.paymentStatus == PaymentStatus.PARTIAL }
        val unpaidCount = dayInvoices.count { it.invoice.paymentStatus == PaymentStatus.UNPAID }
        val avgTicket = if (dayInvoices.isEmpty()) 0.0 else roundMoney(totalSales / dayInvoices.size)

        val topItems = dayInvoices
            .flatMap { it.items }
            .groupBy { it.name.trim() to it.unitLabel }
            .map { (key, lines) ->
                TopItemStat(
                    name = key.first,
                    quantity = lines.sumOf { it.quantity },
                    unitLabel = key.second,
                    revenue = roundMoney(lines.sumOf { it.lineTotal })
                )
            }
            .sortedByDescending { it.revenue }
            .take(5)

        val trend = (-6..0).map { offset ->
            val key = DateFormats.dayKeyOffset(offset)
            val invForDay = allInvoices.filter { it.invoice.dayKey == key }
            val payForDay = allPayments.filter { it.dayKey == key }
            val cash = roundMoney(payForDay.filter { it.method == PaymentMethod.CASH }.sumOf { it.amount })
            val digital = roundMoney(payForDay.filter { it.method == PaymentMethod.DIGITAL }.sumOf { it.amount })
            val credit = roundMoney(
                invForDay.sumOf { max(0.0, it.invoice.totalAmount - it.invoice.paidAmount) }
            )
            DailyBarPoint(
                dayKey = key,
                shortLabel = DateFormats.shortLabelForDayKey(key),
                dateLabel = DateFormats.shortDateForDayKey(key),
                cashCollected = cash,
                digitalCollected = digital,
                creditPending = credit,
                grossSales = roundMoney(invForDay.sumOf { it.invoice.totalAmount })
            )
        }

        val dayPaymentRows = dayPaymentEntities.map { payment ->
            val inv = invoiceMap[payment.invoiceId]?.invoice
            PaymentLedgerRow(
                paymentId = payment.id,
                invoiceId = payment.invoiceId,
                invoiceNumber = inv?.invoiceNumber ?: "#${payment.invoiceId.take(6)}",
                customerName = inv?.customerName ?: "Customer",
                amount = payment.amount,
                method = payment.method,
                digitalChannel = payment.digitalChannel,
                referenceCode = payment.referenceCode,
                recordedAt = payment.recordedAtMillis
            )
        }

        DailyReportUiState(
            dayKey = dayKey,
            dayLabel = DateFormats.displayDateForDayKey(dayKey),
            totalInvoicedSales = totalSales,
            cashCollected = cashCollected,
            digitalCollected = digitalCollected,
            pendingCreditToday = pendingToday,
            totalAllTimeReceivables = totalAllTimeReceivables,
            invoiceCount = dayInvoices.size,
            paidCount = paidCount,
            partialCount = partialCount,
            unpaidCount = unpaidCount,
            averageTicket = avgTicket,
            topItems = topItems,
            sevenDayTrend = trend,
            dayPayments = dayPaymentRows
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DailyReportUiState()
    )

    fun clearError() {
        _syncError.value = null
    }

    fun verifyAndUnlockPin(pin: String): Boolean {
        val profile = shopProfile.value
        val ok = ShopPinHasher.verifyPin(pin.trim(), profile.accessPinSalt, profile.accessPinHash)
        if (ok) {
            _isPinUnlocked.value = true
        }
        return ok
    }

    fun lockShopNow() {
        if (shopProfile.value.hasAccessPin) {
            _isPinUnlocked.value = false
        }
    }

    fun setShopAccessPin(pin: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.setShopAccessPin(pin)
            if (res.isSuccess) {
                _isPinUnlocked.value = true
                onDone(true)
            } else {
                _syncError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save Shop Access Code"
                onDone(false)
            }
        }
    }

    fun clearShopAccessPin(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.clearShopAccessPin()
            if (res.isSuccess) {
                _isPinUnlocked.value = true
                onDone(true)
            } else {
                _syncError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to remove Shop Access Code"
                onDone(false)
            }
        }
    }

    fun observeInvoice(invoiceId: String): Flow<InvoiceWithDetails?> =
        repository.observeInvoice(invoiceId)
            .unwrapFirestoreStream(null, "invoice detail")

    fun selectReportDay(dayKey: String) {
        _selectedDayKey.value = dayKey
    }

    fun stepReportDay(deltaDays: Int) {
        val current = _selectedDayKey.value
        val trendKeys = (-30..0).map { DateFormats.dayKeyOffset(it) }
        val idx = trendKeys.indexOf(current)
        if (idx != -1) {
            val nextIdx = (idx + deltaDays).coerceIn(0, trendKeys.lastIndex)
            _selectedDayKey.value = trendKeys[nextIdx]
        } else {
            _selectedDayKey.value = DateFormats.todayKey()
        }
    }

    fun createInvoice(input: CreateInvoiceInput, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repository.createInvoice(input)
                .onSuccess { newId -> onCreated(newId) }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to create invoice"
                }
        }
    }

    fun recordPayment(
        invoiceId: String,
        amount: Double,
        method: String,
        digitalChannel: String,
        referenceCode: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordPayment(
                invoiceId = invoiceId,
                amount = amount,
                method = method,
                digitalChannel = digitalChannel,
                referenceCode = referenceCode
            )
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to record payment"
                }
        }
    }

    fun updateInvoiceCustomization(
        invoiceId: String,
        headerTitle: String,
        accentTheme: String,
        notes: String,
        showBusinessPhone: Boolean,
        showTaxId: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateInvoiceCustomization(
                invoiceId = invoiceId,
                headerTitle = headerTitle,
                accentTheme = accentTheme,
                notes = notes,
                showBusinessPhone = showBusinessPhone,
                showTaxId = showTaxId
            )
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to update invoice layout"
                }
        }
    }

    fun deleteInvoice(invoiceId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteInvoice(invoiceId)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to delete invoice"
                }
        }
    }

    fun saveCatalogItem(item: CatalogItemEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCatalogItem(item)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to save catalog item"
                }
        }
    }

    fun deleteCatalogItem(id: String) {
        viewModelScope.launch {
            repository.deleteCatalogItem(id)
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to delete catalog item"
                }
        }
    }

    fun saveShopProfile(profile: ShopProfileEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveShopProfile(profile)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to save shop profile"
                }
        }
    }

    fun saveStaffMember(staff: StaffMemberEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStaffMember(staff)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to save staff member"
                }
        }
    }

    fun deleteStaffMember(staffId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStaffMember(staffId)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to remove staff member"
                }
        }
    }

    fun recordStaffSalaryPayment(
        staffId: String,
        amount: Double? = null,
        paymentMode: String = StaffPaymentMode.CASH,
        note: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordStaffSalaryPayment(
                staffId = staffId,
                amount = amount,
                paymentMode = paymentMode,
                note = note
            )
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to record salary payment"
                }
        }
    }

    fun deleteStaffSalaryPayment(paymentId: String) {
        viewModelScope.launch {
            repository.deleteStaffSalaryPayment(paymentId)
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to delete salary payment"
                }
        }
    }

    suspend fun generateBackupJson(): String = repository.exportBackupJson()

    suspend fun generateSalesCsv(): String = repository.exportSalesCsv()

    suspend fun generateStaffSalaryCsv(): String = repository.exportStaffSalaryCsv()

    fun restoreFromBackup(
        backup: TradeLedgerBackupData,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.restoreBackup(backup)
                .onSuccess { onDone() }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Failed to restore backup"
                }
        }
    }

    private companion object {
        const val TAG = "TradeLedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
