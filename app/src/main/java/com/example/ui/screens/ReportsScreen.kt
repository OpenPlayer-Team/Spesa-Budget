package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CategoryCatalog
import com.example.data.CloudExpenseRecord
import com.example.ui.GroceryViewModel
import com.example.ui.StoreTotals
import com.example.ui.components.AppHeader
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.MercatoAdaptiveShell
import com.example.ui.components.ProviderBarsChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatEuro
import com.example.ui.components.parseMarkdownAnnotatedString
import com.example.ui.theme.GroceryColors
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ReportsScreen(
    viewModel: GroceryViewModel,
    onNavigateToList: () -> Unit,
    onNavigateToCoupons: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToChat: () -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val storeTotals by viewModel.storeTotals.collectAsStateWithLifecycle()
    val selectedChains by viewModel.selectedChains.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingReport.collectAsStateWithLifecycle()
    val reportText by viewModel.aiReportText.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val hazeState = rememberHazeState()

    val categoryTotals = remember(items) {
        items
            .groupBy { CategoryCatalog.smartNormalize(it.name, it.category) }
            .map { (cat, list) ->
                val sum = list.sumOf { it.effectiveUnitPrice() * it.quantity }
                cat to sum
            }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
    }

    val chainChartValues = remember(selectedChains, storeTotals) {
        selectedChains.map { chain -> chain to storeTotals.totalFor(chain) }
    }
    val hasStoreTotals = chainChartValues.any { it.second > 0.0 }

    val reportSections = remember(reportText) {
        reportText
            ?.replace(Regex("\\r\\n?"), "\n")
            ?.replace(Regex("\\n{3,}"), "\n\n")
            ?.split("\n\n")
            ?.map { block ->
                block.replace(Regex("^#+\\s*", RegexOption.MULTILINE), "").trim()
            }
            ?.filter { it.isNotBlank() }
            .orEmpty()
    }

    val groupedExpenses = remember(expenses) {
        expenses.groupBy { it.monthKey.ifBlank { "Archivio" } }
            .entries
            .sortedByDescending { it.key }
    }

    MercatoAdaptiveShell(
        activeScreen = "REPORT",
        onNavigateToList = onNavigateToList,
        onNavigateToCoupons = onNavigateToCoupons,
        onNavigateToStores = onNavigateToStores,
        onNavigateToReports = {},
        onNavigateToChat = onNavigateToChat,
        hazeState = hazeState,
        topBar = {
            AppHeader(
                title = stringResource(R.string.ai_report_title),
                subtitle = "Analisi, azioni AI & storico",
                icon = Icons.Default.Insights,
                accent = MaterialTheme.colorScheme.primary,
                trailingContent = {
                    if (items.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.generateWeeklyReport(context) },
                            enabled = !isGenerating,
                            modifier = Modifier.testTag("refresh_report_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Aggiorna report AI",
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
        val onFindAlternatives = {
            viewModel.triggerCheaperAlternatives(context)
            onNavigateToChat()
        }
        val onAntiWasteRecipe = {
            viewModel.triggerActionableRecipe(context)
            onNavigateToChat()
        }
        val onGenerateReport = { viewModel.generateWeeklyReport(context) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .hazeSource(hazeState)
        ) {
            if (items.isEmpty() && expenses.isEmpty()) {
                ReportsBlurredPreviewEmptyState(
                    bottomPadding = paddingValues.calculateBottomPadding(),
                    onGoToList = onNavigateToList
                )
            } else if (isExpanded) {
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
                        reportAnalyticsItems(
                            categoryTotals = categoryTotals,
                            hasStoreTotals = hasStoreTotals,
                            chainChartValues = chainChartValues,
                            storeTotals = storeTotals,
                            totalItems = items.size
                        )
                        reportHistoryItems(groupedExpenses = groupedExpenses)
                    }

                    LazyColumn(
                        modifier = Modifier.weight(0.5f),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        reportAiItems(
                            hasItems = items.isNotEmpty(),
                            isGenerating = isGenerating,
                            hasExistingReport = !reportText.isNullOrBlank(),
                            chainsLabel = selectedChains.joinToString(", "),
                            reportSections = reportSections,
                            onFindAlternatives = onFindAlternatives,
                            onAntiWasteRecipe = onAntiWasteRecipe,
                            onGenerateReport = onGenerateReport
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 12.dp,
                        end = 16.dp,
                        bottom = bottomClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    reportAnalyticsItems(
                        categoryTotals = categoryTotals,
                        hasStoreTotals = hasStoreTotals,
                        chainChartValues = chainChartValues,
                        storeTotals = storeTotals,
                        totalItems = items.size
                    )
                    reportAiItems(
                        hasItems = items.isNotEmpty(),
                        isGenerating = isGenerating,
                        hasExistingReport = !reportText.isNullOrBlank(),
                        chainsLabel = selectedChains.joinToString(", "),
                        reportSections = reportSections,
                        onFindAlternatives = onFindAlternatives,
                        onAntiWasteRecipe = onAntiWasteRecipe,
                        onGenerateReport = onGenerateReport
                    )
                    reportHistoryItems(groupedExpenses = groupedExpenses)
                }
            }
        }
    }
}

private fun LazyListScope.reportAnalyticsItems(
    categoryTotals: List<Pair<String, Double>>,
    hasStoreTotals: Boolean,
    chainChartValues: List<Pair<String, Double>>,
    storeTotals: StoreTotals,
    totalItems: Int
) {
    if (categoryTotals.isNotEmpty()) {
        item(key = "category_donut_card") {
            CategoryBreakdownCard(categoryTotals)
        }
    }
    if (hasStoreTotals) {
        item(key = "provider_bars_card") {
            StoreComparisonReportCard(
                chainChartValues = chainChartValues,
                effectiveTotal = storeTotals.effectiveTotal,
                bestChain = storeTotals.bestChain,
                bestTotal = storeTotals.bestTotal,
                confirmedCount = storeTotals.confirmedCount,
                totalItems = totalItems
            )
        }
    }
}

private fun LazyListScope.reportAiItems(
    hasItems: Boolean,
    isGenerating: Boolean,
    hasExistingReport: Boolean,
    chainsLabel: String,
    reportSections: List<String>,
    onFindAlternatives: () -> Unit,
    onAntiWasteRecipe: () -> Unit,
    onGenerateReport: () -> Unit
) {
    if (hasItems) {
        item(key = "actionable_ai_chips") {
            ActionableAiRow(
                onFindAlternatives = onFindAlternatives,
                onAntiWasteRecipe = onAntiWasteRecipe
            )
        }
        item(key = "generate_report_button_item") {
            GenerateReportButton(
                isGenerating = isGenerating,
                hasExisting = hasExistingReport,
                onClick = onGenerateReport
            )
        }
    }
    if (isGenerating && reportSections.isEmpty()) {
        item(key = "generating_report_card") {
            GeneratingReportCard(chainsLabel = chainsLabel)
        }
    } else if (reportSections.isNotEmpty()) {
        itemsIndexed(
            items = reportSections,
            key = { index, _ -> "report_section_$index" }
        ) { _, section ->
            ReportSectionCard(section)
        }
    }
}

private fun LazyListScope.reportHistoryItems(
    groupedExpenses: List<Map.Entry<String, List<CloudExpenseRecord>>>
) {
    if (groupedExpenses.isNotEmpty()) {
        item(key = "history_header") {
            SectionHeader(
                eyebrow = "Archivio scontrini",
                title = "Storico Spese Mensile"
            )
        }
        groupedExpenses.forEach { (monthKey, records) ->
            item(key = "month_card_$monthKey") {
                MonthlyExpenseGroupCard(monthKey = monthKey, records = records)
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(categoryTotals: List<Pair<String, Double>>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionHeader(
                eyebrow = "Corsie & Categorie",
                title = "Ripartizione della spesa"
            )
            CategoryDonutChart(totals = categoryTotals)
        }
    }
}

@Composable
private fun StoreComparisonReportCard(
    chainChartValues: List<Pair<String, Double>>,
    effectiveTotal: Double,
    bestChain: String?,
    bestTotal: Double,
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
                eyebrow = "Supermercati",
                title = "Confronto catene"
            )
            ProviderBarsChart(
                values = chainChartValues,
                annotateBest = true
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    val explanation = buildString {
                        append("Stima AI (miglior prezzo misto / confermati): ${formatEuro(effectiveTotal)}. ")
                        if (bestChain != null && bestTotal > 0.0) {
                            append("Totale stimato se acquisti tutto da $bestChain: ${formatEuro(bestTotal)}. ")
                        }
                        append("La differenza deriva dal confronto tra prezzi medi stimati per singolo prodotto e il listino dell'insegna scelta")
                        if (confirmedCount > 0) {
                            append(" ($confirmedCount/$totalItems prezzi confermati da te).")
                        } else {
                            append(".")
                        }
                    }
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionableAiRow(
    onFindAlternatives: () -> Unit,
    onAntiWasteRecipe: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onFindAlternatives,
            shape = GroceryColors.ButtonCorner,
            modifier = Modifier
                .weight(1f)
                .testTag("ai_cheaper_alternatives_button")
        ) {
            Icon(
                imageVector = Icons.Default.LocalOffer,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Alternative", maxLines = 1)
        }

        OutlinedButton(
            onClick = onAntiWasteRecipe,
            shape = GroceryColors.ButtonCorner,
            modifier = Modifier
                .weight(1f)
                .testTag("ai_recipe_button")
        ) {
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ricetta AI", maxLines = 1)
        }
    }
}

@Composable
private fun GenerateReportButton(
    isGenerating: Boolean,
    hasExisting: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isGenerating,
        shape = GroceryColors.ButtonCorner,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("generate_report_button")
    ) {
        if (isGenerating) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Analisi AI in corso...",
                style = MaterialTheme.typography.labelLarge
            )
        } else {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (!hasExisting) {
                    stringResource(R.string.generate_report)
                } else {
                    "Aggiorna report AI"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun GeneratingReportCard(chainsLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.tertiary
            )
            Text(
                text = stringResource(R.string.loading_report),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Sto analizzando prodotti, stime tra $chainsLabel e i tuoi coupon.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ReportSectionCard(section: String) {
    val lines = remember(section) {
        section.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
    }
    val hasDistinctHeader = remember(lines) {
        lines.size > 1 && lines.first().length <= 64
    }
    val headerText = if (hasDistinctHeader) lines.first().replace("**", "") else null
    val bodyRaw = if (hasDistinctHeader) lines.drop(1).joinToString("\n") else section
    val formattedBody = remember(bodyRaw) { parseMarkdownAnnotatedString(bodyRaw) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (headerText != null) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = formattedBody,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ReportsBlurredPreviewEmptyState(
    bottomPadding: Dp,
    onGoToList: () -> Unit
) {
    val previewCategories = remember {
        listOf(
            CategoryCatalog.FRUTTA_E_VERDURA to 14.50,
            CategoryCatalog.LATTICINI to 11.20,
            CategoryCatalog.DISPENSA to 16.80,
            CategoryCatalog.CARNE_E_PESCE to 18.90
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomPadding + 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .blur(7.dp)
                .alpha(0.38f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CategoryBreakdownCard(categoryTotals = previewCategories)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = GroceryColors.CardCorner,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "📊 DIARIO DI BUDGET AI",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Confronto automatico tra corsie, stima media e supermercati della tua zona.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = GroceryColors.CardCorner,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Insights,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Sblocca la tua Analisi AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Aggiungi prodotti alla lista per vedere il grafico per corsie, capire la differenza tra stima AI e scontrino reale e ricevere consigli di risparmio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onGoToList,
                    shape = GroceryColors.ButtonCorner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("empty_report_go_to_list_button")
                ) {
                    Text(
                        text = "Vai alla Lista e inizia",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyExpenseGroupCard(
    monthKey: String,
    records: List<CloudExpenseRecord>
) {
    val monthTotal = remember(records) { records.sumOf { it.totalAmount } }
    val monthSaved = remember(records) { records.sumOf { it.savedAmount } }
    val monthLabel = remember(monthKey) { formatMonthLabel(monthKey) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GroceryColors.CardCorner,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = monthLabel.uppercase(Locale.ITALY),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${records.size} spese archiviate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatEuro(monthTotal),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (monthSaved > 0.0) {
                        Text(
                            text = "Risparmiati ${formatEuro(monthSaved)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            records.forEach { rec ->
                var expanded by remember(rec.id) { mutableStateOf(false) }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "${rec.storeName} (${rec.itemCount} articoli)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val dateStr = rec.createdAt?.toDate()?.let {
                                    SimpleDateFormat("dd MMM HH:mm", Locale.ITALY).format(it)
                                } ?: "Oggi"
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatEuro(rec.totalAmount),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Espandi scontrino",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = expanded && rec.summaryItems.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, start = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rec.summaryItems.forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatMonthLabel(monthKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
        SimpleDateFormat("MMMM yyyy", Locale.ITALY).format(parsed)
    } catch (_: Exception) {
        monthKey
    }
}
