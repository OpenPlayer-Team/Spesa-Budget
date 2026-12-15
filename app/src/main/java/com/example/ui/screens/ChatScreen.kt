package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.ChatMessage
import com.example.ui.GroceryViewModel
import com.example.ui.components.AppHeader
import com.example.ui.components.MercatoAdaptiveShell
import com.example.ui.components.MercatoEmptyState
import com.example.ui.components.TypingDots
import com.example.ui.components.formatEuro
import com.example.ui.components.launchItalianSpeechInput
import com.example.ui.components.parseMarkdownAnnotatedString
import com.example.ui.components.rememberSpeechInputLauncher
import com.example.ui.theme.GroceryColors
import com.example.ui.theme.liquidGlass
import com.example.util.ImageEncoder
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private data class StarterPromptItem(
    val label: String,
    val tag: String,
    val action: () -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: GroceryViewModel,
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val storeTotals by viewModel.storeTotals.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val backgroundHazeState = rememberHazeState()
    val chromeHazeState = rememberHazeState()

    var inputText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedMessageId by remember { mutableStateOf<Long?>(null) }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }

    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val canSend = inputText.isNotBlank() || selectedImageUri != null
    val hasUserMessages = remember(messages) { messages.any { it.isUser } }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
        }
    }

    val speechRecognizerLauncher = rememberSpeechInputLauncher { spokenText ->
        inputText = if (inputText.isBlank()) spokenText else "$inputText $spokenText"
    }

    fun sendMessage(overrideText: String? = null) {
        val textToSend = (overrideText ?: inputText).trim()
        val uriToSend = if (overrideText == null) selectedImageUri else null
        if (textToSend.isBlank() && uriToSend == null) return

        if (overrideText == null) {
            inputText = ""
            selectedImageUri = null
        }
        selectedMessageId = null

        scope.launch {
            val base64Str = uriToSend?.let { uri ->
                ImageEncoder.encodeUriToBase64Jpeg(context, uri)
            }
            viewModel.sendChatMessage(
                text = textToSend,
                imageUri = uriToSend?.toString(),
                base64Image = base64Str,
                context = context
            )
        }
    }

    val contextualWelcomeText = remember(items, storeTotals) {
        if (items.isEmpty()) {
            "Ehi! La tua lista della spesa è ancora vuota 😊 Dimmi cosa vorresti preparare stasera o che ingredienti hai in frigo e aggiungo tutto io!"
        } else {
            val bestStoreHint = storeTotals.bestChain?.let { " • miglior carrello da $it" } ?: ""
            "Ciao! Vedo ${items.size} prodotti in lista (${formatEuro(storeTotals.effectiveTotal)}$bestStoreHint). Chiedimi una ricetta anti-spreco, alternative più economiche o mandami una foto della dispensa!"
        }
    }

    val displayedMessages = remember(messages, contextualWelcomeText, hasUserMessages) {
        if (!hasUserMessages && messages.size == 1 && !messages.first().isUser) {
            listOf(messages.first().copy(text = contextualWelcomeText))
        } else {
            messages
        }
    }

    val starterPrompts = remember(items.isEmpty()) {
        buildList {
            add(
                StarterPromptItem(
                    label = "Crea lista per la cena",
                    tag = "starter_dinner_list",
                    action = {
                        sendMessage("Creiamo insieme una lista della spesa semplice e gustosa per la cena di stasera per 2 persone: aggiungi direttamente gli ingredienti alla lista!")
                    }
                )
            )
            add(
                StarterPromptItem(
                    label = "Cosa cucino con pollo e riso?",
                    tag = "starter_chicken_rice",
                    action = {
                        sendMessage("Cosa posso cucinare di sfizioso con pollo e riso? Suggeriscimi la ricetta e aggiungi alla lista eventuali ingredienti mancanti.")
                    }
                )
            )
            if (items.isNotEmpty()) {
                add(
                    StarterPromptItem(
                        label = "Ricetta con la mia lista",
                        tag = "starter_recipe_from_list",
                        action = { viewModel.triggerActionableRecipe(context) }
                    )
                )
                add(
                    StarterPromptItem(
                        label = "Alternative più economiche",
                        tag = "starter_cheaper_alternatives",
                        action = { viewModel.triggerCheaperAlternatives(context) }
                    )
                )
            }
            add(
                StarterPromptItem(
                    label = "Analizza scontrino",
                    tag = "starter_scan_receipt",
                    action = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            )
        }
    }

    MercatoAdaptiveShell(
        activeScreen = "CHAT AI",
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = {},
        hazeState = chromeHazeState,
        showBottomBarOnCompact = !imeVisible,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AppHeader(
                title = "Assistente",
                subtitle = "Il tuo personal shopper",
                icon = Icons.Default.AutoAwesome,
                accent = MaterialTheme.colorScheme.primary,
                showIconBadge = false
            )
        },
        bottomBarExtra = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (imeVisible) Modifier.imePadding() else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                ) {
                    if (!hasUserMessages) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(starterPrompts, key = { it.tag }) { starter ->
                                Surface(
                                    onClick = starter.action,
                                    shape = GroceryColors.PillCorner,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(starter.tag)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = starter.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedImageUri != null) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "Immagine selezionata",
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { fullScreenImageUri = selectedImageUri.toString() },
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                onClick = { selectedImageUri = null },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Rimuovi immagine",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    val inputShape = RoundedCornerShape(26.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .liquidGlass(
                                shape = inputShape,
                                hazeState = chromeHazeState
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("chat_add_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Allega foto o scontrino",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                launchItalianSpeechInput(
                                    launcher = speechRecognizerLauncher,
                                    prompt = "Parla con l'assistente Mercato...",
                                    onUnavailable = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Dettatura vocale non disponibile su questo dispositivo.")
                                        }
                                    }
                                )
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("chat_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Dettatura vocale",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = "Chiedi qualcosa...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_input_field"),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = { sendMessage() }
                                )
                            )
                        }

                        IconButton(
                            onClick = { sendMessage() },
                            enabled = canSend,
                            modifier = Modifier
                                .size(48.dp)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                )
                                .testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Invia messaggio",
                                tint = if (canSend) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues, _ ->
        val bottomClearance = paddingValues.calculateBottomPadding() + 12.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .hazeSource(chromeHazeState),
            contentAlignment = Alignment.TopCenter
        ) {
            val primaryOrb = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            val tertiaryOrb = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.30f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(primaryOrb, Color.Transparent),
                            center = Offset(120f, 180f),
                            radius = 750f
                        )
                    )
                    .background(
                        Brush.radialGradient(
                            colors = listOf(tertiaryOrb, Color.Transparent),
                            center = Offset(900f, 950f),
                            radius = 700f
                        )
                    )
                    .hazeSource(backgroundHazeState)
            )

            Box(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                if (displayedMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomClearance),
                        contentAlignment = Alignment.Center
                    ) {
                        MercatoEmptyState(
                            icon = Icons.Default.AutoAwesome,
                            title = "Come posso aiutarti?",
                            body = contextualWelcomeText
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            top = 12.dp,
                            end = 14.dp,
                            bottom = bottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        reverseLayout = true
                    ) {
                        items(displayedMessages.reversed(), key = { it.id }) { msg ->
                            val isSelected = selectedMessageId == msg.id
                            ChatBubbleRow(
                                msg = msg,
                                isSelected = isSelected,
                                hazeState = backgroundHazeState,
                                onLongClick = {
                                    if (!msg.isLoading) {
                                        selectedMessageId = if (isSelected) null else msg.id
                                    }
                                },
                                onImageClick = { uri -> fullScreenImageUri = uri },
                                onRetry = {
                                    selectedMessageId = null
                                    viewModel.retryChatMessage(context)
                                },
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Messaggio Mercato AI", msg.text))
                                    selectedMessageId = null
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Testo copiato")
                                    }
                                },
                                onDelete = {
                                    val index = messages.indexOfFirst { it.id == msg.id }
                                    selectedMessageId = null
                                    viewModel.deleteChatMessage(msg.id)
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Messaggio eliminato",
                                            actionLabel = "Annulla",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed && index >= 0) {
                                            viewModel.restoreChatMessage(msg, index)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val previewUri = fullScreenImageUri
    if (previewUri != null) {
        Dialog(
            onDismissRequest = { fullScreenImageUri = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { fullScreenImageUri = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = previewUri,
                    contentDescription = "Immagine a schermo intero",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { fullScreenImageUri = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Chiudi anteprima",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleRow(
    msg: ChatMessage,
    isSelected: Boolean,
    hazeState: HazeState,
    onLongClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val isUser = msg.isUser
    val userShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 4.dp
    )
    val assistantShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 4.dp,
        bottomEnd = 20.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Assistente Mercato",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            if (isUser) {
                Surface(
                    shape = userShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .clip(userShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = onLongClick
                        )
                ) {
                    BubbleInnerContent(
                        msg = msg,
                        isUser = true,
                        onImageClick = onImageClick,
                        onRetry = onRetry
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Tu",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .liquidGlass(
                            shape = assistantShape,
                            hazeState = hazeState
                        )
                        .combinedClickable(
                            onClick = {},
                            onLongClick = onLongClick
                        )
                ) {
                    BubbleInnerContent(
                        msg = msg,
                        isUser = false,
                        onImageClick = onImageClick,
                        onRetry = onRetry
                    )
                }
            }
        }

        if (isSelected) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = GroceryColors.PillCorner,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (msg.text.isNotBlank()) {
                        TextButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copia")
                        }
                    }
                    if (msg.isError) {
                        TextButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Riprova")
                        }
                    }
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Elimina")
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleInnerContent(
    msg: ChatMessage,
    isUser: Boolean,
    onImageClick: (String) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (msg.imageUri != null) {
            AsyncImage(
                model = msg.imageUri,
                contentDescription = "Foto allegata",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onImageClick(msg.imageUri) },
                contentScale = ContentScale.Crop
            )
        }

        if (msg.isLoading) {
            TypingDots()
        } else {
            val formattedText = remember(msg.text, isUser) {
                if (isUser) AnnotatedString(msg.text) else parseMarkdownAnnotatedString(msg.text)
            }
            Text(
                text = formattedText,
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    isUser -> MaterialTheme.colorScheme.onPrimary
                    msg.isError -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }

        if (msg.aiEstimatedPrice != null) {
            Surface(
                shape = GroceryColors.PillCorner,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "Stima AI: ${formatEuro(msg.aiEstimatedPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (msg.isError) {
            Button(
                onClick = onRetry,
                shape = GroceryColors.ButtonCorner,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("chat_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Riprova")
            }
        }
    }
}
