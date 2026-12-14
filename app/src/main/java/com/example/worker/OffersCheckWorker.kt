package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.ChainCatalog
import com.example.network.AiRepository
import com.example.ui.components.formatEuro
import com.example.util.LocationHelper
import com.example.util.NotificationHelper
import com.example.util.configureAppCheck
import kotlinx.coroutines.CancellationException

class OffersCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // The Worker may run in a fresh process where MainActivity never
        // ran: FirebaseApp may not exist yet and App Check has no provider
        // installed. Initialise both here, otherwise Firebase AI calls
        // fail. configureAppCheck() is idempotent-safe: it only installs
        // the provider and reads the debug token from BuildConfig.
        configureAppCheck(applicationContext, null)

        val db = AppDatabase.getDatabase(applicationContext)
        val uncheckedItems = db.groceryDao().getAllItemsOnce().filter { !it.isChecked }
        if (uncheckedItems.isEmpty()) {
            return Result.success()
        }

        val city = LocationHelper.getCurrentLocationStr(applicationContext) ?: "Italia"
        val itemsSummary = uncheckedItems.joinToString("\n") { item ->
            val refPrice = item.effectiveUnitPrice()
            val refStr = if (refPrice > 0.0) formatEuro(refPrice) else "N/D"
            "- ${item.name} (prezzo stimato attuale: $refStr)"
        }

        return try {
            val offersResult = AiRepository.checkOffersForWorker(
                city = city,
                chains = ChainCatalog.DEFAULT_SELECTED,
                itemsSummary = itemsSummary
            )
            val offers = offersResult.getOrElse {
                return Result.retry()
            }

            val matchedOffers = offers.mapNotNull { offer ->
                val item = uncheckedItems.find {
                    it.name.trim().equals(offer.productName.trim(), ignoreCase = true)
                }
                val currentRef = item?.effectiveUnitPrice() ?: 0.0
                if (item != null && currentRef > 0.0 && offer.price > 0.0 && offer.price < currentRef) {
                    offer to item
                } else {
                    null
                }
            }

            if (matchedOffers.isNotEmpty()) {
                val bestPair = matchedOffers.maxByOrNull { (offer, item) ->
                    item.effectiveUnitPrice() - offer.price
                }
                if (bestPair != null) {
                    val (bestOffer, bestItem) = bestPair
                    val currentRef = bestItem.effectiveUnitPrice()
                    val message = if (matchedOffers.size == 1) {
                        "${bestItem.name}: ${formatEuro(bestOffer.price)} da ${bestOffer.store} (prima ${formatEuro(currentRef)})"
                    } else {
                        "${matchedOffers.size} offerte, la migliore: ${bestItem.name} ${formatEuro(bestOffer.price)} da ${bestOffer.store}"
                    }
                    NotificationHelper.showNewOffersNotification(applicationContext, message)
                }
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
