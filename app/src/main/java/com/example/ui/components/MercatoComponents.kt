package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleanHands
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryCatalog
import com.example.network.DailyFlyerDeal
import com.example.ui.DailyDealsUiState
import com.example.ui.theme.GroceryColors
import com.example.ui.theme.liquidGlass
import dev.chrisbanes.haze.HazeState
import java.util.Locale

fun formatEuro(amount: Double): String {
    return String.format(Locale.ITALY, "€%.2f", amount)
}

fun parseMarkdownAnnotatedString(raw: String): AnnotatedString {
    val cleaned = raw
        .replace(Regex("\\r\\n?"), "\n")
        .replace(Regex("[ \\t]+\\n"), "\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .lines()
        .joinToString("\n") { line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ")}"
                trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ")}"
                trimmed.startsWith("### ") -> trimmed.removePrefix("### ")
                trimmed.startsWith("## ") -> trimmed.removePrefix("## ")
                trimmed.startsWith("# ") -> trimmed.removePrefix("# ")
                else -> line
            }
        }
        .trim()

    val tokenRegex = Regex("(\\*\\*(.+?)\\*\\*|\\*(?!\\s)(.+?)(?<!\\s)\\*|`([^`]+)`)")
    return buildAnnotatedString {
        var lastIndex = 0
        for (match in tokenRegex.findAll(cleaned)) {
            if (match.range.first > lastIndex) {
                append(cleaned.substring(lastIndex, match.range.first))
            }
            when {
                match.groupValues[2].isNotEmpty() -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(match.groupValues[2])
                    }
                }
                match.groupValues[3].isNotEmpty() -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(match.groupValues[3])
                    }
                }
                match.groupValues[4].isNotEmpty() -> {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)) {
                        append(match.groupValues[4])
                    }
                }
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < cleaned.length) {
            append(cleaned.substring(lastIndex))
        }
    }
}

@Composable
fun rememberSpeechInputLauncher(
    onResult: (String) -> Unit
): ManagedActivityResultLauncher<Intent, ActivityResult> {
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                onResult(spokenText)
            }
        }
    }
}

fun launchItalianSpeechInput(
    launcher: ManagedActivityResultLauncher<Intent, ActivityResult>,
    prompt: String,
    onUnavailable: () -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.ITALY.toString())
        putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    }
    try {
        launcher.launch(intent)
    } catch (_: Exception) {
        onUnavailable()
    }
}

fun categoryVisual(category: String): Pair<ImageVector, Color> {
    val normalized = CategoryCatalog.normalize(category)
    return when (normalized) {
        CategoryCatalog.FRUTTA_E_VERDURA -> Icons.Default.Eco to GroceryColors.CategoryTeal
        CategoryCatalog.LATTICINI -> Icons.Default.Kitchen to GroceryColors.CategoryBlue
        CategoryCatalog.CARNE_E_PESCE -> Icons.Default.Restaurant to GroceryColors.CategoryPink
        CategoryCatalog.PANE_E_FORNO -> Icons.Default.LocalPizza to GroceryColors.CategoryOrange
        CategoryCatalog.BEVANDE -> Icons.Default.LocalCafe to GroceryColors.CategorySkyBlue
        CategoryCatalog.SURGELATI -> Icons.Default.AcUnit to GroceryColors.CategoryCyan
        CategoryCatalog.DISPENSA -> Icons.Default.Inbox to GroceryColors.CategoryBrown
        CategoryCatalog.PULIZIA_CASA -> Icons.Default.CleanHands to GroceryColors.CategoryTeal
        CategoryCatalog.CURA_PERSONALE -> Icons.Default.Face to GroceryColors.CategoryPurple
        else -> {
            if (category.lowercase(Locale.ROOT).contains("animal")) {
                Icons.Default.Pets to GroceryColors.CategorySlate
            } else {
                Icons.Default.ShoppingBasket to GroceryColors.CategoryGrey
            }
        }
    }
}

