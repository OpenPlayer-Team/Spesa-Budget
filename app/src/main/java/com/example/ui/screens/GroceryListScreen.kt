package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CategoryCatalog
import com.example.data.GroceryItem
import com.example.data.SharedGroceryList
import com.example.ui.GroceryViewModel
import com.example.ui.components.AppHeader
import com.example.ui.components.MercatoAdaptiveShell
import com.example.ui.components.MercatoEmptyState
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryVisual
import com.example.ui.components.formatEuro
import com.example.ui.components.launchItalianSpeechInput
import com.example.ui.components.rememberSpeechInputLauncher
import com.example.ui.theme.GroceryColors
import com.example.util.ImageEncoder
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun GroceryListScreen(
    viewModel: GroceryViewModel,
    onAddItem: () -> Unit,
    onEditItem: (GroceryItem) -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val itemsLoaded by viewModel.itemsLoaded.collectAsStateWithLifecycle()
    val isEstimating by viewModel.isEstimating.collectAsStateWithLifecycle()
    val isIdentifyingPhoto by viewModel.isIdentifyingPhoto.collectAsStateWithLifecycle()
    val photoMessage by viewModel.photoMessage.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val activeList by viewModel.activeList.collectAsStateWithLifecycle()
    val userLists by viewModel.userLists.collectAsStateWithLifecycle()
    val selectedChains by viewModel.selectedChains.collectAsStateWithLifecycle()

    val systemDark = isSystemInDarkTheme()
    val useDark = isDarkTheme ?: systemDark

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val hazeState = rememberHazeState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCameraDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showCompleteTripDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var groupByAisle by remember { mutableStateOf(true) }

    LaunchedEffect(photoMessage) {
        val msg = photoMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearPhotoMessage()
        }
    }

    LaunchedEffect(uiMessage) {
        val msg = uiMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUiMessage()
        }
    }

    val speechRecognizerLauncher = rememberSpeechInputLauncher { spokenText ->
        viewModel.processVoiceCommandToList(spokenText, context)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = ImageEncoder.encodeUriToBase64Jpeg(context, uri)
                if (base64 != null) {
                    viewModel.processPhotoToList(base64, context)
                }
            }
        }
    }

    val estimatedTotal = items.sumOf { it.effectiveUnitPrice() * it.quantity }
    val checkedItems = items.filter { it.isChecked }
    val checkedTotal = checkedItems.sumOf { it.effectiveUnitPrice() * it.quantity }
    val confirmedCount = items.count { it.price > 0.0 }

    val groupedByAisle = remember(items, groupByAisle) {
        if (!groupByAisle) {
            emptyList()
        } else {
            val order = CategoryCatalog.ALL.withIndex().associate { it.value to it.index }
            items.groupBy { CategoryCatalog.normalize(it.category) }
                .entries
                .sortedBy { order[it.key] ?: Int.MAX_VALUE }
                .map { it.key to it.value }
        }
    }

    val deleteItemWithUndo: (GroceryItem) -> Unit = { item ->
        viewModel.deleteItem(item)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = "\"${item.name}\" eliminato",
                actionLabel = "Annulla",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                viewModel.undoDeleteItem(item)
            }
        }
    }

    val onQuickAdd: (String) -> Unit = { text ->
        viewModel.addItem(
            name = text,
            quantity = 1.0,
            category = CategoryCatalog.ALTRO,
            context = context
        )
    }

    val onVoiceClick: () -> Unit = {
        launchItalianSpeechInput(
            launcher = speechRecognizerLauncher,
            prompt = "Di' cosa vuoi aggiungere...",
            onUnavailable = {
                scope.launch {
                    snackbarHostState.showSnackbar("Riconoscimento vocale non disponibile su questo dispositivo.")
                }
            }
        )
    }

    val onGalleryClick: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onQuickStapleAdd: (String) -> Unit = { stapleName ->
        viewModel.addItem(
            name = stapleName,
            quantity = 1.0,
            category = CategoryCatalog.smartNormalize(stapleName, CategoryCatalog.ALTRO),
            context = context
        )
    }

    MercatoAdaptiveShell(
        activeScreen = "LISTA",
        onNavigateToList = {},
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = onNavigateToChat,
        hazeState = hazeState,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AppHeader(
                title = activeList?.name ?: stringResource(R.string.app_name),
                subtitle = if ((activeList?.memberUids?.size ?: 1) > 1) {
                    "Lista condivisa • ${activeList?.memberUids?.size} persone"
                } else {
                    "La tua spesa intelligente"
                },
                icon = Icons.Default.ShoppingBasket,
                accent = MaterialTheme.colorScheme.primary,
                trailingContent = {
                    IconButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.testTag("share_list_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = "Condividi o cambia lista",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleDarkTheme(systemDark) },
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (useDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Cambia tema",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Esci dall'account",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { paddingValues, isExpanded ->
        val bottomOverlayPadding = paddingValues.calculateBottomPadding()
        val listBottomPadding = bottomOverlayPadding + 16.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .hazeSource(hazeState)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = isEstimating || isIdentifyingPhoto) {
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
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickAddBar(
                                onAdd = onQuickAdd,
                                onVoiceClick = onVoiceClick,
                                onCameraClick = { showCameraDialog = true },
                                onGalleryClick = onGalleryClick,
                                onManualDetailsClick = onAddItem,
                                horizontalPadding = 0.dp
                            )

                            if (items.isNotEmpty()) {
                                BudgetSummaryCard(
                                    estimatedTotal = estimatedTotal,
                                    checkedTotal = checkedTotal,
                                    itemCount = items.size,
                                    checkedCount = checkedItems.size,
                                    confirmedCount = confirmedCount,
                                    onCompleteTrip = { showCompleteTripDialog = true }
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(0.58f)) {
                            ItemsListContent(
                                itemsLoaded = itemsLoaded,
                                items = items,
                                groupedByAisle = groupedByAisle,
                                groupByAisle = groupByAisle,
                                onToggleGroupMode = { groupByAisle = !groupByAisle },
                                onToggle = viewModel::toggleChecked,
                                onClick = onEditItem,
                                onDelete = deleteItemWithUndo,
                                onQuickStapleAdd = onQuickStapleAdd,
                                showSummaryInside = false,
                                estimatedTotal = estimatedTotal,
                                checkedTotal = checkedTotal,
                                checkedCount = checkedItems.size,
                                confirmedCount = confirmedCount,
                                listBottomPadding = listBottomPadding,
                                emptyBottomPadding = bottomOverlayPadding,
                                onCompleteTrip = { showCompleteTripDialog = true }
                            )
                        }
                    }
                } else {
                    QuickAddBar(
                        onAdd = onQuickAdd,
                        onVoiceClick = onVoiceClick,
                        onCameraClick = { showCameraDialog = true },
                        onGalleryClick = onGalleryClick,
                        onManualDetailsClick = onAddItem
                    )

                    ItemsListContent(
                        itemsLoaded = itemsLoaded,
                        items = items,
                        groupedByAisle = groupedByAisle,
                        groupByAisle = groupByAisle,
                        onToggleGroupMode = { groupByAisle = !groupByAisle },
                        onToggle = viewModel::toggleChecked,
                        onClick = onEditItem,
                        onDelete = deleteItemWithUndo,
                        onQuickStapleAdd = onQuickStapleAdd,
                        showSummaryInside = true,
                        estimatedTotal = estimatedTotal,
                        checkedTotal = checkedTotal,
                        checkedCount = checkedItems.size,
                        confirmedCount = confirmedCount,
                        listBottomPadding = listBottomPadding,
                        emptyBottomPadding = bottomOverlayPadding,
                        onCompleteTrip = { showCompleteTripDialog = true }
                    )
                }
            }
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            onDismiss = { showCameraDialog = false },
            onPhotoCaptured = { base64 ->
                showCameraDialog = false
                viewModel.processPhotoToList(base64, context)
            },
            onBarcodeScanned = { barcode ->
                showCameraDialog = false
                viewModel.handleBarcodeScanned(barcode, context)
            }
        )
    }

    if (showShareDialog) {
        ShareAndSwitchListDialog(
            activeList = activeList,
            allLists = userLists,
            onDismiss = { showShareDialog = false },
            onCopyCode = { code ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Codice Lista Mercato", code))
                scope.launch { snackbarHostState.showSnackbar("Codice $code copiato!") }
            },
            onSelectList = { listId ->
                viewModel.selectActiveList(listId)
                showShareDialog = false
            },
            onCreateList = { name ->
                viewModel.createSharedList(name)
                showShareDialog = false
            },
            onJoinCode = { code ->
                viewModel.joinListByCode(code)
                showShareDialog = false
            }
        )
    }

    if (showCompleteTripDialog) {
        CompleteShoppingTripDialog(
            checkedCount = checkedItems.size,
            checkedTotal = checkedTotal,
            chains = selectedChains,
            onDismiss = { showCompleteTripDialog = false },
            onConfirm = { storeName ->
                viewModel.completeShoppingTrip(storeName)
                showCompleteTripDialog = false
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Account Google") },
            text = {
                Text("Vuoi disconnetterti dall'account Google? Le tue liste condivise restano salvate nel cloud.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOutUser(credentialManager)
                    }
                ) {
                    Text("Esci")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
private fun ItemsListContent(
    itemsLoaded: Boolean,
    items: List<GroceryItem>,
    groupedByAisle: List<Pair<String, List<GroceryItem>>>,
    groupByAisle: Boolean,
    onToggleGroupMode: () -> Unit,
    onToggle: (GroceryItem) -> Unit,
    onClick: (GroceryItem) -> Unit,
    onDelete: (GroceryItem) -> Unit,
    onQuickStapleAdd: (String) -> Unit,
    showSummaryInside: Boolean,
    estimatedTotal: Double,
    checkedTotal: Double,
    checkedCount: Int,
    confirmedCount: Int,
    listBottomPadding: Dp,
    emptyBottomPadding: Dp,
    onCompleteTrip: () -> Unit
) {
    if (itemsLoaded && items.isEmpty()) {
        val quickStaples = remember {
            listOf("Latte", "Pane", "Uova", "Pasta", "Olio EVO", "Pomodori", "Acqua")
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = emptyBottomPadding + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MercatoEmptyState(
                icon = Icons.Default.ShoppingCart,
                title = stringResource(R.string.empty_list),
                body = "Inizia subito con i prodotti essenziali qui sotto oppure usa voce, foto o scanner in alto."
            )
            Text(
                text = "AGGIUNTA RAPIDA",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickStaples, key = { it }) { staple ->
                    Surface(
                        onClick = { onQuickStapleAdd(staple) },
                        shape = GroceryColors.PillCorner,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_staple_${staple.lowercase(Locale.ROOT).replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = staple,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 12.dp,
            end = 16.dp,
            bottom = listBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (items.isNotEmpty() && showSummaryInside) {
            item(key = "budget_card") {
                BudgetSummaryCard(
                    estimatedTotal = estimatedTotal,
                    checkedTotal = checkedTotal,
                    itemCount = items.size,
                    checkedCount = checkedCount,
                    confirmedCount = confirmedCount,
                    onCompleteTrip = onCompleteTrip
                )
            }
        }

        if (items.isNotEmpty()) {
            item(key = "list_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeader(
                        eyebrow = if (groupByAisle) "Organizzata per corsia" else "Ordine alfabetico",
                        title = "${items.size} prodotti",
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onToggleGroupMode,
                        shape = GroceryColors.PillCorner,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("toggle_aisle_grouping")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (groupByAisle) Icons.Default.Category else Icons.Default.SortByAlpha,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (groupByAisle) "Per corsia" else "Lista unica",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (groupByAisle) {
            groupedByAisle.forEach { (aisle, aisleItems) ->
                item(key = "aisle_header_$aisle") {
                    val (aisleIcon, aisleColor) = categoryVisual(aisle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = aisleIcon,
                            contentDescription = null,
                            tint = aisleColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${aisle.uppercase(Locale.ITALY)} (${aisleItems.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.3.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = aisleColor
                        )
                    }
                }
                items(aisleItems, key = { it.cloudId.ifBlank { it.id.toString() } }) { item ->
                    GroceryItemCard(
                        item = item,
                        onToggle = { onToggle(item) },
                        onClick = { onClick(item) },
                        onDelete = { onDelete(item) }
                    )
                }
            }
        } else {
            items(items, key = { it.cloudId.ifBlank { it.id.toString() } }) { item ->
                GroceryItemCard(
                    item = item,
                    onToggle = { onToggle(item) },
                    onClick = { onClick(item) },
                    onDelete = { onDelete(item) }
                )
            }
        }
    }
}

@Composable
private fun QuickAddBar(
    onAdd: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onManualDetailsClick: () -> Unit,
    horizontalPadding: Dp = 16.dp
) {
    var text by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        shape = GroceryColors.CardCorner,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text(
                            text = "Cerca o aggiungi prodotto...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_input"),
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
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (text.isNotBlank()) {
                                onAdd(text)
                                text = ""
                            }
                        }
                    )
                )

                if (text.isNotBlank()) {
                    IconButton(
                        onClick = {
                            onAdd(text)
                            text = ""
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("quick_add_submit")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Aggiungi prodotto",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickActionMicroButton(
                    icon = Icons.Default.Mic,
                    label = "Dettatura",
                    onClick = onVoiceClick,
                    tag = "voice_add_button"
                )
                QuickActionMicroButton(
                    icon = Icons.Default.CameraAlt,
                    label = "Scatta / EAN",
                    onClick = onCameraClick,
                    tag = "camera_add_button"
                )
                QuickActionMicroButton(
                    icon = Icons.Default.PhotoLibrary,
                    label = "Galleria",
                    onClick = onGalleryClick,
                    tag = "gallery_add_button"
                )
                QuickActionMicroButton(
                    icon = Icons.Default.Tune,
                    label = "Dettagli",
                    onClick = onManualDetailsClick,
                    tag = "add_item_details_button"
                )
            }
        }
    }
}

@Composable
private fun QuickActionMicroButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BudgetSummaryCard(
    estimatedTotal: Double,
    checkedTotal: Double,
    itemCount: Int,
    checkedCount: Int,
    confirmedCount: Int,
    onCompleteTrip: () -> Unit
) {
    val remaining = (estimatedTotal - checkedTotal).coerceAtLeast(0.0)
    val progress = if (estimatedTotal > 0.0) (checkedTotal / estimatedTotal).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "budgetProgress"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (confirmedCount > 0) "SPESA RIMANENTE ($confirmedCount confermati)" else "SPESA STIMATA (MIGLIOR PREZZO)",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$checkedCount / $itemCount presi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatEuro(remaining),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "/ ${formatEuro(estimatedTotal)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(GroceryColors.PillCorner),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
            )

            if (checkedCount > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    onClick = onCompleteTrip,
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("complete_shopping_trip_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Completa spesa e archivia ($checkedCount)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroceryItemCard(
    item: GroceryItem,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val checkmarkScale by animateFloatAsState(
        targetValue = if (item.isChecked) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "checkScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (item.isChecked) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "itemBg"
    )

    val (catIcon, catColor) = categoryVisual(item.category)
    val effectivePrice = item.effectiveUnitPrice()
    val qtyText = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else String.format(Locale.ITALY, "%.1f", item.quantity)
    val qtyBadge = "$qtyText ${item.unit}"

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grocery_item_${item.id}"),
        shape = GroceryColors.CardCorner,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isChecked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .testTag("toggle_item_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (item.isChecked) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(7.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.isChecked) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Completato",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(14.dp)
                                .scale(checkmarkScale)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(catColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = catIcon,
                    contentDescription = item.category,
                    tint = catColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$qtyBadge • ${item.name}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    item.price > 0.0 -> "${item.category} • Prezzo confermato"
                    effectivePrice > 0.0 -> "${item.category} • Stima ${item.storeLocation}"
                    else -> item.category
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (effectivePrice > 0.0) formatEuro(effectivePrice * item.quantity) else "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    color = if (item.price > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (item.discountAmount > 0.0) {
                    Text(
                        text = "-${formatEuro(item.discountAmount * item.quantity)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_item_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun ShareAndSwitchListDialog(
    activeList: SharedGroceryList?,
    allLists: List<SharedGroceryList>,
    onDismiss: () -> Unit,
    onCopyCode: (String) -> Unit,
    onSelectList: (String) -> Unit,
    onCreateList: (String) -> Unit,
    onJoinCode: (String) -> Unit
) {
    var newListName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Liste & Condivisione") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeList != null && activeList.shareCode.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CODICE DI CONDIVISIONE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activeList.shareCode,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = { onCopyCode(activeList.shareCode) }) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copia codice",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (allLists.size > 1) {
                    Text(
                        text = "Le tue liste",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    allLists.forEach { list ->
                        val selected = list.id == activeList?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectList(list.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = { onSelectList(list.id) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(list.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${list.memberUids.size} membri • ${list.shareCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = joinCode,
                    onValueChange = { joinCode = it.uppercase(Locale.ROOT) },
                    label = { Text("Unisciti con codice invito") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (joinCode.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onJoinCode(joinCode) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Partecipa alla lista")
                    }
                }

                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    label = { Text("Nuova lista condivisa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (newListName.isNotBlank()) {
                    Button(
                        onClick = { onCreateList(newListName) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Crea lista")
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

@Composable
private fun CompleteShoppingTripDialog(
    checkedCount: Int,
    checkedTotal: Double,
    chains: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var chosenStore by remember { mutableStateOf(chains.firstOrNull() ?: "Esselunga") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Archivia spesa completata") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Stai archiviando $checkedCount prodotti spuntati (totale stimato ${formatEuro(checkedTotal)}) nello storico mensile.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "In che supermercato hai fatto acquisti?",
                    style = MaterialTheme.typography.labelLarge
                )
                chains.forEach { chain ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { chosenStore = chain }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = chosenStore == chain, onClick = { chosenStore = chain })
                        Text(chain, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(chosenStore) }) {
                Text("Archivia spesa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
