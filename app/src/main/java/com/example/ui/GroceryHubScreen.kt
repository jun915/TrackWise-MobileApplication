package com.example.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GroceryItemEntity
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet

private enum class GroceryStatusFilter(val label: String) {
    ALL("All"),
    TO_BUY("To Buy"),
    IN_CART("In Cart")
}

@Composable
fun GroceryHubScreen(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val groceryItems by viewModel.allGroceryItems.collectAsState()
    val pinnedIds by viewModel.pinnedGroceryIds.collectAsState()
    val tripBudget by viewModel.groceryTripBudget.collectAsState()
    val staples by viewModel.groceryStaples.collectAsState()
    val triggerAddGrocery by viewModel.triggerAddGrocery.collectAsState()

    // Interactive state
    var quickAddText by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(GroceryStatusFilter.ALL) }
    var selectedAisleFilter by remember { mutableStateOf<GroceryAisle?>(null) }
    val collapsedAisles = remember { mutableStateMapOf<String, Boolean>() }

    // Sheets & dialogs
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<GroceryItemEntity?>(null) }
    var prefillEditorName by remember { mutableStateOf("") }
    var showStaplesSheet by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showFinanceCheckoutSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showClearBoughtConfirm by remember { mutableStateOf(false) }
    var deleteConfirmItem by remember { mutableStateOf<GroceryItemEntity?>(null) }

    LaunchedEffect(triggerAddGrocery) {
        if (triggerAddGrocery) {
            editingItem = null
            prefillEditorName = quickAddText.trim()
            showEditorSheet = true
            viewModel.consumeAddGrocery()
        }
    }

    // Derived metrics
    val totalCount = groceryItems.size
    val boughtCount = remember(groceryItems) { groceryItems.count { it.completed } }
    val pendingCount = totalCount - boughtCount
    val totalCost = remember(groceryItems) { groceryItems.sumOf { computeGroceryLineTotal(it) } }
    val boughtCost = remember(groceryItems) { groceryItems.filter { it.completed }.sumOf { computeGroceryLineTotal(it) } }
    val pendingCost = remember(groceryItems) { groceryItems.filter { !it.completed }.sumOf { computeGroceryLineTotal(it) } }

    val aisleCounts = remember(groceryItems, statusFilter) {
        val base = when (statusFilter) {
            GroceryStatusFilter.ALL -> groceryItems
            GroceryStatusFilter.TO_BUY -> groceryItems.filter { !it.completed }
            GroceryStatusFilter.IN_CART -> groceryItems.filter { it.completed }
        }
        base.groupingBy { GroceryAisle.fromCategory(it.category) }.eachCount()
    }

    val filteredItems = remember(groceryItems, searchQuery, statusFilter, selectedAisleFilter, pinnedIds) {
        val q = searchQuery.trim().lowercase()
        groceryItems
            .filter { item ->
                val matchesStatus = when (statusFilter) {
                    GroceryStatusFilter.ALL -> true
                    GroceryStatusFilter.TO_BUY -> !item.completed
                    GroceryStatusFilter.IN_CART -> item.completed
                }
                val matchesAisle = selectedAisleFilter == null ||
                    GroceryAisle.fromCategory(item.category) == selectedAisleFilter
                val matchesSearch = q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.quantity.lowercase().contains(q) ||
                    GroceryAisle.fromCategory(item.category).label.lowercase().contains(q)
                matchesStatus && matchesAisle && matchesSearch
            }
            .sortedWith(
                compareBy<GroceryItemEntity> { it.completed }
                    .thenBy { !pinnedIds.contains(it.id) }
                    .thenBy { it.name.lowercase() }
            )
    }

    val pinnedVisible = remember(filteredItems, pinnedIds) {
        filteredItems.filter { pinnedIds.contains(it.id) }
    }
    val unpinnedVisible = remember(filteredItems, pinnedIds) {
        filteredItems.filterNot { pinnedIds.contains(it.id) }
    }
    val groupedByAisle = remember(unpinnedVisible) {
        val map = unpinnedVisible.groupBy { GroceryAisle.fromCategory(it.category) }
        GroceryAisle.entries.mapNotNull { aisle ->
            map[aisle]?.takeIf { it.isNotEmpty() }?.let { aisle to it }
        }
    }

    fun submitQuickAdd() {
        val raw = quickAddText.trim()
        if (raw.isEmpty()) return
        val parsed = parseQuickGroceryInput(raw)
        viewModel.addGroceryItem(
            name = parsed.name,
            quantity = parsed.quantityLabel,
            category = parsed.aisle.id,
            price = null,
            priceUnit = priceUnitForShortLabel(parsed.unitShort),
            numericQuantity = parsed.numericQuantity
        )
        quickAddText = ""
        focusManager.clearFocus()
        Toast.makeText(context, "Added ${parsed.name} to ${parsed.aisle.shortLabel}", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Cart & Trip Budget Hero Card
        GroceryHeroBudgetCard(
            totalCount = totalCount,
            boughtCount = boughtCount,
            pendingCount = pendingCount,
            totalCost = totalCost,
            boughtCost = boughtCost,
            pendingCost = pendingCost,
            tripBudget = tripBudget,
            onEditBudget = { showBudgetDialog = true },
            onShareClick = { showShareSheet = true },
            onLogToFinanceClick = { showFinanceCheckoutSheet = true },
            onClearBoughtClick = { showClearBoughtConfirm = true }
        )

        // 2. Quick-Add Bar with Smart Aisle Detection
        GroceryQuickAddBar(
            value = quickAddText,
            onValueChange = { quickAddText = it },
            onQuickSubmit = { submitQuickAdd() },
            onOpenDetails = {
                editingItem = null
                prefillEditorName = quickAddText.trim()
                showEditorSheet = true
            }
        )

        // 3. One-Tap Frequent Staples Strip
        GroceryStaplesStrip(
            staples = staples,
            groceryItems = groceryItems,
            onStapleTap = { staple ->
                val msg = viewModel.restockFromStaple(staple)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
            onManageStaples = { showStaplesSheet = true }
        )

        // 4. Search + Status & Aisle Filter Bar (shown whenever list has items)
        if (groceryItems.isNotEmpty()) {
            GrocerySearchAndFilters(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                statusFilter = statusFilter,
                onStatusChange = { statusFilter = it },
                totalCount = totalCount,
                pendingCount = pendingCount,
                boughtCount = boughtCount,
                selectedAisle = selectedAisleFilter,
                onSelectAisle = { selectedAisleFilter = it },
                aisleCounts = aisleCounts
            )
        }

        // 5. Empty States or Grouped Aisle Sections
        if (groceryItems.isEmpty()) {
            GroceryEmptyStateCard(
                title = "Your grocery basket is empty",
                subtitle = "Type an item above (try \"2 kg Rice\" or \"Bananas\"), tap a staple chip, or add full pricing details.",
                primaryLabel = "Add First Item",
                onPrimaryClick = {
                    editingItem = null
                    prefillEditorName = ""
                    showEditorSheet = true
                },
                secondaryLabel = "Browse Staples",
                onSecondaryClick = { showStaplesSheet = true }
            )
        } else if (filteredItems.isEmpty()) {
            GroceryEmptyStateCard(
                title = "No matching items",
                subtitle = "Try clearing your search or switching status and aisle filters.",
                primaryLabel = "Reset Filters",
                onPrimaryClick = {
                    searchQuery = ""
                    statusFilter = GroceryStatusFilter.ALL
                    selectedAisleFilter = null
                },
                secondaryLabel = null,
                onSecondaryClick = null
            )
        } else {
            // Pinned Priority Group
            if (pinnedVisible.isNotEmpty()) {
                GrocerySectionCard(
                    title = "Pinned Essentials",
                    icon = Icons.Rounded.PushPin,
                    tint = BrandAmber,
                    items = pinnedVisible,
                    collapsed = collapsedAisles["__pinned__"] == true,
                    onToggleCollapse = {
                        collapsedAisles["__pinned__"] = !(collapsedAisles["__pinned__"] == true)
                    },
                    pinnedIds = pinnedIds,
                    onToggleChecked = { viewModel.toggleGroceryItem(it) },
                    onStepQuantity = { item, dir -> viewModel.stepGroceryItemQuantity(item, dir) },
                    onEditItem = {
                        editingItem = it
                        prefillEditorName = ""
                        showEditorSheet = true
                    }
                )
            }

            // Collapsible Aisle Sections
            groupedByAisle.forEach { (aisle, aisleItems) ->
                GrocerySectionCard(
                    title = aisle.label,
                    icon = aisle.icon,
                    tint = aisle.tint,
                    items = aisleItems,
                    collapsed = collapsedAisles[aisle.id] == true,
                    onToggleCollapse = {
                        collapsedAisles[aisle.id] = !(collapsedAisles[aisle.id] == true)
                    },
                    pinnedIds = pinnedIds,
                    onToggleChecked = { viewModel.toggleGroceryItem(it) },
                    onStepQuantity = { item, dir -> viewModel.stepGroceryItemQuantity(item, dir) },
                    onEditItem = {
                        editingItem = it
                        prefillEditorName = ""
                        showEditorSheet = true
                    }
                )
            }
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---
    if (showEditorSheet) {
        val currentEdit = editingItem
        GroceryItemEditorSheet(
            existingItem = currentEdit,
            prefillName = prefillEditorName,
            isPinned = currentEdit != null && pinnedIds.contains(currentEdit.id),
            onDismiss = {
                showEditorSheet = false
                editingItem = null
                prefillEditorName = ""
            },
            onSave = { name, qtyLabel, numQty, unitShort, aisle, price, saveAsStaple, pinItem ->
                val priceUnit = priceUnitForShortLabel(unitShort)
                if (currentEdit == null) {
                    viewModel.addGroceryItem(
                        name = name,
                        quantity = qtyLabel,
                        category = aisle.id,
                        price = price,
                        priceUnit = priceUnit,
                        numericQuantity = numQty
                    )
                } else {
                    viewModel.updateGroceryItem(
                        currentEdit.copy(
                            name = name,
                            quantity = qtyLabel,
                            category = aisle.id,
                            price = price,
                            priceUnit = priceUnit,
                            numericQuantity = numQty
                        )
                    )
                    val currentlyPinned = pinnedIds.contains(currentEdit.id)
                    if (currentlyPinned != pinItem) {
                        viewModel.togglePinGroceryItem(currentEdit.id)
                    }
                }
                if (saveAsStaple) {
                    viewModel.addGroceryStaple(
                        name = name,
                        numericQuantity = numQty,
                        unitShort = unitShort,
                        aisleId = aisle.id,
                        defaultPrice = price
                    )
                }
                quickAddText = ""
                showEditorSheet = false
                editingItem = null
                prefillEditorName = ""
            },
            onRequestDelete = currentEdit?.let { itemToDel ->
                {
                    showEditorSheet = false
                    editingItem = null
                    deleteConfirmItem = itemToDel
                }
            }
        )
    }

    if (showStaplesSheet) {
        GroceryStaplesManagerSheet(
            staples = staples,
            activeGroceryItems = groceryItems,
            onRestockStaple = { staple ->
                val msg = viewModel.restockFromStaple(staple)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
            onAddCustomStaple = { name, numQty, unitShort, aisle, price ->
                viewModel.addGroceryStaple(name, numQty, unitShort, aisle.id, price)
                Toast.makeText(context, "Saved $name to frequent staples", Toast.LENGTH_SHORT).show()
            },
            onDeleteStaple = { viewModel.deleteGroceryStaple(it) },
            onResetDefaults = {
                viewModel.resetDefaultGroceryStaples()
                Toast.makeText(context, "Default staples restored", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showStaplesSheet = false }
        )
    }

    if (showFinanceCheckoutSheet) {
        val boughtItems = remember(groceryItems) { groceryItems.filter { it.completed } }
        GroceryFinanceCheckoutSheet(
            boughtItems = boughtItems,
            suggestedTotal = boughtCost,
            onConfirmLog = { title, amount, notes, clearAfter ->
                viewModel.logBoughtGroceriesToFinance(
                    title = title,
                    amount = amount,
                    notes = notes,
                    clearBoughtAfter = clearAfter
                )
                showFinanceCheckoutSheet = false
                Toast.makeText(
                    context,
                    "Logged ₹${formatGroceryNumber(amount)} to Finance (Groceries)",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showFinanceCheckoutSheet = false }
        )
    }

    if (showShareSheet) {
        GroceryShareSheet(
            items = groceryItems,
            onDismiss = { showShareSheet = false }
        )
    }

    if (showBudgetDialog) {
        GroceryTripBudgetDialog(
            currentBudget = tripBudget,
            onSave = { amount ->
                viewModel.setGroceryTripBudget(amount)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false }
        )
    }

    if (showClearBoughtConfirm) {
        AlertDialog(
            onDismissRequest = { showClearBoughtConfirm = false },
            title = { Text("Clear Bought Items", fontWeight = FontWeight.Bold) },
            text = { Text("Remove all $boughtCount checked-off items from your grocery basket?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCompletedGroceries()
                        showClearBoughtConfirm = false
                    },
                    modifier = Modifier.testTag("grocery_clear_bought_confirm")
                ) {
                    Text("Clear Bought", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearBoughtConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    deleteConfirmItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteConfirmItem = null },
            title = { Text("Delete Grocery Item", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${item.name}\" from your grocery list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGroceryItem(item.id)
                        deleteConfirmItem = null
                    },
                    modifier = Modifier.testTag("grocery_delete_confirm")
                ) {
                    Text("Delete", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GroceryHeroBudgetCard(
    totalCount: Int,
    boughtCount: Int,
    pendingCount: Int,
    totalCost: Double,
    boughtCost: Double,
    pendingCost: Double,
    tripBudget: Double,
    onEditBudget: () -> Unit,
    onShareClick: () -> Unit,
    onLogToFinanceClick: () -> Unit,
    onClearBoughtClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val completionFraction by animateFloatAsState(
        targetValue = if (totalCount > 0) boughtCount.toFloat() / totalCount.toFloat() else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "grocery_cart_progress"
    )
    val budgetRatio = if (tripBudget > 0.0) (totalCost / tripBudget).toFloat() else 0f
    val animatedBudgetBar by animateFloatAsState(
        targetValue = budgetRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "grocery_budget_progress"
    )
    val budgetColor = when {
        tripBudget <= 0.0 -> primary
        budgetRatio > 1.0f -> BrandRose
        budgetRatio >= 0.85f -> BrandAmber
        else -> BrandGreen
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.20f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grocery_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            BrandGreen.copy(alpha = 0.12f),
                            primary.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header Row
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(BrandGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = "Grocery Cart",
                                tint = BrandGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "GROCERY HUB",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrandGreen,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = if (totalCount == 0) "Ready to plan" else "$boughtCount of $totalCount in cart",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Budget pill trigger
                    Surface(
                        onClick = onEditBudget,
                        shape = RoundedCornerShape(999.dp),
                        color = budgetColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, budgetColor.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("grocery_set_budget_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = "Trip budget",
                                tint = budgetColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (tripBudget > 0.0) "Budget ₹${formatGroceryNumber(tripBudget)}" else "Set Budget",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = budgetColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Animated Cart Completion Bar
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(completionFraction.coerceIn(0f, 1f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(BrandGreen, primary))
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (pendingCount == 0 && totalCount > 0) "All items collected!" else "$pendingCount left to pick",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pendingCount == 0 && totalCount > 0) BrandGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val pct = if (totalCount > 0) (boughtCount * 100 / totalCount) else 0
                        Text(
                            text = "$pct%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primary
                        )
                    }
                }

                // Cost Breakdown Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroceryMetricTile(
                        label = "In Cart",
                        value = "₹${formatGroceryNumber(boughtCost)}",
                        tint = BrandGreen,
                        modifier = Modifier.weight(1f)
                    )
                    GroceryMetricTile(
                        label = "Pending",
                        value = "₹${formatGroceryNumber(pendingCost)}",
                        tint = BrandAmber,
                        modifier = Modifier.weight(1f)
                    )
                    GroceryMetricTile(
                        label = "Total Est.",
                        value = "₹${formatGroceryNumber(totalCost)}",
                        tint = primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Trip Budget Progress Bar (shown when budget > 0)
                if (tripBudget > 0.0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(budgetColor.copy(alpha = 0.08f))
                            .clickable(onClick = onEditBudget)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val diff = tripBudget - totalCost
                            Text(
                                text = if (diff >= 0) {
                                    "₹${formatGroceryNumber(diff)} remaining in trip budget"
                                } else {
                                    "Over trip budget by ₹${formatGroceryNumber(-diff)}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = budgetColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(budgetRatio * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = budgetColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(budgetColor.copy(alpha = 0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedBudgetBar)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(budgetColor)
                            )
                        }
                    }
                }

                // Action Pills Strip: Share • Log to Finance • Clear Bought
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (boughtCount > 0) {
                        GroceryHeroActionPill(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            label = "Log to Finance",
                            tint = BrandGreen,
                            filled = true,
                            onClick = onLogToFinanceClick,
                            testTagName = "grocery_log_finance_btn"
                        )
                    }
                    if (totalCount > 0) {
                        GroceryHeroActionPill(
                            icon = Icons.Rounded.Share,
                            label = "Share / Copy",
                            tint = BrandIndigo,
                            filled = false,
                            onClick = onShareClick,
                            testTagName = "grocery_share_btn"
                        )
                    }
                    if (boughtCount > 0) {
                        GroceryHeroActionPill(
                            icon = Icons.Rounded.DeleteSweep,
                            label = "Clear Bought ($boughtCount)",
                            tint = BrandRose,
                            filled = false,
                            onClick = onClearBoughtClick,
                            testTagName = "grocery_clear_bought_btn"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroceryMetricTile(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GroceryHeroActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    filled: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (filled) tint else tint.copy(alpha = 0.12f),
        border = if (filled) null else BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (filled) Color.White else tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled) Color.White else tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GroceryQuickAddBar(
    value: String,
    onValueChange: (String) -> Unit,
    onQuickSubmit: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val detectedAisle = remember(value) {
        if (value.trim().length >= 2) parseQuickGroceryInput(value).aisle else null
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = {
                        Text(
                            text = "Quick add (e.g. 2 kg Rice, Milk)...",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onQuickSubmit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("grocery_quick_add_input")
                )

                Surface(
                    onClick = onOpenDetails,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("grocery_open_details_sheet")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Add with price & details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (value.isNotBlank()) onQuickSubmit() else onOpenDetails()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = primary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("grocery_quick_add_submit")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add grocery item",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = detectedAisle != null) {
                detectedAisle?.let { aisle ->
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = aisle.icon,
                            contentDescription = null,
                            tint = aisle.tint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Auto-aisle: ${aisle.label} • Tap tune icon for price & units",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = aisle.tint,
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
private fun GroceryStaplesStrip(
    staples: List<GroceryStaple>,
    groceryItems: List<GroceryItemEntity>,
    onStapleTap: (GroceryStaple) -> Unit,
    onManageStaples: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = BrandAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Quick Staples",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onManageStaples,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("grocery_manage_staples_btn")
            ) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Manage (${staples.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            staples.take(10).forEach { staple ->
                val match = groceryItems.firstOrNull { it.name.equals(staple.name, ignoreCase = true) }
                val isPendingOnList = match != null && !match.completed
                val aisleTint = staple.aisle.tint
                Surface(
                    onClick = { onStapleTap(staple) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPendingOnList) aisleTint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isPendingOnList) aisleTint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.20f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("grocery_staple_chip_${staple.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isPendingOnList) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (isPendingOnList) aisleTint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = staple.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPendingOnList) aisleTint else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrocerySearchAndFilters(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: GroceryStatusFilter,
    onStatusChange: (GroceryStatusFilter) -> Unit,
    totalCount: Int,
    pendingCount: Int,
    boughtCount: Int,
    selectedAisle: GroceryAisle?,
    onSelectAisle: (GroceryAisle?) -> Unit,
    aisleCounts: Map<GroceryAisle, Int>
) {
    val primary = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    text = "Search items or aisles...",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = "Search groceries", tint = primary)
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grocery_search_input")
        )

        // Status Segmented Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val pills = listOf(
                Triple(GroceryStatusFilter.ALL, "All ($totalCount)", primary),
                Triple(GroceryStatusFilter.TO_BUY, "To Buy ($pendingCount)", BrandOrange),
                Triple(GroceryStatusFilter.IN_CART, "In Cart ($boughtCount)", BrandGreen)
            )
            pills.forEach { (filter, label, tint) ->
                val selected = statusFilter == filter
                Surface(
                    onClick = { onStatusChange(filter) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("grocery_status_${filter.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Horizontal Aisle Filter Chips
        val presentAisles = GroceryAisle.entries.filter { (aisleCounts[it] ?: 0) > 0 }
        if (presentAisles.size > 1 || selectedAisle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { onSelectAisle(null) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selectedAisle == null) primary else MaterialTheme.colorScheme.surface,
                    border = if (selectedAisle == null) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.20f)),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("grocery_aisle_filter_all")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "All Aisles",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedAisle == null) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                presentAisles.forEach { aisle ->
                    val selected = selectedAisle == aisle
                    val count = aisleCounts[aisle] ?: 0
                    Surface(
                        onClick = { onSelectAisle(if (selected) null else aisle) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) aisle.tint else aisle.tint.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, aisle.tint.copy(alpha = if (selected) 1f else 0.25f)),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("grocery_aisle_filter_${aisle.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = aisle.icon,
                                contentDescription = null,
                                tint = if (selected) Color.White else aisle.tint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${aisle.shortLabel} ($count)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else aisle.tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrocerySectionCard(
    title: String,
    icon: ImageVector,
    tint: Color,
    items: List<GroceryItemEntity>,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    pinnedIds: List<String>,
    onToggleChecked: (GroceryItemEntity) -> Unit,
    onStepQuantity: (GroceryItemEntity, Int) -> Unit,
    onEditItem: (GroceryItemEntity) -> Unit
) {
    val pendingInSection = items.count { !it.completed }
    val sectionSubtotal = remember(items) { items.sumOf { computeGroceryLineTotal(it) } }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Aisle Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(18.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(if (pendingInSection == 0) "All ${items.size} in cart" else "$pendingInSection of ${items.size} left")
                            if (sectionSubtotal > 0.0) append(" • ₹${formatGroceryNumber(sectionSubtotal)}")
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tint.copy(alpha = 0.13f)
                ) {
                    Text(
                        text = "${items.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tint,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }

                Icon(
                    imageVector = if (collapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (collapsed) "Expand $title" else "Collapse $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f))
                    items.forEachIndexed { idx, item ->
                        GroceryItemRow(
                            item = item,
                            aisleTint = GroceryAisle.fromCategory(item.category).tint,
                            isPinned = pinnedIds.contains(item.id),
                            onToggleChecked = { onToggleChecked(item) },
                            onDecrement = { onStepQuantity(item, -1) },
                            onIncrement = { onStepQuantity(item, +1) },
                            onEditClick = { onEditItem(item) }
                        )
                        if (idx < items.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroceryItemRow(
    item: GroceryItemEntity,
    aisleTint: Color,
    isPinned: Boolean,
    onToggleChecked: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onEditClick: () -> Unit
) {
    val lineTotal = remember(item.price, item.numericQuantity, item.quantity) {
        computeGroceryLineTotal(item)
    }
    val unitShort = remember(item.priceUnit) { unitShortLabelForPriceUnit(item.priceUnit) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditClick)
            .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
            .testTag("grocery_item_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 48dp touch target check circle
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleChecked)
                .testTag("grocery_check_${item.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (item.completed) BrandGreen else Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = if (item.completed) BrandGreen else aisleTint.copy(alpha = 0.7f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item.completed) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Bought",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Item Title & Price Meta
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = BrandAmber,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.completed) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (lineTotal > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (item.completed) BrandGreen.copy(alpha = 0.12f) else aisleTint.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "₹${formatGroceryNumber(lineTotal)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (item.completed) BrandGreen else aisleTint,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    item.price?.let { unitPrice ->
                        Text(
                            text = "₹${formatGroceryNumber(unitPrice)}/$unitShort",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = "Tap to edit or add price",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
        }

        // Inline - / qty / + Stepper Pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (item.completed) 0.30f else 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDecrement)
                        .testTag("grocery_qty_minus_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease quantity",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = item.quantity.ifBlank { "1 pc" },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (item.completed) 0.55f else 1f),
                    maxLines = 1,
                    modifier = Modifier
                        .widthIn(min = 38.dp)
                        .padding(horizontal = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onIncrement)
                        .testTag("grocery_qty_plus_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase quantity",
                        tint = aisleTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GroceryEmptyStateCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String?,
    onSecondaryClick: (() -> Unit)?
) {
    val primary = MaterialTheme.colorScheme.primary
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(BrandGreen.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingBag,
                    contentDescription = null,
                    tint = BrandGreen,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Button(
                    onClick = onPrimaryClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primary),
                    modifier = Modifier.heightIn(min = 46.dp)
                ) {
                    Text(primaryLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text(secondaryLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