@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    showIconBadge: Boolean = true,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = subtitle.uppercase(Locale.ITALY),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            trailingContent()
            if (showIconBadge) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(GroceryColors.HeaderIconSize + 4.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = eyebrow.uppercase(Locale.ITALY),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.4.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun FlyerDealsSection(
    eyebrow: String,
    title: String,
    loadingText: String,
    refreshDescription: String,
    dealsState: DailyDealsUiState,
    onRetry: () -> Unit,
    onDealAction: (DailyFlyerDeal) -> Unit,
    actionLabel: (isSaved: Boolean) -> String,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 240.dp,
    showCouponCode: Boolean = false,
    savedCodes: Set<String> = emptySet(),
    refreshTestTag: String? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionHeader(
                eyebrow = eyebrow,
                title = title,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRetry,
                modifier = if (refreshTestTag != null) Modifier.testTag(refreshTestTag) else Modifier
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = refreshDescription,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        when (dealsState) {
            DailyDealsUiState.Idle, DailyDealsUiState.Loading -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = GroceryColors.CardCorner,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = loadingText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is DailyDealsUiState.Error -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = GroceryColors.CardCorner,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dealsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetry) {
                            Text("Riprova")
                        }
                    }
                }
            }
            is DailyDealsUiState.Success -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        dealsState.deals,
                        key = { idx, it -> "${idx}_${it.chain}_${it.couponCode}" }
                    ) { _, deal ->
                        val isSaved = showCouponCode &&
                            deal.couponCode.trim().uppercase(Locale.ITALY) in savedCodes
                        FlyerDealCard(
                            deal = deal,
                            cardWidth = cardWidth,
                            showCouponCode = showCouponCode,
                            isSaved = isSaved,
                            actionLabel = actionLabel(isSaved),
                            onAction = { onDealAction(deal) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlyerDealCard(
    deal: DailyFlyerDeal,
    cardWidth: Dp,
    showCouponCode: Boolean,
    isSaved: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val savings = (deal.regularPrice - deal.promoPrice).coerceAtLeast(0.0)

    Card(
        modifier = Modifier.width(cardWidth),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = deal.chain,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = deal.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = deal.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatEuro(deal.promoPrice),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1
                )
                Text(
                    text = formatEuro(deal.regularPrice),
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                if (showCouponCode && savings > 0.0) {
                    Text(
                        text = "(-${formatEuro(savings)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            if (showCouponCode) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Codice: ${deal.couponCode.uppercase(Locale.ITALY)}",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onAction,
                enabled = !isSaved,
                shape = GroceryColors.ButtonCorner,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun MercatoEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun TypingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 180, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 360, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(dot1, dot2, dot3).forEach { alphaVal ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(alphaVal)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

data class NavTabSpec(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun rememberMercatoTabs(
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit
): List<NavTabSpec> {
    return remember(
        onNavigateToList,
        onNavigateToCoupons,
        onNavigateToStores,
        onNavigateToReports,
        onNavigateToChat
    ) {
        listOf(
            NavTabSpec("LISTA", "Lista", Icons.AutoMirrored.Filled.List, onNavigateToList),
            NavTabSpec("SCONTI", "Coupon", Icons.Default.ConfirmationNumber, onNavigateToCoupons),
            NavTabSpec("NEGOZI", "Negozi", Icons.Default.Explore, onNavigateToStores),
            NavTabSpec("REPORT", "Report", Icons.Default.Insights, onNavigateToReports),
            NavTabSpec("CHAT AI", "Chat AI", Icons.Default.AutoAwesome, onNavigateToChat)
        )
    }
}

@Composable
fun MercatoAdaptiveShell(
    activeScreen: String,
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit,
    hazeState: HazeState? = null,
    showBottomBarOnCompact: Boolean = true,
    bottomBarExtra: @Composable (() -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    topBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable (PaddingValues, Boolean) -> Unit
) {
    val tabs = rememberMercatoTabs(
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = onNavigateToChat
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isExpanded = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 8.dp)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ShoppingBasket,
                                contentDescription = "Mercato",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxHeight()
                ) {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .width(36.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    tabs.forEach { tab ->
                        val isSelected = activeScreen == tab.key
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = tab.onClick,
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(
                                "nav_tab_${tab.label.lowercase(Locale.ROOT).replace(" ", "_")}"
                            )
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = containerColor,
                snackbarHost = snackbarHost,
                topBar = topBar,
                floatingActionButton = floatingActionButton,
                bottomBar = {
                    if (bottomBarExtra != null || (!useRail && showBottomBarOnCompact)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            bottomBarExtra?.invoke()
                            if (!useRail && showBottomBarOnCompact) {
                                SummaryBottomBar(
                                    activeScreen = activeScreen,
                                    onNavigateToList = onNavigateToList,
                                    onNavigateToCoupons = onNavigateToCoupons,
                                    onNavigateToStores = onNavigateToStores,
                                    onNavigateToReports = onNavigateToReports,
                                    onNavigateToChat = onNavigateToChat,
                                    hazeState = hazeState
                                )
                            }
                        }
                    }
                }
            ) { paddingValues ->
                content(paddingValues, isExpanded)
            }
        }
    }
}

@Composable
fun SummaryBottomBar(
    activeScreen: String,
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier
) {
    val tabs = rememberMercatoTabs(
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = onNavigateToReports,
        onNavigateToChat = onNavigateToChat
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .liquidGlass(
                    shape = GroceryColors.PillCorner,
                    hazeState = hazeState
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = activeScreen == tab.key
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(GroceryColors.PillCorner)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = tab.onClick
                        )
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .testTag("nav_tab_${tab.label.lowercase(Locale.ROOT).replace(" ", "_")}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
