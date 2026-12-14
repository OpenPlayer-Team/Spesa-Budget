package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CategoryCatalog
import com.example.data.GroceryItem
import com.example.data.UnitCatalog
import com.example.ui.GroceryViewModel
import com.example.ui.components.categoryVisual
import com.example.ui.components.formatEuro
import com.example.ui.theme.GroceryColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditItemScreen(
    viewModel: GroceryViewModel,
    itemToEdit: GroceryItem? = null,
    onNavigateBack: () -> Unit
) {
    val selectedChains by viewModel.selectedChains.collectAsStateWithLifecycle()

    var name by remember(itemToEdit) { mutableStateOf(itemToEdit?.name ?: "") }
    var quantity by remember(itemToEdit) {
        mutableStateOf(
            itemToEdit?.quantity?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            } ?: "1"
        )
    }
    var unit by remember(itemToEdit) {
        mutableStateOf(UnitCatalog.normalize(itemToEdit?.unit))
    }
    var priceText by remember(itemToEdit) {
        mutableStateOf(
            if (itemToEdit != null && itemToEdit.price > 0.0) itemToEdit.price.toString() else ""
        )
    }
    var category by remember(itemToEdit) {
        mutableStateOf(CategoryCatalog.normalize(itemToEdit?.category))
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var quantityError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val inputShape = RoundedCornerShape(16.dp)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (itemToEdit == null) stringResource(R.string.add_item) else stringResource(R.string.edit_item),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("add_edit_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.systemBars.union(WindowInsets.ime)
                                .only(WindowInsetsSides.Bottom)
                        )
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val parsedQty = quantity.replace(",", ".").toDoubleOrNull()
                            val parsedPrice = if (priceText.isBlank()) {
                                0.0
                            } else {
                                priceText.replace(",", ".").toDoubleOrNull()
                            }

                            nameError = if (cleanName.isBlank()) "Inserisci il nome del prodotto" else null
                            quantityError = if (parsedQty == null || parsedQty <= 0.0) "La quantità deve essere maggiore di 0" else null
                            priceError = if (parsedPrice == null || parsedPrice < 0.0) "Inserisci un prezzo valido (≥ 0)" else null

                            if (nameError == null && quantityError == null && priceError == null && parsedQty != null && parsedPrice != null) {
                                val normalizedCat = CategoryCatalog.normalize(category)
                                val normalizedUnit = UnitCatalog.normalize(unit)
                                if (itemToEdit == null) {
                                    viewModel.addItem(
                                        name = cleanName,
                                        quantity = parsedQty,
                                        category = normalizedCat,
                                        unit = normalizedUnit,
                                        context = context,
                                        price = parsedPrice,
                                        allowAutoCategory = normalizedCat == CategoryCatalog.ALTRO,
                                        allowAutoUnit = false
                                    )
                                } else {
                                    viewModel.updateItem(
                                        itemToEdit.copy(
                                            name = cleanName,
                                            quantity = parsedQty,
                                            unit = normalizedUnit,
                                            price = parsedPrice,
                                            category = normalizedCat
                                        )
                                    )
                                }
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_item_button"),
                        shape = GroceryColors.ButtonCorner
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text(stringResource(R.string.item_name)) },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_name_input"),
                    shape = inputShape,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )

                if (itemToEdit != null && itemToEdit.barcode.isNotBlank()) {
                    Surface(
                        shape = GroceryColors.PillCorner,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "EAN: ${itemToEdit.barcode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = {
                            quantity = it
                            quantityError = null
                        },
                        label = { Text(stringResource(R.string.quantity)) },
                        isError = quantityError != null,
                        supportingText = quantityError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("item_quantity_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = inputShape,
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = priceText,
                        onValueChange = {
                            priceText = it
                            priceError = null
                        },
                        label = { Text("Prezzo confermato (€)") },
                        placeholder = { Text("Stima AI") },
                        isError = priceError != null,
                        supportingText = priceError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("item_price_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = inputShape,
                        singleLine = true
                    )
                }

                Text(
                    text = "UNITÀ DI MISURA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(UnitCatalog.ALL, key = { it }) { u ->
                        val isSelected = unit.equals(u, ignoreCase = true)
                        Surface(
                            onClick = { unit = u },
                            shape = GroceryColors.PillCorner,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("unit_chip_$u")
                        ) {
                            Text(
                                text = u,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(stringResource(R.string.category)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_category_input"),
                    shape = inputShape,
                    singleLine = true
                )

                Text(
                    text = "CORSIA / CATEGORIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CategoryCatalog.ALL, key = { it }) { cat ->
                        val isSelected = category.trim().equals(cat, ignoreCase = true)
                        val (chipIcon, chipColor) = categoryVisual(cat)

                        Surface(
                            onClick = { category = cat },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) chipColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) chipColor else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) chipColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) chipColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (itemToEdit != null) {
                    val priceMap = itemToEdit.parsedStorePrices()
                    if (priceMap.isNotEmpty() || itemToEdit.comparisonNotes.isNotBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = GroceryColors.CardCorner,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "STIME AI PER CATENA (migliore: ${itemToEdit.storeLocation})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.2.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                val orderedEntries = selectedChains.mapNotNull { ch ->
                                    val p = itemToEdit.priceForChain(ch)
                                    if (p > 0.0) ch to p else null
                                }
                                if (orderedEntries.isNotEmpty()) {
                                    orderedEntries.forEach { (chain, p) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = chain,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = formatEuro(p),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (chain.equals(itemToEdit.storeLocation, ignoreCase = true)) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                } else if (itemToEdit.comparisonNotes.isNotBlank()) {
                                    Text(
                                        text = itemToEdit.comparisonNotes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (itemToEdit.discountDetails.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Sconto rilevato: ${itemToEdit.discountDetails}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
