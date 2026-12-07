package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.NoteEntity
import com.example.data.NotebookEntity
import com.example.ui.theme.*
import kotlinx.coroutines.delay

private enum class NoteFilterTab(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    REMINDERS("Reminders"),
    CHECKLISTS("Checklists")
}

private enum class NoteSortMode(val label: String) {
    UPDATED("Recently Updated"),
    CREATED("Newest Created"),
    TITLE("Title A–Z"),
    COLOR("By Color")
}

@Composable
fun NotesScreen(
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        viewModel.ensureDefaultNotebookSeeded()
    }

    val notebooks by viewModel.allNotebooks.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()
    val selectedNotebook by viewModel.selectedNotebook.collectAsState()
    val activeNoteToEdit by viewModel.activeNoteToEdit.collectAsState()
    val showTemplatePicker by viewModel.showNoteTemplatePicker.collectAsState()

    if (activeNoteToEdit != null) {
        NoteEditorScreen(
            note = activeNoteToEdit!!,
            notebooks = notebooks,
            onAutoSave = { updatedNote ->
                viewModel.saveNoteSilently(updatedNote)
            },
            onSaveAndClose = { updatedNote ->
                viewModel.updateNote(updatedNote)
                viewModel.closeNoteEditor()
            },
            onMoveToNotebook = { noteToMove, targetNbId ->
                viewModel.moveNoteToNotebook(noteToMove, targetNbId)
            },
            onDuplicate = { noteToDup ->
                viewModel.duplicateNote(noteToDup)
            },
            onDelete = {
                viewModel.deleteNote(activeNoteToEdit!!.id)
                viewModel.closeNoteEditor()
            },
            onBack = { viewModel.closeNoteEditor() }
        )
    } else if (selectedNotebook != null) {
        NotebookDetailScreen(
            notebook = selectedNotebook!!,
            allNotebooks = notebooks,
            viewModel = viewModel,
            onBack = { viewModel.selectNotebook(null) }
        )
    } else {
        UnifiedNotesHubScreen(
            notebooks = notebooks,
            allNotes = allNotes,
            viewModel = viewModel,
            onNotebookClick = { viewModel.selectNotebook(it) }
        )
    }

    if (showTemplatePicker) {
        NoteTemplatesDialog(
            onSelectTemplate = { tmpl ->
                viewModel.setShowNoteTemplatePicker(false)
                viewModel.quickCreateNote(
                    notebookId = selectedNotebook?.id,
                    initialTitle = tmpl.defaultTitle,
                    initialContent = tmpl.contentBuilder(),
                    cardColor = tmpl.cardColorHex
                )
            },
            onDismiss = { viewModel.setShowNoteTemplatePicker(false) }
        )
    }
}

// ==========================================
// 1. UNIFIED NOTES HUB (Notebooks Strip + All Notes)
// ==========================================

