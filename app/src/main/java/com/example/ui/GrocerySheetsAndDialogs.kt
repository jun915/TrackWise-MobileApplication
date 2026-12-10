package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GroceryItemEntity
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandRose
import java.util.Locale
import kotlin.math.roundToInt

private fun detectUnitShortFromEntity(item: GroceryItemEntity): String {
    if (!item.priceUnit.isNullOrBlank()) {
        return unitShortLabelForPriceUnit(item.priceUnit)
    }
    val qLower = item.quantity.lowercase(Locale.ROOT)
    return when {
        qLower.contains("kg") -> "kg"
        qLower.contains("dozen") || qLower.contains("doz") -> "dozen"
        qLower.contains("pack") || qLower.contains("set") -> "pack"
        Regex("\\b\\d+(\\.\\d+)?\\s*l\\b").containsMatchIn(qLower) -> "L"
        Regex("\\b\\d+(\\.\\d+)?\\s*g\\b").containsMatchIn(qLower) -> "g"
        else -> "pcs"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryItemEditorSheet(
    existingItem: GroceryItemEntity?,
    prefillName: String,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        qtyLabel: String,
        numQty: Double,
        unitShort: String,
        aisle: GroceryAisle,
        price: Double?,
        saveAsStaple: Boolean,
        pinItem: Boolean
    ) -> Unit,
    onRequestDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parsedPrefill = remember(existingItem, prefillName) {
        if (existingItem == null && prefillName.isNotBlank()) parseQuickGroceryInput(prefillName) else null
    }

    var name by remember(existingItem, prefillName) {
        mutableStateOf(existingItem?.name ?: parsedPrefill?.name ?: "")
    }
    var unitShort by remember(existingItem, prefillName) {
        mutableStateOf(
            when {
                existingItem != null -> detectUnitShortFromEntity(existingItem)
                parsedPrefill != null -> parsedPrefill.unitShort
                else -> "pcs"
            }
        )
    }
    var qtyText by remember(existingItem, prefillName) {
        val initialQty = existingItem?.numericQuantity
            ?: parseLeadingQuantity(existingItem?.quantity)
            ?: parsedPrefill?.numericQuantity
            ?: 1.0
        mutableStateOf(formatGroceryNumber(initialQty))
    }
    var selectedAisle by remember(existingItem, prefillName) {
        mutableStateOf(
            when {
                existingItem != null -> GroceryAisle.fromCategory(existingItem.category)
                parsedPrefill != null -> parsedPrefill.aisle
                else -> GroceryAisle.PRODUCE
            }
        )
    }
    var aisleManuallyPicked by remember(existingItem) {
        mutableStateOf(existingItem != null)
    }
    var showPricing by remember(existingItem) {
        mutableStateOf(existingItem?.price != null && (existingItem.price ?: 0.0) > 0.0)
    }
    var priceText by remember(existingItem) {
        mutableStateOf(
            existingItem?.price?.takeIf { it > 0.0 }?.let { formatGroceryNumber(it) } ?: ""
        )
    }
    var saveAsStaple by remember { mutableStateOf(false) }
    var pinItem by remember(existingItem, isPinned) { mutableStateOf(isPinned) }

    val parsedQty = (qtyText.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
    val parsedPrice = if (showPricing) priceText.toDoubleOrNull()?.takeIf { it > 0.0 } else null
    val unitOption = GroceryUnitPresets.firstOrNull { it.shortLabel == unitShort } ?: GroceryUnitPresets.first()
    val estimatedLineTotal = if (parsedPrice != null) parsedPrice * parsedQty else 0.0
    val primary = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingItem == null) "Add Grocery Item" else "Edit Grocery Item",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Set quantity, supermarket aisle & optional unit price",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("grocery_editor_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            // Item Name
            OutlinedTextField(
                value = name,
                onValueChange = { next ->
                    name = next
                    if (!aisleManuallyPicked && next.trim().length >= 2) {
                        val detected = GroceryAisle.detectFromItemName(next)
                        if (detected != GroceryAisle.OTHER) {
                            selectedAisle = detected
                        }
                    }
                },
                label = { Text("Item Name") },
                placeholder = { Text("e.g. Organic Milk, Roma Tomatoes") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grocery_editor_name_input")
            )

            // Quantity & Unit Presets
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quantity & Unit",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            val minVal = when (unitShort) {
                                "kg", "L" -> 0.5
                                "g" -> 50.0
                                else -> 1.0
                            }
                            val next = (parsedQty - unitOption.step).coerceAtLeast(minVal)
                            val rounded = if (unitOption.step < 1.0) (next * 2.0).roundToInt() / 2.0 else next.roundToInt().toDouble()
                            qtyText = formatGroceryNumber(rounded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("grocery_editor_qty_minus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                    }

                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) qtyText = filtered
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        suffix = {
                            Text(
                                text = unitShort,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grocery_editor_qty_input")
                    )

                    Surface(
                        onClick = {
                            val next = parsedQty + unitOption.step
                            val rounded = if (unitOption.step < 1.0) (next * 2.0).roundToInt() / 2.0 else next.roundToInt().toDouble()
                            qtyText = formatGroceryNumber(rounded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("grocery_editor_qty_plus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = primary)
                        }
                    }
                }

                // Unit preset pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroceryUnitPresets.forEach { preset ->
                        val active = unitShort == preset.shortLabel
                        Surface(
                            onClick = {
                                unitShort = preset.shortLabel
                                if (preset.shortLabel == "g" && parsedQty < 50.0) {
                                    qtyText = "250"
                                } else if (preset.shortLabel != "g" && parsedQty >= 50.0) {
                                    qtyText = "1"
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("grocery_editor_unit_${preset.shortLabel}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.shortLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Aisle Picker Grid (2 columns)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Supermarket Aisle",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GroceryAisle.entries.chunked(2).forEach { rowAisles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowAisles.forEach { aisle ->
                            val isSelected = selectedAisle == aisle
                            Surface(
                                onClick = {
                                    selectedAisle = aisle
                                    aisleManuallyPicked = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) aisle.tint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) aisle.tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("grocery_editor_aisle_${aisle.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(aisle.tint.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = aisle.icon,
                                            contentDescription = null,
                                            tint = aisle.tint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = aisle.shortLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) aisle.tint else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected aisle",
                                            tint = aisle.tint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pricing & Unit Rate Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyRupee,
                                contentDescription = null,
                                tint = BrandGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Track Price & Budget",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Optional cost per $unitShort",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = showPricing,
                            onCheckedChange = { showPricing = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandGreen),
                            modifier = Modifier.testTag("grocery_editor_price_toggle")
                        )
                    }

                    AnimatedVisibility(visible = showPricing) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' }
                                    if (filtered.count { it == '.' } <= 1) priceText = filtered
                                },
                                label = { Text("Price per $unitShort") },
                                prefix = { Text("₹", fontWeight = FontWeight.Bold) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grocery_editor_price_input")
                            )
                            if (estimatedLineTotal > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BrandGreen.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Estimated item subtotal (${formatGroceryQuantityLabel(parsedQty, unitShort)})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "₹${formatGroceryNumber(estimatedLineTotal)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BrandGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Options: Save as Staple + Pin to Top
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = BrandAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Save as Frequent Staple",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = saveAsStaple,
                            onCheckedChange = { saveAsStaple = it },
                            modifier = Modifier.testTag("grocery_editor_save_staple_toggle")
                        )
                    }

                    if (existingItem != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = BrandOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pin to Top Essentials",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = pinItem,
                                onCheckedChange = { pinItem = it },
                                modifier = Modifier.testTag("grocery_editor_pin_toggle")
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onRequestDelete != null) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandRose.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandRose),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("grocery_editor_delete_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete item",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val cleanedName = name.trim()
                        if (cleanedName.isNotEmpty()) {
                            onSave(
                                cleanedName,
                                formatGroceryQuantityLabel(parsedQty, unitShort),
                                parsedQty,
                                unitShort,
                                selectedAisle,
                                parsedPrice,
                                saveAsStaple,
                                pinItem
                            )
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("grocery_editor_save_btn")
                ) {
                    Icon(
                        imageVector = if (existingItem == null) Icons.Rounded.Add else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (existingItem == null) "Add to Basket" else "Save Changes",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryStaplesManagerSheet(
    staples: List<GroceryStaple>,
    activeGroceryItems: List<GroceryItemEntity>,
    onRestockStaple: (GroceryStaple) -> Unit,
    onAddCustomStaple: (name: String, numQty: Double, unitShort: String, aisle: GroceryAisle, price: Double?) -> Unit,
    onDeleteStaple: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddForm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newQty by remember { mutableStateOf("1") }
    var newUnit by remember { mutableStateOf("pcs") }
    var newAisle by remember { mutableStateOf(GroceryAisle.PRODUCE) }
    var newPrice by remember { mutableStateOf("") }
    var aislePicked by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Default Staples", fontWeight = FontWeight.Bold) },
            text = { Text("Restore the 12 curated default staples? Custom staples you added will be replaced.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetDefaults()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("grocery_staples_reset_confirm")
                ) {
                    Text("Reset", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Frequent Staples",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "One-tap restock your weekly essentials",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.testTag("grocery_staples_reset_btn")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close staples")
                }
            }

            // Collapsible Add Custom Staple Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = primary.copy(alpha = 0.08f)
                ),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Surface(
                        onClick = { showAddForm = !showAddForm },
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .testTag("grocery_staples_toggle_add_form")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = primary)
                                Text(
                                    text = "Create Custom Staple",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primary
                                )
                            }
                            Icon(
                                imageVector = if (showAddForm) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showAddForm) "Collapse form" else "Expand form",
                                tint = primary
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAddForm) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { next ->
                                    newName = next
                                    if (!aislePicked && next.trim().length >= 2) {
                                        val det = GroceryAisle.detectFromItemName(next)
                                        if (det != GroceryAisle.OTHER) newAisle = det
                                    }
                                },
                                label = { Text("Staple Name") },
                                placeholder = { Text("e.g. Oats, Almond Milk") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grocery_staple_new_name")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newQty,
                                    onValueChange = { raw ->
                                        val f = raw.filter { it.isDigit() || it == '.' }
                                        if (f.count { it == '.' } <= 1) newQty = f
                                    },
                                    label = { Text("Qty") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newPrice,
                                    onValueChange = { raw ->
                                        val f = raw.filter { it.isDigit() || it == '.' }
                                        if (f.count { it == '.' } <= 1) newPrice = f
                                    },
                                    label = { Text("Price (opt)") },
                                    prefix = { Text("₹") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1.2f)
                                )
                            }

                            // Units
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GroceryUnitPresets.forEach { preset ->
                                    val selected = newUnit == preset.shortLabel
                                    Surface(
                                        onClick = { newUnit = preset.shortLabel },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) primary else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    ) {
                                        Text(
                                            text = preset.shortLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Aisles
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GroceryAisle.entries.forEach { aisle ->
                                    val selected = newAisle == aisle
                                    Surface(
                                        onClick = {
                                            newAisle = aisle
                                            aislePicked = true
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) aisle.tint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (selected) aisle.tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = aisle.icon,
                                                contentDescription = null,
                                                tint = aisle.tint,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = aisle.shortLabel,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) aisle.tint else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val cleaned = newName.trim()
                                    if (cleaned.isNotEmpty()) {
                                        val q = (newQty.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.5)
                                        val p = newPrice.toDoubleOrNull()?.takeIf { it > 0.0 }
                                        onAddCustomStaple(cleaned, q, newUnit, newAisle, p)
                                        newName = ""
                                        newQty = "1"
                                        newPrice = ""
                                        aislePicked = false
                                        showAddForm = false
                                    }
                                },
                                enabled = newName.trim().isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("grocery_staple_save_custom_btn")
                            ) {
                                Text("Save Staple", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Staples List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(staples, key = { it.id }) { staple ->
                    val existingMatch = activeGroceryItems.firstOrNull {
                        it.name.equals(staple.name, ignoreCase = true)
                    }
                    val isPending = existingMatch != null && !existingMatch.completed
                    val aisle = staple.aisle

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isPending) aisle.tint.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(aisle.tint.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = aisle.icon,
                                    contentDescription = aisle.label,
                                    tint = aisle.tint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = staple.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isPending) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = BrandGreen.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "In List",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                val priceInfo = staple.defaultPrice?.takeIf { it > 0.0 }?.let {
                                    " • ₹${formatGroceryNumber(it)}/${staple.unitShort}"
                                } ?: ""
                                Text(
                                    text = "${staple.quantityLabel} • ${aisle.shortLabel}$priceInfo",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { onRestockStaple(staple) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPending) aisle.tint.copy(alpha = 0.14f) else primary,
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("grocery_staple_restock_${staple.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Restock ${staple.name}",
                                        tint = if (isPending) aisle.tint else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isPending) "+1" else "Restock",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPending) aisle.tint else Color.White
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onDeleteStaple(staple.id) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("grocery_staple_delete_${staple.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete staple ${staple.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryFinanceCheckoutSheet(
    boughtItems: List<GroceryItemEntity>,
    suggestedTotal: Double,
    onConfirmLog: (title: String, amount: Double, notes: String?, clearAfter: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("Grocery Shopping") }
    var amountText by remember(suggestedTotal) {
        mutableStateOf(if (suggestedTotal > 0.0) formatGroceryNumber(suggestedTotal) else "")
    }
    var notesText by remember(boughtItems) {
        val summary = boughtItems.take(8).joinToString(", ") {
            if (it.quantity.isNotBlank()) "${it.name} (${it.quantity})" else it.name
        }
        val extra = if (boughtItems.size > 8) " +${boughtItems.size - 8} more" else ""
        mutableStateOf(if (summary.isNotBlank()) "Bought: $summary$extra" else "")
    }
    var clearAfter by remember { mutableStateOf(true) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val unpricedCount = boughtItems.count { (it.price ?: 0.0) <= 0.0 }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(BrandGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = BrandGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Log to Finance",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Category: Groceries • ${boughtItems.size} bought items",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close checkout")
                }
            }

            // Bought items preview chips
            if (boughtItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    boughtItems.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = BrandGreen.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrandGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${item.name} (${item.quantity.ifBlank { "1 pc" }})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (unpricedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BrandAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$unpricedCount bought item${if (unpricedCount == 1) "" else "s"} had no unit price set — enter your final receipt total below.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Expense Title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grocery_finance_title_input")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) amountText = filtered
                },
                label = { Text("Receipt Total Amount") },
                prefix = { Text("₹", fontWeight = FontWeight.ExtraBold) },
                placeholder = { Text("Enter amount paid") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grocery_finance_amount_input")
            )

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Notes (Optional)") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grocery_finance_notes_input")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clear bought items after logging",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Removes checked items to prep your next trip",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = clearAfter,
                        onCheckedChange = { clearAfter = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandGreen),
                        modifier = Modifier.testTag("grocery_finance_clear_toggle")
                    )
                }
            }

            Button(
                onClick = {
                    if (parsedAmount > 0.0) {
                        onConfirmLog(
                            title.trim().ifBlank { "Grocery Shopping" },
                            parsedAmount,
                            notesText.trim().ifBlank { null },
                            clearAfter
                        )
                    }
                },
                enabled = parsedAmount > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("grocery_finance_confirm_btn")
            ) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (parsedAmount > 0.0) "Log ₹${formatGroceryNumber(parsedAmount)} Expense" else "Enter Receipt Total",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryShareSheet(
    items: List<GroceryItemEntity>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val pendingCount = remember(items) { items.count { !it.completed } }
    var remainingOnly by remember(pendingCount) { mutableStateOf(pendingCount > 0) }
    val formattedText = remember(items, remainingOnly) {
        formatGroceryListForShare(items, remainingOnly)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share Grocery List",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Formatted by aisle with quantities & estimated cost",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close share sheet")
                }
            }

            // Scope toggle pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    true to "To Buy Only ($pendingCount)",
                    false to "Full List (${items.size})"
                )
                options.forEach { (isRemOnly, label) ->
                    val selected = remainingOnly == isRemOnly
                    Surface(
                        onClick = { remainingOnly = isRemOnly },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) BrandIndigo.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) BrandIndigo else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag(if (isRemOnly) "grocery_share_scope_remaining" else "grocery_share_scope_full")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) BrandIndigo else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Formatted Preview Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 280.dp)
            ) {
                Text(
                    text = formattedText,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(formattedText))
                        Toast.makeText(context, "Grocery list copied to clipboard", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("grocery_share_copy_btn")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Text", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "TrackWise Grocery List")
                            putExtra(Intent.EXTRA_TEXT, formattedText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Grocery List"))
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("grocery_share_send_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share List", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun GroceryTripBudgetDialog(
    currentBudget: Double,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var budgetText by remember(currentBudget) {
        mutableStateOf(if (currentBudget > 0.0) formatGroceryNumber(currentBudget) else "")
    }
    val presets = listOf(500.0, 1000.0, 2000.0, 5000.0)
    val primary = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingCart,
                    contentDescription = null,
                    tint = primary
                )
            }
        },
        title = {
            Text(
                text = "Set Trip Budget",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Track your basket spend live. The meter turns amber at 85% and rose if you go over budget.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { raw ->
                        val f = raw.filter { it.isDigit() || it == '.' }
                        if (f.count { it == '.' } <= 1) budgetText = f
                    },
                    label = { Text("Budget Cap") },
                    prefix = { Text("₹", fontWeight = FontWeight.Bold) },
                    placeholder = { Text("e.g. 2000") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grocery_budget_dialog_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        val active = (budgetText.toDoubleOrNull() ?: -1.0) == preset
                        Surface(
                            onClick = { budgetText = formatGroceryNumber(preset) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag("grocery_budget_preset_${preset.toInt()}")
                        ) {
                            Text(
                                text = "₹${formatGroceryNumber(preset)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (currentBudget > 0.0) {
                    TextButton(
                        onClick = { onSave(0.0) },
                        modifier = Modifier.testTag("grocery_budget_clear_btn")
                    ) {
                        Text("Remove Trip Budget", color = BrandRose, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = (budgetText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    onSave(value)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("grocery_budget_save_btn")
            ) {
                Text("Save Budget", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
