package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Locale

class CloudGroceryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Utente non autenticato con Google.")
    }

    private fun generateShareCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return (1..8).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserLists(userId: String): Flow<List<SharedGroceryList>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "lists"
        emitAll(
            db.collection("lists")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SharedGroceryList::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeItems(listId: String, userId: String): Flow<List<CloudGroceryItem>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        require(listId.isNotBlank()) { "listId must not be blank" }
        val path = "lists/$listId/items"
        emitAll(
            db.collection("lists").document(listId).collection("items")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudGroceryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase(Locale.ITALY) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCoupons(listId: String, userId: String): Flow<List<CloudCoupon>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        require(listId.isNotBlank()) { "listId must not be blank" }
        val path = "lists/$listId/coupons"
        emitAll(
            db.collection("lists").document(listId).collection("coupons")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudCoupon::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeExpenses(listId: String, userId: String): Flow<List<CloudExpenseRecord>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        require(listId.isNotBlank()) { "listId must not be blank" }
        val path = "lists/$listId/expenses"
        emitAll(
            db.collection("lists").document(listId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudExpenseRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserSetup(displayName: String): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid).get().await()
            if (userDoc.exists()) {
                val activeListId = userDoc.getString("activeListId").orEmpty()
                if (activeListId.isNotBlank()) {
                    return Result.success(activeListId)
                }
            }

            val existingLists = db.collection("lists")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
            val chosenListId = if (existingLists.isNotEmpty()) {
                existingLists.first().id
            } else {
                createListInternal(uid, "Spesa di Casa")
            }

            val cleanName = displayName.trim().take(80)
            if (userDoc.exists()) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "activeListId" to chosenListId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("users").document(uid).set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "activeListId" to chosenListId,
                        "selectedChains" to ChainCatalog.DEFAULT_SELECTED,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chosenListId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun createListInternal(uid: String, listName: String): String {
        val cleanListName = listName.trim().take(80).ifBlank { "Spesa di Casa" }
        val listRef = db.collection("lists").document()
        val listId = listRef.id
        val shareCode = generateShareCode()

        listRef.set(
            mapOf(
                "ownerId" to uid,
                "name" to cleanListName,
                "shareCode" to shareCode,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("shareCodes").document(shareCode).set(
            mapOf(
                "listId" to listId,
                "ownerId" to uid,
                "listName" to cleanListName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        return listId
    }

    suspend fun createSharedList(name: String): Result<String> {
        return try {
            val uid = requireUserId()
            val listId = createListInternal(uid, name)
            setActiveList(listId)
            Result.success(listId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "lists")
            Result.failure(e)
        }
    }

    suspend fun setActiveList(listId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "listId blank" }
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "activeListId" to listId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSelectedChains(chains: List<String>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val normalized = ChainCatalog.normalizeSelection(chains).take(12)
            db.collection("users").document(uid).update(
                mapOf(
                    "selectedChains" to normalized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinListByShareCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase(Locale.ROOT)
        if (!code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
            return Result.failure(IllegalArgumentException("Codice condivisione non valido (usa 6-12 caratteri alfanumerici)."))
        }
        var path = "shareCodes/$code"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("shareCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("Nessuna lista trovata con questo codice."))
            }
            val listId = inviteSnap.getString("listId").orEmpty()
            if (listId.isBlank()) {
                return Result.failure(IllegalStateException("Codice non valido."))
            }

            path = "lists/$listId"
            db.collection("lists").document(listId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            setActiveList(listId)
            Result.success(listId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncListMembersToSubcollections(
        listId: String,
        memberUids: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (listId.isBlank() || uid !in memberUids) return Result.success(Unit)
            val normalizedMembers = memberUids.distinct().take(20)
            val targetSet = normalizedMembers.toSet()

            val itemsDocs = db.collection("lists").document(listId).collection("items")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
            val couponDocs = db.collection("lists").document(listId).collection("coupons")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
            val expenseDocs = db.collection("lists").document(listId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents

            val staleRefs = buildList {
                (itemsDocs + couponDocs).forEach { doc ->
                    val existingMembers = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.toSet()
                        .orEmpty()
                    if (existingMembers != targetSet) {
                        add(doc.reference to true)
                    }
                }
                expenseDocs.forEach { doc ->
                    val existingMembers = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.toSet()
                        .orEmpty()
                    if (existingMembers != targetSet) {
                        add(doc.reference to false)
                    }
                }
            }

            staleRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, hasUpdatedAt) ->
                    if (hasUpdatedAt) {
                        batch.update(
                            ref,
                            mapOf(
                                "memberUids" to normalizedMembers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.update(ref, mapOf("memberUids" to normalizedMembers))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "lists/$listId")
            Result.failure(e)
        }
    }

    suspend fun upsertItem(
        listId: String,
        memberUids: List<String>,
        item: CloudGroceryItem
    ): Result<String> {
        var path = "lists/$listId/items"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "listId blank" }
            val safeMembers = (memberUids + uid).distinct().take(20)
            val safeName = item.name.trim().take(120)
            require(safeName.isNotBlank()) { "Nome prodotto obbligatorio" }
            val safeQty = item.quantity.coerceIn(0.01, 1000.0)
            val safePrice = item.price.coerceIn(0.0, 10000.0)
            val safeEstimated = item.estimatedPrice.coerceIn(0.0, 10000.0)
            val safeDiscount = item.discountAmount.coerceIn(0.0, 10000.0)
            val safeStorePrices = item.storePrices
                .filter { it.key.isNotBlank() && it.value > 0.0 && it.value <= 10000.0 }
                .entries.take(15).associate { it.key.take(40) to it.value }

            val colRef = db.collection("lists").document(listId).collection("items")
            if (item.id.isBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mapOf(
                    "listId" to listId,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "name" to safeName,
                    "price" to safePrice,
                    "quantity" to safeQty,
                    "unit" to UnitCatalog.normalize(item.unit).take(16),
                    "category" to CategoryCatalog.normalize(item.category).take(40),
                    "checked" to item.checked,
                    "storeLocation" to item.storeLocation.ifBlank { "Esselunga" }.take(40),
                    "estimatedPrice" to safeEstimated,
                    "storePrices" to safeStorePrices,
                    "discountAmount" to safeDiscount,
                    "discountDetails" to item.discountDetails.take(500),
                    "comparisonNotes" to item.comparisonNotes.take(1000),
                    "barcode" to item.barcode.take(64),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(item.id)
                path = docRef.path
                val payload = mapOf(
                    "name" to safeName,
                    "price" to safePrice,
                    "quantity" to safeQty,
                    "unit" to UnitCatalog.normalize(item.unit).take(16),
                    "category" to CategoryCatalog.normalize(item.category).take(40),
                    "checked" to item.checked,
                    "storeLocation" to item.storeLocation.ifBlank { "Esselunga" }.take(40),
                    "estimatedPrice" to safeEstimated,
                    "storePrices" to safeStorePrices,
                    "discountAmount" to safeDiscount,
                    "discountDetails" to item.discountDetails.take(500),
                    "comparisonNotes" to item.comparisonNotes.take(1000),
                    "barcode" to item.barcode.take(64),
                    "memberUids" to safeMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
                Result.success(item.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleItemChecked(listId: String, itemId: String, checked: Boolean): Result<Unit> {
        val path = "lists/$listId/items/$itemId"
        return try {
            requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank())
            db.collection("lists").document(listId).collection("items").document(itemId)
                .update(
                    mapOf(
                        "checked" to checked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(listId: String, itemId: String): Result<Unit> {
        val path = "lists/$listId/items/$itemId"
        return try {
            requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank())
            db.collection("lists").document(listId).collection("items").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addCoupon(
        listId: String,
        memberUids: List<String>,
        code: String,
        description: String,
        discountValue: Double,
        chain: String = ""
    ): Result<String> {
        var path = "lists/$listId/coupons"
        return try {
            val uid = requireUserId()
            val cleanCode = code.trim().uppercase(Locale.ITALY).take(64)
            require(cleanCode.isNotBlank()) { "Codice coupon vuoto" }
            val safeMembers = (memberUids + uid).distinct().take(20)
            val docRef = db.collection("lists").document(listId).collection("coupons").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "listId" to listId,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "code" to cleanCode,
                    "description" to description.trim().take(300),
                    "discountValue" to discountValue.coerceIn(0.0, 10000.0),
                    "chain" to chain.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCoupon(listId: String, couponId: String): Result<Unit> {
        val path = "lists/$listId/coupons/$couponId"
        return try {
            requireUserId()
            require(listId.isNotBlank() && couponId.isNotBlank())
            db.collection("lists").document(listId).collection("coupons").document(couponId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun archiveCompletedShopping(
        listId: String,
        memberUids: List<String>,
        storeName: String,
        totalAmount: Double,
        savedAmount: Double,
        monthKey: String,
        checkedItems: List<CloudGroceryItem>
    ): Result<String> {
        var path = "lists/$listId/expenses"
        return try {
            val uid = requireUserId()
            require(checkedItems.isNotEmpty()) { "Nessun prodotto completato da archiviare" }
            val safeMembers = (memberUids + uid).distinct().take(20)
            val summaryLines = checkedItems.take(100).map { item ->
                val qty = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else String.format(Locale.ITALY, "%.1f", item.quantity)
                val unitPrice = if (item.price > 0.0) item.price else item.estimatedPrice
                val lineTotal = unitPrice * item.quantity * UnitCatalog.quantityFactor(item.unit)
                "$qty ${item.unit} ${item.name} • €${String.format(Locale.ITALY, "%.2f", lineTotal)}".take(120)
            }

            val expenseRef = db.collection("lists").document(listId).collection("expenses").document()
            path = expenseRef.path
            val batch = db.batch()
            batch.set(
                expenseRef,
                mapOf(
                    "listId" to listId,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "storeName" to storeName.ifBlank { "Spesa" }.take(40),
                    "totalAmount" to totalAmount.coerceIn(0.0, 100000.0),
                    "savedAmount" to savedAmount.coerceIn(0.0, 100000.0),
                    "itemCount" to checkedItems.size.coerceIn(1, 500).toLong(),
                    "monthKey" to monthKey,
                    "summaryItems" to summaryLines,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            checkedItems.forEach { item ->
                if (item.id.isNotBlank()) {
                    val itemRef = db.collection("lists").document(listId)
                        .collection("items").document(item.id)
                    batch.delete(itemRef)
                }
            }
            batch.commit().await()
            Result.success(expenseRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
