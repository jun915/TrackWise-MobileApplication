package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.NoteEntity
import com.example.data.NotebookEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

val NOTE_CARD_COLORS = listOf(
    Color(0xFFFFF59D) to "#FFF59D", // Light Yellow
    Color(0xFFFFCC80) to "#FFCC80", // Light Orange
    Color(0xFFC8E6C9) to "#C8E6C9", // Light Green
    Color(0xFFB3E5FC) to "#B3E5FC", // Light Blue
    Color(0xFFE1BEE7) to "#E1BEE7", // Light Purple
    Color(0xFFFFAB91) to "#FFAB91", // Light Peach
    Color(0xFFFFFFFF) to "#FFFFFF"  // White
)

val COVER_PRESETS = listOf("preset_1", "preset_2", "preset_3", "preset_4", "preset_5", "preset_6")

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
    val selectedNotebook by viewModel.selectedNotebook.collectAsState()
    val activeNoteToEdit by viewModel.activeNoteToEdit.collectAsState()

    if (activeNoteToEdit != null) {
        // Rich Text Note Editor View
        NoteEditorScreen(
            note = activeNoteToEdit!!,
            onSave = { updatedNote ->
                viewModel.updateNote(updatedNote)
                viewModel.closeNoteEditor()
            },
            onDelete = {
                viewModel.deleteNote(activeNoteToEdit!!.id)
                viewModel.closeNoteEditor()
            },
            onBack = { viewModel.closeNoteEditor() }
        )
    } else if (selectedNotebook != null) {
        // Notebook Detail / Notes List View
        NotebookDetailScreen(
            notebook = selectedNotebook!!,
            viewModel = viewModel,
            onBack = { viewModel.selectNotebook(null) }
        )
    } else {
        // Notebooks Grid View
        NotebooksGridScreen(
            notebooks = notebooks,
            viewModel = viewModel,
            onNotebookClick = { viewModel.selectNotebook(it) }
        )
    }
}

