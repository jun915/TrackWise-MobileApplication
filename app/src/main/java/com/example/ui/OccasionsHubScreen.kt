package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.BirthdayEntity
import com.example.ui.theme.BackgroundPresets
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet

private enum class OccasionTypeFilter(val label: String) {
    ALL("All"),
    BIRTHDAYS("Birthdays"),
    ANNIVERSARIES("Anniversaries"),
    EVENTS("Events"),
    HOLIDAYS("Holidays"),
    COUNT_UP("Count-Up")
}

private data class EnrichedOccasion(
    val entity: BirthdayEntity,
    val info: OccasionCountdownInfo,
    val prepTasks: List<OccasionPrepTask>
)

@Composable
fun OccasionsHubScreen(viewModel: TrackWiseViewModel) {
    val occasions by viewModel.allBirthdays.collectAsState()
    val checklistsMap by viewModel.occasionChecklists.collectAsState()
    val triggeredCategory by viewModel.triggerAddOccasion.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(OccasionTypeFilter.ALL) }
    var relationshipFilter by remember { mutableStateOf<OccasionRelationship?>(null) }

    var detailTargetId by remember { mutableStateOf<String?>(null) }
    var wishTargetId by remember { mutableStateOf<String?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingOccasion by remember { mutableStateOf<BirthdayEntity?>(null) }
    var editorPrefillTemplate by remember { mutableStateOf<OccasionQuickTemplate?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<BirthdayEntity?>(null) }

    val collapsedBuckets = remember { mutableStateMapOf<OccasionTimelineBucket, Boolean>() }

    // Respond to Workspace FAB or Home Screen Widget "+ Occasion" trigger
    LaunchedEffect(triggeredCategory) {
        triggeredCategory?.let { rawCat ->
            val mappedType = OccasionType.fromRaw(rawCat)
            editorPrefillTemplate = OccasionQuickTemplates.firstOrNull { it.type == mappedType }
                ?: OccasionQuickTemplates.first()
            editingOccasion = null
            showEditorSheet = true
            viewModel.clearTriggerAddOccasion()
        }
    }

    val enrichedAll = remember(occasions, checklistsMap) {
        occasions.map { entity ->
            EnrichedOccasion(
                entity = entity,
                info = computeOccasionCountdownInfo(entity),
                prepTasks = checklistsMap[entity.id].orEmpty()
            )
        }
    }

    // Nearest upcoming countdown occasion for Spotlight Hero (falls back to first count-up if only count-ups exist)
    val spotlightOccasion = remember(enrichedAll) {
        enrichedAll
            .filter { !it.info.isCountUp }
            .sortedWith(compareBy<EnrichedOccasion> { it.info.daysValue }.thenByDescending { it.entity.isPinned })
            .firstOrNull()
            ?: enrichedAll.firstOrNull()
    }

    val upcomingCount = remember(enrichedAll) { enrichedAll.count { !it.info.isCountUp } }
    val thisMonthCount = remember(enrichedAll) { enrichedAll.count { !it.info.isCountUp && it.info.daysValue <= 30 } }
    val countUpCount = remember(enrichedAll) { enrichedAll.count { it.info.isCountUp } }

    val filteredOccasions = remember(enrichedAll, searchQuery, typeFilter, relationshipFilter) {
        val q = searchQuery.trim().lowercase()
        enrichedAll.filter { item ->
            val matchesQuery = q.isBlank() ||
                item.entity.name.lowercase().contains(q) ||
                item.info.parsedCategory.type.label.lowercase().contains(q) ||
                item.info.parsedCategory.relationship.label.lowercase().contains(q) ||
                (item.entity.giftIdea?.lowercase()?.contains(q) == true)

            val matchesType = when (typeFilter) {
                OccasionTypeFilter.ALL -> true
                OccasionTypeFilter.BIRTHDAYS -> item.info.parsedCategory.type == OccasionType.BIRTHDAY
                OccasionTypeFilter.ANNIVERSARIES -> item.info.parsedCategory.type == OccasionType.ANNIVERSARY
                OccasionTypeFilter.EVENTS -> item.info.parsedCategory.type == OccasionType.EVENT || item.info.parsedCategory.type == OccasionType.CUSTOM
                OccasionTypeFilter.HOLIDAYS -> item.info.parsedCategory.type == OccasionType.HOLIDAY
                OccasionTypeFilter.COUNT_UP -> item.info.isCountUp
            }

            val matchesRelation = relationshipFilter == null ||
                item.info.parsedCategory.relationship == relationshipFilter

            matchesQuery && matchesType && matchesRelation
        }
    }

    val groupedTimeline = remember(filteredOccasions) {
        val grouped = filteredOccasions.groupBy { it.info.bucket }
        OccasionTimelineBucket.entries.mapNotNull { bucket ->
            val itemsInBucket = grouped[bucket].orEmpty()
            if (itemsInBucket.isEmpty()) {
                null
            } else {
                val sorted = if (bucket == OccasionTimelineBucket.COUNT_UP) {
                    itemsInBucket.sortedByDescending { it.info.daysValue }
                } else {
                    itemsInBucket.sortedBy { it.info.daysValue }
                }
                bucket to sorted
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Next-Up Spotlight Hero Card
        if (spotlightOccasion != null) {
            OccasionSpotlightHeroCard(
                item = spotlightOccasion,
                upcomingCount = upcomingCount,
                thisMonthCount = thisMonthCount,
                countUpCount = countUpCount,
                onOpenDetails = { detailTargetId = spotlightOccasion.entity.id },
                onSendWish = { wishTargetId = spotlightOccasion.entity.id },
                onAddNew = {
                    editingOccasion = null
                    editorPrefillTemplate = OccasionQuickTemplates.first()
                    showEditorSheet = true
                }
            )
        }

        // 2. One-Tap Quick Templates Strip
        OccasionQuickTemplatesStrip(
            onSelectTemplate = { tpl ->
                editingOccasion = null
                editorPrefillTemplate = tpl
                showEditorSheet = true
            }
        )

        // 3. Search & Smart Filters (shown when there is at least 1 occasion)
        if (occasions.isNotEmpty()) {
            OccasionSearchAndFilterBar(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                selectedTypeFilter = typeFilter,
                onSelectTypeFilter = { typeFilter = it },
                selectedRelationship = relationshipFilter,
                onSelectRelationship = { relationshipFilter = if (relationshipFilter == it) null else it }
            )
        }

        // 4. Timeline Sections OR Empty State
        if (occasions.isEmpty()) {
            OccasionEmptyStateCard(
                isFilterEmpty = false,
                onClearFilters = {},
                onSelectTemplate = { tpl ->
                    editingOccasion = null
                    editorPrefillTemplate = tpl
                    showEditorSheet = true
                }
            )
        } else if (groupedTimeline.isEmpty()) {
            OccasionEmptyStateCard(
                isFilterEmpty = true,
                onClearFilters = {
                    searchQuery = ""
                    typeFilter = OccasionTypeFilter.ALL
                    relationshipFilter = null
                },
                onSelectTemplate = { tpl ->
                    editingOccasion = null
                    editorPrefillTemplate = tpl
                    showEditorSheet = true
                }
            )
        } else {
            groupedTimeline.forEach { (bucket, itemsInBucket) ->
                val isCollapsed = collapsedBuckets[bucket] == true
                OccasionTimelineSection(
                    bucket = bucket,
                    items = itemsInBucket,
                    isCollapsed = isCollapsed,
                    onToggleCollapse = { collapsedBuckets[bucket] = !isCollapsed },
                    onCardClick = { detailTargetId = it.entity.id }
                )
            }
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---
    val activeDetail = remember(detailTargetId, enrichedAll) {
        detailTargetId?.let { id -> enrichedAll.firstOrNull { it.entity.id == id } }
    }
    if (activeDetail != null) {
        OccasionDetailSheet(
            entity = activeDetail.entity,
            info = activeDetail.info,
            prepTasks = activeDetail.prepTasks,
            onDismiss = { detailTargetId = null },
            onSendWish = {
                wishTargetId = activeDetail.entity.id
            },
            onTogglePin = {
                viewModel.togglePinBirthday(activeDetail.entity.id)
            },
            onEdit = {
                detailTargetId = null
                editorPrefillTemplate = null
                editingOccasion = activeDetail.entity
                showEditorSheet = true
            },
            onDeleteRequest = {
                deleteConfirmTarget = activeDetail.entity
            },
            onAddPrepTask = { title ->
                viewModel.addOccasionPrepTask(activeDetail.entity.id, title)
            },
            onTogglePrepTask = { taskId ->
                viewModel.toggleOccasionPrepTask(activeDetail.entity.id, taskId)
            },
            onDeletePrepTask = { taskId ->
                viewModel.deleteOccasionPrepTask(activeDetail.entity.id, taskId)
            },
            onAddStarterPrepTasks = {
                viewModel.addStarterOccasionPrepTasks(
                    activeDetail.entity.id,
                    activeDetail.info.parsedCategory.type
                )
            }
        )
    }

    val activeWish = remember(wishTargetId, enrichedAll) {
        wishTargetId?.let { id -> enrichedAll.firstOrNull { it.entity.id == id } }
    }
    if (activeWish != null) {
        OccasionWishSheet(
            entity = activeWish.entity,
            info = activeWish.info,
            onDismiss = { wishTargetId = null }
        )
    }

    if (showEditorSheet) {
        val currentEdit = editingOccasion
        OccasionEditorSheet(
            existingOccasion = currentEdit,
            prefillTemplate = editorPrefillTemplate,
            onDismiss = {
                showEditorSheet = false
                editingOccasion = null
                editorPrefillTemplate = null
            },
            onSave = { savedEntity ->
                if (currentEdit != null) {
                    viewModel.updateBirthday(savedEntity)
                } else {
                    viewModel.addBirthday(
                        name = savedEntity.name,
                        date = savedEntity.date,
                        giftIdea = savedEntity.giftIdea,
                        category = savedEntity.category,
                        remindMe = savedEntity.remindMe,
                        reminderDate = savedEntity.reminderDate,
                        reminderTime = savedEntity.reminderTime ?: "09:00",
                        customBgImage = savedEntity.customBgImage,
                        customTextColor = savedEntity.customTextColor,
                        customFontStyle = savedEntity.customFontStyle,
                        reminderOptions = savedEntity.reminderOptions,
                        repeatPattern = savedEntity.repeatPattern,
                        countingMode = savedEntity.countingMode,
                        customIcon = savedEntity.customIcon
                    )
                }
                showEditorSheet = false
                editingOccasion = null
                editorPrefillTemplate = null
            },
            onRequestDelete = currentEdit?.let { target ->
                {
                    showEditorSheet = false
                    editingOccasion = null
                    deleteConfirmTarget = target
                }
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Occasion", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.name}\" and its reminders from your Occasions Hub?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBirthday(target.id)
                        if (detailTargetId == target.id) detailTargetId = null
                        if (wishTargetId == target.id) wishTargetId = null
                        deleteConfirmTarget = null
                    },
                    modifier = Modifier.testTag("occasion_delete_confirm_btn")
                ) {
                    Text("Delete", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun OccasionSpotlightHeroCard(
    item: EnrichedOccasion,
    upcomingCount: Int,
    thisMonthCount: Int,
    countUpCount: Int,
    onOpenDetails: () -> Unit,
    onSendWish: () -> Unit,
    onAddNew: () -> Unit
) {
    val entity = item.entity
    val info = item.info
    val type = info.parsedCategory.type
    val theme = resolveOccasionTheme(entity.customBgImage, type)
    val scenicUrl = entity.customBgImage?.takeIf { isScenicImageUrl(it) }
    val fontFamily = resolveOccasionFontFamily(entity.customFontStyle)
    val donePrep = item.prepTasks.count { it.isDone }

    Card(
        shape = RoundedCornerShape(26.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("occasion_spotlight_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(theme.colors))
        ) {
            if (scenicUrl != null) {
                AsyncImage(
                    model = BackgroundPresets.getOptimizedUnsplashUrl(scenicUrl, width = 900),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Row: Spotlight Label + Quick Add Icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.20f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (info.isToday) Icons.Rounded.Celebration else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    info.isToday -> "CELEBRATING TODAY"
                                    info.isCountUp -> "FEATURED MILESTONE"
                                    else -> "NEXT UP SPOTLIGHT"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        onClick = onAddNew,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("occasion_hero_add_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add occasion",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Main Content: Title & Metadata on Left + Bold Countdown Badge on Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entity.name,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = fontFamily,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            HeroPillTag(text = info.formattedDate)
                            HeroPillTag(text = info.parsedCategory.relationship.label)
                            info.milestoneBadge?.let { HeroPillTag(text = it, emphasized = true) }
                        }
                    }

                    // Big Countdown Pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (info.isToday) "🎉" else info.daysValue.toString(),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                lineHeight = 30.sp
                            )
                            Text(
                                text = when {
                                    info.isToday -> "TODAY"
                                    info.isCountUp -> if (info.daysValue == 1) "DAY AGO" else "DAYS AGO"
                                    else -> if (info.daysValue == 1) "DAY LEFT" else "DAYS LEFT"
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                // Gift / Prep Readiness Line if present
                if (!entity.giftIdea.isNullOrBlank() || item.prepTasks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (item.prepTasks.isNotEmpty()) Icons.Rounded.Checklist else Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        val readinessText = buildString {
                            if (item.prepTasks.isNotEmpty()) {
                                append("Prep $donePrep/${item.prepTasks.size} ready")
                            }
                            if (!entity.giftIdea.isNullOrBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("Gift: ${entity.giftIdea}")
                            }
                        }
                        Text(
                            text = readinessText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Bottom Action Row: Send Wish + Open Details + Compact Metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onSendWish,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("occasion_hero_send_wish_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Send wish",
                                tint = theme.colors.first(),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Send Wish",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = theme.colors.first()
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenDetails,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("occasion_hero_details_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = "Prep and details",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Prep & Details",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Compact Hub Stats Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$upcomingCount Upcoming • $thisMonthCount Within 30d • $countUpCount Count-Up",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.84f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPillTag(text: String, emphasized: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (emphasized) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.20f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = if (emphasized) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun OccasionQuickTemplatesStrip(
    onSelectTemplate: (OccasionQuickTemplate) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = "Quick Add Templates",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OccasionQuickTemplates.forEach { tpl ->
                Surface(
                    onClick = { onSelectTemplate(tpl) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tpl.type.tint.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("occasion_template_${tpl.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(tpl.type.tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (tpl.countingMode == "Count Up") Icons.Rounded.Schedule else tpl.type.icon,
                                contentDescription = tpl.label,
                                tint = tpl.type.tint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = tpl.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = tpl.subtitle,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun OccasionSearchAndFilterBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedTypeFilter: OccasionTypeFilter,
    onSelectTypeFilter: (OccasionTypeFilter) -> Unit,
    selectedRelationship: OccasionRelationship?,
    onSelectRelationship: (OccasionRelationship) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    text = "Search people, events, or gift ideas...",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = "Search occasions", tint = primary)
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
                .testTag("occasion_search_input")
        )

        // Occasion Type Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OccasionTypeFilter.entries.forEach { filter ->
                val selected = selectedTypeFilter == filter
                val tint = when (filter) {
                    OccasionTypeFilter.ALL -> primary
                    OccasionTypeFilter.BIRTHDAYS -> BrandRose
                    OccasionTypeFilter.ANNIVERSARIES -> BrandAmber
                    OccasionTypeFilter.EVENTS -> BrandIndigo
                    OccasionTypeFilter.HOLIDAYS -> BrandGreen
                    OccasionTypeFilter.COUNT_UP -> BrandViolet
                }
                Surface(
                    onClick = { onSelectTypeFilter(filter) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) tint else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("occasion_type_filter_${filter.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Relationship Tag Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OccasionRelationship.entries.forEach { rel ->
                val selected = selectedRelationship == rel
                Surface(
                    onClick = { onSelectRelationship(rel) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) rel.tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) rel.tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("occasion_rel_filter_${rel.name.lowercase()}")
                ) {
                    Text(
                        text = rel.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) rel.tint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OccasionTimelineSection(
    bucket: OccasionTimelineBucket,
    items: List<EnrichedOccasion>,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onCardClick: (EnrichedOccasion) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            onClick = onToggleCollapse,
            shape = RoundedCornerShape(14.dp),
            color = bucket.accent.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, bucket.accent.copy(alpha = 0.22f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .testTag("occasion_bucket_header_${bucket.name.lowercase()}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(bucket.accent)
                    )
                    Column {
                        Text(
                            text = bucket.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bucket.subtitle,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bucket.accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = items.size.toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = bucket.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = if (isCollapsed) "Expand section" else "Collapse section",
                        tint = bucket.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { enriched ->
                    OccasionTimelineCard(
                        item = enriched,
                        onClick = { onCardClick(enriched) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OccasionTimelineCard(
    item: EnrichedOccasion,
    onClick: () -> Unit
) {
    val entity = item.entity
    val info = item.info
    val type = info.parsedCategory.type
    val theme = resolveOccasionTheme(entity.customBgImage, type)
    val fontFamily = resolveOccasionFontFamily(entity.customFontStyle)
    val donePrep = item.prepTasks.count { it.isDone }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (info.isToday) 1.6.dp else 1.dp,
            color = if (info.isToday) BrandRose.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("occasion_card_${entity.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Themed Gradient Icon Tile
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Brush.linearGradient(theme.colors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (info.isCountUp) Icons.Rounded.Schedule else type.icon,
                    contentDescription = type.label,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Middle Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (entity.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = BrandAmber,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = entity.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                // Date + Milestone badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = info.formattedDate,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    info.milestoneBadge?.let { badge ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = type.tint.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = type.tint,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Meta badges row: Relationship • Reminder • Gift/Prep
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = info.parsedCategory.relationship.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = info.parsedCategory.relationship.tint
                    )
                    if (entity.remindMe) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Reminder set",
                                tint = BrandGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Alert on",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandGreen
                            )
                        }
                    }
                    if (item.prepTasks.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = "Prep progress",
                                tint = BrandIndigo,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "$donePrep/${item.prepTasks.size}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandIndigo
                            )
                        }
                    } else if (!entity.giftIdea.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Gift idea saved",
                            tint = BrandAmber,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            // Right Countdown Chip
            val badgeTint = when {
                info.isToday -> BrandRose
                info.isCountUp -> BrandViolet
                info.daysValue <= 7 -> BrandAmber
                else -> type.tint
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (info.isToday) badgeTint else badgeTint.copy(alpha = 0.12f),
                border = if (info.isToday) null else BorderStroke(1.dp, badgeTint.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (info.isToday) "🎉" else info.daysValue.toString(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (info.isToday) Color.White else badgeTint,
                        lineHeight = 20.sp
                    )
                    Text(
                        text = when {
                            info.isToday -> "TODAY"
                            info.isCountUp -> "DAYS"
                            else -> if (info.daysValue == 1) "DAY" else "DAYS"
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (info.isToday) Color.White else badgeTint
                    )
                }
            }
        }
    }
}

@Composable
private fun OccasionEmptyStateCard(
    isFilterEmpty: Boolean,
    onClearFilters: () -> Unit,
    onSelectTemplate: (OccasionQuickTemplate) -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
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
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(BrandRose.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Celebration,
                    contentDescription = null,
                    tint = BrandRose,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (isFilterEmpty) "No matching occasions" else "Never miss a special day",
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isFilterEmpty) {
                    "Try clearing your search or switching category filters."
                } else {
                    "Track birthdays with turning ages, anniversaries, upcoming trips, and count-up milestones all in one place."
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isFilterEmpty) {
                Button(
                    onClick = onClearFilters,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("occasion_clear_filters_btn")
                ) {
                    Text("Clear Filters", fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSelectTemplate(OccasionQuickTemplates[0]) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("occasion_empty_add_birthday")
                    ) {
                        Text("Add Birthday", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Button(
                        onClick = { onSelectTemplate(OccasionQuickTemplates[1]) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("occasion_empty_add_anniversary")
                    ) {
                        Text("Anniversary", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
