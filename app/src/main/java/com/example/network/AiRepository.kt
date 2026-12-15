package com.example.network

import android.graphics.Bitmap
import android.util.Log
import com.example.data.CategoryCatalog
import com.example.data.UnitCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class EstimatedStoreOffer(
    val storePrices: Map<String, Double>,
    val category: String,
    val unit: String,
    val bestStore: String,
    val discountAmount: Double,
    val discountDetails: String,
    val comparisonNotes: String
)

data class ParsedListProduct(
    val name: String,
    val quantity: Double,
    val unit: String,
    val category: String
)

data class DiscoveredCoupon(
    val code: String,
    val description: String,
    val discountValue: Double,
    val chain: String
)

data class DiscoveredOfferAlert(
    val productName: String,
    val store: String,
    val price: Double
)

data class DailyFlyerDeal(
    val title: String,
    val chain: String,
    val category: String,
    val promoPrice: Double,
    val regularPrice: Double,
    val couponCode: String,
    val badgeText: String
)

object AiRepository {
    private const val TAG = "AiRepository"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val estimationSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = CategoryCatalog.ALL,
                description = "Categoria italiana del prodotto"
            ),
            "unit" to Schema.enumeration(
                values = UnitCatalog.ALL,
                description = "Unita di misura piu adatta"
            ),
            "chain_prices" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "chain" to Schema.string(),
                        "price" to Schema.double()
                    )
                )
            ),
            "best_store" to Schema.string(),
            "discount_amount" to Schema.double(),
            "discount_details" to Schema.string()
        )
    )

    private val parsedItemsSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "quantity" to Schema.double(),
                        "unit" to Schema.enumeration(values = UnitCatalog.ALL),
                        "category" to Schema.enumeration(values = CategoryCatalog.ALL)
                    )
                )
            )
        )
    )

    private val couponSchema = Schema.obj(
        properties = mapOf(
            "code" to Schema.string(),
            "description" to Schema.string(),
            "discount_value" to Schema.double(),
            "chain" to Schema.string()
        )
    )

    private val couponListSchema = Schema.obj(
        properties = mapOf(
            "coupons" to Schema.array(items = couponSchema)
        )
    )

    private val offersSchema = Schema.obj(
        properties = mapOf(
            "offers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "product_name" to Schema.string(),
                        "store" to Schema.string(),
                        "price" to Schema.double()
                    )
                )
            )
        )
    )

    private val flyerDealsSchema = Schema.obj(
        properties = mapOf(
            "deals" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "chain" to Schema.string(),
                        "category" to Schema.enumeration(values = CategoryCatalog.ALL),
                        "promo_price" to Schema.double(),
                        "regular_price" to Schema.double(),
                        "coupon_code" to Schema.string(),
                        "badge_text" to Schema.string()
                    )
                )
            )
        )
    )

    private fun structuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val primaryEstimationModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, estimationSchema)
    }
    private val fallbackEstimationModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, estimationSchema)
    }

    private val primaryItemsModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, parsedItemsSchema, maxTokens = 8192)
    }
    private val fallbackItemsModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, parsedItemsSchema, maxTokens = 8192)
    }

    private val primaryCouponModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, couponSchema)
    }
    private val fallbackCouponModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, couponSchema)
    }

    private val primaryCouponListModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, couponListSchema)
    }
    private val fallbackCouponListModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, couponListSchema)
    }

    private val primaryOffersModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, offersSchema)
    }
    private val fallbackOffersModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, offersSchema)
    }

    private val primaryFlyerDealsModel by lazy {
        structuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, flyerDealsSchema, maxTokens = 4096)
    }
    private val fallbackFlyerDealsModel by lazy {
        structuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, flyerDealsSchema, maxTokens = 4096)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun collectStream(model: GenerativeModel, promptContent: Content): String {
        val sb = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
            }
        }
        return sb.toString().trim()
    }

    suspend fun streamTextPrompt(
        prompt: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val result = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(content { text(prompt) }).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onChunk(sb.toString())
                    }
                }
                sb.toString().trim()
            }
            if (result.isBlank()) {
                Result.failure(IllegalStateException("Risposta vuota dal modello AI."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI text generation timed out", e)
            Result.failure(Exception("Tempo scaduto durante la risposta AI. Riprova tra poco.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI text generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun streamChat(
        systemInstructionText: String,
        history: List<Content>,
        userText: String,
        userBitmap: Bitmap? = null,
        onPartialReply: (String) -> Unit
    ): Result<String> {
        return try {
            val primaryChatModel = Firebase.ai.generativeModel(
                modelName = PRIMARY_MODEL,
                systemInstruction = content { text(systemInstructionText) },
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                }
            )
            val fallbackChatModel = Firebase.ai.generativeModel(
                modelName = FALLBACK_MODEL,
                systemInstruction = content { text(systemInstructionText) },
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                }
            )
            val userContent = content("user") {
                if (userBitmap != null) image(userBitmap)
                text(userText)
            }
            val fullReply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = history)
                val sb = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onPartialReply(sb.toString())
                    }
                }
                sb.toString().trim()
            }
            if (fullReply.isBlank()) {
                Result.failure(IllegalStateException("L'assistente non ha restituito testo."))
            } else {
                Result.success(fullReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat timed out", e)
            Result.failure(Exception("Connessione lenta o timeout AI. Riprova.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat failed", e)
            Result.failure(e)
        }
    }

    suspend fun estimateProductPrices(
        productName: String,
        selectedChains: List<String>,
        locationContext: String,
        activeCouponsSummary: String
    ): Result<EstimatedStoreOffer> {
        val chains = selectedChains.ifEmpty { listOf("Esselunga", "Iperal", "Bennet", "Lidl", "Conad") }
        val prompt = """
            Sei un esperto dei supermercati italiani. Analizza il prodotto "$productName" vicino a $locationContext.
            Catene scelte dall'utente: ${chains.joinToString(", ")}.
            Coupon disponibili: [$activeCouponsSummary].

            Compiti:
            1. Classifica il prodotto nella categoria italiana più precisa tra: ${CategoryCatalog.promptList()}.
            2. Scegli l'unità di misura standard più adatta tra: ${UnitCatalog.ALL.joinToString(", ")}.
            3. Stima un prezzo unitario realistico in Euro per OGNI catena indicata sopra. Il prezzo è riferito all'unità scelta al punto 2: per "pz" o "conf" è il prezzo del singolo pezzo/confezione, per "kg" e "g" è il prezzo al chilogrammo, per "L" e "ml" è il prezzo al litro (es. pane 100 g a €3/kg => price 3.0).
            4. Indica la catena più conveniente in "best_store".
            5. Stima lo sconto eventuale ("discount_amount" in Euro, esattamente 0.0 se nessun'offerta). Se "discount_amount" è 0.0, imposta "discount_details" come stringa vuota ""; altrimenti spiega brevemente lo sconto in italiano (es. "Promo 3x2 / carta fedeltà -€0,60").
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(primaryEstimationModel, fallbackEstimationModel) { model ->
                collectStream(model, content { text(prompt) })
            }
            val json = JSONObject(jsonString)
            val category = CategoryCatalog.normalize(json.optString("category", CategoryCatalog.ALTRO))
            val unit = UnitCatalog.normalize(json.optString("unit", "pz"))
            val pricesMap = linkedMapOf<String, Double>()
            val chainArr = json.optJSONArray("chain_prices") ?: JSONArray()
            for (i in 0 until chainArr.length()) {
                val obj = chainArr.optJSONObject(i) ?: continue
                val chain = obj.optString("chain").trim()
                val price = obj.optDouble("price", 0.0)
                val canonicalChain = chains.find { it.equals(chain, ignoreCase = true) } ?: chain
                if (canonicalChain.isNotBlank() && !price.isNaN() && price > 0.0) {
                    pricesMap[canonicalChain] = price
                }
            }
            val cheapest = pricesMap.minByOrNull { it.value }?.key
            val bestStore = json.optString("best_store").trim()
                .takeIf { it.isNotBlank() }
                ?: cheapest
                ?: chains.first()
            val discountAmount = json.optDouble("discount_amount", 0.0)
                .let { if (it.isNaN() || it < 0.0) 0.0 else it }
            val discountDetails = if (discountAmount > 0.0) {
                json.optString("discount_details", "").trim()
            } else {
                ""
            }
            val comparisonNotes = pricesMap.entries
                .sortedBy { it.value }
                .joinToString("\n") { (chain, p) ->
                    "$chain: €${String.format(java.util.Locale.ITALY, "%.2f", p)}"
                }
            Result.success(
                EstimatedStoreOffer(
                    storePrices = pricesMap,
                    category = category,
                    unit = unit,
                    bestStore = bestStore,
                    discountAmount = discountAmount,
                    discountDetails = discountDetails,
                    comparisonNotes = comparisonNotes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "estimateProductPrices failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseVoiceToItems(query: String): Result<List<ParsedListProduct>> {
        val prompt = """
            Estrai tutti gli articoli per la spesa dal seguente comando vocale in italiano: "$query".
            Usa solo categorie tra: ${CategoryCatalog.promptList()}.
            Usa solo unità tra: ${UnitCatalog.ALL.joinToString(", ")}.
        """.trimIndent()
        return parseStructuredItems(content { text(prompt) })
    }

    suspend fun parsePhotoToItems(bitmap: Bitmap): Result<List<ParsedListProduct>> {
        val promptText = """
            Analizza questa immagine (scontrino, lista scritta, frigo o prodotti della spesa).
            Estrai i prodotti alimentari o per la casa da aggiungere alla lista della spesa con quantità, unità (${UnitCatalog.ALL.joinToString(", ")}) e categoria italiana (${CategoryCatalog.promptList()}).
            Se non riconosci alcun prodotto restituisci un array items vuoto.
        """.trimIndent()
        return parseStructuredItems(
            content {
                image(bitmap)
                text(promptText)
            }
        )
    }

    suspend fun identifyBarcodeWithAi(barcode: String): Result<ParsedListProduct?> {
        val prompt = """
            Identifica il prodotto commerciale corrispondente al codice a barre EAN/UPC "$barcode" se noto in Italia, altrimenti rispondi con items vuoto.
            Usa solo categorie tra: ${CategoryCatalog.promptList()} e unità tra: ${UnitCatalog.ALL.joinToString(", ")}.
        """.trimIndent()
        return parseStructuredItems(content { text(prompt) }).map { it.firstOrNull() }
    }

    private suspend fun parseStructuredItems(promptContent: Content): Result<List<ParsedListProduct>> {
        return try {
            val jsonString = runWithFallback(primaryItemsModel, fallbackItemsModel) { model ->
                collectStream(model, promptContent)
            }
            val obj = JSONObject(jsonString)
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = item.optString("name").trim()
                if (name.isBlank()) return@mapNotNull null
                val qty = item.optDouble("quantity", 1.0).let { if (it.isNaN() || it <= 0.0) 1.0 else it }
                val unit = UnitCatalog.normalize(item.optString("unit", "pz"))
                val cat = CategoryCatalog.normalize(item.optString("category", CategoryCatalog.ALTRO))
                ParsedListProduct(name = name, quantity = qty, unit = unit, category = cat)
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseStructuredItems failed", e)
            Result.failure(e)
        }
    }

    suspend fun searchCouponWithAi(query: String, chains: List<String>): Result<DiscoveredCoupon?> {
        val prompt = """
            Trova un coupon o sconto realistico in Italia per la richiesta: "$query".
            Considera le catene: ${chains.joinToString(", ")}.
            Restituisci codice coupon breve in maiuscolo, descrizione in italiano, valore stimato in Euro e catena.
        """.trimIndent()
        return try {
            val jsonString = runWithFallback(primaryCouponModel, fallbackCouponModel) { model ->
                collectStream(model, content { text(prompt) })
            }
            val json = JSONObject(jsonString)
            val code = json.optString("code").trim().uppercase(java.util.Locale.ITALY)
            if (code.isBlank()) return Result.success(null)
            Result.success(
                DiscoveredCoupon(
                    code = code,
                    description = json.optString("description").trim(),
                    discountValue = json.optDouble("discount_value", 0.0).coerceAtLeast(0.0),
                    chain = json.optString("chain").trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "searchCouponWithAi failed", e)
            Result.failure(e)
        }
    }

    suspend fun checkOffersForWorker(
        city: String,
        chains: List<String>,
        itemsSummary: String
    ): Result<List<DiscoveredOfferAlert>> {
        val prompt = """
            Cerca offerte convenienti a $city presso ${chains.joinToString(", ")} per questi prodotti:
            $itemsSummary
            Non inventare sconti esagerati: segnala solo offerte realistiche e inferiori al prezzo stimato attuale.
        """.trimIndent()
        return try {
            val jsonString = runWithFallback(primaryOffersModel, fallbackOffersModel) { model ->
                collectStream(model, content { text(prompt) })
            }
            val json = JSONObject(jsonString)
            val arr = json.optJSONArray("offers") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("product_name").trim()
                val store = obj.optString("store").trim()
                val price = obj.optDouble("price", 0.0)
                if (name.isBlank() || store.isBlank() || price <= 0.0 || price.isNaN()) null
                else DiscoveredOfferAlert(name, store, price)
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "checkOffersForWorker failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFlyerDeals(
        city: String,
        chains: List<String>,
        listItemsSummary: String
    ): Result<List<DailyFlyerDeal>> {
        val targetChains = chains.ifEmpty { listOf("Esselunga", "Lidl", "Bennet", "Eurospin", "In's") }
        val contextNote = if (listItemsSummary.isBlank()) {
            "L'utente non ha ancora articoli in lista: proponi 5 offerte tipiche settimanali su prodotti essenziali (olio EVO, pasta, latte, caffè, petto di pollo)."
        } else {
            "Dai priorità a offerte pertinenti per questi prodotti in lista: $listItemsSummary (e completa fino a 5 offerte settimanali realistiche)."
        }
        val prompt = """
            Sei l'assistente offerte dell'app italiana Mercato per la zona di $city.
            Catene e discount disponibili: ${targetChains.joinToString(", ")}.
            $contextNote
            Usa SOLO categorie tra: ${CategoryCatalog.promptList()}.
            Per ogni offerta restituisci:
            - "title": nome prodotto breve (es. "Olio EVO Monini 1L")
            - "chain": una delle insegne indicate
            - "category": categoria italiana
            - "promo_price": prezzo promo realistico in Euro al pezzo o al kg/litro
            - "regular_price": prezzo pieno stimato in Euro (> promo_price), stessa base (pezzo o kg/litro)
            - "coupon_code": breve codice promo alfanumerico (es. "FIDATY20", "LIDLPLUS", "BENNET15")
            - "badge_text": etichetta breve sconto (es. "-30%", "SottoCosto", "3x2")
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(primaryFlyerDealsModel, fallbackFlyerDealsModel) { model ->
                collectStream(model, content { text(prompt) })
            }
            val json = JSONObject(jsonString)
            val arr = json.optJSONArray("deals") ?: JSONArray()
            val deals = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = obj.optString("title").trim()
                val chain = obj.optString("chain").trim()
                val promo = obj.optDouble("promo_price", 0.0)
                val regular = obj.optDouble("regular_price", 0.0)
                if (title.isBlank() || chain.isBlank() || promo <= 0.0 || promo.isNaN()) return@mapNotNull null
                val canonicalChain = targetChains.find { it.equals(chain, ignoreCase = true) } ?: chain
                val safeRegular = if (regular.isNaN() || regular <= promo) promo * 1.25 else regular
                DailyFlyerDeal(
                    title = title,
                    chain = canonicalChain,
                    category = CategoryCatalog.smartNormalize(title, obj.optString("category")),
                    promoPrice = promo,
                    regularPrice = safeRegular,
                    couponCode = obj.optString("coupon_code").trim().uppercase(java.util.Locale.ITALY)
                        .ifBlank { canonicalChain.uppercase(java.util.Locale.ITALY).take(6) + "20" },
                    badgeText = obj.optString("badge_text").trim().ifBlank { "Offerta" }
                )
            }.distinctBy {
                "${it.chain.lowercase()}_${it.couponCode.lowercase()}_${it.title.lowercase()}"
            }
            Result.success(deals)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateFlyerDeals failed", e)
            Result.failure(e)
        }
    }

    suspend fun extractCouponsFromPhoto(
        bitmap: Bitmap,
        chains: List<String>
    ): Result<List<DiscoveredCoupon>> {
        val promptText = """
            Analizza questa immagine di uno scontrino, volantino o buono sconto italiano.
            Se sono presenti buoni sconto, codici promozionali, sconti cassa o offerte da volantino (${chains.joinToString(", ")}), estraili nell'array "coupons".
            Per ogni sconto indica:
            - "code": codice promo o breve identificativo in maiuscolo (es. "SCONTO5", "LIDL10")
            - "description": descrizione chiara in italiano dell'offerta
            - "discount_value": valore sconto stimato in Euro (numero > 0)
            - "chain": insegna del supermercato se riconoscibile, altrimenti stringa vuota.
            Se l'immagine è un normale scontrino senza sconti né coupon, restituisci un array coupons vuoto.
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(primaryCouponListModel, fallbackCouponListModel) { model ->
                collectStream(
                    model,
                    content {
                        image(bitmap)
                        text(promptText)
                    }
                )
            }
            val json = JSONObject(jsonString)
            val arr = json.optJSONArray("coupons") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val code = obj.optString("code").trim().uppercase(java.util.Locale.ITALY)
                val description = obj.optString("description").trim()
                val value = obj.optDouble("discount_value", 0.0)
                if (code.isBlank() || description.isBlank() || value.isNaN() || value <= 0.0) {
                    null
                } else {
                    DiscoveredCoupon(
                        code = code,
                        description = description,
                        discountValue = value,
                        chain = obj.optString("chain").trim()
                    )
                }
            }.distinctBy { it.code }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "extractCouponsFromPhoto failed", e)
            Result.failure(e)
        }
    }
}