// ==========================================
// 1. NOTEBOOKS GRID SCREEN
// ==========================================
@Composable
fun NotebooksGridScreen(
    notebooks: List<NotebookEntity>,
    viewModel: TrackWiseViewModel,
    onNotebookClick: (NotebookEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val isSearchActive by viewModel.isNotebookSearchActive.collectAsState()
    val showCreateDialogFromVm by viewModel.showCreateNotebookDialog.collectAsState()
    var localShowCreateDialog by remember { mutableStateOf(false) }
    var notebookToEdit by remember { mutableStateOf<NotebookEntity?>(null) }
    var notebookMenuTarget by remember { mutableStateOf<NotebookEntity?>(null) }
    var notebookToDelete by remember { mutableStateOf<NotebookEntity?>(null) }

    val showDialog = showCreateDialogFromVm || localShowCreateDialog || notebookToEdit != null

    val filteredNotebooks = remember(notebooks, searchQuery) {
        if (searchQuery.isBlank()) notebooks
        else notebooks.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Bar header if active
            AnimatedVisibility(visible = isSearchActive) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notebooks...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            searchQuery = ""
                            viewModel.setNotebookSearchActive(false)
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close Search")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            if (filteredNotebooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Book,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No notebooks found",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap the + button to create a new notebook",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredNotebooks, key = { it.id }) { notebook ->
                        Box {
                            NotebookCoverItem(
                                notebook = notebook,
                                onClick = { onNotebookClick(notebook) },
                                onLongClick = { notebookMenuTarget = notebook }
                            )
                            DropdownMenu(
                                expanded = notebookMenuTarget?.id == notebook.id,
                                onDismissRequest = { notebookMenuTarget = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open") },
                                    onClick = {
                                        notebookMenuTarget = null
                                        onNotebookClick(notebook)
                                    },
                                    leadingIcon = { Icon(Icons.Default.Book, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Title & Cover") },
                                    onClick = {
                                        notebookToEdit = notebook
                                        notebookMenuTarget = null
                                    },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Notebook", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        val target = notebook
                                        notebookMenuTarget = null
                                        notebookToDelete = target
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (notebookToDelete != null) {
        val targetNotebook = notebookToDelete!!
        AlertDialog(
            onDismissRequest = { notebookToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Notebook?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete \"${targetNotebook.title}\" and all its notes? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        val id = targetNotebook.id
                        notebookToDelete = null
                        viewModel.deleteNotebook(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { notebookToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Create / Edit Notebook Dialog
    if (showDialog) {
        NotebookDialog(
            initialNotebook = notebookToEdit,
            onDismiss = {
                localShowCreateDialog = false
                viewModel.setShowCreateNotebookDialog(false)
                notebookToEdit = null
            },
            onConfirm = { title, preset, customUri ->
                if (notebookToEdit != null) {
                    viewModel.updateNotebook(notebookToEdit!!.copy(title = title, coverPreset = preset, customCoverUri = customUri))
                } else {
                    viewModel.createNotebook(title, preset, customCoverUri = customUri)
                }
                localShowCreateDialog = false
                viewModel.setShowCreateNotebookDialog(false)
                notebookToEdit = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotebookCoverItem(
    notebook: NotebookEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(140.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Book Cover Card
        Card(
            shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier
                .aspectRatio(0.72f)
                .fillMaxWidth()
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

                // Notebook Spine effect on left
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(10.dp)
                        .background(Color.Black.copy(alpha = 0.25f))
                        .align(Alignment.CenterStart)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = notebook.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// Render Abstract Geometric Painted Canvas Art
@Composable
fun AbstractCanvasCover(preset: String) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (preset) {
            "preset_2" -> {
                drawRect(Color(0xFFE53935))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.3f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path1, Color(0xFFFB8C00))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.75f)
                    lineTo(w, h * 0.4f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path2, Color(0xFF3949AB))
            }
            "preset_3" -> {
                drawRect(Color(0xFF1A237E))
                val path1 = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.8f, 0f)
                    lineTo(0f, h * 0.6f)
                    close()
                }
                drawPath(path1, Color(0xFF558B2F))
                val path2 = Path().apply {
                    moveTo(w * 0.3f, h)
                    lineTo(w, h * 0.25f)
                    lineTo(w, h)
                    close()
                }
                drawPath(path2, Color(0xFFEF6C00))
            }
            "preset_4" -> {
                drawRect(Color(0xFFB71C1C))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.4f)
                    lineTo(w, h * 0.1f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path1, Color(0xFF0D47A1))
                val path2 = Path().apply {
                    moveTo(w * 0.4f, h)
                    lineTo(w, h * 0.6f)
                    lineTo(w, h)
                    close()
                }
                drawPath(path2, Color(0xFFFBC02D))
            }
            "preset_5" -> {
                drawRect(Color(0xFF1B5E20))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.25f)
                    lineTo(w, h * 0.6f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path1, Color(0xFFF57F17))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.7f)
                    lineTo(w * 0.8f, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path2, Color(0xFFD84315))
            }
            "preset_6" -> {
                drawRect(Color(0xFF4A148C))
                val path1 = Path().apply {
                    moveTo(w * 0.2f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.7f)
                    close()
                }
                drawPath(path1, Color(0xFF8E24AA))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.5f)
                    lineTo(w * 0.7f, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path2, Color(0xFF00695C))
            }
            else -> {
                // preset_1 default teal/indigo gradient block
                drawRect(Color(0xFF00897B))
                val path1 = Path().apply {
                    moveTo(0f, h * 0.4f)
                    lineTo(w, h * 0.2f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path1, Color(0xFF1E88E5))
                val path2 = Path().apply {
                    moveTo(0f, h * 0.65f)
                    lineTo(w, h * 0.85f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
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
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val persistentPath = copyUriToInternalStorage(context, uri)
            if (persistentPath != null) {
                selectedCustomUri = persistentPath
                selectedPreset = "custom"
            } else {
                selectedCustomUri = uri.toString()
                selectedPreset = "custom"
            }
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
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notebook Title") },
                    placeholder = { Text("e.g. My Notebook") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Choose Cover Style", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    // Custom Local Image Tile
                    Box(
                        modifier = Modifier
                            .size(42.dp, 58.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = if (!selectedCustomUri.isNullOrBlank() || selectedPreset == "custom") 3.dp else 1.dp,
                                color = if (!selectedCustomUri.isNullOrBlank() || selectedPreset == "custom") BrandViolet else Color.Gray.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { photoPickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!selectedCustomUri.isNullOrBlank()) {
                            AsyncImage(
                                model = selectedCustomUri,
                                contentDescription = "Local Image Cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Upload Local Image",
                                    tint = BrandViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text("Upload", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BrandViolet)
                            }
                        }
                    }

                    // Built-in Cover Presets
                    COVER_PRESETS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .size(42.dp, 58.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(
                                    width = if (selectedPreset == preset && selectedCustomUri == null) 3.dp else 1.dp,
                                    color = if (selectedPreset == preset && selectedCustomUri == null) BrandViolet else Color.Gray.copy(alpha = 0.3f),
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
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ==========================================
// 2. NOTEBOOK DETAIL / NOTES LIST SCREEN
// ==========================================
@Composable
fun NotebookDetailScreen(
    notebook: NotebookEntity,
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit
) {
    val notes by viewModel.notesForSelectedNotebook.collectAsState()
    val viewMode by viewModel.notesViewMode.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    val isSearchActive by viewModel.isNoteSearchActive.collectAsState()
    var noteMenuTarget by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }

    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) notes
        else notes.filter {
            it.title.contains(searchQuery, ignoreCase = true) || it.content.contains(searchQuery, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Bar header if active
            AnimatedVisibility(visible = isSearchActive) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notes in ${notebook.title}...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            searchQuery = ""
                            viewModel.setNoteSearchActive(false)
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close Search")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.NoteAlt,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No notes in ${notebook.title}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap the + button to create your first note!",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                if (viewMode == "grid") {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            Box {
                                NoteStickyCard(
                                    note = note,
                                    onClick = { viewModel.openNoteToEdit(note) },
                                    onLongClick = { noteMenuTarget = note }
                                )
                                DropdownMenu(
                                    expanded = noteMenuTarget?.id == note.id,
                                    onDismissRequest = { noteMenuTarget = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Note") },
                                        onClick = {
                                            noteMenuTarget = null
                                            viewModel.openNoteToEdit(note)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (note.isPinned) "Unpin Note" else "Pin Note") },
                                        onClick = {
                                            noteMenuTarget = null
                                            viewModel.updateNote(note.copy(isPinned = !note.isPinned))
                                        },
                                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Note", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            val target = note
                                            noteMenuTarget = null
                                            noteToDelete = target
                                        },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            Box {
                                NoteStickyCard(
                                    note = note,
                                    onClick = { viewModel.openNoteToEdit(note) },
                                    onLongClick = { noteMenuTarget = note }
                                )
                                DropdownMenu(
                                    expanded = noteMenuTarget?.id == note.id,
                                    onDismissRequest = { noteMenuTarget = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Note") },
                                        onClick = {
                                            noteMenuTarget = null
                                            viewModel.openNoteToEdit(note)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (note.isPinned) "Unpin Note" else "Pin Note") },
                                        onClick = {
                                            noteMenuTarget = null
                                            viewModel.updateNote(note.copy(isPinned = !note.isPinned))
                                        },
                                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Note", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            val target = note
                                            noteMenuTarget = null
                                            noteToDelete = target
                                        },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (noteToDelete != null) {
        val targetNote = noteToDelete!!
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Note?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete \"${targetNote.title.ifBlank { "this note" }}\"? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        val id = targetNote.id
                        noteToDelete = null
                        viewModel.deleteNote(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteStickyCard(
    note: NoteEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val cardColor = remember(note.cardColor) {
        try {
            Color(android.graphics.Color.parseColor(note.cardColor))
        } catch (e: Exception) {
            Color(0xFFFFF59D)
        }
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = if (note.isPinned) BorderStroke(1.5.dp, BrandAmber.copy(alpha = 0.9f)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (note.title.isBlank()) "Untitled" else note.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (note.content.isNotBlank()) {
                    Text(
                        text = parseMarkdownToAnnotatedString(note.content),
                        fontSize = 13.sp,
                        color = Color.Black.copy(alpha = 0.75f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = note.updatedAt.take(10),
                        fontSize = 11.sp,
                        color = Color.Black.copy(alpha = 0.5f)
                    )
                    if (note.reminderDate != null) {
                        Icon(
                            Icons.Default.Alarm,
                            contentDescription = "Reminder",
                            modifier = Modifier.size(14.dp),
                            tint = Color.Black.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            if (note.isPinned) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "Pinned",
                    tint = BrandAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .rotate(-35f)
                        .size(13.dp)
                )
            }
        }
    }
}

// ==========================================
// 3. RICH TEXT NOTE EDITOR SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    note: NoteEntity,
    onSave: (NoteEntity) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    var title by remember(note.id) { mutableStateOf(note.title) }
    var contentValue by remember(note.id) { mutableStateOf(TextFieldValue(note.content)) }
    var selectedColorHex by remember(note.id) { mutableStateOf(note.cardColor) }
    var isPinned by remember(note.id) { mutableStateOf(note.isPinned) }
    var reminderDate by remember(note.id) { mutableStateOf(note.reminderDate) }
    var reminderTime by remember(note.id) { mutableStateOf(note.reminderTime) }

    fun buildCurrentNote(): NoteEntity {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        return note.copy(
            title = title,
            content = contentValue.text,
            cardColor = selectedColorHex,
            isPinned = isPinned,
            reminderDate = reminderDate,
            reminderTime = reminderTime,
            updatedAt = now
        )
    }

    androidx.activity.compose.BackHandler {
        onSave(buildCurrentNote())
        onBack()
    }

    var showReminderPicker by remember { mutableStateOf(false) }
    var showTableSizeDialog by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    // Undo & Redo History Stack
    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }

    fun updateContent(newValue: TextFieldValue) {
        var processedValue = newValue
        if (newValue.text != contentValue.text) {
            undoStack.add(contentValue)
            redoStack.clear()
            if (undoStack.size > 50) undoStack.removeAt(0)

            // Auto-list continuation on Enter keypress
            val oldText = contentValue.text
            val newText = newValue.text
            val oldSelStart = contentValue.selection.start

            // Check if the difference is exactly one newline character inserted
            if (newText.length == oldText.length + 1 && 
                newValue.selection.start > 0 && 
                newText[newValue.selection.start - 1] == '\n'
            ) {
                // The newline was inserted at oldSelStart
                val lastNewLineBeforeEnter = if (oldSelStart > 0) oldText.lastIndexOf('\n', oldSelStart - 1) else -1
                val lineStart = lastNewLineBeforeEnter + 1
                val lineText = oldText.substring(lineStart, oldSelStart)

                // Check if this line has a list prefix
                val prefixes = listOf("• ", "[ ] ", "[x] ", "# ", "> ", "    ")
                var detectedPrefix: String? = null

                // Special check for numbered lists (e.g., "1. ", "2. ", etc.)
                val numberRegex = Regex("^(\\d+)\\.\\s")
                val numberMatch = numberRegex.find(lineText)

                for (pref in prefixes) {
                    if (lineText.startsWith(pref)) {
                        detectedPrefix = pref
                        break
                    }
                }

                if (detectedPrefix == null && numberMatch != null) {
                    try {
                        val currentNum = numberMatch.groupValues[1].toInt()
                        detectedPrefix = "${currentNum + 1}. "
                    } catch (e: Exception) {}
                }

                if (detectedPrefix != null) {
                    // Check if the line was JUST the prefix (i.e. user wants to terminate the list by pressing Enter on an empty list item)
                    val trimmedLine = lineText.trim()
                    val isJustPrefix = trimmedLine == detectedPrefix.trim() || 
                        (numberMatch != null && trimmedLine == "${numberMatch.groupValues[1]}.") ||
                        trimmedLine == "[ ]" || trimmedLine == "[x]"

                    if (isJustPrefix) {
                        // User pressed Enter on an empty list item -> terminate list (remove the prefix from the previous line)
                        val textBeforeLine = oldText.substring(0, lineStart)
                        val textAfterLine = oldText.substring(oldSelStart)
                        val cleanText = textBeforeLine + textAfterLine
                        val newCursor = lineStart
                        processedValue = TextFieldValue(
                            text = cleanText,
                            selection = TextRange(newCursor.coerceIn(0, cleanText.length))
                        )
                    } else {
                        // Continue the list: insert the prefix after the newline
                        val textBeforeCursor = newText.substring(0, newValue.selection.start)
                        val textAfterCursor = newText.substring(newValue.selection.start)
                        val continuedText = textBeforeCursor + detectedPrefix + textAfterCursor
                        val newCursor = newValue.selection.start + detectedPrefix.length
                        processedValue = TextFieldValue(
                            text = continuedText,
                            selection = TextRange(newCursor.coerceIn(0, continuedText.length))
                        )
                    }
                }
            }
        }
        contentValue = processedValue
    }

    fun handleUndo() {
        if (undoStack.isNotEmpty()) {
            val prev = undoStack.removeAt(undoStack.size - 1)
            redoStack.add(contentValue)
            contentValue = prev
        }
    }

    fun handleRedo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.size - 1)
            undoStack.add(contentValue)
            contentValue = next
        }
    }

    fun insertTextAtSelection(prefix: String, suffix: String = "") {
        val text = contentValue.text
        val selStart = contentValue.selection.start.coerceIn(0, text.length)
        val selEnd = contentValue.selection.end.coerceIn(0, text.length)
        val minSel = minOf(selStart, selEnd)
        val maxSel = maxOf(selStart, selEnd)
        val selectedStr = text.substring(minSel, maxSel)
        val newText = text.substring(0, minSel) + prefix + selectedStr + suffix + text.substring(maxSel)
        val newCursorPos = minSel + prefix.length + selectedStr.length
        updateContent(TextFieldValue(text = newText, selection = TextRange(newCursorPos)))
    }

    fun insertLinePrefix(prefix: String) {
        val text = contentValue.text
        val selStart = contentValue.selection.start.coerceIn(0, text.length)
        val selEnd = contentValue.selection.end.coerceIn(0, text.length)
        val minSel = minOf(selStart, selEnd)
        val maxSel = maxOf(selStart, selEnd)
        
        val lineStart = if (minSel > 0) text.lastIndexOf('\n', minSel - 1) + 1 else 0
        val lineEnd = text.indexOf('\n', maxSel).let { if (it == -1) text.length else it }
        
        val selectedBlock = text.substring(lineStart, lineEnd)
        val lines = selectedBlock.split("\n")
        val knownPrefixes = listOf("• ", "1. ", "2. ", "3. ", "4. ", "5. ", "[ ] ", "[x] ", "# ", "> ", "    ")

        val updatedLines = lines.mapIndexed { index, line ->
            if (prefix.isBlank()) {
                // Outdent action
                var clean = line
                for (kp in knownPrefixes) {
                    if (clean.startsWith(kp)) {
                        clean = clean.substring(kp.length)
                        break
                    }
                }
                clean
            } else if (line.startsWith(prefix)) {
                // Toggle off existing prefix
                line.substring(prefix.length)
            } else {
                // Strip previous list prefix if any
                var clean = line
                for (kp in knownPrefixes) {
                    if (clean.startsWith(kp)) {
                        clean = clean.substring(kp.length)
                        break
                    }
                }
                val actualPrefix = if (prefix == "1. ") "${index + 1}. " else prefix
                actualPrefix + clean
            }
        }

        val newBlock = updatedLines.joinToString("\n")
        val newText = text.substring(0, lineStart) + newBlock + text.substring(lineEnd)
        val newCursor = lineStart + newBlock.length
        updateContent(TextFieldValue(text = newText, selection = TextRange(newCursor.coerceIn(0, newText.length))))
    }

    val cardBgColor = remember(selectedColorHex) {
        try {
            Color(android.graphics.Color.parseColor(selectedColorHex))
        } catch (e: Exception) {
            Color(0xFFFFF59D)
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = cardBgColor,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
                            onSave(
                                note.copy(
                                    title = title,
                                    content = contentValue.text,
                                    cardColor = selectedColorHex,
                                    isPinned = isPinned,
                                    reminderDate = reminderDate,
                                    reminderTime = reminderTime,
                                    updatedAt = now
                                )
                            )
                        }) {
                            Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Save and Back", tint = Color.Black)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Undo
                        IconButton(
                            onClick = { handleUndo() },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Default.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty()) Color.Black else Color.Gray.copy(alpha = 0.4f)
                            )
                        }
                        // Redo
                        IconButton(
                            onClick = { handleRedo() },
                            enabled = redoStack.isNotEmpty()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Default.Redo,
                                contentDescription = "Redo",
                                tint = if (redoStack.isNotEmpty()) Color.Black else Color.Gray.copy(alpha = 0.4f)
                            )
                        }
                        // Alarm / Reminder
                        IconButton(onClick = { showReminderPicker = true }) {
                            Icon(
                                Icons.Default.Alarm,
                                contentDescription = "Set Reminder",
                                tint = if (reminderDate != null) BrandViolet else Color.Black
                            )
                        }
                        // Color palette
                        IconButton(onClick = { showColorPicker = true }) {
                            Icon(Icons.Default.Palette, contentDescription = "Card Color", tint = Color.Black)
                        }
                        // More options
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.Black)
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isPinned) "Unpin Note" else "Pin Note") },
                                    onClick = {
                                        isPinned = !isPinned
                                        showMenu = false
                                    },
                                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Note", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirmation = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Horizontal Slider Toolbar sitting directly above keyboard when open
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.imePadding()
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Bold
                        IconButton(onClick = { insertTextAtSelection("**", "**") }) {
                            Icon(Icons.Default.FormatBold, contentDescription = "Bold")
                        }
                        // 2. Italics
                        IconButton(onClick = { insertTextAtSelection("*", "*") }) {
                            Icon(Icons.Default.FormatItalic, contentDescription = "Italics")
                        }
                        // 3. Underline
                        IconButton(onClick = { insertTextAtSelection("<u>", "</u>") }) {
                            Icon(Icons.Default.FormatUnderlined, contentDescription = "Underline")
                        }
                        // 4. Strike Text
                        IconButton(onClick = { insertTextAtSelection("~~", "~~") }) {
                            Icon(Icons.Default.FormatStrikethrough, contentDescription = "Strike Text")
                        }
                        // 5. Pointer (Bullet points)
                        IconButton(onClick = { insertLinePrefix("• ") }) {
                            Icon(Icons.AutoMirrored.Default.FormatListBulleted, contentDescription = "Bullet List")
                        }
                        // 6. Number points
                        IconButton(onClick = { insertLinePrefix("1. ") }) {
                            Icon(Icons.Default.FormatListNumbered, contentDescription = "Numbered List")
                        }
                        // 7. Left align
                        IconButton(onClick = { insertTextAtSelection("<div align=\"left\">", "</div>") }) {
                            Icon(Icons.AutoMirrored.Default.FormatAlignLeft, contentDescription = "Left Align")
                        }
                        // 8. Center align
                        IconButton(onClick = { insertTextAtSelection("<div align=\"center\">", "</div>") }) {
                            Icon(Icons.Default.FormatAlignCenter, contentDescription = "Center Align")
                        }
                        // 9. Right align
                        IconButton(onClick = { insertTextAtSelection("<div align=\"right\">", "</div>") }) {
                            Icon(Icons.AutoMirrored.Default.FormatAlignRight, contentDescription = "Right Align")
                        }
                        // 10. Check boxes
                        IconButton(onClick = { insertLinePrefix("[ ] ") }) {
                            Icon(Icons.Default.CheckBox, contentDescription = "Checkboxes")
                        }
                        // 11. Table cells
                        IconButton(onClick = {
                            showTableSizeDialog = true
                        }) {
                            Icon(Icons.Default.GridOn, contentDescription = "Insert Table")
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(cardBgColor)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Note Title Field
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = TextStyle(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black.copy(alpha = 0.9f)
                ),
                cursorBrush = SolidColor(BrandViolet),
                decorationBox = { innerTextField ->
                    Box {
                        if (title.isEmpty()) {
                            Text(
                                "Title",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black.copy(alpha = 0.35f)
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Rich Content Text Field
            BasicTextField(
                value = contentValue,
                onValueChange = { updateContent(it) },
                visualTransformation = MarkdownVisualTransformation(),
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = Color.Black.copy(alpha = 0.85f),
                    lineHeight = 22.sp
                ),
                cursorBrush = SolidColor(BrandViolet),
                decorationBox = { innerTextField ->
                    Box {
                        if (contentValue.text.isEmpty()) {
                            Text(
                                "Start typing your note...",
                                fontSize = 16.sp,
                                color = Color.Black.copy(alpha = 0.35f)
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 350.dp)
            )
        }
    }

    // Color Picker Dialog
    if (showColorPicker) {
        AlertDialog(
            onDismissRequest = { showColorPicker = false },
            title = { Text("Choose Note Color", fontWeight = FontWeight.Bold) },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NOTE_CARD_COLORS.forEach { (color, hex) ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColorHex == hex) 3.dp else 1.dp,
                                    color = if (selectedColorHex == hex) BrandViolet else Color.Gray.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedColorHex = hex
                                    showColorPicker = false
                                }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showColorPicker = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Reminder Picker Dialog
    if (showReminderPicker) {
        val context = LocalContext.current
        var selectedDate by remember(reminderDate) { mutableStateOf(reminderDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }
        var selectedTime by remember(reminderTime) { mutableStateOf(reminderTime ?: "09:00 AM") }

        fun openDatePicker() {
            val cal = Calendar.getInstance()
            try {
                val parts = selectedDate.split("-")
                if (parts.size == 3) {
                    cal.set(Calendar.YEAR, parts[0].toInt())
                    cal.set(Calendar.MONTH, parts[1].toInt() - 1)
                    cal.set(Calendar.DAY_OF_MONTH, parts[2].toInt())
                }
            } catch (e: Exception) {}

            android.app.DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        fun openTimePicker() {
            val cal = Calendar.getInstance()
            android.app.TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    val amPm = if (hourOfDay >= 12) "PM" else "AM"
                    val h12 = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
                    selectedTime = String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
            ).show()
        }

        AlertDialog(
            onDismissRequest = { showReminderPicker = false },
            title = { Text("Set Note Reminder 🔔", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = selectedDate,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Reminder Date") },
                        trailingIcon = {
                            IconButton(onClick = { openDatePicker() }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "Select Calendar Date")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openDatePicker() }
                    )
                    OutlinedTextField(
                        value = selectedTime,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Reminder Time") },
                        trailingIcon = {
                            IconButton(onClick = { openTimePicker() }) {
                                Icon(Icons.Default.AccessTime, contentDescription = "Select Clock Time")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openTimePicker() }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        reminderDate = selectedDate
                        reminderTime = selectedTime
                        showReminderPicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandViolet)
                ) {
                    Text("Save Reminder")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        reminderDate = null
                        reminderTime = null
                        showReminderPicker = false
                    }
                ) {
                    Text("Clear")
                }
            }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Note?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this note? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTableSizeDialog) {
        var rowsInput by remember { mutableStateOf("3") }
        var colsInput by remember { mutableStateOf("3") }

        AlertDialog(
            onDismissRequest = { showTableSizeDialog = false },
            title = { Text("Create Table 📊", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Enter the dimensions for your Excel-style table:", fontSize = 14.sp)
                    
                    OutlinedTextField(
                        value = rowsInput,
                        onValueChange = { rowsInput = it.filter { char -> char.isDigit() } },
                        label = { Text("Number of Rows") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    OutlinedTextField(
                        value = colsInput,
                        onValueChange = { colsInput = it.filter { char -> char.isDigit() } },
                        label = { Text("Number of Columns") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rows = rowsInput.toIntOrNull()?.coerceIn(1, 50) ?: 3
                        val cols = colsInput.toIntOrNull()?.coerceIn(1, 26) ?: 3
                        
                        val sb = StringBuilder()
                        sb.append("\n<table border=\"1\" style=\"border-collapse: collapse; width: 100%;\">\n")
                        sb.append("  <thead>\n")
                        sb.append("    <tr style=\"background-color: #f2f2f2;\">\n")
                        for (c in 1..cols) {
                            sb.append("      <th style=\"padding: 8px; text-align: left;\">Header $c</th>\n")
                        }
                        sb.append("    </tr>\n")
                        sb.append("  </thead>\n")
                        sb.append("  <tbody>\n")
                        
                        val dataRows = maxOf(1, rows - 1)
                        var dataCounter = 1
                        for (r in 1..dataRows) {
                            sb.append("    <tr>\n")
                            for (c in 1..cols) {
                                sb.append("      <td style=\"padding: 8px;\">Data $dataCounter</td>\n")
                                dataCounter++
                            }
                            sb.append("    </tr>\n")
                        }
                        sb.append("  </tbody>\n")
                        sb.append("</table>\n")
                        
                        insertTextAtSelection(sb.toString())
                        showTableSizeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandViolet)
                ) {
                    Text("Create Table")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTableSizeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

data class HtmlCellInfo(
    val text: String,
    val originalStartIdx: Int, // start index of the text in the HTML string
    val originalEndIdx: Int    // end index of the text in the HTML string
)

fun parseAndFormatHtmlTable(html: String): Pair<String, List<Int>> {
    val rows = mutableListOf<List<HtmlCellInfo>>()
    var lastIdx = 0
    while (true) {
        val trStart = html.indexOf("<tr", lastIdx)
        if (trStart == -1) break
        val trEnd = html.indexOf("</tr>", trStart)
        if (trEnd == -1) break
        
        val trContent = html.substring(trStart, trEnd)
        val cells = mutableListOf<HtmlCellInfo>()
        var cellIdx = 0
        while (true) {
            val thStart = trContent.indexOf("<th", cellIdx)
            val tdStart = trContent.indexOf("<td", cellIdx)
            
            val start = when {
                thStart != -1 && tdStart != -1 -> minOf(thStart, tdStart)
                thStart != -1 -> thStart
                tdStart != -1 -> tdStart
                else -> -1
            }
            if (start == -1) break
            
            val isHeader = start == thStart
            val tagEnd = trContent.indexOf(">", start)
            if (tagEnd == -1) break
            
            val closeTag = if (isHeader) "</th>" else "</td>"
            val end = trContent.indexOf(closeTag, tagEnd)
            if (end == -1) break
            
            val cellText = trContent.substring(tagEnd + 1, end).trim()
            
            // Absolute start and end indices of the cellText in the full `html` string
            val absStart = trStart + tagEnd + 1
            val absEnd = trStart + end
            
            cells.add(HtmlCellInfo(cellText, absStart, absEnd))
            cellIdx = end + closeTag.length
        }
        if (cells.isNotEmpty()) {
            rows.add(cells)
        }
        lastIdx = trEnd + 5
    }
    
    if (rows.isEmpty()) {
        return Pair("", emptyList())
    }
    
    val numCols = rows.maxOf { it.size }
    val colWidths = IntArray(numCols) { 0 }
    for (row in rows) {
        for (colIdx in 0 until numCols) {
            val cellText = row.getOrNull(colIdx)?.text ?: ""
            if (cellText.length > colWidths[colIdx]) {
                colWidths[colIdx] = cellText.length
            }
        }
    }
    // Set a nice minimum padding for columns
    for (i in colWidths.indices) {
        colWidths[i] = maxOf(colWidths[i] + 2, 10)
    }
    
    val sb = StringBuilder()
    val mapping = ArrayList<Int>()
    
    // Helper to append a string and map each of its characters to a specific original index
    fun appendMapped(str: String, origIdx: Int) {
        str.forEach { char ->
            sb.append(char)
            mapping.add(origIdx)
        }
    }
    
    // Top border: ┌──────────┬──────────┐
    appendMapped("┌", 0)
    for (colIdx in 0 until numCols) {
        appendMapped("─".repeat(colWidths[colIdx]), 0)
        if (colIdx < numCols - 1) appendMapped("┬", 0)
    }
    appendMapped("┐\n", 0)
    
    // Rows
    rows.forEachIndexed { rowIdx, row ->
        // Content: │ Header 1 │ Header 2 │
        appendMapped("│", row.firstOrNull()?.originalStartIdx ?: 0)
        for (colIdx in 0 until numCols) {
            val cellInfo = row.getOrNull(colIdx)
            val cellText = cellInfo?.text ?: ""
            val cellStart = cellInfo?.originalStartIdx ?: 0
            val cellEnd = cellInfo?.originalEndIdx ?: 0
            
            val totalPad = colWidths[colIdx] - cellText.length
            val leftPad = totalPad / 2
            val rightPad = totalPad - leftPad
            
            // Left padding
            appendMapped(" ".repeat(leftPad), cellStart)
            
            // Cell text characters mapped 1-to-1 to their actual original indices in cellText!
            cellText.forEachIndexed { charIdx, char ->
                sb.append(char)
                mapping.add(cellStart + charIdx)
            }
            
            // Right padding
            appendMapped(" ".repeat(rightPad), cellEnd)
            
            appendMapped("│", cellEnd)
        }
        val endLineOrigIdx = row.lastOrNull()?.originalEndIdx ?: 0
        appendMapped("\n", endLineOrigIdx)
        
        // Separator
        if (rowIdx < rows.size - 1) {
            val sepOrigIdx = row.lastOrNull()?.originalEndIdx ?: 0
            appendMapped("├", sepOrigIdx)
            for (colIdx in 0 until numCols) {
                appendMapped("─".repeat(colWidths[colIdx]), sepOrigIdx)
                if (colIdx < numCols - 1) appendMapped("┼", sepOrigIdx)
            }
            appendMapped("┤\n", sepOrigIdx)
        }
    }
    
    // Bottom border: └──────────┴──────────┘
    val lastRowOrigIdx = rows.lastOrNull()?.lastOrNull()?.originalEndIdx ?: 0
    appendMapped("└", lastRowOrigIdx)
    for (colIdx in 0 until numCols) {
        appendMapped("─".repeat(colWidths[colIdx]), lastRowOrigIdx)
        if (colIdx < numCols - 1) appendMapped("┴", lastRowOrigIdx)
    }
    appendMapped("┘", html.length - 1)
    
    return Pair(sb.toString(), mapping)
}

fun transformContentGlobally(original: String): Pair<AnnotatedString, List<Int>> {
    val builder = AnnotatedString.Builder()
    val mapping = ArrayList<Int>()
    
    var i = 0
    val len = original.length
    
    var activeAlignment: TextAlign? = null
    
    var lineStartTransformed = 0
    val currentAlignmentHolder = arrayOf<TextAlign?>(null)
    
    fun commitLine() {
        val lineEndTransformed = builder.length
        val alignment = currentAlignmentHolder[0]
        if (alignment != null && lineEndTransformed > lineStartTransformed) {
            builder.addStyle(ParagraphStyle(textAlign = alignment), lineStartTransformed, lineEndTransformed)
        }
        lineStartTransformed = lineEndTransformed
    }
    
    while (i < len) {
        // 1. Check for HTML Table Block!
        if (original.startsWith("<table", i)) {
            val tableEnd = original.indexOf("</table>", i)
            if (tableEnd != -1) {
                val tableHtml = original.substring(i, tableEnd + 8) // inclusive of </table>
                val (visualTable, tableMapping) = parseAndFormatHtmlTable(tableHtml)
                
                // Commit any ongoing line alignment style before inserting the table
                commitLine()
                
                val tableStartTransformed = builder.length
                
                // Append the visual table and map its characters
                visualTable.forEachIndexed { charIdx, char ->
                    val origOffset = i + tableMapping[charIdx]
                    builder.append(char)
                    mapping.add(origOffset)
                }
                
                val tableEndTransformed = builder.length
                // Tables are rendered with monospace font family and left alignment
                builder.addStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp), tableStartTransformed, tableEndTransformed)
                builder.addStyle(ParagraphStyle(textAlign = TextAlign.Left), tableStartTransformed, tableEndTransformed)
                
                i = tableEnd + 8
                lineStartTransformed = tableEndTransformed
                continue
            }
        }
        
        // 2. Check for Alignment Tags!
        if (original.startsWith("<div align=\"center\">", i)) {
            activeAlignment = TextAlign.Center
            currentAlignmentHolder[0] = TextAlign.Center
            i += 20
            continue
        }
        if (original.startsWith("<div align=\"right\">", i)) {
            activeAlignment = TextAlign.Right
            currentAlignmentHolder[0] = TextAlign.Right
            i += 19
            continue
        }
        if (original.startsWith("<div align=\"left\">", i)) {
            activeAlignment = TextAlign.Left
            currentAlignmentHolder[0] = TextAlign.Left
            i += 18
            continue
        }
        if (original.startsWith("</div>", i)) {
            activeAlignment = null
            i += 6
            continue
        }
        
        // 3. Check for Checkboxes
        if (original.startsWith("[ ]", i)) {
            builder.append("☐")
            mapping.add(i)
            i += 3
            continue
        }
        if (original.startsWith("[x]", i)) {
            builder.append("☑")
            mapping.add(i)
            i += 3
            continue
        }
        
        // 4. Check for Markdown Inline Formats: **, ~~, *, <u>, </u>
        if (original.startsWith("**", i)) { i += 2; continue }
        if (original.startsWith("~~", i)) { i += 2; continue }
        if (original.startsWith("*", i)) { i += 1; continue }
        if (original.startsWith("<u>", i)) { i += 3; continue }
        if (original.startsWith("</u>", i)) { i += 4; continue }
        
        // Append normal character
        val char = original[i]
        val startStyle = builder.length
        builder.append(char)
        mapping.add(i)
        val endStyle = builder.length
        
        // Compute active styles for this char
        var activeBold = false
        var activeItalic = false
        var activeUnderline = false
        var activeStrike = false
        
        var k = 0
        while (k < i) {
            if (original.startsWith("<table", k)) {
                val tableEnd = original.indexOf("</table>", k)
                if (tableEnd != -1 && tableEnd + 8 <= i) {
                    k = tableEnd + 8
                    continue
                }
            }
            if (original.startsWith("<div align=\"center\">", k)) { k += 20; continue }
            if (original.startsWith("<div align=\"right\">", k)) { k += 19; continue }
            if (original.startsWith("<div align=\"left\">", k)) { k += 18; continue }
            if (original.startsWith("</div>", k)) { k += 6; continue }
            
            if (original.startsWith("**", k)) { activeBold = !activeBold; k += 2 }
            else if (original.startsWith("~~", k)) { activeStrike = !activeStrike; k += 2 }
            else if (original.startsWith("*", k)) { activeItalic = !activeItalic; k += 1 }
            else if (original.startsWith("<u>", k)) { activeUnderline = true; k += 3 }
            else if (original.startsWith("</u>", k)) { activeUnderline = false; k += 4 }
            else k++
        }
        
        if (activeBold) builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), startStyle, endStyle)
        if (activeItalic) builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), startStyle, endStyle)
        if (activeUnderline) builder.addStyle(SpanStyle(textDecoration = TextDecoration.Underline), startStyle, endStyle)
        if (activeStrike) builder.addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), startStyle, endStyle)
        
        if (char == '\n') {
            commitLine()
            currentAlignmentHolder[0] = activeAlignment
        }
        
        i++
    }
    
    commitLine()
    
    return Pair(builder.toAnnotatedString(), mapping)
}

class MarkdownVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val (transformedAnnotatedString, mapping) = transformContentGlobally(original)
        
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                if (offset >= original.length) return transformedAnnotatedString.length
                
                var index = mapping.indexOfFirst { it >= offset }
                if (index == -1) {
                    index = transformedAnnotatedString.length
                }
                return index.coerceIn(0, transformedAnnotatedString.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                if (mapping.isEmpty()) return 0
                if (offset >= mapping.size) {
                    return (mapping.last() + 1).coerceAtMost(original.length)
                }
                return mapping[offset].coerceIn(0, original.length)
            }
        }
        
        return TransformedText(transformedAnnotatedString, offsetMapping)
    }
}

fun parseMarkdownToAnnotatedString(original: String): AnnotatedString {
    return transformContentGlobally(original).first
}
