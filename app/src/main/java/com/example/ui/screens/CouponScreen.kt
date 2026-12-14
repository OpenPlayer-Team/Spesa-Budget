package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Coupon
import com.example.data.GroceryItem
import com.example.ui.GroceryViewModel
import com.example.ui.components.AppHeader
import com.example.ui.components.FlyerDealsSection
import com.example.ui.components.MercatoAdaptiveShell
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatEuro
import com.example.ui.theme.GroceryColors
import com.example.util.ImageEncoder
import com.example.util.LocationHelper
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouponScreen(
    viewModel: GroceryViewModel,
    onNavigateToList: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit
) {
    val coupons by viewModel.coupons.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val selectedChains by viewModel.selectedChains.collectAsStateWithLifecycle()
    val isEstimating by viewModel.isEstimating.collectAsStateWithLifecycle()
    val isIdentifyingPhoto by viewModel.isIdentifyingPhoto.collectAsStateWithLifecycle()
    val dailyDealsState by viewModel.dailyDealsState.collectAsStateWithLifecycle()
    val photoMessage by viewModel.photoMessage.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var dialogInitialQuery by remember { mutableStateOf("") }
    var showCameraDialog by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val hazeState = rememberHazeState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.loadDailyDeals(context)
        userLocation = LocationHelper.getCurrentLocationStr(context)
    }

    LaunchedEffect(uiMessage) {
        val msg = uiMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUiMessage()
        }
    }

    LaunchedEffect(photoMessage) {
        val msg = photoMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearPhotoMessage()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = ImageEncoder.encodeUriToBase64Jpeg(context, uri)
                if (base64 != null) {
                    viewModel.processCouponPhoto(base64, context)
                }
            }
        }
    }

    val savedCodes = remember(coupons) {
        coupons.map { it.code.trim().uppercase(Locale.ITALY) }.toSet()
    }
    val totalWalletSavings = remember(coupons) {
        coupons.sumOf { it.discountValue }
    }

    val focusItem = remember(items) {
        if (items.isEmpty()) {
            null
        } else {
            items.firstOrNull { it.name.contains("olio", ignoreCase = true) }
                ?: items.maxByOrNull { it.effectiveUnitPrice() * it.quantity }
        }
    }

    val deleteCouponWithUndo: (Coupon) -> Unit = { coupon ->
        viewModel.deleteCoupon(coupon)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = "Coupon \"${coupon.code}\" eliminato",
                actionLabel = "Annulla",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                viewModel.undoDeleteCoupon(coupon)
            }
        }
    }

    val copyCouponCode: (String) -> Unit = { code ->
        val clean = code.trim().uppercase(Locale.ITALY)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Codice Coupon Mercato", clean))
        scope.launch {
            snackbarHostState.showSnackbar("Codice $clean copiato negli appunti!")
        }
    }

    MercatoAdaptiveShell(
        activeScreen = "SCONTI",
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = {},
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = onNavigateToChat,
        hazeState = hazeState,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AppHeader(
                title = stringResource(R.string.coupons),
                subtitle = if (coupons.isEmpty()) {
                    "Offerte della settimana"
                } else {
                    "${coupons.size} promozioni attive"
                },
                icon = Icons.Default.ConfirmationNumber,
                accent = MaterialTheme.colorScheme.primary
            )
        },
        floatingActionButton = {
            if (coupons.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        dialogInitialQuery = ""
                        showAddDialog = true
                    },
                    shape = GroceryColors.ButtonCorner,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_coupon_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_coupon))
                }
            }
        }
    ) { paddingValues, _ ->
        val bottomClearance = paddingValues.calculateBottomPadding() +
            if (coupons.isNotEmpty()) 80.dp else 16.dp
        val cityLabel = userLocation ?: "Milano e provincia"

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .hazeSource(hazeState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                if (isEstimating || isIdentifyingPhoto) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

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
                    if (focusItem != null) {
                        val codePrefix = focusItem.storeLocation
                            .take(4)
                            .uppercase(Locale.ITALY)
                            .ifBlank { "PROMO" }
                        val namePrefix = focusItem.name
                            .replace(" ", "")
                            .take(4)
                            .uppercase(Locale.ITALY)
                        val contextualCode = "$codePrefix-$namePrefix"
                        val alreadySaved = contextualCode in savedCodes

                        item(key = "contextual_coupon_alert") {
                            ContextualItemCouponCard(
                                item = focusItem,
                                alreadySaved = alreadySaved,
                                onSaveEstimatedDiscount = {
                                    viewModel.addCoupon(
                                        code = contextualCode,
                                        description = "${focusItem.name}: ${focusItem.discountDetails.ifBlank { "Offerta rilevata in lista" }}",
                                        value = focusItem.discountAmount.coerceAtLeast(0.5),
                                        chain = focusItem.storeLocation
                                    )
                                },
                                onSearchAiOffer = {
                                    viewModel.searchCouponsWithAI(focusItem.name)
                                }
                            )
                        }
                    }

                    if (coupons.isEmpty()) {
                        item(key = "weekly_deals_carousel") {
                            FlyerDealsSection(
                                eyebrow = "Offerte vicino a te • $cityLabel",
                                title = "Migliori sconti sui volantini",
                                loadingText = "Analizzo i volantini e i coupon della settimana nella tua zona...",
                                refreshDescription = "Aggiorna offerte della settimana",
                                dealsState = dailyDealsState,
                                cardWidth = 248.dp,
                                showCouponCode = true,
                                savedCodes = savedCodes,
                                refreshTestTag = "refresh_weekly_deals_button",
                                onRetry = { viewModel.loadDailyDeals(context, forceRefresh = true) },
                                actionLabel = { saved -> if (saved) "Già salvato" else "Salva coupon" },
                                onDealAction = { deal -> viewModel.saveFlyerDealAsCoupon(deal) }
                            )
                        }

                        item(key = "coupons_empty_actions") {
                            CouponEmptyActionCard(
                                onScanReceipt = { showCameraDialog = true },
                                onPickGallery = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onSearchWithAi = {
                                    dialogInitialQuery = focusItem?.name.orEmpty()
                                    showAddDialog = true
                                }
                            )
                        }
                    } else {
                        item(key = "coupon_wallet_summary") {
                            CouponWalletSummaryCard(
                                couponCount = coupons.size,
                                totalSavings = totalWalletSavings,
                                onScanPhoto = { showCameraDialog = true },
                                onPickGallery = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }

                        item(key = "saved_coupons_header") {
                            SectionHeader(
                                eyebrow = "Portafoglio sconti (tocca per copiare)",
                                title = "${coupons.size} coupon salvati"
                            )
                        }

                        itemsIndexed(
                            coupons,
                            key = { idx, c -> c.cloudId.ifBlank { "local_${idx}_${c.code}" } }
                        ) { _, coupon ->
                            SwipeableCouponCard(
                                coupon = coupon,
                                onCopyCode = { copyCouponCode(coupon.code) },
                                onDelete = { deleteCouponWithUndo(coupon) }
                            )
                        }

                        item(key = "weekly_deals_carousel_secondary") {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlyerDealsSection(
                                eyebrow = "Offerte vicino a te • $cityLabel",
                                title = "Migliori sconti sui volantini",
                                loadingText = "Analizzo i volantini e i coupon della settimana nella tua zona...",
                                refreshDescription = "Aggiorna offerte della settimana",
                                dealsState = dailyDealsState,
                                cardWidth = 248.dp,
                                showCouponCode = true,
                                savedCodes = savedCodes,
                                refreshTestTag = "refresh_weekly_deals_button",
                                onRetry = { viewModel.loadDailyDeals(context, forceRefresh = true) },
                                actionLabel = { saved -> if (saved) "Già salvato" else "Salva coupon" },
                                onDealAction = { deal -> viewModel.saveFlyerDealAsCoupon(deal) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            onDismiss = { showCameraDialog = false },
            onPhotoCaptured = { base64 ->
                showCameraDialog = false
                viewModel.processCouponPhoto(base64, context)
            },
            onBarcodeScanned = { barcode ->
                showCameraDialog = false
                viewModel.handleBarcodeScanned(barcode, context)
            }
        )
    }

    if (showAddDialog) {
        AddCouponDialog(
            initialQuery = dialogInitialQuery,
            chains = selectedChains,
            onDismiss = { showAddDialog = false },
            onSearch = { query ->
                viewModel.searchCouponsWithAI(query)
                showAddDialog = false
            },
            onManualAdd = { code, description, value, chain ->
                viewModel.addCoupon(code, description, value, chain)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun CouponWalletSummaryCard(
    couponCount: Int,
    totalSavings: Double,
    onScanPhoto: () -> Unit,
    onPickGallery: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RISPARMIO POTENZIALE ATTIVO",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatEuro(totalSavings),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "$couponCount attivi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onScanPhoto,
                    shape = GroceryColors.ButtonCorner,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coupon_wallet_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scansiona", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onPickGallery,
                    shape = GroceryColors.ButtonCorner,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coupon_wallet_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galleria", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ContextualItemCouponCard(
    item: GroceryItem,
    alreadySaved: Boolean,
    onSaveEstimatedDiscount: () -> Unit,
    onSearchAiOffer: () -> Unit
) {
    val hasDiscount = item.discountAmount > 0.0
    val unitOrTotal = item.effectiveUnitPrice() * item.quantity
    val message = if (hasDiscount) {
        "Ho notato che cerchi ${item.name} in lista: da ${item.storeLocation} c'è uno sconto stimato di -${formatEuro(item.discountAmount)}."
    } else {
        "Ho notato che cerchi ${item.name} in lista (stima ${formatEuro(unitOrTotal)}). Vuoi cercare subito un buono sconto dedicato?"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contextual_coupon_card"),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CONSIGLIO SCONTO CONTESTUALE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (hasDiscount) {
                    Surface(
                        shape = GroceryColors.PillCorner,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "-${formatEuro(item.discountAmount)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasDiscount) {
                    Button(
                        onClick = onSaveEstimatedDiscount,
                        enabled = !alreadySaved,
                        shape = GroceryColors.ButtonCorner,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("contextual_coupon_save_btn")
                    ) {
                        if (alreadySaved) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Già salvato")
                        } else {
                            Text("Salva sconto")
                        }
                    }
                    OutlinedButton(
                        onClick = onSearchAiOffer,
                        shape = GroceryColors.ButtonCorner,
                        modifier = Modifier.testTag("contextual_coupon_search_btn")
                    ) {
                        Text("Cerca con AI")
                    }
                } else {
                    Button(
                        onClick = onSearchAiOffer,
                        shape = GroceryColors.ButtonCorner,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contextual_coupon_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalOffer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cerca offerta per ${item.name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CouponEmptyActionCard(
    onScanReceipt: () -> Unit,
    onPickGallery: () -> Unit,
    onSearchWithAi: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ConfirmationNumber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Nessun coupon ancora salvato",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Salva una delle offerte qui sopra, scansiona uno scontrino o volantino per estrarre coupon e prezzi, oppure chiedi all'AI nuovi codici promozionali.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSearchWithAi,
                    shape = GroceryColors.ButtonCorner,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coupon_search_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cerca Offerte con l'AI", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onScanReceipt,
                    shape = GroceryColors.ButtonCorner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coupon_scan_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scansiona Scontrino o Volantino", maxLines = 1)
                }
            }

            TextButton(
                onClick = onPickGallery,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coupon_pick_gallery_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Carica foto dalla Galleria",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableCouponCard(
    coupon: Coupon,
    onCopyCode: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(GroceryColors.CardCorner)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    ) {
        Card(
            onClick = onCopyCode,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coupon_card_${coupon.id}"),
            shape = GroceryColors.CardCorner,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = coupon.code.uppercase(Locale.ITALY),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        if (coupon.chain.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = coupon.chain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = coupon.description,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Sconto: -${formatEuro(coupon.discountValue)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCouponDialog(
    initialQuery: String = "",
    chains: List<String>,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onManualAdd: (String, String, Double, String) -> Unit
) {
    var isManual by remember { mutableStateOf(false) }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discountValue by remember { mutableStateOf("") }
    var selectedChain by remember { mutableStateOf("") }

    var queryError by remember { mutableStateOf<String?>(null) }
    var codeError by remember { mutableStateOf<String?>(null) }
    var descriptionError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                if (isManual) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                if (isManual) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isManual) Icons.Default.Savings else Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = if (isManual) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row {
                        Text(
                            text = "AI",
                            modifier = Modifier
                                .clip(GroceryColors.PillCorner)
                                .background(if (!isManual) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { isManual = false }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            color = if (!isManual) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Manuale",
                            modifier = Modifier
                                .clip(GroceryColors.PillCorner)
                                .background(if (isManual) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { isManual = true }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            color = if (isManual) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isManual) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = {
                            code = it
                            codeError = null
                        },
                        label = { Text(stringResource(R.string.coupon_code)) },
                        isError = codeError != null,
                        supportingText = codeError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            descriptionError = null
                        },
                        label = { Text("Descrizione") },
                        isError = descriptionError != null,
                        supportingText = descriptionError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = discountValue,
                        onValueChange = {
                            val str = it.replace(",", ".")
                            if (str.isEmpty() || str.toDoubleOrNull() != null) discountValue = str
                        },
                        label = { Text(stringResource(R.string.discount_value)) },
                        placeholder = { Text("es. 2.50") },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(chains, key = { idx, c -> "${idx}_$c" }) { _, chain ->
                            val isChosen = selectedChain == chain
                            Surface(
                                onClick = { selectedChain = if (isChosen) "" else chain },
                                shape = GroceryColors.PillCorner,
                                color = if (isChosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = chain,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Dimmi cosa cerchi (es. 'Sconto Lidl', 'Coupon Esselunga' o 'Offerta Olio')",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            queryError = null
                        },
                        label = { Text("Cerca offerta") },
                        isError = queryError != null,
                        supportingText = queryError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isManual) {
                        var hasErr = false
                        if (code.isBlank()) {
                            codeError = "Inserisci il codice promo"
                            hasErr = true
                        }
                        if (description.isBlank()) {
                            descriptionError = "Inserisci una descrizione"
                            hasErr = true
                        }
                        if (!hasErr) {
                            val parsedValue = discountValue.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.0
                            onManualAdd(code, description, parsedValue, selectedChain)
                        }
                    } else {
                        if (query.isBlank()) {
                            queryError = "Scrivi cosa vuoi cercare"
                        } else {
                            onSearch(query)
                        }
                    }
                },
                shape = GroceryColors.ButtonCorner,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (isManual) "Aggiungi" else "Cerca")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
