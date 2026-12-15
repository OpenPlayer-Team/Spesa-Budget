package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CategoryCatalog
import com.example.data.ChainCatalog
import com.example.data.CloudCoupon
import com.example.data.CloudExpenseRecord
import com.example.data.CloudGroceryItem
import com.example.data.CloudGroceryRepository
import com.example.data.Coupon
import com.example.data.GroceryItem
import com.example.data.GroceryRepository
import com.example.data.SettingsRepository
import com.example.data.SharedGroceryList
import com.example.data.UnitCatalog
import com.example.data.UserProfile
import com.example.network.AiRepository
import com.example.network.DailyFlyerDeal
import com.example.network.OpenFoodFactsClient
import com.example.ui.components.formatEuro
import com.example.util.ImageEncoder
import com.example.util.LocationHelper
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiscountBreakdownItem(
    val itemName: String,
    val bestStore: String,
    val discountAmount: Double,
    val discountDetails: String
)

data class StoreTotals(
    val chainTotals: Map<String, Double> = emptyMap(),
    val chainCompleteness: Map<String, Boolean> = emptyMap(),
    val chainPricedCounts: Map<String, Int> = emptyMap(),
    val savedFromDiscounts: Double = 0.0,
    val discountBreakdowns: List<DiscountBreakdownItem> = emptyList(),
    val bestChain: String? = null,
    val bestTotal: Double = 0.0,
    val confirmedTotal: Double = 0.0,
    val confirmedCount: Int = 0,
    val effectiveTotal: Double = 0.0
) {
    fun totalFor(chain: String): Double = chainTotals[chain] ?: 0.0
    fun isCompleteFor(chain: String): Boolean = chainCompleteness[chain] == true
    fun pricedCountFor(chain: String): Int = chainPricedCounts[chain] ?: 0
}

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val isLoading: Boolean = false,
    val imageUri: String? = null,
    val id: Long = System.nanoTime(),
    val isError: Boolean = false,
    val aiEstimatedPrice: Double? = null
)

sealed interface DailyDealsUiState {
    data object Idle : DailyDealsUiState
    data object Loading : DailyDealsUiState
    data class Success(val deals: List<DailyFlyerDeal>) : DailyDealsUiState
    data class Error(val message: String) : DailyDealsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class GroceryViewModel(
    private val cloudRepo: CloudGroceryRepository,
    private val localRepository: GroceryRepository,
    private val settingsRepository: SettingsRepository? = null,
    private val currentUserId: String,
    private val displayName: String = ""
) : ViewModel() {

    private val _itemsLoaded = MutableStateFlow(false)
    val itemsLoaded: StateFlow<Boolean> = _itemsLoaded.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _estimatingCount = MutableStateFlow(0)
    val isEstimating: StateFlow<Boolean> = _estimatingCount
        .map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isIdentifyingPhoto = MutableStateFlow(false)
    val isIdentifyingPhoto: StateFlow<Boolean> = _isIdentifyingPhoto.asStateFlow()

    private val _photoMessage = MutableStateFlow<String?>(null)
    val photoMessage: StateFlow<String?> = _photoMessage.asStateFlow()

    private val _inMemoryDarkTheme = MutableStateFlow<Boolean?>(null)
    val isDarkTheme: StateFlow<Boolean?> = settingsRepository?.isDarkThemeOverride
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        ?: _inMemoryDarkTheme.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                text = "Ciao! Sono il tuo assistente Mercato. Chiedimi consigli di risparmio, ricette anti-spreco o mandami una foto per aggiornare la lista.",
                isUser = false
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiReportText = MutableStateFlow<String?>(null)
    val aiReportText: StateFlow<String?> = _aiReportText.asStateFlow()

    private val _isGeneratingReport = MutableStateFlow(false)
    val isGeneratingReport: StateFlow<Boolean> = _isGeneratingReport.asStateFlow()

    private val _isRefreshingPrices = MutableStateFlow(false)
    val isRefreshingPrices: StateFlow<Boolean> = _isRefreshingPrices.asStateFlow()

    private val _dailyDealsState = MutableStateFlow<DailyDealsUiState>(DailyDealsUiState.Idle)
    val dailyDealsState: StateFlow<DailyDealsUiState> = _dailyDealsState.asStateFlow()

    private fun <T> Flow<T>.unwrapFirestoreErrors(fallback: T, label: String): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        // While signed out (e.g. the instant right after tapping logout, before
        // the UI switches to the auth screen) Firestore listeners fail with
        // PERMISSION_DENIED. That is expected, not a sync problem: swallow it
        // instead of leaving a stale error banner that reappears after re-login
        // (the ViewModel instance is reused for the same uid).
        if (Firebase.auth.currentUser == null) {
            Log.d("GroceryViewModel", "Firestore flow error ($label) while signed out - ignored")
            emit(fallback)
            return@catch
        }
        Log.e("GroceryViewModel", "Firestore flow error ($label)", root)
        _uiMessage.value = "Sincronizzazione cloud: ${root.localizedMessage ?: "errore temporaneo"}"
        emit(fallback)
    }