@Composable
private fun UnifiedNotesHubScreen(
    notebooks: List<NotebookEntity>,
    allNotes: List<NoteEntity>,
    viewModel: TrackWiseViewModel,
    onNotebookClick: (NotebookEntity) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val viewMode by viewModel.notesViewMode.collectAsState()
    val showCreateDialogFromVm by viewModel.showCreateNotebookDialog.collectAsState()
    val isSearchFromVm by viewModel.isNotebookSearchActive.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(NoteFilterTab.ALL) }
    var selectedColorFilter by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(NoteSortMode.UPDATED) }
    var showSortMenu by remember { mutableStateOf(false) }

    var localShowCreateNotebook by remember { mutableStateOf(false) }
    var notebookToEdit by remember { mutableStateOf<NotebookEntity?>(null) }
    var notebookToDelete by remember { mutableStateOf<NotebookEntity?>(null) }
    var noteToMove by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice != null) {
            delay(2000)
            copiedNotice = null
        }
    }

    val notebookTitleMap = remember(notebooks) { notebooks.associate { it.id to it.title } }
    val noteCountByNotebook = remember(allNotes) { allNotes.groupingBy { it.notebookId }.eachCount() }

    val filteredNotebooks = remember(notebooks, searchQuery) {
        if (searchQuery.isBlank()) notebooks
        else notebooks.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    val filteredNotes = remember(allNotes, searchQuery, selectedFilter, selectedColorFilter, sortMode) {
        applyNoteFilterAndSort(
            notes = allNotes,
            searchQuery = searchQuery,
            filter = selectedFilter,
            colorHexFilter = selectedColorFilter,
            sortMode = sortMode
        )
    }

    val pinnedCount = remember(allNotes) { allNotes.count { it.isPinned } }
    val reminderCount = remember(allNotes) { allNotes.count { !it.reminderDate.isNullOrBlank() } }
    val checklistCount = remember(allNotes) { allNotes.count { hasChecklistItems(it.content) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Search Bar + Quick Actions Header
            item(key = "hub_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search ${allNotes.size} notes & ${notebooks.size} notebooks...",
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty() || isSearchFromVm) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    viewModel.setNotebookSearchActive(false)
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = BrandViolet,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_hub_search_input")
                    )

                    // Quick-Capture + Templates + Sort + Grid/List Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.quickCreateNote() },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("notes_quick_add_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Quick Note", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = { viewModel.setShowNoteTemplatePicker(true) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("notes_templates_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Templates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Sort Dropdown
                        Box {
                            Surface(
                                onClick = { showSortMenu = true },
                                shape = RoundedCornerShape(11.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(40.dp).testTag("notes_sort_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Default.Sort,
                                        contentDescription = "Sort Notes",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                NoteSortMode.values().forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                mode.label,
                                                fontWeight = if (sortMode == mode) FontWeight.Bold else FontWeight.Normal,
                                                color = if (sortMode == mode) BrandViolet else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            sortMode = mode
                                            showSortMenu = false
                                        },
                                        trailingIcon = if (sortMode == mode) {
                                            { Icon(Icons.Default.Check, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }
                        }

                        // Grid / List Toggle
                        Surface(
                            onClick = { viewModel.setNotesViewMode(if (viewMode == "grid") "list" else "grid") },
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(40.dp).testTag("notes_layout_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (viewMode == "grid") Icons.Default.ViewAgenda else Icons.Default.GridView,
                                    contentDescription = if (viewMode == "grid") "Switch to List View" else "Switch to Grid View",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Tactile Notebooks Strip
            item(key = "notebooks_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Notebooks",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = BrandViolet.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${notebooks.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandViolet,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = { localShowCreateNotebook = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("notes_new_notebook_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("New Notebook", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(filteredNotebooks, key = { it.id }) { notebook ->
                            var menuExpanded by remember { mutableStateOf(false) }
                            Box {
                                CompactNotebookCoverCard(
                                    notebook = notebook,
                                    noteCount = noteCountByNotebook[notebook.id] ?: 0,
                                    onClick = { onNotebookClick(notebook) },
                                    onLongClick = { menuExpanded = true }
                                )
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Open Notebook") },
                                        onClick = {
                                            menuExpanded = false
                                            onNotebookClick(notebook)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Book, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New Note Here") },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.quickCreateNote(notebookId = notebook.id)
                                        },
                                        leadingIcon = { Icon(Icons.Default.NoteAdd, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Title & Cover") },
                                        onClick = {
                                            menuExpanded = false
                                            notebookToEdit = notebook
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Notebook", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            notebookToDelete = notebook
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "add_notebook_tile") {
                            Surface(
                                onClick = { localShowCreateNotebook = true },
                                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.5.dp, BrandViolet.copy(alpha = 0.35f)),
                                modifier = Modifier.width(96.dp).height(132.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(BrandViolet.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Create Notebook", tint = BrandViolet)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "New Book",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandViolet,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Smart Filter Chips + Color Dots Strip
            item(key = "filter_strip") {
                NoteFilterAndColorStrip(
                    totalCount = allNotes.size,
                    pinnedCount = pinnedCount,
                    reminderCount = reminderCount,
                    checklistCount = checklistCount,
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it },
                    selectedColorHex = selectedColorFilter,
                    onSelectColorHex = { selectedColorFilter = it }
                )
            }

            // Section Title for Recent / All Notes
            item(key = "notes_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "Matching Notes (${filteredNotes.size})"
                            selectedFilter != NoteFilterTab.ALL -> "${selectedFilter.label} Notes (${filteredNotes.size})"
                            else -> "All Notes (${filteredNotes.size})"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = sortMode.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. Notes Feed (Grid or List)
            if (filteredNotes.isEmpty()) {
                item(key = "empty_notes_hub") {
                    NotesEmptyStateCard(
                        title = if (searchQuery.isNotBlank() || selectedFilter != NoteFilterTab.ALL || selectedColorFilter != null)
                            "No matching notes"
                        else "Your studio is ready",
                        subtitle = if (searchQuery.isNotBlank() || selectedFilter != NoteFilterTab.ALL || selectedColorFilter != null)
                            "Try clearing filters or search keywords to see all your notes."
                        else "Capture a quick note or pick a structured template to begin.",
                        primaryActionLabel = if (searchQuery.isNotBlank() || selectedFilter != NoteFilterTab.ALL || selectedColorFilter != null)
                            "Reset Filters"
                        else "Create First Note",
                        onPrimaryAction = {
                            if (searchQuery.isNotBlank() || selectedFilter != NoteFilterTab.ALL || selectedColorFilter != null) {
                                searchQuery = ""
                                selectedFilter = NoteFilterTab.ALL
                                selectedColorFilter = null
                            } else {
                                viewModel.quickCreateNote()
                            }
                        }
                    )
                }
            } else if (viewMode == "grid") {
                val rows = filteredNotes.chunked(2)
                items(rows, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { note ->
                            Box(modifier = Modifier.weight(1f)) {
                                EditorialNoteCard(
                                    note = note,
                                    notebookTitle = notebookTitleMap[note.notebookId],
                                    isGridMode = true,
                                    hasMultipleNotebooks = notebooks.size > 1,
                                    onClick = { viewModel.openNoteToEdit(note) },
                                    onTogglePin = { viewModel.updateNote(note.copy(isPinned = !note.isPinned)) },
                                    onMoveRequest = { noteToMove = note },
                                    onDuplicate = { viewModel.duplicateNote(note) },
                                    onCopyClean = {
                                        clipboardManager.setText(AnnotatedString(convertNoteToCleanPlainText(note.title, note.content)))
                                        copiedNotice = "Copied \"${note.title.ifBlank { "Untitled" }}\""
                                    },
                                    onShare = { shareNoteAsCleanText(context, note.title, note.content) },
                                    onDeleteRequest = { noteToDelete = note }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    EditorialNoteCard(
                        note = note,
                        notebookTitle = notebookTitleMap[note.notebookId],
                        isGridMode = false,
                        hasMultipleNotebooks = notebooks.size > 1,
                        onClick = { viewModel.openNoteToEdit(note) },
                        onTogglePin = { viewModel.updateNote(note.copy(isPinned = !note.isPinned)) },
                        onMoveRequest = { noteToMove = note },
                        onDuplicate = { viewModel.duplicateNote(note) },
                        onCopyClean = {
                            clipboardManager.setText(AnnotatedString(convertNoteToCleanPlainText(note.title, note.content)))
                            copiedNotice = "Copied \"${note.title.ifBlank { "Untitled" }}\""
                        },
                        onShare = { shareNoteAsCleanText(context, note.title, note.content) },
                        onDeleteRequest = { noteToDelete = note }
                    )
                }
            }

            item(key = "hub_bottom_spacer") {
                Spacer(modifier = Modifier.height(88.dp))
            }
        }

        // Subtle copied banner
        AnimatedVisibility(
            visible = copiedNotice != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BrandViolet,
                shadowElevation = 6.dp
            ) {
                Text(
                    text = copiedNotice ?: "",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }

    // Dialogs
    if (showCreateDialogFromVm || localShowCreateNotebook || notebookToEdit != null) {
        NotebookDialog(
            initialNotebook = notebookToEdit,
            onDismiss = {
                localShowCreateNotebook = false
                viewModel.setShowCreateNotebookDialog(false)
                notebookToEdit = null
            },
            onConfirm = { title, preset, customUri ->
                if (notebookToEdit != null) {
                    viewModel.updateNotebook(notebookToEdit!!.copy(title = title, coverPreset = preset, customCoverUri = customUri))
                } else {
                    viewModel.createNotebook(title, preset, customCoverUri = customUri)
                }
                localShowCreateNotebook = false
                viewModel.setShowCreateNotebookDialog(false)
                notebookToEdit = null
            }
        )
    }

    if (notebookToDelete != null) {
        val target = notebookToDelete!!
        AlertDialog(
            onDismissRequest = { notebookToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Notebook?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${target.title}\" and all its notes? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteNotebook(target.id)
                        notebookToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { notebookToDelete = null }) { Text("Cancel") } }
        )
    }

    if (noteToMove != null) {
        val target = noteToMove!!
        MoveNoteToNotebookDialog(
            notebooks = notebooks,
            currentNotebookId = target.notebookId,
            onSelectNotebook = { newNbId ->
                viewModel.moveNoteToNotebook(target, newNbId)
                noteToMove = null
            },
            onDismiss = { noteToMove = null }
        )
    }

    if (noteToDelete != null) {
        val target = noteToDelete!!
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Note?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${target.title.ifBlank { "this note" }}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteNote(target.id)
                        noteToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { noteToDelete = null }) { Text("Cancel") } }
        )
    }
}

// ==========================================
// 2. FOCUSED NOTEBOOK DETAIL VIEW
// ==========================================

@Composable
fun NotebookDetailScreen(
    notebook: NotebookEntity,
    allNotebooks: List<NotebookEntity>,
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val notes by viewModel.notesForSelectedNotebook.collectAsState()
    val viewMode by viewModel.notesViewMode.collectAsState()
    val isSearchFromVm by viewModel.isNoteSearchActive.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(NoteFilterTab.ALL) }
    var selectedColorFilter by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(NoteSortMode.UPDATED) }
    var showSortMenu by remember { mutableStateOf(false) }

    var showEditCoverDialog by remember { mutableStateOf(false) }
    var noteToMove by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    BackHandler { onBack() }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice != null) {
            delay(2000)
            copiedNotice = null
        }
    }

    val filteredNotes = remember(notes, searchQuery, selectedFilter, selectedColorFilter, sortMode) {
        applyNoteFilterAndSort(notes, searchQuery, selectedFilter, selectedColorFilter, sortMode)
    }

    val pinnedCount = remember(notes) { notes.count { it.isPinned } }
    val reminderCount = remember(notes) { notes.count { !it.reminderDate.isNullOrBlank() } }
    val checklistCount = remember(notes) { notes.count { hasChecklistItems(it.content) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Notebook Hero Banner
            item(key = "nb_hero") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp, 64.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp))
                                .clickable { showEditCoverDialog = true }
                        ) {
                            if (!notebook.customCoverUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = notebook.customCoverUri,
                                    contentDescription = notebook.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                AbstractCanvasCover(preset = notebook.coverPreset)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(5.dp)
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .align(Alignment.CenterStart)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notebook.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${notes.size} ${if (notes.size == 1) "note" else "notes"} · $pinnedCount pinned",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { viewModel.quickCreateNote(notebookId = notebook.id) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = BrandViolet
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("New Note", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                                Surface(
                                    onClick = { showEditCoverDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        "Edit Cover",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.Close, contentDescription = "Back to All Notes")
                        }
                    }
                }
            }

            // Search + Sort + Grid/List Controls
            item(key = "nb_search_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search in ${notebook.title}...", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (searchQuery.isNotEmpty() || isSearchFromVm) {
                            {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    viewModel.setNoteSearchActive(false)
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Box {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Default.Sort, contentDescription = "Sort Notes", modifier = Modifier.size(20.dp))
                            }
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            NoteSortMode.values().forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            mode.label,
                                            fontWeight = if (sortMode == mode) FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortMode == mode) BrandViolet else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        sortMode = mode
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { viewModel.setNotesViewMode(if (viewMode == "grid") "list" else "grid") },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (viewMode == "grid") Icons.Default.ViewAgenda else Icons.Default.GridView,
                                contentDescription = "Toggle Layout",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Filter & Color Strip
            item(key = "nb_filters") {
                NoteFilterAndColorStrip(
                    totalCount = notes.size,
                    pinnedCount = pinnedCount,
                    reminderCount = reminderCount,
                    checklistCount = checklistCount,
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it },
                    selectedColorHex = selectedColorFilter,
                    onSelectColorHex = { selectedColorFilter = it }
                )
            }

            if (filteredNotes.isEmpty()) {
                item(key = "nb_empty") {
                    NotesEmptyStateCard(
                        title = "No notes in ${notebook.title}",
                        subtitle = "Create a new note or start from a template inside this notebook.",
                        primaryActionLabel = "New Note",
                        onPrimaryAction = { viewModel.quickCreateNote(notebookId = notebook.id) }
                    )
                }
            } else if (viewMode == "grid") {
                val rows = filteredNotes.chunked(2)
                items(rows, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { note ->
                            Box(modifier = Modifier.weight(1f)) {
                                EditorialNoteCard(
                                    note = note,
                                    notebookTitle = null,
                                    isGridMode = true,
                                    hasMultipleNotebooks = allNotebooks.size > 1,
                                    onClick = { viewModel.openNoteToEdit(note) },
                                    onTogglePin = { viewModel.updateNote(note.copy(isPinned = !note.isPinned)) },
                                    onMoveRequest = { noteToMove = note },
                                    onDuplicate = { viewModel.duplicateNote(note) },
                                    onCopyClean = {
                                        clipboardManager.setText(AnnotatedString(convertNoteToCleanPlainText(note.title, note.content)))
                                        copiedNotice = "Copied clean text"
                                    },
                                    onShare = { shareNoteAsCleanText(context, note.title, note.content) },
                                    onDeleteRequest = { noteToDelete = note }
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    EditorialNoteCard(
                        note = note,
                        notebookTitle = null,
                        isGridMode = false,
                        hasMultipleNotebooks = allNotebooks.size > 1,
                        onClick = { viewModel.openNoteToEdit(note) },
                        onTogglePin = { viewModel.updateNote(note.copy(isPinned = !note.isPinned)) },
                        onMoveRequest = { noteToMove = note },
                        onDuplicate = { viewModel.duplicateNote(note) },
                        onCopyClean = {
                            clipboardManager.setText(AnnotatedString(convertNoteToCleanPlainText(note.title, note.content)))
                            copiedNotice = "Copied clean text"
                        },
                        onShare = { shareNoteAsCleanText(context, note.title, note.content) },
                        onDeleteRequest = { noteToDelete = note }
                    )
                }
            }

            item(key = "nb_bottom_spacer") {
                Spacer(modifier = Modifier.height(88.dp))
            }
        }

        AnimatedVisibility(
            visible = copiedNotice != null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        ) {
            Surface(shape = RoundedCornerShape(14.dp), color = BrandViolet, shadowElevation = 6.dp) {
                Text(
                    text = copiedNotice ?: "",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }

    if (showEditCoverDialog) {
        NotebookDialog(
            initialNotebook = notebook,
            onDismiss = { showEditCoverDialog = false },
            onConfirm = { newTitle, newPreset, newCustomUri ->
                viewModel.updateNotebook(notebook.copy(title = newTitle, coverPreset = newPreset, customCoverUri = newCustomUri))
                showEditCoverDialog = false
            }
        )
    }

    if (noteToMove != null) {
        val target = noteToMove!!
        MoveNoteToNotebookDialog(
            notebooks = allNotebooks,
            currentNotebookId = target.notebookId,
            onSelectNotebook = { newNbId ->
                viewModel.moveNoteToNotebook(target, newNbId)
                noteToMove = null
            },
            onDismiss = { noteToMove = null }
        )
    }

    if (noteToDelete != null) {
        val target = noteToDelete!!
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Note?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${target.title.ifBlank { "this note" }}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteNote(target.id)
                        noteToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { noteToDelete = null }) { Text("Cancel") } }
        )
    }
}

// ==========================================
// 3. EDITORIAL NOTE CARD & FILTER STRIP
// ==========================================

private fun applyNoteFilterAndSort(
    notes: List<NoteEntity>,
    searchQuery: String,
    filter: NoteFilterTab,
    colorHexFilter: String?,
    sortMode: NoteSortMode
): List<NoteEntity> {
    val filtered = notes.filter { note ->
        val matchesSearch = searchQuery.isBlank() ||
            note.title.contains(searchQuery, ignoreCase = true) ||
            note.content.contains(searchQuery, ignoreCase = true)

        val matchesTab = when (filter) {
            NoteFilterTab.ALL -> true
            NoteFilterTab.PINNED -> note.isPinned
            NoteFilterTab.REMINDERS -> !note.reminderDate.isNullOrBlank()
            NoteFilterTab.CHECKLISTS -> hasChecklistItems(note.content)
        }

        val matchesColor = colorHexFilter == null || note.cardColor.equals(colorHexFilter, ignoreCase = true)
        matchesSearch && matchesTab && matchesColor
    }

    return when (sortMode) {
        NoteSortMode.UPDATED -> filtered.sortedWith(
            compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt }
        )
        NoteSortMode.CREATED -> filtered.sortedWith(
            compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.createdAt }
        )
        NoteSortMode.TITLE -> filtered.sortedWith(
            compareByDescending<NoteEntity> { it.isPinned }.thenBy { it.title.ifBlank { "zzz" }.lowercase() }
        )
        NoteSortMode.COLOR -> filtered.sortedWith(
            compareByDescending<NoteEntity> { it.isPinned }.thenBy { it.cardColor }.thenByDescending { it.updatedAt }
        )
    }
}

@Composable
private fun NoteFilterAndColorStrip(
    totalCount: Int,
    pinnedCount: Int,
    reminderCount: Int,
    checklistCount: Int,
    selectedFilter: NoteFilterTab,
    onSelectFilter: (NoteFilterTab) -> Unit,
    selectedColorHex: String?,
    onSelectColorHex: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val counts = mapOf(
                NoteFilterTab.ALL to totalCount,
                NoteFilterTab.PINNED to pinnedCount,
                NoteFilterTab.REMINDERS to reminderCount,
                NoteFilterTab.CHECKLISTS to checklistCount
            )
            NoteFilterTab.values().forEach { tab ->
                val selected = selectedFilter == tab
                val count = counts[tab] ?: 0
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(tab) },
                    label = {
                        Text(
                            text = if (count > 0 && tab != NoteFilterTab.ALL) "${tab.label} ($count)" else tab.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = when (tab) {
                        NoteFilterTab.PINNED -> {
                            { Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        }
                        NoteFilterTab.REMINDERS -> {
                            { Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        }
                        NoteFilterTab.CHECKLISTS -> {
                            { Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        }
                        else -> null
                    },
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        // Color Dot Filter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onSelectColorHex(null) },
                shape = RoundedCornerShape(99.dp),
                color = if (selectedColorHex == null) BrandViolet.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = if (selectedColorHex == null) BorderStroke(1.2.dp, BrandViolet) else null
            ) {
                Text(
                    text = "All Colors",
                    fontSize = 11.sp,
                    fontWeight = if (selectedColorHex == null) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedColorHex == null) BrandViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            NOTE_COLOR_OPTIONS.forEach { opt ->
                val isSelected = selectedColorHex.equals(opt.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(opt.pastelColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.2.dp,
                            color = if (isSelected) opt.accentColor else opt.accentColor.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColorHex(if (isSelected) null else opt.hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = opt.name, tint = opt.accentColor, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorialNoteCard(
    note: NoteEntity,
    notebookTitle: String?,
    isGridMode: Boolean,
    hasMultipleNotebooks: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveRequest: () -> Unit,
    onDuplicate: () -> Unit,
    onCopyClean: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f || isSystemInDarkTheme()
    val colors = resolveNoteThemeColors(note.cardColor, isDark, MaterialTheme.colorScheme.surface)
    val stats = remember(note.title, note.content) { computeNoteStats(note.title, note.content) }
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardTint,
        border = BorderStroke(
            width = if (note.isPinned) 1.5.dp else 1.dp,
            color = if (note.isPinned) colors.accentBar.copy(alpha = 0.7f) else colors.borderTint
        ),
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showMenu = true }
            )
            .testTag("note_card_${note.id}")
    ) {
        if (isGridMode) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top editorial color accent strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.5.dp)
                        .background(colors.accentBar)
                )
                EditorialNoteCardContent(
                    note = note,
                    notebookTitle = notebookTitle,
                    colors = colors,
                    stats = stats,
                    isDark = isDark,
                    maxPreviewLines = 4,
                    hasMultipleNotebooks = hasMultipleNotebooks,
                    showMenu = showMenu,
                    onMenuChange = { showMenu = it },
                    onEdit = onClick,
                    onTogglePin = onTogglePin,
                    onMoveRequest = onMoveRequest,
                    onDuplicate = onDuplicate,
                    onCopyClean = onCopyClean,
                    onShare = onShare,
                    onDeleteRequest = onDeleteRequest
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                // Left editorial color accent strip
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(colors.accentBar)
                )
                Box(modifier = Modifier.weight(1f)) {
                    EditorialNoteCardContent(
                        note = note,
                        notebookTitle = notebookTitle,
                        colors = colors,
                        stats = stats,
                        isDark = isDark,
                        maxPreviewLines = 3,
                        hasMultipleNotebooks = hasMultipleNotebooks,
                        showMenu = showMenu,
                        onMenuChange = { showMenu = it },
                        onEdit = onClick,
                        onTogglePin = onTogglePin,
                        onMoveRequest = onMoveRequest,
                        onDuplicate = onDuplicate,
                        onCopyClean = onCopyClean,
                        onShare = onShare,
                        onDeleteRequest = onDeleteRequest
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialNoteCardContent(
    note: NoteEntity,
    notebookTitle: String?,
    colors: ResolvedNoteThemeColors,
    stats: NoteStats,
    isDark: Boolean,
    maxPreviewLines: Int,
    hasMultipleNotebooks: Boolean,
    showMenu: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveRequest: () -> Unit,
    onDuplicate: () -> Unit,
    onCopyClean: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Column(
        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (note.isPinned) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = colors.accentBar,
                        modifier = Modifier.size(13.dp).rotate(-30f)
                    )
                }
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { onMenuChange(true) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Note Actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { onMenuChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Note") },
                        onClick = { onMenuChange(false); onEdit() },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (note.isPinned) "Unpin" else "Pin Note") },
                        onClick = { onMenuChange(false); onTogglePin() },
                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                    )
                    if (hasMultipleNotebooks) {
                        DropdownMenuItem(
                            text = { Text("Move to Notebook") },
                            onClick = { onMenuChange(false); onMoveRequest() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Default.DriveFileMove, contentDescription = null) }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        onClick = { onMenuChange(false); onDuplicate() },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Copy Clean Text") },
                        onClick = { onMenuChange(false); onCopyClean() },
                        leadingIcon = { Icon(Icons.Default.Assignment, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        onClick = { onMenuChange(false); onShare() },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = { onMenuChange(false); onDeleteRequest() },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                    )
                }
            }
        }

        if (note.content.isNotBlank()) {
            Text(
                text = parseMarkdownToAnnotatedString(note.content, isDark, colors.accentBar),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                maxLines = maxPreviewLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 4.dp)
            )
        }

        // Footer badges row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (!notebookTitle.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.chipTint
                    ) {
                        Text(
                            text = notebookTitle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentBar,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .widthIn(max = 82.dp)
                        )
                    }
                }
                if (stats.totalTasks > 0) {
                    val allDone = stats.checkedTasks == stats.totalTasks
                    val badgeColor = if (allDone) Color(0xFF16A34A) else colors.accentBar
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "☑ ${stats.checkedTasks}/${stats.totalTasks}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!note.reminderDate.isNullOrBlank()) {
                    Icon(
                        Icons.Default.Alarm,
                        contentDescription = "Reminder Active",
                        tint = colors.accentBar,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = note.updatedAt.take(10),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NotesEmptyStateCard(
    title: String,
    subtitle: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(BrandViolet.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoStories, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(28.dp))
            }
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onPrimaryAction,
                colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(primaryActionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// 4. TACTILE NOTEBOOK COVER CARD & ART
// ==========================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactNotebookCoverCard(
    notebook: NotebookEntity,
    noteCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(102.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("notebook_cover_${notebook.id}")
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 14.dp, bottomEnd = 14.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
            modifier = Modifier
                .width(102.dp)
                .height(132.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!notebook.customCoverUri.isNullOrBlank()) {
                    AsyncImage(
                        model = notebook.customCoverUri,
                        contentDescription = notebook.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AbstractCanvasCover(preset = notebook.coverPreset)
                }

                // Subtle bottom readability gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )

                // Tactile book spine on left
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(9.dp)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .align(Alignment.CenterStart)
                )

                // Note count pill at top right
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "$noteCount",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Notebook title embossed on bottom cover
                Text(
                    text = notebook.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    lineHeight = 14.sp,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 13.dp, end = 6.dp, bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
fun AbstractCanvasCover(preset: String) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (preset) {
            "preset_2" -> {
                drawRect(Color(0xFFE53935))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.3f); lineTo(w, 0f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path1, Color(0xFFFB8C00))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.75f); lineTo(w, h * 0.4f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path2, Color(0xFF3949AB))
            }
            "preset_3" -> {
                drawRect(Color(0xFF1A237E))
                val path1 = Path().apply {
                    moveTo(0f, 0f); lineTo(w * 0.8f, 0f); lineTo(0f, h * 0.6f); close()
                }
                drawPath(path1, Color(0xFF558B2F))
                val path2 = Path().apply {
                    moveTo(w * 0.3f, h); lineTo(w, h * 0.25f); lineTo(w, h); close()
                }
                drawPath(path2, Color(0xFFEF6C00))
            }
            "preset_4" -> {
                drawRect(Color(0xFFB71C1C))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.4f); lineTo(w, h * 0.1f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path1, Color(0xFF0D47A1))
                val path2 = Path().apply {
                    moveTo(w * 0.4f, h); lineTo(w, h * 0.6f); lineTo(w, h); close()
                }
                drawPath(path2, Color(0xFFFBC02D))
            }
            "preset_5" -> {
                drawRect(Color(0xFF1B5E20))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.25f); lineTo(w, h * 0.6f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path1, Color(0xFFF57F17))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.7f); lineTo(w * 0.8f, h); lineTo(0f, h); close()
                }
                drawPath(path2, Color(0xFFD84315))
            }
            "preset_6" -> {
                drawRect(Color(0xFF4A148C))
                val path1 = Path().apply {
                    moveTo(w * 0.2f, 0f); lineTo(w, 0f); lineTo(w, h * 0.7f); close()
                }
                drawPath(path1, Color(0xFF8E24AA))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.5f); lineTo(w * 0.7f, h); lineTo(0f, h); close()
                }
                drawPath(path2, Color(0xFF00695C))
            }
            else -> {
                drawRect(Color(0xFF00897B))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.4f); lineTo(w, h * 0.2f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path1, Color(0xFF1E88E5))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.65f); lineTo(w, h * 0.85f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path2, Color(0xFFD81B60))
            }
        }
    }
}

fun copyUriToInternalStorage(context: android.content.Context, uri: android.net.Uri): String? {
    try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val fileName = "notebook_cover_${System.currentTimeMillis()}.jpg"
        val outputFile = java.io.File(context.filesDir, fileName)
        val outputStream = java.io.FileOutputStream(outputFile)
        val buffer = ByteArray(4 * 1024)
        var read: Int
        while (inputStream.read(buffer).also { read = it } != -1) {
            outputStream.write(buffer, 0, read)
        }
        outputStream.flush()
        outputStream.close()
        inputStream.close()
        return outputFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}

@Composable
fun NotebookDialog(
    initialNotebook: NotebookEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?) -> Unit
) {
    var title by remember { mutableStateOf(initialNotebook?.title ?: "") }
    var selectedPreset by remember { mutableStateOf(initialNotebook?.coverPreset ?: "preset_1") }
    var selectedCustomUri by remember { mutableStateOf<String?>(initialNotebook?.customCoverUri) }

    val context = LocalContext.current
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val persistentPath = copyUriToInternalStorage(context, uri)
            selectedCustomUri = persistentPath ?: uri.toString()
            selectedPreset = "custom"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialNotebook != null) "Edit Notebook" else "New Notebook",
                fontWeight = FontWeight.Bold,
                color = BrandViolet
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live mini book cover preview
                Card(
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.size(72.dp, 94.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!selectedCustomUri.isNullOrBlank()) {
                            AsyncImage(
                                model = selectedCustomUri,
                                contentDescription = "Cover Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AbstractCanvasCover(preset = selectedPreset)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(7.dp)
                                .background(Color.Black.copy(alpha = 0.28f))
                                .align(Alignment.CenterStart)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notebook Title") },
                    placeholder = { Text("e.g. Work Ideas, Personal Journal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("notebook_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    "Choose Cover Style",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    // Zero-permission Photo Picker tile
                    Box(
                        modifier = Modifier
                            .size(44.dp, 60.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = if (!selectedCustomUri.isNullOrBlank() || selectedPreset == "custom") 3.dp else 1.dp,
                                color = if (!selectedCustomUri.isNullOrBlank() || selectedPreset == "custom") BrandViolet
                                else Color.Gray.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!selectedCustomUri.isNullOrBlank()) {
                            AsyncImage(
                                model = selectedCustomUri,
                                contentDescription = "Custom Cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Pick Photo", tint = BrandViolet, modifier = Modifier.size(20.dp))
                                Text("Photo", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BrandViolet)
                            }
                        }
                    }

                    COVER_PRESETS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .size(44.dp, 60.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(
                                    width = if (selectedPreset == preset && selectedCustomUri == null) 3.dp else 1.dp,
                                    color = if (selectedPreset == preset && selectedCustomUri == null) BrandViolet
                                    else Color.Gray.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    selectedPreset = preset
                                    selectedCustomUri = null
                                }
                        ) {
                            AbstractCanvasCover(preset = preset)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, selectedPreset, selectedCustomUri) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandViolet)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
