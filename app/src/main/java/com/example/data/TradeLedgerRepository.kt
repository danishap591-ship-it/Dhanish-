package com.example.data

import android.content.Context
import com.example.R
import com.example.util.BackupSerializer
import com.example.util.DateFormats
import com.example.util.TradeLedgerBackupData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.roundToLong

data class DraftLineItem(
    val catalogItemId: String? = null,
    val name: String,
    val quantity: Double,
    val unitLabel: String,
    val unitPrice: Double
) {
    val lineTotal: Double get() = roundMoney(quantity * unitPrice)
}

data class CreateInvoiceInput(
    val customerName: String,
    val customerPhone: String,
    val items: List<DraftLineItem>,
    val discountInput: Double,
    val discountIsPercent: Boolean,
    val taxRate: Double,
    val initialPaymentAmount: Double,
    val paymentMethod: String,
    val digitalChannel: String,
    val referenceCode: String,
    val notes: String,
    val headerTitle: String,
    val accentTheme: String,
    val showBusinessPhone: Boolean,
    val showTaxId: Boolean
)

fun roundMoney(value: Double): Double = (value * 100.0).roundToLong() / 100.0

class TradeLedgerRepository(
    private val db: FirebaseFirestore,
    private val shopId: String,
    private val ownerEmail: String = "",
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(
        context: Context,
        shopId: String,
        ownerEmail: String = ""
    ) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        shopId = shopId,
        ownerEmail = ownerEmail
    )

    private val shopRef: DocumentReference = db.collection("shops").document(shopId)
    private val catalogCollection = shopRef.collection("catalogItems")
    private val invoicesCollection = shopRef.collection("invoices")
    private val invoiceItemsCollection = shopRef.collection("invoiceItems")
    private val paymentsCollection = shopRef.collection("payments")
    private val staffCollection = shopRef.collection("staff")
    private val staffPaymentsCollection = shopRef.collection("staffPayments")

    private fun requireShopOwner(): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing shop data.")
        check(uid == shopId) { "Authenticated account changed; refusing cross-shop operation." }
        require(shopId.isNotBlank()) { "Shop ID must not be blank." }
        return uid
    }

    private fun <T> Flow<T>.logAndRethrowFirestoreErrors(
        opType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == shopId) {
            handleFirestoreError(exceptionToLog, opType, path)
        }
        throw error
    }

    val shopProfile: Flow<ShopProfileEntity> = flow {
        requireShopOwner()
        emitAll(
            shopRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        ShopProfileEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: ShopProfileEntity(
                        id = shopId,
                        ownerUid = shopId,
                        ownerEmail = ownerEmail
                    )
                }
                .logAndRethrowFirestoreErrors(OperationType.GET, shopRef.path)
        )
    }

    val catalogItems: Flow<List<CatalogItemEntity>> = flow {
        requireShopOwner()
        emitAll(
            catalogCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CatalogItemEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, catalogCollection.path)
        )
    }

    private val rawInvoices: Flow<List<InvoiceEntity>> = flow {
        requireShopOwner()
        emitAll(
            invoicesCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InvoiceEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, invoicesCollection.path)
        )
    }

    private val rawInvoiceItems: Flow<List<InvoiceItemEntity>> = flow {
        requireShopOwner()
        emitAll(
            invoiceItemsCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InvoiceItemEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, invoiceItemsCollection.path)
        )
    }

    val allPayments: Flow<List<PaymentEntity>> = flow {
        requireShopOwner()
        emitAll(
            paymentsCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.recordedAtMillis }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, paymentsCollection.path)
        )
    }

    val invoices: Flow<List<InvoiceWithDetails>> = combine(
        rawInvoices,
        rawInvoiceItems,
        allPayments
    ) { invoiceList, itemList, paymentList ->
        val itemsByInvoice = itemList.groupBy { it.invoiceId }
        val paymentsByInvoice = paymentList.groupBy { it.invoiceId }
        invoiceList.map { invoice ->
            InvoiceWithDetails(
                invoice = invoice,
                items = itemsByInvoice[invoice.id].orEmpty(),
                payments = paymentsByInvoice[invoice.id].orEmpty()
                    .sortedByDescending { it.recordedAtMillis }
            )
        }
    }

    private val rawStaffMembers: Flow<List<StaffMemberEntity>> = flow {
        requireShopOwner()
        emitAll(
            staffCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffMemberEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, staffCollection.path)
        )
    }

    private val rawStaffPayments: Flow<List<StaffSalaryPaymentEntity>> = flow {
        requireShopOwner()
        emitAll(
            staffPaymentsCollection.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffSalaryPaymentEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.paidAtMillis }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, staffPaymentsCollection.path)
        )
    }

    val staffWithPayments: Flow<List<StaffWithPayments>> = combine(
        rawStaffMembers,
        rawStaffPayments
    ) { staffList, paymentList ->
        val paymentsByStaff = paymentList.groupBy { it.staffId }
        staffList.map { staff ->
            StaffWithPayments(
                staff = staff,
                payments = paymentsByStaff[staff.id].orEmpty()
                    .sortedByDescending { it.paidAtMillis }
            )
        }
    }

    fun observeInvoice(invoiceId: String): Flow<InvoiceWithDetails?> =
        invoices.map { list -> list.firstOrNull { it.invoice.id == invoiceId } }

    suspend fun ensureShopProfileInitialized(): Result<ShopProfileEntity> {
        return try {
            requireShopOwner()
            val snap = shopRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    ShopProfileEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: ShopProfileEntity(id = shopId, ownerUid = shopId, ownerEmail = ownerEmail)
                Result.success(existing)
            } else {
                val defaultProfile = ShopProfileEntity(
                    id = shopId,
                    ownerUid = shopId,
                    ownerEmail = ownerEmail.take(150)
                )
                shopRef.set(shopProfileCreateMap(defaultProfile)).await()
                Result.success(defaultProfile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, shopRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveShopProfile(profile: ShopProfileEntity): Result<Unit> {
        return try {
            requireShopOwner()
            val clean = sanitizeShopProfile(profile)
            val snap = shopRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "businessName" to clean.businessName,
                    "tagline" to clean.tagline,
                    "address" to clean.address,
                    "phone" to clean.phone,
                    "taxIdLabel" to clean.taxIdLabel,
                    "taxIdValue" to clean.taxIdValue,
                    "currencySymbol" to clean.currencySymbol,
                    "defaultTaxRate" to clean.defaultTaxRate,
                    "invoicePrefix" to clean.invoicePrefix,
                    "footerNote" to clean.footerNote,
                    "accentTemplate" to clean.accentTemplate,
                    "showTaxBreakdown" to clean.showTaxBreakdown,
                    "showDigitalPayHint" to clean.showDigitalPayHint,
                    "digitalPayHandle" to clean.digitalPayHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (clean.ownerEmail.isNotBlank()) {
                    updates["ownerEmail"] = clean.ownerEmail
                }
                shopRef.update(updates).await()
            } else {
                shopRef.set(shopProfileCreateMap(clean)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, shopRef.path)
            Result.failure(e)
        }
    }

    suspend fun setShopAccessPin(pin: String): Result<Unit> {
        return try {
            requireShopOwner()
            val trimmed = pin.trim()
            require(trimmed.length in 4..12) { "Shop Access Code must be 4 to 12 characters." }
            ensureShopProfileInitialized().getOrThrow()
            val salt = ShopPinHasher.generateSaltHex()
            val hash = ShopPinHasher.hashPin(trimmed, salt)
            shopRef.update(
                mapOf(
                    "accessPinHash" to hash,
                    "accessPinSalt" to salt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, shopRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearShopAccessPin(): Result<Unit> {
        return try {
            requireShopOwner()
            val snap = shopRef.get().await()
            if (snap.exists()) {
                shopRef.update(
                    mapOf(
                        "accessPinHash" to "",
                        "accessPinSalt" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, shopRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveCatalogItem(item: CatalogItemEntity): Result<String> {
        var targetPath = catalogCollection.path
        return try {
            requireShopOwner()
            val cleanName = item.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Catalog item name cannot be blank." }
            val cleanUnit = item.unitLabel.trim().ifBlank { "pcs" }.take(20)
            val cleanCategory = item.category.trim().ifBlank { "General" }.take(60)
            val cleanSku = item.sku.trim().take(60)
            val cleanPrice = roundMoney(item.unitPrice.coerceAtLeast(0.0))
            val cleanStock = item.stockQty.coerceAtLeast(0.0)

            if (item.id.isBlank()) {
                val docRef = catalogCollection.document()
                targetPath = docRef.path
                docRef.set(
                    mapOf(
                        "shopId" to shopId,
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "unitPrice" to cleanPrice,
                        "unitLabel" to cleanUnit,
                        "category" to cleanCategory,
                        "stockQty" to cleanStock,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = catalogCollection.document(item.id)
                targetPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "unitPrice" to cleanPrice,
                        "unitLabel" to cleanUnit,
                        "category" to cleanCategory,
                        "stockQty" to cleanStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(item.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(id: String): Result<Unit> {
        if (id.isBlank()) return Result.success(Unit)
        val docRef = catalogCollection.document(id)
        return try {
            requireShopOwner()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createInvoice(input: CreateInvoiceInput): Result<String> {
        var targetPath = invoicesCollection.path
        return try {
            requireShopOwner()
            require(input.items.isNotEmpty()) { "Invoice must contain at least one item." }
            val profile = ensureShopProfileInitialized().getOrThrow()

            val now = System.currentTimeMillis()
            val dayKey = DateFormats.dayKeyFromMillis(now)

            val subtotal = roundMoney(input.items.sumOf { it.lineTotal })
            val rawDiscount = if (input.discountIsPercent) {
                subtotal * (input.discountInput.coerceIn(0.0, 100.0) / 100.0)
            } else {
                input.discountInput.coerceAtLeast(0.0)
            }
            val discountAmount = roundMoney(rawDiscount.coerceAtMost(subtotal))
            val taxableBase = max(0.0, subtotal - discountAmount)
            val safeTaxRate = input.taxRate.coerceIn(0.0, 100.0)
            val taxAmount = roundMoney(taxableBase * (safeTaxRate / 100.0))
            val totalAmount = roundMoney(taxableBase + taxAmount)

            val paidAmount = when (input.paymentMethod) {
                PaymentMethod.CREDIT -> 0.0
                else -> roundMoney(input.initialPaymentAmount.coerceIn(0.0, totalAmount))
            }

            val paymentStatus = when {
                totalAmount <= 0.0 || paidAmount >= totalAmount - 0.005 -> PaymentStatus.PAID
                paidAmount > 0.0 -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            val primaryMethod = when {
                paidAmount <= 0.0 && totalAmount > 0.0 -> PaymentMethod.CREDIT
                input.paymentMethod in setOf(
                    PaymentMethod.CASH,
                    PaymentMethod.DIGITAL,
                    PaymentMethod.CREDIT,
                    PaymentMethod.MIXED
                ) -> input.paymentMethod
                else -> PaymentMethod.CASH
            }

            val seqStr = profile.nextInvoiceSequence.coerceAtLeast(1).toString().padStart(4, '0')
            val cleanPrefix = profile.invoicePrefix.trim().ifBlank { "INV-" }.take(12)
            val invoiceNumber = "$cleanPrefix$seqStr".take(32)

            val safeTheme = if (input.accentTheme in VALID_THEMES) input.accentTheme else InvoiceTheme.EMERALD
            val invoiceRef = invoicesCollection.document()
            targetPath = invoiceRef.path

            val stockDeltas = input.items
                .mapNotNull { item -> item.catalogItemId?.takeIf { it.isNotBlank() }?.let { it to item.quantity } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, qtys) -> qtys.sum() }

            val trackedCatalogSnaps = stockDeltas.keys.mapNotNull { catId ->
                val snap = catalogCollection.document(catId).get().await()
                if (snap.exists()) {
                    val currentQty = snap.getDouble("stockQty") ?: 0.0
                    catId to currentQty
                } else null
            }.toMap()

            val batch = db.batch()
            batch.set(
                invoiceRef,
                mapOf(
                    "shopId" to shopId,
                    "invoiceNumber" to invoiceNumber,
                    "customerName" to input.customerName.trim().ifBlank { "Walk-in Customer" }.take(120),
                    "customerPhone" to input.customerPhone.trim().take(40),
                    "subtotal" to subtotal,
                    "discountAmount" to discountAmount,
                    "discountIsPercent" to input.discountIsPercent,
                    "discountInput" to input.discountInput.coerceAtLeast(0.0),
                    "taxRate" to safeTaxRate,
                    "taxAmount" to taxAmount,
                    "totalAmount" to totalAmount,
                    "paidAmount" to paidAmount,
                    "paymentStatus" to paymentStatus,
                    "primaryMethod" to primaryMethod,
                    "notes" to input.notes.trim().take(500),
                    "headerTitle" to input.headerTitle.trim().ifBlank { "INVOICE" }.take(40),
                    "accentTheme" to safeTheme,
                    "showBusinessPhone" to input.showBusinessPhone,
                    "showTaxId" to input.showTaxId,
                    "createdAtMillis" to now,
                    "dayKey" to dayKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            input.items.forEach { item ->
                val lineRef = invoiceItemsCollection.document()
                val lineMap = mutableMapOf<String, Any>(
                    "shopId" to shopId,
                    "invoiceId" to invoiceRef.id,
                    "name" to item.name.trim().ifBlank { "Item" }.take(120),
                    "quantity" to item.quantity.coerceAtLeast(0.001),
                    "unitLabel" to item.unitLabel.trim().ifBlank { "pcs" }.take(20),
                    "unitPrice" to roundMoney(item.unitPrice.coerceAtLeast(0.0)),
                    "lineTotal" to roundMoney(item.lineTotal.coerceAtLeast(0.0)),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (!item.catalogItemId.isNullOrBlank()) {
                    lineMap["catalogItemId"] = item.catalogItemId
                }
                batch.set(lineRef, lineMap)
            }

            trackedCatalogSnaps.forEach { (catId, currentQty) ->
                if (currentQty > 0.0) {
                    val delta = stockDeltas[catId] ?: 0.0
                    val updatedQty = max(0.0, roundMoney(currentQty - delta))
                    batch.update(
                        catalogCollection.document(catId),
                        mapOf(
                            "stockQty" to updatedQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (paidAmount > 0.0) {
                val paymentRef = paymentsCollection.document()
                val payMethod = if (input.paymentMethod == PaymentMethod.DIGITAL) {
                    PaymentMethod.DIGITAL
                } else {
                    PaymentMethod.CASH
                }
                val channel = if (payMethod == PaymentMethod.DIGITAL) {
                    input.digitalChannel.trim().take(40)
                } else {
                    ""
                }
                batch.set(
                    paymentRef,
                    mapOf(
                        "shopId" to shopId,
                        "invoiceId" to invoiceRef.id,
                        "amount" to paidAmount,
                        "method" to payMethod,
                        "digitalChannel" to channel,
                        "referenceCode" to input.referenceCode.trim().take(80),
                        "recordedAtMillis" to now,
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                shopRef,
                mapOf(
                    "nextInvoiceSequence" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(invoiceRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        invoiceId: String,
        amount: Double,
        method: String,
        digitalChannel: String,
        referenceCode: String
    ): Result<Unit> {
        val invoiceRef = invoicesCollection.document(invoiceId)
        return try {
            requireShopOwner()
            require(invoiceId.isNotBlank()) { "Invoice ID must not be blank." }
            val invSnap = invoiceRef.get().await()
            val invoice = invSnap.toObject(
                InvoiceEntity::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Invoice not found."))

            if (invoice.paymentStatus == PaymentStatus.PAID) {
                return Result.success(Unit)
            }

            val remaining = roundMoney(max(0.0, invoice.totalAmount - invoice.paidAmount))
            val applied = roundMoney(amount.coerceIn(0.0, remaining))
            if (applied <= 0.0) return Result.success(Unit)

            val existingPayments = paymentsCollection
                .whereEqualTo("invoiceId", invoiceId)
                .get()
                .await()
                .toObjects(PaymentEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val normalizedMethod = if (method == PaymentMethod.DIGITAL) {
                PaymentMethod.DIGITAL
            } else {
                PaymentMethod.CASH
            }
            val now = System.currentTimeMillis()
            val dayKey = DateFormats.dayKeyFromMillis(now)
            val newPaid = roundMoney((invoice.paidAmount + applied).coerceAtMost(invoice.totalAmount))
            val newStatus = if (newPaid >= invoice.totalAmount - 0.005) {
                PaymentStatus.PAID
            } else {
                PaymentStatus.PARTIAL
            }
            val allMethods = (existingPayments.map { it.method } + normalizedMethod).distinct()
            val newPrimaryMethod = if (allMethods.size > 1) {
                PaymentMethod.MIXED
            } else {
                allMethods.firstOrNull() ?: normalizedMethod
            }

            val batch = db.batch()
            val paymentRef = paymentsCollection.document()
            batch.set(
                paymentRef,
                mapOf(
                    "shopId" to shopId,
                    "invoiceId" to invoiceId,
                    "amount" to applied,
                    "method" to normalizedMethod,
                    "digitalChannel" to if (normalizedMethod == PaymentMethod.DIGITAL) {
                        digitalChannel.trim().take(40)
                    } else "",
                    "referenceCode" to referenceCode.trim().take(80),
                    "recordedAtMillis" to now,
                    "dayKey" to dayKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                invoiceRef,
                mapOf(
                    "paidAmount" to newPaid,
                    "paymentStatus" to newStatus,
                    "primaryMethod" to newPrimaryMethod,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invoiceRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateInvoiceCustomization(
        invoiceId: String,
        headerTitle: String,
        accentTheme: String,
        notes: String,
        showBusinessPhone: Boolean,
        showTaxId: Boolean
    ): Result<Unit> {
        val invoiceRef = invoicesCollection.document(invoiceId)
        return try {
            requireShopOwner()
            require(invoiceId.isNotBlank()) { "Invoice ID must not be blank." }
            val safeTheme = if (accentTheme in VALID_THEMES) accentTheme else InvoiceTheme.EMERALD
            invoiceRef.update(
                mapOf(
                    "headerTitle" to headerTitle.trim().ifBlank { "INVOICE" }.take(40),
                    "accentTheme" to safeTheme,
                    "notes" to notes.trim().take(500),
                    "showBusinessPhone" to showBusinessPhone,
                    "showTaxId" to showTaxId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invoiceRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> {
        if (invoiceId.isBlank()) return Result.success(Unit)
        val invoiceRef = invoicesCollection.document(invoiceId)
        return try {
            requireShopOwner()
            val itemRefs = invoiceItemsCollection.whereEqualTo("invoiceId", invoiceId).get().await()
                .documents.map { it.reference }
            val paymentRefs = paymentsCollection.whereEqualTo("invoiceId", invoiceId).get().await()
                .documents.map { it.reference }
            commitInBatches(itemRefs + paymentRefs + invoiceRef) { batch, ref ->
                batch.delete(ref)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, invoiceRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveStaffMember(staff: StaffMemberEntity): Result<String> {
        var targetPath = staffCollection.path
        return try {
            requireShopOwner()
            val cleanName = staff.name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Staff name cannot be blank." }
            val cleanRole = staff.role.trim().ifBlank { "Staff" }.take(60)
            val cleanType = if (staff.salaryType == SalaryType.DAILY) SalaryType.DAILY else SalaryType.MONTHLY
            val cleanSalary = roundMoney(staff.salaryAmount.coerceAtLeast(0.0))

            if (staff.id.isBlank()) {
                val docRef = staffCollection.document()
                targetPath = docRef.path
                val now = System.currentTimeMillis()
                docRef.set(
                    mapOf(
                        "shopId" to shopId,
                        "name" to cleanName,
                        "role" to cleanRole,
                        "salaryType" to cleanType,
                        "salaryAmount" to cleanSalary,
                        "createdAtMillis" to now,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = staffCollection.document(staff.id)
                targetPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "role" to cleanRole,
                        "salaryType" to cleanType,
                        "salaryAmount" to cleanSalary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(staff.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffMember(staffId: String): Result<Unit> {
        if (staffId.isBlank()) return Result.success(Unit)
        val staffRef = staffCollection.document(staffId)
        return try {
            requireShopOwner()
            val paymentRefs = staffPaymentsCollection.whereEqualTo("staffId", staffId).get().await()
                .documents.map { it.reference }
            commitInBatches(paymentRefs + staffRef) { batch, ref ->
                batch.delete(ref)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, staffRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordStaffSalaryPayment(
        staffId: String,
        amount: Double?,
        paymentMode: String,
        note: String = ""
    ): Result<Unit> {
        var targetPath = staffPaymentsCollection.path
        return try {
            requireShopOwner()
            require(staffId.isNotBlank()) { "Staff ID must not be blank." }
            val staffSnap = staffCollection.document(staffId).get().await()
            val staff = staffSnap.toObject(
                StaffMemberEntity::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Staff member not found."))

            val existingPayments = staffPaymentsCollection
                .whereEqualTo("staffId", staffId)
                .get()
                .await()
                .toObjects(
                    StaffSalaryPaymentEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )

            val now = System.currentTimeMillis()
            val periodKey = if (staff.salaryType == SalaryType.DAILY) {
                DateFormats.dayKeyFromMillis(now)
            } else {
                DateFormats.monthKeyFromMillis(now)
            }
            val alreadyPaid = roundMoney(
                existingPayments.filter { it.periodKey == periodKey }.sumOf { it.amount }
            )
            val remaining = roundMoney(max(0.0, staff.salaryAmount - alreadyPaid))
            val payAmount = roundMoney(amount?.coerceAtLeast(0.0) ?: remaining)
            if (payAmount <= 0.0) return Result.success(Unit)

            val normalizedMode = if (paymentMode == StaffPaymentMode.UPI) {
                StaffPaymentMode.UPI
            } else {
                StaffPaymentMode.CASH
            }

            val paymentRef = staffPaymentsCollection.document()
            targetPath = paymentRef.path
            paymentRef.set(
                mapOf(
                    "shopId" to shopId,
                    "staffId" to staffId,
                    "amount" to payAmount,
                    "paymentMode" to normalizedMode,
                    "note" to note.trim().take(200),
                    "periodKey" to periodKey,
                    "paidAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffSalaryPayment(paymentId: String): Result<Unit> {
        if (paymentId.isBlank()) return Result.success(Unit)
        val docRef = staffPaymentsCollection.document(paymentId)
        return try {
            requireShopOwner()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun exportBackupJson(): String {
        requireShopOwner()
        val profile = ensureShopProfileInitialized().getOrElse {
            ShopProfileEntity(id = shopId, ownerUid = shopId, ownerEmail = ownerEmail)
        }
        val catalog = fetchCatalogOnce()
        val invoiceDetails = fetchInvoicesWithDetailsOnce()
        val staffDetails = fetchStaffWithPaymentsOnce()
        return BackupSerializer.toJsonString(
            TradeLedgerBackupData(
                exportedAt = System.currentTimeMillis(),
                shopProfile = profile,
                catalogItems = catalog,
                invoices = invoiceDetails,
                staffWithPayments = staffDetails
            )
        )
    }

    suspend fun exportSalesCsv(): String {
        requireShopOwner()
        return BackupSerializer.toSalesCsv(fetchInvoicesWithDetailsOnce())
    }

    suspend fun exportStaffSalaryCsv(): String {
        requireShopOwner()
        return BackupSerializer.toStaffSalaryCsv(fetchStaffWithPaymentsOnce())
    }

    suspend fun restoreBackup(backup: TradeLedgerBackupData): Result<Unit> {
        return try {
            requireShopOwner()
            // 1. Delete existing shop subcollections cleanly in batches
            val existingRefs = listOf(
                staffPaymentsCollection,
                staffCollection,
                paymentsCollection,
                invoiceItemsCollection,
                invoicesCollection,
                catalogCollection
            ).flatMap { col ->
                col.get().await().documents.map { it.reference }
            }
            commitInBatches(existingRefs) { batch, ref -> batch.delete(ref) }

            // 2. Restore shop profile (preserving ownerUid, createdAt, and optional access PIN)
            val cleanProfile = sanitizeShopProfile(backup.shopProfile)
            val shopSnap = shopRef.get().await()
            if (shopSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "businessName" to cleanProfile.businessName,
                    "tagline" to cleanProfile.tagline,
                    "address" to cleanProfile.address,
                    "phone" to cleanProfile.phone,
                    "taxIdLabel" to cleanProfile.taxIdLabel,
                    "taxIdValue" to cleanProfile.taxIdValue,
                    "currencySymbol" to cleanProfile.currencySymbol,
                    "defaultTaxRate" to cleanProfile.defaultTaxRate,
                    "invoicePrefix" to cleanProfile.invoicePrefix,
                    "nextInvoiceSequence" to cleanProfile.nextInvoiceSequence,
                    "footerNote" to cleanProfile.footerNote,
                    "accentTemplate" to cleanProfile.accentTemplate,
                    "showTaxBreakdown" to cleanProfile.showTaxBreakdown,
                    "showDigitalPayHint" to cleanProfile.showDigitalPayHint,
                    "digitalPayHandle" to cleanProfile.digitalPayHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (ownerEmail.isNotBlank()) {
                    updates["ownerEmail"] = ownerEmail.take(150)
                }
                shopRef.update(updates).await()
            } else {
                shopRef.set(shopProfileCreateMap(cleanProfile)).await()
            }

            // 3. Restore catalog items and keep oldId -> newId mapping
            val catalogIdMap = mutableMapOf<String, String>()
            val catalogWrites = backup.catalogItems.map { cat ->
                val ref = catalogCollection.document()
                if (cat.id.isNotBlank()) {
                    catalogIdMap[cat.id] = ref.id
                }
                ref to mapOf(
                    "shopId" to shopId,
                    "name" to cat.name.trim().ifBlank { "Item" }.take(120),
                    "sku" to cat.sku.trim().take(60),
                    "unitPrice" to roundMoney(cat.unitPrice.coerceAtLeast(0.0)),
                    "unitLabel" to cat.unitLabel.trim().ifBlank { "pcs" }.take(20),
                    "category" to cat.category.trim().ifBlank { "General" }.take(60),
                    "stockQty" to cat.stockQty.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            commitInBatches(catalogWrites) { batch, (ref, payload) -> batch.set(ref, payload) }

            // 4. Restore invoices first, then child items & payments (parent exists for existsAfter)
            val invoiceChildWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val invoiceParentWrites = backup.invoices.map { details ->
                val inv = details.invoice
                val invRef = invoicesCollection.document()
                val safeTheme = if (inv.accentTheme in VALID_THEMES) inv.accentTheme else InvoiceTheme.EMERALD
                val safeStatus = if (inv.paymentStatus in VALID_STATUSES) inv.paymentStatus else PaymentStatus.UNPAID
                val safeMethod = if (inv.primaryMethod in VALID_METHODS) inv.primaryMethod else PaymentMethod.CASH
                val createdAtMillis = if (inv.createdAtMillis > 0L) inv.createdAtMillis else System.currentTimeMillis()
                val dayKey = inv.dayKey.takeIf { it.length == 10 } ?: DateFormats.dayKeyFromMillis(createdAtMillis)
                val safeTotal = roundMoney(inv.totalAmount.coerceAtLeast(0.0))
                val safePaid = roundMoney(inv.paidAmount.coerceIn(0.0, safeTotal))

                details.items.forEach { item ->
                    val lineMap = mutableMapOf<String, Any>(
                        "shopId" to shopId,
                        "invoiceId" to invRef.id,
                        "name" to item.name.trim().ifBlank { "Item" }.take(120),
                        "quantity" to item.quantity.coerceAtLeast(0.001),
                        "unitLabel" to item.unitLabel.trim().ifBlank { "pcs" }.take(20),
                        "unitPrice" to roundMoney(item.unitPrice.coerceAtLeast(0.0)),
                        "lineTotal" to roundMoney(item.lineTotal.coerceAtLeast(0.0)),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    val mappedCatId = item.catalogItemId?.let { catalogIdMap[it] }
                    if (!mappedCatId.isNullOrBlank()) {
                        lineMap["catalogItemId"] = mappedCatId
                    }
                    invoiceChildWrites.add(invoiceItemsCollection.document() to lineMap)
                }

                details.payments.forEach { pay ->
                    val payAmt = roundMoney(pay.amount)
                    if (payAmt > 0.0) {
                        val recMillis = if (pay.recordedAtMillis > 0L) pay.recordedAtMillis else createdAtMillis
                        val payDayKey = pay.dayKey.takeIf { it.length == 10 } ?: DateFormats.dayKeyFromMillis(recMillis)
                        val payMethod = if (pay.method == PaymentMethod.DIGITAL) PaymentMethod.DIGITAL else PaymentMethod.CASH
                        invoiceChildWrites.add(
                            paymentsCollection.document() to mapOf(
                                "shopId" to shopId,
                                "invoiceId" to invRef.id,
                                "amount" to payAmt,
                                "method" to payMethod,
                                "digitalChannel" to if (payMethod == PaymentMethod.DIGITAL) pay.digitalChannel.trim().take(40) else "",
                                "referenceCode" to pay.referenceCode.trim().take(80),
                                "recordedAtMillis" to recMillis,
                                "dayKey" to payDayKey,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                invRef to mapOf(
                    "shopId" to shopId,
                    "invoiceNumber" to inv.invoiceNumber.trim().ifBlank { "INV-0101" }.take(32),
                    "customerName" to inv.customerName.trim().ifBlank { "Walk-in Customer" }.take(120),
                    "customerPhone" to inv.customerPhone.trim().take(40),
                    "subtotal" to roundMoney(inv.subtotal.coerceAtLeast(0.0)),
                    "discountAmount" to roundMoney(inv.discountAmount.coerceAtLeast(0.0)),
                    "discountIsPercent" to inv.discountIsPercent,
                    "discountInput" to inv.discountInput.coerceAtLeast(0.0),
                    "taxRate" to inv.taxRate.coerceIn(0.0, 100.0),
                    "taxAmount" to roundMoney(inv.taxAmount.coerceAtLeast(0.0)),
                    "totalAmount" to safeTotal,
                    "paidAmount" to safePaid,
                    "paymentStatus" to safeStatus,
                    "primaryMethod" to safeMethod,
                    "notes" to inv.notes.trim().take(500),
                    "headerTitle" to inv.headerTitle.trim().ifBlank { "INVOICE" }.take(40),
                    "accentTheme" to safeTheme,
                    "showBusinessPhone" to inv.showBusinessPhone,
                    "showTaxId" to inv.showTaxId,
                    "createdAtMillis" to createdAtMillis,
                    "dayKey" to dayKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            commitInBatches(invoiceParentWrites) { batch, (ref, payload) -> batch.set(ref, payload) }
            commitInBatches(invoiceChildWrites) { batch, (ref, payload) -> batch.set(ref, payload) }

            // 5. Restore staff members first, then child salary payments
            val staffChildWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val staffParentWrites = backup.staffWithPayments.map { entry ->
                val s = entry.staff
                val staffRef = staffCollection.document()
                val createdAtMillis = if (s.createdAtMillis > 0L) s.createdAtMillis else System.currentTimeMillis()
                val salaryType = if (s.salaryType == SalaryType.DAILY) SalaryType.DAILY else SalaryType.MONTHLY

                entry.payments.forEach { sp ->
                    val amt = roundMoney(sp.amount)
                    if (amt > 0.0) {
                        val paidAt = if (sp.paidAtMillis > 0L) sp.paidAtMillis else createdAtMillis
                        val fallbackPeriod = if (salaryType == SalaryType.DAILY) {
                            DateFormats.dayKeyFromMillis(paidAt)
                        } else {
                            DateFormats.monthKeyFromMillis(paidAt)
                        }
                        val periodKey = sp.periodKey.trim().takeIf { it.length in 7..10 } ?: fallbackPeriod
                        val mode = if (sp.paymentMode == StaffPaymentMode.UPI) StaffPaymentMode.UPI else StaffPaymentMode.CASH
                        staffChildWrites.add(
                            staffPaymentsCollection.document() to mapOf(
                                "shopId" to shopId,
                                "staffId" to staffRef.id,
                                "amount" to amt,
                                "paymentMode" to mode,
                                "note" to sp.note.trim().take(200),
                                "periodKey" to periodKey,
                                "paidAtMillis" to paidAt,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                staffRef to mapOf(
                    "shopId" to shopId,
                    "name" to s.name.trim().ifBlank { "Staff" }.take(100),
                    "role" to s.role.trim().ifBlank { "Staff" }.take(60),
                    "salaryType" to salaryType,
                    "salaryAmount" to roundMoney(s.salaryAmount.coerceAtLeast(0.0)),
                    "createdAtMillis" to createdAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            commitInBatches(staffParentWrites) { batch, (ref, payload) -> batch.set(ref, payload) }
            commitInBatches(staffChildWrites) { batch, (ref, payload) -> batch.set(ref, payload) }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, shopRef.path)
            Result.failure(e)
        }
    }

    private suspend fun fetchCatalogOnce(): List<CatalogItemEntity> =
        catalogCollection.get().await()
            .toObjects(CatalogItemEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }

    private suspend fun fetchInvoicesWithDetailsOnce(): List<InvoiceWithDetails> {
        val invList = invoicesCollection.get().await()
            .toObjects(InvoiceEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAtMillis }
        val itemList = invoiceItemsCollection.get().await()
            .toObjects(InvoiceItemEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val payList = paymentsCollection.get().await()
            .toObjects(PaymentEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val itemsByInv = itemList.groupBy { it.invoiceId }
        val paysByInv = payList.groupBy { it.invoiceId }
        return invList.map { inv ->
            InvoiceWithDetails(
                invoice = inv,
                items = itemsByInv[inv.id].orEmpty(),
                payments = paysByInv[inv.id].orEmpty().sortedByDescending { it.recordedAtMillis }
            )
        }
    }

    private suspend fun fetchStaffWithPaymentsOnce(): List<StaffWithPayments> {
        val staffList = staffCollection.get().await()
            .toObjects(StaffMemberEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAtMillis }
        val payList = staffPaymentsCollection.get().await()
            .toObjects(StaffSalaryPaymentEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val paysByStaff = payList.groupBy { it.staffId }
        return staffList.map { st ->
            StaffWithPayments(
                staff = st,
                payments = paysByStaff[st.id].orEmpty().sortedByDescending { it.paidAtMillis }
            )
        }
    }

    private suspend fun <T> commitInBatches(
        items: List<T>,
        applyOp: (WriteBatch, T) -> Unit
    ) {
        if (items.isEmpty()) return
        items.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { applyOp(batch, it) }
            batch.commit().await()
        }
    }

    private fun sanitizeShopProfile(profile: ShopProfileEntity): ShopProfileEntity {
        val safeTheme = if (profile.accentTemplate in VALID_THEMES) {
            profile.accentTemplate
        } else {
            InvoiceTheme.EMERALD
        }
        return profile.copy(
            id = shopId,
            ownerUid = shopId,
            ownerEmail = (profile.ownerEmail.ifBlank { ownerEmail }).trim().take(150),
            businessName = profile.businessName.trim().ifBlank { "My Local Shop" }.take(100),
            tagline = profile.tagline.trim().take(150),
            address = profile.address.trim().take(250),
            phone = profile.phone.trim().take(40),
            taxIdLabel = profile.taxIdLabel.trim().ifBlank { "Tax / GST ID" }.take(40),
            taxIdValue = profile.taxIdValue.trim().take(60),
            currencySymbol = profile.currencySymbol.trim().ifBlank { "₹" }.take(8),
            defaultTaxRate = profile.defaultTaxRate.coerceIn(0.0, 100.0),
            invoicePrefix = profile.invoicePrefix.trim().ifBlank { "INV-" }.take(12),
            nextInvoiceSequence = profile.nextInvoiceSequence.coerceAtLeast(1),
            footerNote = profile.footerNote.trim().take(250),
            accentTemplate = safeTheme,
            digitalPayHandle = profile.digitalPayHandle.trim().take(100)
        )
    }

    private fun shopProfileCreateMap(profile: ShopProfileEntity): Map<String, Any> {
        val clean = sanitizeShopProfile(profile)
        return mapOf(
            "ownerUid" to shopId,
            "ownerEmail" to clean.ownerEmail,
            "businessName" to clean.businessName,
            "tagline" to clean.tagline,
            "address" to clean.address,
            "phone" to clean.phone,
            "taxIdLabel" to clean.taxIdLabel,
            "taxIdValue" to clean.taxIdValue,
            "currencySymbol" to clean.currencySymbol,
            "defaultTaxRate" to clean.defaultTaxRate,
            "invoicePrefix" to clean.invoicePrefix,
            "nextInvoiceSequence" to clean.nextInvoiceSequence,
            "footerNote" to clean.footerNote,
            "accentTemplate" to clean.accentTemplate,
            "showTaxBreakdown" to clean.showTaxBreakdown,
            "showDigitalPayHint" to clean.showDigitalPayHint,
            "digitalPayHandle" to clean.digitalPayHandle,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private companion object {
        val VALID_THEMES = setOf(
            InvoiceTheme.EMERALD,
            InvoiceTheme.AMBER,
            InvoiceTheme.SLATE,
            InvoiceTheme.CLASSIC
        )
        val VALID_STATUSES = setOf(
            PaymentStatus.PAID,
            PaymentStatus.PARTIAL,
            PaymentStatus.UNPAID
        )
        val VALID_METHODS = setOf(
            PaymentMethod.CASH,
            PaymentMethod.DIGITAL,
            PaymentMethod.CREDIT,
            PaymentMethod.MIXED
        )
    }
}