    // Firestore listeners must not run (and must not fail with PERMISSION_DENIED)
    // while signed out. Gating on the auth state also re-attaches them on every
    // sign-in, which matters because a ViewModel instance is reused across
    // logout/login for the same uid and a flow that errors once would otherwise
    // stay dead after re-login.
    private val isSignedInFlow: Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser != null) }
        Firebase.auth.addAuthStateListener(listener)
        awaitClose { Firebase.auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val userProfile: StateFlow<UserProfile?> = isSignedInFlow
        .flatMapLatest { signedIn ->
            if (signedIn) {
                cloudRepo.observeUserProfile(currentUserId).unwrapFirestoreErrors(null, "profile")
            } else {
                flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val userLists: StateFlow<List<SharedGroceryList>> = isSignedInFlow
        .flatMapLatest { signedIn ->
            if (signedIn) {
                cloudRepo.observeUserLists(currentUserId).unwrapFirestoreErrors(emptyList(), "lists")
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeList: StateFlow<SharedGroceryList?> = combine(userProfile, userLists) { profile, lists ->
        val requestedId = profile?.activeListId.orEmpty()
        lists.find { it.id == requestedId } ?: lists.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedChains: StateFlow<List<String>> = userProfile
        .map { ChainCatalog.normalizeSelection(it?.selectedChains ?: ChainCatalog.DEFAULT_SELECTED) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChainCatalog.DEFAULT_SELECTED)

    private val activeListIdFlow: Flow<String> = activeList
        .map { it?.id.orEmpty() }
        .distinctUntilChanged()

    private val cloudItems: StateFlow<List<CloudGroceryItem>> = activeListIdFlow
        .flatMapLatest { listId ->
            if (listId.isBlank()) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeItems(listId, currentUserId)
                    .onEach {
                        _itemsLoaded.value = true
                        mergeDuplicateCloudItems(listId, it)
                    }
                    .unwrapFirestoreErrors(emptyList(), "items")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Duplicate rows can appear when two adds race each other before the first
    // item syncs back from Firestore. Merge them once per group (name+unit+barcode):
    // keep the row with the richest price data, sum the quantities, delete the rest.
    private val attemptedMerges = mutableSetOf<String>()

    private fun mergeDuplicateCloudItems(listId: String, list: List<CloudGroceryItem>) {
        if (listId.isBlank() || list.size < 2) return
        val groups = list
            .groupBy { "${it.name.trim().lowercase(Locale.ROOT)}|${it.unit.lowercase(Locale.ROOT)}|${it.barcode}" }
            .filterValues { it.size > 1 }
            .filterKeys { attemptedMerges.add("$listId:$it") } // skip groups already merged this session
        if (groups.isEmpty()) return
        viewModelScope.launch {
            groups.values.forEach { group ->
                val keeper = group.maxWithOrNull(
                    compareBy(
                        { it.price > 0.0 },
                        { it.estimatedPrice > 0.0 },
                        { it.storePrices.isNotEmpty() },
                        { it.createdAt?.seconds ?: 0L }
                    )
                ) ?: return@forEach
                val totalQty = group.sumOf { it.quantity }.coerceIn(0.01, 1000.0)
                if (totalQty > keeper.quantity + 0.001) {
                    cloudRepo.upsertItem(listId, keeper.memberUids, keeper.copy(quantity = totalQty))
                }
                group.filter { it.id != keeper.id }.forEach { duplicate ->
                    cloudRepo.deleteItem(listId, duplicate.id)
                }
            }
        }
    }

    val items: StateFlow<List<GroceryItem>> = cloudItems
        .map { list -> list.map { it.toUiItem() } }
        .onEach { mapped ->
            viewModelScope.launch {
                localRepository.replaceLocalItemsMirror(mapped)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudCoupons: StateFlow<List<CloudCoupon>> = activeListIdFlow
        .flatMapLatest { listId ->
            if (listId.isBlank()) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeCoupons(listId, currentUserId)
                    .unwrapFirestoreErrors(emptyList(), "coupons")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val coupons: StateFlow<List<Coupon>> = cloudCoupons
        .map { list -> list.map { it.toUiCoupon() } }
        .onEach { mapped ->
            viewModelScope.launch {
                localRepository.replaceLocalCouponsMirror(mapped)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<CloudExpenseRecord>> = activeListIdFlow
        .flatMapLatest { listId ->
            if (listId.isBlank()) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeExpenses(listId, currentUserId)
                    .unwrapFirestoreErrors(emptyList(), "expenses")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storeTotals: StateFlow<StoreTotals> = combine(items, selectedChains) { list, chains ->
        if (list.isEmpty()) {
            StoreTotals()
        } else {
            val activeChains = ChainCatalog.normalizeSelection(chains)
            val totals = linkedMapOf<String, Double>()
            val completeness = linkedMapOf<String, Boolean>()
            val counts = linkedMapOf<String, Int>()

            activeChains.forEach { chain ->
                var pricedCount = 0
                var sum = 0.0
                list.forEach { item ->
                    val chainPrice = item.priceForChain(chain)
                    val unitCost = when {
                        chainPrice > 0.0 -> {
                            pricedCount += 1
                            chainPrice
                        }
                        item.price > 0.0 -> {
                            pricedCount += 1
                            item.price
                        }
                        else -> 0.0
                    }
                    sum += unitCost * item.quantity * item.quantityFactor()
                }
                totals[chain] = sum
                completeness[chain] = pricedCount == list.size
                counts[chain] = pricedCount
            }

            val bestEntry = totals.entries.filter { it.value > 0.0 }.minByOrNull { it.value }
            val confirmedItems = list.filter { it.price > 0.0 }
            val confirmedSum = confirmedItems.sumOf { it.price * it.quantity * it.quantityFactor() }
            val effectiveSum = list.sumOf { it.effectiveLineTotal() }

            val breakdowns = list.mapNotNull { item ->
                if (item.discountAmount > 0.0) {
                    DiscountBreakdownItem(
                        itemName = item.name,
                        bestStore = item.storeLocation,
                        discountAmount = item.discountLineTotal(),
                        discountDetails = item.discountDetails.ifBlank {
                            "Risparmio stimato su ${item.storeLocation}"
                        }
                    )
                } else {
                    null
                }
            }

            StoreTotals(
                chainTotals = totals,
                chainCompleteness = completeness,
                chainPricedCounts = counts,
                savedFromDiscounts = list.sumOf { it.discountLineTotal() },
                discountBreakdowns = breakdowns,
                bestChain = bestEntry?.key,
                bestTotal = bestEntry?.value ?: 0.0,
                confirmedTotal = confirmedSum,
                confirmedCount = confirmedItems.size,
                effectiveTotal = effectiveSum
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreTotals())

    init {
        viewModelScope.launch {
            cloudRepo.ensureUserSetup(displayName)
                .onSuccess { _itemsLoaded.value = true }
                .onFailure { err ->
                    _itemsLoaded.value = true
                    _uiMessage.value = "Errore inizializzazione lista: ${err.localizedMessage ?: "riprova"}"
                }
        }
    }

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun clearPhotoMessage() {
        _photoMessage.value = null
    }

    fun toggleDarkTheme(systemDark: Boolean) {
        val current = isDarkTheme.value ?: systemDark
        val next = !current
        if (settingsRepository != null) {
            viewModelScope.launch {
                settingsRepository.setDarkThemeOverride(next)
            }
        } else {
            _inMemoryDarkTheme.value = next
        }
    }

    fun signOutUser(credentialManager: CredentialManager, onSignedOut: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignedOut()
                }
            }
        }
    }

    fun updateSelectedChains(chains: List<String>) {
        viewModelScope.launch {
            val res = cloudRepo.updateSelectedChains(chains)
            res.onFailure { _uiMessage.value = it.localizedMessage ?: "Errore salvataggio supermercati" }
        }
    }

    fun selectActiveList(listId: String) {
        viewModelScope.launch {
            val res = cloudRepo.setActiveList(listId)
            res.onFailure { _uiMessage.value = it.localizedMessage ?: "Impossibile cambiare lista" }
        }
    }

    fun createSharedList(name: String) {
        viewModelScope.launch {
            val res = cloudRepo.createSharedList(name)
            res.onSuccess {
                _uiMessage.value = "Lista \"${name.trim()}\" creata e attivata!"
            }.onFailure {
                _uiMessage.value = it.localizedMessage ?: "Errore creazione lista"
            }
        }
    }

    fun joinListByCode(code: String) {
        val clean = code.trim().uppercase(Locale.ROOT)
        val alreadyMember = userLists.value.firstOrNull { it.shareCode.equals(clean, ignoreCase = true) }
        if (alreadyMember != null) {
            selectActiveList(alreadyMember.id)
            _uiMessage.value = "Lista \"${alreadyMember.name}\" già collegata e attivata!"
            return
        }
        viewModelScope.launch {
            val res = cloudRepo.joinListByShareCode(clean)
            res.onSuccess {
                _uiMessage.value = "Ti sei unito alla lista condivisa!"
            }.onFailure {
                _uiMessage.value = it.localizedMessage ?: "Codice non valido o lista non trovata"
            }
        }
    }

    private suspend fun requireActiveListContext(): Pair<String, List<String>>? {
        val existing = activeList.value
        if (existing != null) return existing.id to existing.memberUids
        val ensuredId = cloudRepo.ensureUserSetup(displayName).getOrNull() ?: return null
        return ensuredId to listOf(currentUserId)
    }

    fun addItem(
        name: String,
        quantity: Double,
        category: String,
        unit: String = "pz",
        barcode: String = "",
        context: Context? = null,
        price: Double = 0.0,
        allowAutoCategory: Boolean = category.trim().equals(CategoryCatalog.ALTRO, ignoreCase = true),
        allowAutoUnit: Boolean = unit == "pz"
    ) {
        viewModelScope.launch {
            addItemInternal(
                name = name,
                quantity = quantity,
                category = category,
                unit = unit,
                barcode = barcode,
                context = context,
                price = price,
                allowAutoCategory = allowAutoCategory,
                allowAutoUnit = allowAutoUnit
            )
        }
    }

    private suspend fun addItemInternal(
        name: String,
        quantity: Double,
        category: String,
        unit: String = "pz",
        barcode: String = "",
        context: Context? = null,
        price: Double = 0.0,
        allowAutoCategory: Boolean = true,
        allowAutoUnit: Boolean = true
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        val (listId, members) = requireActiveListContext() ?: return
        val safeQty = if (quantity > 0.0) quantity else 1.0
        val normalizedCat = CategoryCatalog.smartNormalize(trimmedName, category)
        val normalizedUnit = UnitCatalog.normalize(unit)

        val existingCloud = cloudItems.value.find {
            it.name.trim().equals(trimmedName, ignoreCase = true) ||
                (barcode.isNotBlank() && it.barcode == barcode)
        }

        if (existingCloud != null) {
            val newPrice = if (price > 0.0) price else existingCloud.price
            val updatedCloud = existingCloud.copy(
                quantity = (existingCloud.quantity + safeQty).coerceAtMost(999.0),
                price = newPrice,
                category = if (existingCloud.category == CategoryCatalog.ALTRO && normalizedCat != CategoryCatalog.ALTRO) {
                    normalizedCat
                } else {
                    existingCloud.category
                },
                unit = if (existingCloud.unit == "pz" && normalizedUnit != "pz") normalizedUnit else existingCloud.unit,
                barcode = existingCloud.barcode.ifBlank { barcode }
            )
            cloudRepo.upsertItem(listId, members, updatedCloud)
            if (updatedCloud.estimatedPrice <= 0.0 && updatedCloud.storePrices.isEmpty()) {
                estimatePriceSuspend(listId, members, updatedCloud, context, allowAutoCategory, allowAutoUnit)
            }
        } else {
            val newCloud = CloudGroceryItem(
                listId = listId,
                createdBy = currentUserId,
                memberUids = (members + currentUserId).distinct(),
                name = trimmedName,
                price = price.coerceAtLeast(0.0),
                quantity = safeQty,
                unit = normalizedUnit,
                category = normalizedCat,
                checked = false,
                storeLocation = selectedChains.value.firstOrNull() ?: "Esselunga",
                barcode = barcode
            )
            val createdId = cloudRepo.upsertItem(listId, members, newCloud).getOrNull() ?: return
            val persisted = newCloud.copy(id = createdId)
            if (persisted.price <= 0.0) {
                estimatePriceSuspend(listId, members, persisted, context, allowAutoCategory, allowAutoUnit)
            }
        }
    }

    fun updateItem(item: GroceryItem) {
        viewModelScope.launch {
            val (listId, members) = requireActiveListContext() ?: return@launch
            val existingCloud = cloudItems.value.find { it.id == item.cloudId }
            val updated = CloudGroceryItem(
                id = item.cloudId,
                listId = listId,
                createdBy = existingCloud?.createdBy ?: currentUserId,
                memberUids = members,
                name = item.name.trim(),
                price = item.price.coerceAtLeast(0.0),
                quantity = item.quantity.coerceAtLeast(0.01),
                unit = UnitCatalog.normalize(item.unit),
                category = CategoryCatalog.normalize(item.category),
                checked = item.isChecked,
                storeLocation = item.storeLocation.ifBlank { selectedChains.value.firstOrNull() ?: "Esselunga" },
                estimatedPrice = item.estimatedPrice,
                storePrices = item.parsedStorePrices(),
                discountAmount = item.discountAmount,
                discountDetails = item.discountDetails,
                comparisonNotes = item.comparisonNotes,
                barcode = item.barcode
            )
            val res = cloudRepo.upsertItem(listId, members, updated)
            res.onFailure { _uiMessage.value = "Errore aggiornamento prodotto" }
        }
    }

    fun deleteItem(item: GroceryItem) {
        viewModelScope.launch {
            val listId = activeList.value?.id.orEmpty()
            if (listId.isBlank() || item.cloudId.isBlank()) return@launch
            cloudRepo.deleteItem(listId, item.cloudId).onFailure {
                _uiMessage.value = "Impossibile eliminare il prodotto"
            }
        }
    }

    fun undoDeleteItem(item: GroceryItem) {
        viewModelScope.launch {
            val (listId, members) = requireActiveListContext() ?: return@launch
            val restored = CloudGroceryItem(
                id = "",
                listId = listId,
                createdBy = currentUserId,
                memberUids = members,
                name = item.name,
                price = item.price,
                quantity = item.quantity,
                unit = UnitCatalog.normalize(item.unit),
                category = CategoryCatalog.normalize(item.category),
                checked = item.isChecked,
                storeLocation = item.storeLocation,
                estimatedPrice = item.estimatedPrice,
                storePrices = item.parsedStorePrices(),
                discountAmount = item.discountAmount,
                discountDetails = item.discountDetails,
                comparisonNotes = item.comparisonNotes,
                barcode = item.barcode
            )
            cloudRepo.upsertItem(listId, members, restored)
        }
    }

    fun toggleChecked(item: GroceryItem) {
        viewModelScope.launch {
            val listId = activeList.value?.id.orEmpty()
            if (listId.isBlank() || item.cloudId.isBlank()) return@launch
            cloudRepo.toggleItemChecked(listId, item.cloudId, !item.isChecked)
        }
    }

    fun completeShoppingTrip(storeName: String) {
        viewModelScope.launch {
            val (listId, members) = requireActiveListContext() ?: return@launch
            val checked = cloudItems.value.filter { it.checked }
            if (checked.isEmpty()) return@launch

            val total = checked.sumOf { item ->
                val priceForChosenStore = item.storePrices.entries
                    .find { it.key.equals(storeName, ignoreCase = true) }?.value ?: 0.0
                val unitCost = when {
                    item.price > 0.0 -> item.price
                    priceForChosenStore > 0.0 -> priceForChosenStore
                    item.estimatedPrice > 0.0 -> item.estimatedPrice
                    else -> item.storePrices.values.filter { it > 0.0 }.minOrNull() ?: 0.0
                }
                unitCost * item.quantity * UnitCatalog.quantityFactor(item.unit)
            }
            val saved = checked.sumOf { it.discountAmount * it.quantity * UnitCatalog.quantityFactor(it.unit) }
            val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

            val res = cloudRepo.archiveCompletedShopping(
                listId = listId,
                memberUids = members,
                storeName = storeName,
                totalAmount = total,
                savedAmount = saved,
                monthKey = monthKey,
                checkedItems = checked
            )
            res.onSuccess {
                _uiMessage.value = "Spesa da ${formatEuro(total)} archiviata nello storico!"
            }.onFailure {
                _uiMessage.value = "Errore salvataggio storico spesa"
            }
        }
    }

    fun addCoupon(code: String, description: String, value: Double, chain: String = "") {
        viewModelScope.launch {
            val cleanCode = code.trim().uppercase(Locale.ITALY).take(64)
            if (cleanCode.isBlank()) {
                _uiMessage.value = "Inserisci un codice coupon valido"
                return@launch
            }
            if (coupons.value.any { it.code.equals(cleanCode, ignoreCase = true) }) {
                _uiMessage.value = "Il coupon $cleanCode è già salvato!"
                return@launch
            }
            val (listId, members) = requireActiveListContext() ?: run {
                _uiMessage.value = "Lista non ancora pronta, riprova tra un attimo."
                return@launch
            }
            cloudRepo.addCoupon(
                listId = listId,
                memberUids = members,
                code = cleanCode,
                description = description.trim(),
                discountValue = value.coerceAtLeast(0.0),
                chain = chain.trim()
            ).onSuccess {
                _uiMessage.value = "Coupon $cleanCode salvato!"
            }.onFailure { err ->
                _uiMessage.value = "Errore salvataggio coupon: ${err.localizedMessage ?: "riprova"}"
            }
        }
    }

    fun deleteCoupon(coupon: Coupon) {
        viewModelScope.launch {
            val listId = activeList.value?.id.orEmpty()
            if (listId.isBlank() || coupon.cloudId.isBlank()) return@launch
            cloudRepo.deleteCoupon(listId, coupon.cloudId).onFailure { err ->
                _uiMessage.value = "Impossibile eliminare il coupon: ${err.localizedMessage ?: "riprova"}"
            }
        }
    }

    fun undoDeleteCoupon(coupon: Coupon) {
        addCoupon(
            code = coupon.code,
            description = coupon.description,
            value = coupon.discountValue,
            chain = coupon.chain
        )
    }

    fun searchCouponsWithAI(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return
        viewModelScope.launch {
            _estimatingCount.value += 1
            try {
                val (listId, members) = requireActiveListContext() ?: return@launch
                val discovered = AiRepository.searchCouponWithAi(cleanQuery, selectedChains.value)
                    .getOrElse { err ->
                        _uiMessage.value = "Ricerca AI coupon fallita: ${err.localizedMessage ?: "riprova"}"
                        return@launch
                    }
                if (discovered == null || discovered.code.isBlank()) {
                    _uiMessage.value = "Nessun coupon trovato per \"$cleanQuery\""
                } else if (coupons.value.any { it.code.equals(discovered.code, ignoreCase = true) }) {
                    _uiMessage.value = "Il coupon ${discovered.code} è già nel tuo portafoglio!"
                } else {
                    cloudRepo.addCoupon(
                        listId = listId,
                        memberUids = members,
                        code = discovered.code,
                        description = discovered.description,
                        discountValue = discovered.discountValue,
                        chain = discovered.chain
                    ).onSuccess {
                        _uiMessage.value = "Coupon ${discovered.code} trovato e salvato!"
                    }.onFailure { err ->
                        _uiMessage.value = "Errore salvataggio coupon: ${err.localizedMessage ?: "riprova"}"
                    }
                }
            } finally {
                _estimatingCount.value = (_estimatingCount.value - 1).coerceAtLeast(0)
            }
        }
    }

    fun processCouponPhoto(base64Image: String, context: Context? = null) {
        viewModelScope.launch {
            _isIdentifyingPhoto.value = true
            _photoMessage.value = null
            try {
                val bitmap = ImageEncoder.decodeBase64ToBitmap(base64Image)
                if (bitmap == null) {
                    _photoMessage.value = "Impossibile leggere l'immagine selezionata."
                    return@launch
                }
                val (listId, members) = requireActiveListContext() ?: run {
                    _photoMessage.value = "Lista non ancora pronta, riprova tra un attimo."
                    return@launch
                }
                val couponRes = AiRepository.extractCouponsFromPhoto(bitmap, selectedChains.value)
                val extracted = couponRes.getOrNull().orEmpty()
                if (extracted.isNotEmpty()) {
                    var addedCount = 0
                    extracted.forEach { found ->
                        val exists = coupons.value.any { it.code.equals(found.code, ignoreCase = true) }
                        if (!exists) {
                            val saveRes = cloudRepo.addCoupon(
                                listId = listId,
                                memberUids = members,
                                code = found.code,
                                description = found.description,
                                discountValue = found.discountValue,
                                chain = found.chain
                            )
                            if (saveRes.isSuccess) addedCount += 1
                        }
                    }
                    _photoMessage.value = if (addedCount > 0) {
                        "Salvati $addedCount coupon dalla scansione!"
                    } else {
                        "I coupon nella foto erano già presenti nel portafoglio."
                    }
                    return@launch
                }

                // Fallback: if the photo is a regular receipt without promo codes, add its grocery items
                val itemsRes = AiRepository.parsePhotoToItems(bitmap)
                itemsRes.onFailure { err ->
                    _photoMessage.value = err.localizedMessage
                        ?: couponRes.exceptionOrNull()?.localizedMessage
                        ?: "Errore analisi foto AI."
                }.onSuccess { validItems ->
                    if (validItems.isEmpty()) {
                        _photoMessage.value = "Nessun coupon o prodotto riconosciuto nella foto."
                    } else {
                        validItems.forEach { parsed ->
                            addItemInternal(
                                name = parsed.name,
                                quantity = parsed.quantity,
                                category = parsed.category,
                                unit = parsed.unit,
                                context = context,
                                allowAutoCategory = parsed.category == CategoryCatalog.ALTRO,
                                allowAutoUnit = parsed.unit == "pz"
                            )
                        }
                        _photoMessage.value =
                            "Nessun coupon trovato: aggiunti ${validItems.size} prodotti dallo scontrino alla lista."
                    }
                }
            } finally {
                _isIdentifyingPhoto.value = false
            }
        }
    }

    fun loadDailyDeals(context: Context, forceRefresh: Boolean = false) {
        if (_dailyDealsState.value is DailyDealsUiState.Loading) return
        if (!forceRefresh && _dailyDealsState.value is DailyDealsUiState.Success) return
        viewModelScope.launch {
            _dailyDealsState.value = DailyDealsUiState.Loading
            val city = LocationHelper.getCurrentLocationStr(context) ?: "Milano"
            val listSummary = items.value.take(6).joinToString(", ") { it.name }
            val result = AiRepository.generateFlyerDeals(
                city = city,
                chains = selectedChains.value,
                listItemsSummary = listSummary
            )
            result.onSuccess { deals ->
                _dailyDealsState.value = if (deals.isEmpty()) {
                    DailyDealsUiState.Error("Nessuna offerta disponibile al momento per la tua zona.")
                } else {
                    DailyDealsUiState.Success(deals)
                }
            }.onFailure { err ->
                _dailyDealsState.value = DailyDealsUiState.Error(
                    err.localizedMessage ?: "Errore durante il caricamento delle offerte AI."
                )
            }
        }
    }

    fun saveFlyerDealAsCoupon(deal: DailyFlyerDeal) {
        val savings = (deal.regularPrice - deal.promoPrice).coerceAtLeast(0.5)
        addCoupon(
            code = deal.couponCode,
            description = "${deal.title} (${deal.badgeText} • Promo ${formatEuro(deal.promoPrice)})",
            value = savings,
            chain = deal.chain
        )
    }

    fun addFlyerDealToList(deal: DailyFlyerDeal, context: Context) {
        addItem(
            name = deal.title,
            quantity = 1.0,
            category = deal.category,
            unit = "pz",
            context = context,
            price = deal.promoPrice,
            allowAutoCategory = false,
            allowAutoUnit = true
        )
        _uiMessage.value = "${deal.title} aggiunto alla lista a ${formatEuro(deal.promoPrice)}!"
    }

    fun refreshPrices(context: Context) {
        if (_isRefreshingPrices.value) return
        viewModelScope.launch {
            _isRefreshingPrices.value = true
            try {
                val (listId, members) = requireActiveListContext() ?: return@launch
                val activeChainsSet = selectedChains.value.toSet()
                val targets = cloudItems.value.filter { item ->
                    item.price <= 0.0 || !activeChainsSet.all { chain ->
                        item.storePrices.keys.any { it.equals(chain, ignoreCase = true) }
                    }
                }
                targets.forEach { item ->
                    estimatePriceSuspend(
                        listId = listId,
                        members = members,
                        item = item,
                        context = context,
                        allowAutoCategory = item.category == CategoryCatalog.ALTRO,
                        allowAutoUnit = false
                    )
                }
            } finally {
                _isRefreshingPrices.value = false
            }
        }
    }

    fun handleBarcodeScanned(barcode: String, context: Context) {
        val clean = barcode.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isIdentifyingPhoto.value = true
            _photoMessage.value = null
            try {
                val lookup = OpenFoodFactsClient.lookupBarcode(clean)
                if (lookup != null) {
                    val inferredUnit = inferUnitFromText(lookup.quantityText)
                    val inferredCategory = inferCategoryFromOpenFoodFacts(lookup.categoryHint, lookup.displayName)
                    addItemInternal(
                        name = lookup.displayName,
                        quantity = 1.0,
                        category = inferredCategory,
                        unit = inferredUnit,
                        barcode = clean,
                        context = context,
                        allowAutoCategory = inferredCategory == CategoryCatalog.ALTRO,
                        allowAutoUnit = false
                    )
                    _photoMessage.value = "Codice a barre riconosciuto: ${lookup.displayName}"
                } else {
                    val aiProduct = AiRepository.identifyBarcodeWithAi(clean).getOrNull()
                    if (aiProduct != null && aiProduct.name.isNotBlank()) {
                        addItemInternal(
                            name = aiProduct.name,
                            quantity = aiProduct.quantity,
                            category = aiProduct.category,
                            unit = aiProduct.unit,
                            barcode = clean,
                            context = context,
                            allowAutoCategory = true,
                            allowAutoUnit = false
                        )
                        _photoMessage.value = "Prodotto identificato: ${aiProduct.name}"
                    } else {
                        _photoMessage.value = "Codice $clean non trovato nel catalogo. Aggiungilo manualmente."
                    }
                }
            } finally {
                _isIdentifyingPhoto.value = false
            }
        }
    }

    fun sendChatMessage(
        text: String,
        imageUri: String? = null,
        base64Image: String? = null,
        context: Context? = null
    ) {
        val cleanInput = text.trim().ifBlank { if (base64Image != null) "Analizza questa foto e aggiorna la mia lista!" else "" }
        if (cleanInput.isBlank() && base64Image == null) return

        val historySnapshot = _chatMessages.value
            .filter { !it.isLoading && !it.isError }
            .takeLast(8)

        val userMsg = ChatMessage(text = cleanInput, isUser = true, imageUri = imageUri)
        val loadingMsg = ChatMessage(text = "", isUser = false, isLoading = true)
        _chatMessages.value = _chatMessages.value + userMsg + loadingMsg

        viewModelScope.launch {
            val currentListText = if (items.value.isEmpty()) {
                "La lista della spesa è attualmente vuota."
            } else {
                items.value.joinToString("; ") {
                    "${it.name} (${formatQty(it.quantity)} ${it.unit}, ${it.category}, miglior prezzo ${formatEuro(it.effectiveUnitPrice())} da ${it.storeLocation})"
                }
            }
            val activeChainsStr = selectedChains.value.joinToString(", ")

            val instructionText = """
                Sei l'assistente intelligente dell'app italiana Mercato. Rispondi sempre in italiano naturale, chiaro e utile.
                
                REGOLE OBBLIGATORIE:
                1. Quando l'utente chiede di aggiungere prodotti, propone una ricetta con ingredienti mancanti, o invia una foto con prodotti alimentari/domestici, DEVI SEMPRE aggiungere direttamente i prodotti citati o suggeriti alla lista della spesa senza chiedere conferma.
                2. Ogni volta che aggiungi o modifichi prodotti, includi uno o più blocchi JSON delimitati ESATTAMENTE da ```json e ``` nel seguente formato:
                ```json
                {
                  "action": "add",
                  "items": [
                    { "name": "Pomodori", "quantity": 0.5, "unit": "kg", "category": "Frutta e Verdura" }
                  ]
                }
                ```
                Per modificare un prodotto esistente usa `"action": "modify"`.
                3. Usa ESCLUSIVAMENTE queste categorie: ${CategoryCatalog.promptList()}.
                4. Usa ESCLUSIVAMENTE queste unità: ${UnitCatalog.ALL.joinToString(", ")}.
                5. Catene supermercati scelte dall'utente: $activeChainsStr.
                
                Lista della spesa attuale: $currentListText
            """.trimIndent()

            val geminiHistory = historySnapshot.map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }
            val userBitmap = base64Image?.let { ImageEncoder.decodeBase64ToBitmap(it) }

            val result = AiRepository.streamChat(
                systemInstructionText = instructionText,
                history = geminiHistory,
                userText = cleanInput,
                userBitmap = userBitmap,
                onPartialReply = { partial ->
                    val displayPreview = partial
                        .replace(Regex("```[\\s\\S]*?(```|$)", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\n{3,}"), "\n\n")
                        .trim()
                    if (displayPreview.isNotBlank()) {
                        _chatMessages.value = _chatMessages.value.dropLast(1) + loadingMsg.copy(
                            text = displayPreview,
                            isLoading = false
                        )
                    }
                }
            )

            result.onFailure { err ->
                _chatMessages.value = _chatMessages.value.dropLast(1) + ChatMessage(
                    text = err.localizedMessage ?: "Errore di connessione con l'assistente AI.",
                    isUser = false,
                    isError = true
                )
            }.onSuccess { botText ->
                val jsonRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
                val addedNames = mutableListOf<String>()
                jsonRegex.findAll(botText).forEach { match ->
                    val block = match.groupValues[1].trim()
                    addedNames.addAll(applyChatActions(block, context))
                }

                val distinctAdded = addedNames.distinct()
                var insertedAddedSummary = false
                val replacedText = jsonRegex.replace(botText) {
                    if (!insertedAddedSummary && distinctAdded.isNotEmpty()) {
                        insertedAddedSummary = true
                        distinctAdded.joinToString("\n") { "• $it" }
                    } else {
                        ""
                    }
                }
                    .replace(Regex("[ \\t]+\\n"), "\n")
                    .replace(Regex("\\n{3,}"), "\n\n")
                    .trim()

                val finalText = buildString {
                    if (replacedText.isNotBlank()) {
                        append(replacedText)
                    } else {
                        append("Fatto! Ho aggiornato la tua lista della spesa.")
                        if (distinctAdded.isNotEmpty()) {
                            append("\n\n")
                            append(distinctAdded.joinToString("\n") { "• $it" })
                        }
                    }
                }

                _chatMessages.value = _chatMessages.value.dropLast(1) + ChatMessage(
                    text = finalText,
                    isUser = false
                )
            }
        }
    }

    fun triggerActionableRecipe(context: Context) {
        val listSummary = items.value.joinToString(", ") { "${it.name} (${formatQty(it.quantity)} ${it.unit})" }
        val prompt = "Con i prodotti che ho in lista ($listSummary), suggeriscimi una ricetta anti-spreco gustosa e se manca qualche ingrediente base aggiungilo pure alla lista!"
        sendChatMessage(text = prompt, context = context)
    }

    fun triggerCheaperAlternatives(context: Context) {
        val listSummary = items.value.sortedByDescending { it.effectiveLineTotal() }
            .take(6)
            .joinToString(", ") { "${it.name} (${formatEuro(it.effectiveUnitPrice())} su ${it.storeLocation})" }
        val chains = selectedChains.value.joinToString(", ")
        val prompt = "Analizza i prodotti più costosi della mia lista ($listSummary) tra le mie catene ($chains) e proponimi alternative più economiche, marchi del discount o formati convenienza."
        sendChatMessage(text = prompt, context = context)
    }

    fun retryChatMessage(context: Context) {
        val current = _chatMessages.value
        val withoutTrailingErrors = current.dropLastWhile { it.isError || it.isLoading }
        val lastUserMsg = withoutTrailingErrors.lastOrNull { it.isUser } ?: return
        val indexOfLastUser = withoutTrailingErrors.lastIndexOf(lastUserMsg)
        _chatMessages.value = withoutTrailingErrors.take(indexOfLastUser)

        viewModelScope.launch {
            val base64 = lastUserMsg.imageUri?.let { uriStr ->
                ImageEncoder.encodeUriToBase64Jpeg(context, Uri.parse(uriStr))
            }
            sendChatMessage(
                text = lastUserMsg.text,
                imageUri = lastUserMsg.imageUri,
                base64Image = base64,
                context = context
            )
        }
    }

    fun deleteChatMessage(id: Long) {
        _chatMessages.value = _chatMessages.value.filterNot { it.id == id }
    }

    fun restoreChatMessage(msg: ChatMessage, index: Int) {
        val mutable = _chatMessages.value.toMutableList()
        val safeIndex = index.coerceIn(0, mutable.size)
        mutable.add(safeIndex, msg)
        _chatMessages.value = mutable
    }

    private suspend fun applyChatActions(jsonStr: String, context: Context?): List<String> {
        val addedNames = mutableListOf<String>()
        try {
            val sanitized = jsonStr
                .replace(Regex("//[^\\n]*"), "")
                .replace(Regex(",\\s*([}\\]])"), "$1")
                .trim()
            if (sanitized.startsWith("[")) {
                val arr = JSONArray(sanitized)
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    addedNames.addAll(handleSingleItemAction("add", itemObj, context))
                }
                return addedNames
            }

            val obj = JSONObject(sanitized)
            val action = obj.optString("action", "add").lowercase(Locale.ROOT)
            when {
                obj.has("items") -> {
                    val arr = obj.getJSONArray("items")
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i) ?: continue
                        addedNames.addAll(handleSingleItemAction(action, itemObj, context))
                    }
                }
                obj.has("item") -> {
                    val itemObj = obj.getJSONObject("item")
                    addedNames.addAll(handleSingleItemAction(action, itemObj, context))
                }
                obj.has("name") -> {
                    addedNames.addAll(handleSingleItemAction(action, obj, context))
                }
            }
        } catch (e: Exception) {
            Log.w("GroceryViewModel", "Failed to parse chat JSON action block: ${e.message}")
        }
        return addedNames
    }

    private suspend fun handleSingleItemAction(
        action: String,
        itemObj: JSONObject,
        context: Context?
    ): List<String> {
        val name = itemObj.optString("name", "").trim()
        if (name.isBlank()) return emptyList()
        val qty = itemObj.optDouble("quantity", 1.0).let { if (it.isNaN() || it <= 0.0) 1.0 else it }
        val unit = UnitCatalog.normalize(itemObj.optString("unit", "pz"))
        val category = CategoryCatalog.normalize(itemObj.optString("category", CategoryCatalog.ALTRO))

        return if (action == "modify") {
            val existing = items.value.find { it.name.trim().equals(name, ignoreCase = true) }
            if (existing != null) {
                updateItem(existing.copy(quantity = qty, unit = unit, category = category))
            } else {
                addItemInternal(name, qty, category, unit, context = context)
            }
            emptyList()
        } else {
            addItemInternal(name, qty, category, unit, context = context)
            listOf(name)
        }
    }

    fun processVoiceCommandToList(query: String, context: Context? = null) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _estimatingCount.value += 1
            try {
                val parsed = AiRepository.parseVoiceToItems(query).getOrNull().orEmpty()
                if (parsed.isEmpty()) {
                    addItemInternal(
                        name = query.trim(),
                        quantity = 1.0,
                        category = CategoryCatalog.ALTRO,
                        unit = "pz",
                        context = context,
                        allowAutoCategory = true,
                        allowAutoUnit = true
                    )
                } else {
                    parsed.forEach { product ->
                        addItemInternal(
                            name = product.name,
                            quantity = product.quantity,
                            category = product.category,
                            unit = product.unit,
                            context = context,
                            allowAutoCategory = product.category == CategoryCatalog.ALTRO,
                            allowAutoUnit = product.unit == "pz"
                        )
                    }
                }
            } finally {
                _estimatingCount.value = (_estimatingCount.value - 1).coerceAtLeast(0)
            }
        }
    }

    fun processPhotoToList(base64Image: String, context: Context? = null) {
        viewModelScope.launch {
            _isIdentifyingPhoto.value = true
            _photoMessage.value = null
            try {
                val bitmap = ImageEncoder.decodeBase64ToBitmap(base64Image)
                if (bitmap == null) {
                    _photoMessage.value = "Impossibile leggere l'immagine selezionata."
                    return@launch
                }
                val result = AiRepository.parsePhotoToItems(bitmap)
                result.onFailure { err ->
                    _photoMessage.value = err.localizedMessage ?: "Errore analisi immagine AI."
                }.onSuccess { validItems ->
                    if (validItems.isEmpty()) {
                        _photoMessage.value =
                            "Non ho riconosciuto prodotti nella foto. Prova con una foto più nitida."
                    } else {
                        validItems.forEach { parsed ->
                            addItemInternal(
                                name = parsed.name,
                                quantity = parsed.quantity,
                                category = parsed.category,
                                unit = parsed.unit,
                                context = context,
                                allowAutoCategory = parsed.category == CategoryCatalog.ALTRO,
                                allowAutoUnit = parsed.unit == "pz"
                            )
                        }
                        _photoMessage.value =
                            "Aggiunti ${validItems.size} prodotti dalla foto alla tua lista."
                    }
                }
            } finally {
                _isIdentifyingPhoto.value = false
            }
        }
    }

    fun generateWeeklyReport(context: Context) {
        viewModelScope.launch {
            _isGeneratingReport.value = true
            _aiReportText.value = ""
            try {
                val currentItems = items.value
                val currentCoupons = coupons.value
                val totals = storeTotals.value
                val chains = selectedChains.value

                if (currentItems.isEmpty()) {
                    _aiReportText.value =
                        "La tua lista della spesa è vuota. Aggiungi dei prodotti per ricevere un report personalizzato."
                    return@launch
                }

                val locationContext = LocationHelper.getCurrentLocationStr(context) ?: "Milano"
                val chainTotalsLine = chains.joinToString(" | ") { chain ->
                    "$chain: ${formatEuro(totals.totalFor(chain))}"
                }
                val itemsSummary = currentItems.joinToString("\n") { item ->
                    val chainPrices = chains.joinToString(", ") { ch ->
                        "$ch ${formatEuro(item.priceForChain(ch))}"
                    }
                    "- ${item.name} (${formatQty(item.quantity)} ${item.unit}, ${item.category}): confermato ${formatEuro(item.price)}, stime [$chainPrices]"
                }
                val couponsSummary = if (currentCoupons.isEmpty()) {
                    "Nessun coupon attivo inserito."
                } else {
                    currentCoupons.joinToString("\n") {
                        "- ${it.code} (${it.chain.ifBlank { "Tutte" }}): ${it.description} (Valore: ${formatEuro(it.discountValue)})"
                    }
                }

                val prompt = """
                    Sei un assistente esperto di spesa intelligente in Italia.
                    Analizza questa lista di spesa e i coupon per un utente a $locationContext.
                    Catene selezionate: ${chains.joinToString(", ")}.
                    Riepilogo totali attuali: Totale stimato/confermato misto ${formatEuro(totals.effectiveTotal)} (${totals.confirmedCount} prezzi confermati manualmente su ${currentItems.size}); Totali per singola insegna: $chainTotalsLine.

                    PRODOTTI:
                    $itemsSummary

                    COUPON DISPONIBILI:
                    $couponsSummary

                    Fornisci un report approfondito, chiaro e pratico interamente in italiano.
                    Spiega esplicitamente l'eventuale differenza tra il totale confermato/migliore e il totale presso la singola insegna scelta.
                    Non usare sintassi Markdown complessa (niente # o **): usa testo semplice pulito, con emoji all'inizio delle 4 sezioni esatte:

                    📊 DIARIO DI BUDGET
                    Esamina il costo complessivo dei prodotti stimati e confermati, evidenziando cosa incide di più.

                    🛒 OTTIMIZZAZIONE SUPERMERCATI
                    Confronta i totali stimati tra ${chains.joinToString(", ")} e indica il punto vendita più conveniente e il risparmio stimato in Euro vicino a $locationContext.

                    💡 TRUCCHI DI RISPARMIO AI
                    Dai 3 spunti concreti e pratici su come risparmiare associando i coupon attivi o scegliendo formati/discount alternativi.

                    🥗 SOSTENIBILITÀ E RICETTE
                    Suggerisci una ricetta veloce della tradizione italiana usando gli ingredienti presenti nella lista per ridurre gli sprechi.
                """.trimIndent()

                val res = AiRepository.streamTextPrompt(prompt) { partial ->
                    _aiReportText.value = partial
                }
                res.onFailure { err ->
                    _aiReportText.value =
                        "Impossibile generare il report AI: ${err.localizedMessage ?: "riprova tra poco"}."
                }.onSuccess { finalText ->
                    _aiReportText.value = finalText
                }
            } finally {
                _isGeneratingReport.value = false
            }
        }
    }

    private suspend fun estimatePriceSuspend(
        listId: String,
        members: List<String>,
        item: CloudGroceryItem,
        context: Context? = null,
        allowAutoCategory: Boolean = true,
        allowAutoUnit: Boolean = true
    ) {
        _estimatingCount.value += 1
        try {
            val currentCoupons = coupons.value.joinToString { "${it.code}: ${it.description}" }
            val locationContext = if (context != null) {
                LocationHelper.getCurrentLocationStr(context) ?: "Milano/Lombardia"
            } else {
                "Milano/Lombardia"
            }
            val chains = selectedChains.value

            val estimation = AiRepository.estimateProductPrices(
                productName = item.name,
                selectedChains = chains,
                locationContext = locationContext,
                activeCouponsSummary = currentCoupons
            ).getOrNull() ?: return

            val latestCloud = cloudItems.value.find { it.id == item.id } ?: item
            val finalCategory = if (allowAutoCategory || latestCloud.category == CategoryCatalog.ALTRO) {
                estimation.category
            } else {
                latestCloud.category
            }
            val finalUnit = if (allowAutoUnit && latestCloud.unit == "pz") {
                estimation.unit
            } else {
                latestCloud.unit
            }
            val bestPrice = estimation.storePrices[estimation.bestStore]
                ?: estimation.storePrices.values.filter { it > 0.0 }.minOrNull()
                ?: 0.0
            val defaultEstimate = estimation.storePrices["Esselunga"] ?: bestPrice

            val updatedItem = latestCloud.copy(
                category = finalCategory,
                unit = finalUnit,
                estimatedPrice = defaultEstimate,
                storePrices = estimation.storePrices,
                storeLocation = estimation.bestStore,
                discountAmount = estimation.discountAmount,
                discountDetails = estimation.discountDetails,
                comparisonNotes = estimation.comparisonNotes
            )
            cloudRepo.upsertItem(listId, members, updatedItem)

            if (context != null && estimation.discountAmount > 0.0 && bestPrice > 0.0) {
                NotificationHelper.showOfferNotification(
                    context,
                    "Offerta trovata!",
                    "Offerta per ${item.name} da ${updatedItem.storeLocation}: ${formatEuro(bestPrice)}"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("GroceryViewModel", "Price estimation failed for ${item.name}: ${e.message}")
        } finally {
            _estimatingCount.value = (_estimatingCount.value - 1).coerceAtLeast(0)
        }
    }

    private fun CloudGroceryItem.toUiItem(): GroceryItem {
        val prices = storePrices
        val esselunga = prices["Esselunga"] ?: estimatedPrice
        val iperal = prices["Iperal"] ?: 0.0
        val bennet = prices["Bennet"] ?: 0.0
        return GroceryItem(
            id = stableIntId(id),
            name = name,
            price = price,
            quantity = quantity,
            category = CategoryCatalog.smartNormalize(name, category),
            isChecked = checked,
            storeLocation = storeLocation.ifBlank { "Esselunga" },
            estimatedPrice = esselunga,
            iperalPrice = iperal,
            bennetPrice = bennet,
            discountAmount = discountAmount,
            comparisonNotes = comparisonNotes,
            unit = UnitCatalog.normalize(unit),
            barcode = barcode,
            discountDetails = discountDetails,
            storePricesJson = GroceryItem.encodeStorePrices(prices),
            cloudId = id
        )
    }

    private fun CloudCoupon.toUiCoupon(): Coupon {
        return Coupon(
            id = stableIntId(id),
            code = code,
            description = description,
            discountValue = discountValue,
            chain = chain,
            cloudId = id
        )
    }

    private fun stableIntId(docId: String): Int {
        val hash = docId.hashCode() and 0x7fffffff
        return if (hash == 0) 1 else hash
    }

    private fun inferUnitFromText(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        return when {
            lower.contains("kg") -> "kg"
            lower.contains("ml") -> "ml"
            Regex("\\b\\d+([.,]\\d+)?\\s*l\\b").containsMatchIn(lower) || lower.contains("litr") -> "L"
            Regex("\\b\\d+([.,]\\d+)?\\s*g\\b").containsMatchIn(lower) -> "g"
            lower.contains("x") -> "conf"
            else -> "pz"
        }
    }

    private fun inferCategoryFromOpenFoodFacts(tags: String, name: String): String {
        val combined = "$tags $name".lowercase(Locale.ROOT)
        return when {
            combined.contains("fruit") || combined.contains("vegetab") || combined.contains("produce") -> CategoryCatalog.FRUTTA_E_VERDURA
            combined.contains("dairy") || combined.contains("milk") || combined.contains("cheese") || combined.contains("yogurt") -> CategoryCatalog.LATTICINI
            combined.contains("meat") || combined.contains("fish") || combined.contains("seafood") || combined.contains("poultry") -> CategoryCatalog.CARNE_E_PESCE
            combined.contains("bread") || combined.contains("bakery") || combined.contains("biscuit") || combined.contains("cookie") -> CategoryCatalog.PANE_E_FORNO
            combined.contains("beverage") || combined.contains("drink") || combined.contains("water") || combined.contains("juice") || combined.contains("coffee") -> CategoryCatalog.BEVANDE
            combined.contains("frozen") || combined.contains("ice-cream") -> CategoryCatalog.SURGELATI
            combined.contains("pasta") || combined.contains("rice") || combined.contains("sauce") || combined.contains("oil") || combined.contains("cereal") -> CategoryCatalog.DISPENSA
            else -> CategoryCatalog.ALTRO
        }
    }

    private fun formatQty(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.ITALY, "%.1f", qty)
    }
}
