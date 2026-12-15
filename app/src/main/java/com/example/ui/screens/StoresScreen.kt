package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CategoryCatalog
import com.example.data.ChainCatalog
import com.example.network.DailyFlyerDeal
import com.example.ui.DailyDealsUiState
import com.example.ui.DiscountBreakdownItem
import com.example.ui.GroceryViewModel
import com.example.ui.StoreTotals
import com.example.ui.components.AppHeader
import com.example.ui.components.FlyerDealsSection
import com.example.ui.components.MercatoAdaptiveShell
import com.example.ui.components.ProviderBarsChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatEuro
import com.example.ui.theme.GroceryColors
import com.example.util.LocationHelper
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Locale

private data class StoreSummary(
    val name: String,
    val typeLabel: String,
    val openingHours: String,
    val isDiscount: Boolean,
    val totalCost: Double,
    val isComplete: Boolean,
    val pricedCount: Int,
    val totalCount: Int,
    val accent: Color
)

@Composable
fun StoresScreen(
    viewModel: GroceryViewModel,
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val storeTotals by viewModel.storeTotals.collectAsStateWithLifecycle()
    val selectedChains by viewModel.selectedChains.collectAsStateWithLifecycle()
    val isRefreshingPrices by viewModel.isRefreshingPrices.collectAsStateWithLifecycle()
    val isEstimating by viewModel.isEstimating.collectAsStateWithLifecycle()
    val dailyDealsState by viewModel.dailyDealsState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val hazeState = rememberHazeState()

    var userLocation by remember { mutableStateOf<String?>(null) }
    var locationLoaded by remember { mutableStateOf(false) }
    var showChainDialog by remember { mutableStateOf(false) }
    var showDiscountsDialog by remember { mutableStateOf(false) }
    var onlyDiscountsFilter by remember { mutableStateOf(false) }
    var quickProductQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadDailyDeals(context)
        userLocation = LocationHelper.getCurrentLocationStr(context)
        locationLoaded = true
    }

    val storesSummary = remember(items, storeTotals, selectedChains, onlyDiscountsFilter) {
        val baseChains = if (onlyDiscountsFilter) {
            ChainCatalog.ALL.filter { it.isDiscount }.map { it.name }
        } else {
            selectedChains
        }
        baseChains.map { chain ->
            val info = ChainCatalog.infoFor(chain)
            StoreSummary(
                name = chain,
                typeLabel = info?.typeLabel ?: "Supermercato",
                openingHours = info?.openingHours ?: "08:00 – 21:00",
                isDiscount = info?.isDiscount ?: false,
                totalCost = storeTotals.totalFor(chain),
                isComplete = storeTotals.isCompleteFor(chain),
                pricedCount = storeTotals.pricedCountFor(chain),
                totalCount = items.size,
                accent = ChainCatalog.accentFor(chain)
            )
        }.sortedWith(
            compareBy<StoreSummary> { it.totalCost <= 0.0 }.thenBy { it.totalCost }
        )
    }

    val chartValues = remember(storesSummary) {
        storesSummary.map { it.name to it.totalCost }
    }
    val hasAnyPrices = storesSummary.any { it.totalCost > 0.0 }
    val bestStore = remember(storesSummary) {
        storesSummary.filter { it.totalCost > 0.0 }.minByOrNull { it.totalCost }
    }
    val cityLabel = when {
        !locationLoaded -> "Ricerca città in corso..."
        userLocation != null -> userLocation!!
        else -> "Milano e provincia"
    }

    fun submitQuickProduct() {
        val trimmed = quickProductQuery.trim()
        if (trimmed.isNotBlank()) {
            viewModel.addItem(
                name = trimmed,
                quantity = 1.0,
                category = CategoryCatalog.smartNormalize(trimmed, CategoryCatalog.ALTRO),
                context = context
            )
            quickProductQuery = ""
        }
    }

    MercatoAdaptiveShell(
        activeScreen = "NEGOZI",
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = {},
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = onNavigateToChat,
        hazeState = hazeState,
        topBar = {
            AppHeader(
                title = stringResource(R.string.stores_title),
                subtitle = "${selectedChains.size} catene e discount",
                icon = Icons.Default.Explore,
                accent = MaterialTheme.colorScheme.primary,
                trailingContent = {
                    IconButton(
                        onClick = { showChainDialog = true },
                        modifier = Modifier.testTag("customize_chains_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Personalizza catene e discount",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (items.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.refreshPrices(context) },
                            enabled = !isRefreshingPrices,
                            modifier = Modifier.testTag("refresh_stores_button")
                        ) {
                            if (isRefreshingPrices) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Aggiorna stime prezzi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { paddingValues, isExpanded ->
        val bottomClearance = paddingValues.calculateBottomPadding() + 16.dp
        val onRetryDeals = { viewModel.loadDailyDeals(context, forceRefresh = true) }
        val onAddDeal: (DailyFlyerDeal) -> Unit = { deal -> viewModel.addFlyerDealToList(deal, context) }
        val onRefreshPrices = { viewModel.refreshPrices(context) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .hazeSource(hazeState)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isRefreshingPrices || isEstimating) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier.weight(0.5f),
                            contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            storeHighlightItems(
                                quickProductQuery = quickProductQuery,
                                onQuickQueryChange = { quickProductQuery = it },
                                onSubmitQuickProduct = ::submitQuickProduct,
                                cityLabel = cityLabel,
                                dailyDealsState = dailyDealsState,
                                onRetryDeals = onRetryDeals,
                                onAddDeal = onAddDeal,
                                bestStore = bestStore,
                                storeTotals = storeTotals,
                                onShowDiscountDetails = { showDiscountsDialog = true },
                                hasAnyPrices = hasAnyPrices,
                                chartValues = chartValues,
                                totalItems = items.size,
                                showEstimatePrompt = false,
                                isRefreshingPrices = isRefreshingPrices,
                                onRefreshPrices = onRefreshPrices
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.weight(0.5f),
                            contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            storeDirectoryItems(
                                onlyDiscountsFilter = onlyDiscountsFilter,
                                onToggleDiscounts = { onlyDiscountsFilter = !onlyDiscountsFilter },
                                onCustomizeChains = { showChainDialog = true },
                                showEstimatePrompt = items.isNotEmpty() && !hasAnyPrices,
                                isRefreshingPrices = isRefreshingPrices,
                                onRefreshPrices = onRefreshPrices,
                                storesSummary = storesSummary,
                                hasListItems = items.isNotEmpty(),
                                bestStoreName = bestStore?.name
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = bottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        storeHighlightItems(
                            quickProductQuery = quickProductQuery,
                            onQuickQueryChange = { quickProductQuery = it },
                            onSubmitQuickProduct = ::submitQuickProduct,
                            cityLabel = cityLabel,
                            dailyDealsState = dailyDealsState,
                            onRetryDeals = onRetryDeals,
                            onAddDeal = onAddDeal,
                            bestStore = bestStore,
                            storeTotals = storeTotals,
                            onShowDiscountDetails = { showDiscountsDialog = true },
                            hasAnyPrices = hasAnyPrices,
                            chartValues = chartValues,
                            totalItems = items.size,
                            showEstimatePrompt = items.isNotEmpty() && !hasAnyPrices,
                            isRefreshingPrices = isRefreshingPrices,
                            onRefreshPrices = onRefreshPrices
                        )

                        storeDirectoryItems(
                            onlyDiscountsFilter = onlyDiscountsFilter,
                            onToggleDiscounts = { onlyDiscountsFilter = !onlyDiscountsFilter },
                            onCustomizeChains = { showChainDialog = true },
                            showEstimatePrompt = false,
                            isRefreshingPrices = isRefreshingPrices,
                            onRefreshPrices = onRefreshPrices,
                            storesSummary = storesSummary,
                            hasListItems = items.isNotEmpty(),
                            bestStoreName = bestStore?.name
                        )
                    }
                }
            }
        }
    }

    if (showChainDialog) {
        CustomizeChainsDialog(
            currentSelection = selectedChains,
            onDismiss = { showChainDialog = false },
            onSave = { updated ->
                viewModel.updateSelectedChains(updated)
                showChainDialog = false
                if (items.isNotEmpty()) {
                    viewModel.refreshPrices(context)
                }
                viewModel.loadDailyDeals(context, forceRefresh = true)
            }
        )
    }

    if (showDiscountsDialog) {
        DiscountBreakdownDialog(
            items = storeTotals.discountBreakdowns,
            totalSaved = storeTotals.savedFromDiscounts,
            onDismiss = { showDiscountsDialog = false }
        )
    }
}

private fun LazyListScope.storeHighlightItems(
    quickProductQuery: String,
    onQuickQueryChange: (String) -> Unit,
    onSubmitQuickProduct: () -> Unit,
    cityLabel: String,
    dailyDealsState: DailyDealsUiState,
    onRetryDeals: () -> Unit,
    onAddDeal: (DailyFlyerDeal) -> Unit,
    bestStore: StoreSummary?,
    storeTotals: StoreTotals,
    onShowDiscountDetails: () -> Unit,
    hasAnyPrices: Boolean,
    chartValues: List<Pair<String, Double>>,
    totalItems: Int,
    showEstimatePrompt: Boolean,
    isRefreshingPrices: Boolean,
    onRefreshPrices: () -> Unit
) {
    item(key = "quick_add_store") {
        StoresQuickAddCard(
            query = quickProductQuery,
            onQueryChange = onQuickQueryChange,
            onSubmit = onSubmitQuickProduct
        )
    }
    item(key = "location_card") {
        LocationCard(cityLabel = cityLabel)
    }
    item(key = "daily_deals_carousel") {
        FlyerDealsSection(
            eyebrow = "Volantini AI",
            title = "Offerte del giorno",
            loadingText = "Cerco le migliori offerte tra supermercati e discount vicini...",
            refreshDescription = "Aggiorna offerte del giorno",
            dealsState = dailyDealsState,
            cardWidth = 236.dp,
            showCouponCode = false,
            onRetry = onRetryDeals,
            actionLabel = { "Aggiungi" },
            onDealAction = onAddDeal
        )
    }
    if (showEstimatePrompt) {
        item(key = "estimate_prompt_card") {
            EstimatePricesCtaCard(
                isRefreshing = isRefreshingPrices,
                onRefresh = onRefreshPrices
            )
        }
    }
    if (bestStore != null) {
        item(key = "best_store_card") {
            BestStoreBannerCard(
                storeName = bestStore.name,
                totalCost = bestStore.totalCost,
                savedFromDiscounts = storeTotals.savedFromDiscounts,
                discountCount = storeTotals.discountBreakdowns.size,
                onShowDiscountDetails = onShowDiscountDetails
            )
        }
    }
    if (hasAnyPrices) {
        item(key = "bars_chart_card") {
            StoresChartCard(
                chartValues = chartValues,
                confirmedCount = storeTotals.confirmedCount,
                totalItems = totalItems
            )
        }
    }
}

private fun LazyListScope.storeDirectoryItems(
    onlyDiscountsFilter: Boolean,
    onToggleDiscounts: () -> Unit,
    onCustomizeChains: () -> Unit,
    showEstimatePrompt: Boolean,
    isRefreshingPrices: Boolean,
    onRefreshPrices: () -> Unit,
    storesSummary: List<StoreSummary>,
    hasListItems: Boolean,
    bestStoreName: String?
) {
    item(key = "stores_filter_row") {
        StoresDirectoryHeader(
            onlyDiscounts = onlyDiscountsFilter,
            onToggleDiscounts = onToggleDiscounts,
            onCustomizeChains = onCustomizeChains
        )
    }
    if (showEstimatePrompt) {
        item(key = "estimate_prompt_card") {
            EstimatePricesCtaCard(
                isRefreshing = isRefreshingPrices,
                onRefresh = onRefreshPrices
            )
        }
    }
    items(storesSummary, key = { it.name }) { store ->
        StoreSummaryCard(
            store = store,
            hasListItems = hasListItems,
            isBest = bestStoreName == store.name
        )
    }
}

@Composable
private fun StoresQuickAddCard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Aggiungi prodotto...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("stores_quick_add_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )
            IconButton(
                onClick = onSubmit,
                enabled = query.isNotBlank(),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (query.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .testTag("stores_quick_add_submit")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aggiungi alla lista e confronta",
                    tint = if (query.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StoresDirectoryHeader(
    onlyDiscounts: Boolean,
    onToggleDiscounts: () -> Unit,
    onCustomizeChains: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            eyebrow = "Supermercati & Discount vicini",
            title = if (onlyDiscounts) "Solo Discount (Lidl, Eurospin, MD, In's)" else "Punti vendita e orari"
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = onlyDiscounts,
                onClick = onToggleDiscounts,
                label = { Text("Solo Discount") },
                modifier = Modifier.testTag("filter_discounts_chip")
            )
            OutlinedButton(
                onClick = onCustomizeChains,
                shape = GroceryColors.PillCorner
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scegli insegne")
            }
        }
    }
}

@Composable
private fun EstimatePricesCtaCard(
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Confronta la tua lista",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Calcola i totali stimati in tutte le insegne scelte.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onRefresh,
                enabled = !isRefreshing,
                shape = GroceryColors.ButtonCorner,
                modifier = Modifier.testTag("refresh_prices_empty_button")
            ) {
                Text("Stima AI")
            }
        }
    }
}

@Composable
private fun StoresChartCard(
    chartValues: List<Pair<String, Double>>,
    confirmedCount: Int,
    totalItems: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                eyebrow = "Confronto insegne",
                title = "Totale stimato della lista"
            )
            if (confirmedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hai confermato manualmente $confirmedCount/$totalItems prezzi: i totali qui mostrano la spesa stimata presso ciascuna catena.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            ProviderBarsChart(
                values = chartValues,
                annotateBest = true
            )
        }
    }
}

