package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val activeListId: String = "",
    val selectedChains: List<String> = ChainCatalog.DEFAULT_SELECTED,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedGroceryList(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "Spesa di Casa",
    val shareCode: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShareCodeInvite(
    @DocumentId val id: String = "",
    val listId: String = "",
    val ownerId: String = "",
    val listName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudGroceryItem(
    @DocumentId val id: String = "",
    val listId: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Double = 1.0,
    val unit: String = "pz",
    val category: String = CategoryCatalog.ALTRO,
    val checked: Boolean = false,
    val storeLocation: String = "Esselunga",
    val estimatedPrice: Double = 0.0,
    val storePrices: Map<String, Double> = emptyMap(),
    val discountAmount: Double = 0.0,
    val discountDetails: String = "",
    val comparisonNotes: String = "",
    val barcode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCoupon(
    @DocumentId val id: String = "",
    val listId: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val code: String = "",
    val description: String = "",
    val discountValue: Double = 0.0,
    val chain: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExpenseRecord(
    @DocumentId val id: String = "",
    val listId: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val storeName: String = "",
    val totalAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val itemCount: Long = 0L,
    val monthKey: String = "",
    val summaryItems: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