@Composable
private fun LocationCard(cityLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "Posizione",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ZONA DI RIFERIMENTO",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = cityLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun BestStoreBannerCard(
    storeName: String,
    totalCost: Double,
    savedFromDiscounts: Double,
    discountCount: Int,
    onShowDiscountDetails: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SCELTA PIÙ CONVENIENTE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$storeName • ${formatEuro(totalCost)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            if (savedFromDiscounts > 0.0 && discountCount > 0) {
                Surface(
                    onClick = onShowDiscountDetails,
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discount_breakdown_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalOffer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Risparmio stimato: -${formatEuro(savedFromDiscounts)} ($discountCount offerte)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Vedi dettaglio offerte",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreSummaryCard(
    store: StoreSummary,
    hasListItems: Boolean,
    isBest: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_card_${store.name.lowercase(Locale.ROOT)}"),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(
            width = 1.dp,
            color = if (isBest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isBest) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(store.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Store,
                    contentDescription = store.name,
                    tint = store.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = store.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (store.isDiscount) {
                        Surface(
                            shape = GroceryColors.PillCorner,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Discount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isBest) {
                        Surface(
                            shape = GroceryColors.PillCorner,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "Migliore",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Oggi ${store.openingHours}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasListItems && store.totalCost > 0.0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (store.isComplete) {
                            "${store.pricedCount} / ${store.totalCount} prodotti stimati"
                        } else {
                            "Stima parziale (${store.pricedCount} / ${store.totalCount} prodotti)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (store.totalCost > 0.0) {
                    Text(
                        text = formatEuro(store.totalCost),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = if (isBest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Totale lista",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        shape = GroceryColors.PillCorner,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = store.typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeChainsDialog(
    currentSelection: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var chosen by remember { mutableStateOf(currentSelection.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Scegli i tuoi supermercati") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Seleziona almeno 2 insegne (inclusi discount come Lidl, Eurospin, MD, In's) per confrontare prezzi e offerte:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                ChainCatalog.ALL.forEach { info ->
                    val checked = chosen.any { it.equals(info.name, ignoreCase = true) }
                    val toggleChain = {
                        chosen = if (checked) {
                            if (chosen.size > 2) {
                                chosen.filterNot { it.equals(info.name, ignoreCase = true) }.toSet()
                            } else {
                                chosen
                            }
                        } else {
                            chosen + info.name
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = toggleChain)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { toggleChain() }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = info.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${info.typeLabel} • ${info.openingHours}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(chosen.toList()) },
                enabled = chosen.size >= 2
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@Composable
private fun DiscountBreakdownDialog(
    items: List<DiscountBreakdownItem>,
    totalSaved: Double,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Dettaglio sconti (-${formatEuro(totalSaved)})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (items.isEmpty()) {
                    Text(
                        text = "Nessuna offerta o sconto attivo applicato al momento sui prodotti in lista.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    items.forEachIndexed { index, entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.itemName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                if (entry.discountAmount > 0.0) {
                                    Text(
                                        text = "-${formatEuro(entry.discountAmount)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Text(
                                text = "${entry.bestStore}: ${entry.discountDetails}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (index < items.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        }
    )
}
