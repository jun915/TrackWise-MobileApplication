package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteEntity
import com.example.data.NotebookEntity
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

private enum class EditorToolbarGroup(val label: String) {
    ALL("All"),
    TEXT("Text"),
    STRUCTURE("Blocks"),
    LISTS("Lists"),
    ALIGN("Align"),
    INSERT("Insert")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    note: NoteEntity,
    notebooks: List<NotebookEntity> = emptyList(),
    onAutoSave: (NoteEntity) -> Unit,
    onSaveAndClose: (NoteEntity) -> Unit,
    onMoveToNotebook: (NoteEntity, String) -> Unit = { _, _ -> },
    onDuplicate: (NoteEntity) -> Unit = {},
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f || isSystemInDarkTheme()

    var title by remember(note.id) { mutableStateOf(note.title) }
    var contentValue by remember(note.id) { mutableStateOf(TextFieldValue(note.content)) }
    var selectedColorHex by remember(note.id) { mutableStateOf(note.cardColor) }
    var isPinned by remember(note.id) { mutableStateOf(note.isPinned) }
    var reminderDate by remember(note.id) { mutableStateOf(note.reminderDate) }
    var reminderTime by remember(note.id) { mutableStateOf(note.reminderTime) }
    var currentNotebookId by remember(note.id) { mutableStateOf(note.notebookId) }
    var isReadPreviewMode by remember(note.id) { mutableStateOf(false) }

    // Track whether the user modified anything to prevent saving untouched blank notes
    var hasDirtyChanges by remember(note.id) { mutableStateOf(false) }

    // Find & Replace state
    var showFindBar by remember(note.id) { mutableStateOf(false) }
    var findQuery by remember(note.id) { mutableStateOf("") }
    var replaceQuery by remember(note.id) { mutableStateOf("") }
    var showReplaceRow by remember(note.id) { mutableStateOf(false) }
    var activeMatchIndex by remember(note.id) { mutableStateOf(0) }

    // Toolbar category & dialogs
    var activeToolbarGroup by remember { mutableStateOf(EditorToolbarGroup.ALL) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var showTableSizeDialog by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showMoveSheet by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2200)
            feedbackBanner = null
        }
    }

    val undoStack = remember(note.id) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(note.id) { mutableStateListOf<TextFieldValue>() }

    fun buildCurrentNote(): NoteEntity {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        return note.copy(
            notebookId = currentNotebookId,
            title = title,
            content = contentValue.text,
            cardColor = selectedColorHex,
            isPinned = isPinned,
            reminderDate = reminderDate,
            reminderTime = reminderTime,
            updatedAt = now
        )
    }

    fun finishAndExit() {
        val current = buildCurrentNote()
        if (hasDirtyChanges || note.title.isNotBlank() || note.content.isNotBlank() ||
            current.title.isNotBlank() || current.content.isNotBlank() || current.reminderDate != null
        ) {
            onSaveAndClose(current)
        } else {
            onBack()
        }
    }

    // Silent debounced auto-save — NEVER closes editor
    LaunchedEffect(title, contentValue.text, selectedColorHex, isPinned, reminderDate, reminderTime, currentNotebookId) {
        if (hasDirtyChanges) {
            delay(650)
            onAutoSave(buildCurrentNote())
        }
    }

    BackHandler {
        if (showFindBar) {
            showFindBar = false
            findQuery = ""
        } else {
            finishAndExit()
        }
    }

    val resolvedColors = resolveNoteThemeColors(
        hex = selectedColorHex,
        isDarkTheme = isDark,
        surfaceColor = MaterialTheme.colorScheme.surface
    )
    val currentNotebookTitle = remember(notebooks, currentNotebookId) {
        notebooks.firstOrNull { it.id == currentNotebookId }?.title ?: "Notebook"
    }
    val stats = remember(title, contentValue.text) { computeNoteStats(title, contentValue.text) }
    val findMatches = remember(contentValue.text, findQuery, showFindBar) {
        if (showFindBar && findQuery.isNotBlank()) findAllMatchRanges(contentValue.text, findQuery) else emptyList()
    }
    LaunchedEffect(findMatches.size) {
        activeMatchIndex = if (findMatches.isEmpty()) 0 else activeMatchIndex.coerceIn(0, findMatches.lastIndex)
    }
    val activeSearchRange = findMatches.getOrNull(activeMatchIndex)

    fun updateContent(newValue: TextFieldValue, recordHistory: Boolean = true) {
        var processedValue = newValue
        if (newValue.text != contentValue.text) {
            hasDirtyChanges = true
            if (recordHistory) {
                undoStack.add(contentValue)
                redoStack.clear()
                if (undoStack.size > 60) undoStack.removeAt(0)
            }

            // Smart auto-list continuation on Enter
            val oldText = contentValue.text
            val newText = newValue.text
            val oldSelStart = contentValue.selection.start
            if (newText.length == oldText.length + 1 &&
                newValue.selection.start > 0 &&
                newText[newValue.selection.start - 1] == '\n'
            ) {
                val lastNewLine = if (oldSelStart > 0) oldText.lastIndexOf('\n', oldSelStart - 1) else -1
                val lineStart = lastNewLine + 1
                val lineText = oldText.substring(lineStart, oldSelStart.coerceIn(lineStart, oldText.length))
                val continuationPrefixes = listOf("• ", "[ ] ", "[x] ", "> ", "    ")
                var detectedPrefix: String? = null
                val numberMatch = Regex("^(\\d+)\\.\\s").find(lineText)

                for (pref in continuationPrefixes) {
                    if (lineText.startsWith(pref)) {
                        detectedPrefix = if (pref == "[x] ") "[ ] " else pref
                        break
                    }
                }
                if (detectedPrefix == null && numberMatch != null) {
                    numberMatch.groupValues[1].toIntOrNull()?.let { detectedPrefix = "${it + 1}. " }
                }

                if (detectedPrefix != null) {
                    val trimmedLine = lineText.trim()
                    val isJustPrefix = trimmedLine == detectedPrefix.trim() ||
                        (numberMatch != null && trimmedLine == "${numberMatch.groupValues[1]}.") ||
                        trimmedLine == "[ ]" || trimmedLine == "[x]"

                    processedValue = if (isJustPrefix) {
                        val cleanText = oldText.substring(0, lineStart) + oldText.substring(oldSelStart)
                        TextFieldValue(cleanText, TextRange(lineStart.coerceIn(0, cleanText.length)))
                    } else {
                        val before = newText.substring(0, newValue.selection.start)
                        val after = newText.substring(newValue.selection.start)
                        val continued = before + detectedPrefix + after
                        val cursor = (newValue.selection.start + detectedPrefix.length).coerceIn(0, continued.length)
                        TextFieldValue(continued, TextRange(cursor))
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
            hasDirtyChanges = true
        }
    }

    fun handleRedo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.size - 1)
            undoStack.add(contentValue)
            contentValue = next
            hasDirtyChanges = true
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
        val newCursorPos = (minSel + prefix.length + selectedStr.length).coerceIn(0, newText.length)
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
        val lines = text.substring(lineStart, lineEnd).split("\n")
        val knownPrefixes = listOf("### ", "## ", "# ", "• ", "[ ] ", "[x] ", "[X] ", "> ", "    ")
        val numberedPrefixRegex = Regex("^\\d+\\.\\s")

        val updatedLines = lines.mapIndexed { index, line ->
            if (prefix.isBlank()) {
                var clean = line
                if (numberedPrefixRegex.containsMatchIn(clean)) {
                    clean = clean.replaceFirst(numberedPrefixRegex, "")
                } else {
                    for (kp in knownPrefixes) {
                        if (clean.startsWith(kp)) {
                            clean = clean.substring(kp.length)
                            break
                        }
                    }
                }
                clean
            } else if (line.startsWith(prefix)) {
                line.substring(prefix.length)
            } else {
                var clean = line
                if (numberedPrefixRegex.containsMatchIn(clean)) {
                    clean = clean.replaceFirst(numberedPrefixRegex, "")
                } else {
                    for (kp in knownPrefixes) {
                        if (clean.startsWith(kp)) {
                            clean = clean.substring(kp.length)
                            break
                        }
                    }
                }
                val actualPrefix = if (prefix == "1. ") "${index + 1}. " else prefix
                actualPrefix + clean
            }
        }

        val newBlock = updatedLines.joinToString("\n")
        val newText = text.substring(0, lineStart) + newBlock + text.substring(lineEnd)
        val newCursor = (lineStart + newBlock.length).coerceIn(0, newText.length)
        updateContent(TextFieldValue(text = newText, selection = TextRange(newCursor)))
    }

    fun insertBlockDivider() {
        val text = contentValue.text
        val pos = contentValue.selection.end.coerceIn(0, text.length)
        val before = text.substring(0, pos)
        val after = text.substring(pos)
        val leadNl = if (before.isNotEmpty() && !before.endsWith("\n")) "\n" else ""
        val trailNl = if (after.isNotEmpty() && !after.startsWith("\n")) "\n" else "\n"
        val inserted = "$leadNl---$trailNl"
        val newText = before + inserted + after
        updateContent(TextFieldValue(newText, TextRange((before.length + inserted.length).coerceIn(0, newText.length))))
    }

    fun insertCodeBlock() {
        val text = contentValue.text
        val selStart = minOf(contentValue.selection.start, contentValue.selection.end).coerceIn(0, text.length)
        val selEnd = maxOf(contentValue.selection.start, contentValue.selection.end).coerceIn(0, text.length)
        val selected = text.substring(selStart, selEnd)
        val before = text.substring(0, selStart)
        val after = text.substring(selEnd)
        val leadNl = if (before.isNotEmpty() && !before.endsWith("\n")) "\n" else ""
        val snippet = "$leadNl```\n$selected\n```\n"
        val newText = before + snippet + after
        val cursor = (before.length + leadNl.length + 4 + selected.length).coerceIn(0, newText.length)
        updateContent(TextFieldValue(newText, TextRange(cursor)))
    }

    fun jumpToMatch(index: Int) {
        if (findMatches.isEmpty()) return
        val wrapped = ((index % findMatches.size) + findMatches.size) % findMatches.size
        activeMatchIndex = wrapped
        val range = findMatches[wrapped]
        contentValue = contentValue.copy(selection = TextRange(range.first, (range.last + 1).coerceAtMost(contentValue.text.length)))
    }

    Scaffold(
        containerColor = resolvedColors.cardTint,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = resolvedColors.editorHeaderTint,
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    // Subtle top color accent bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(resolvedColors.accentBar)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            IconButton(
                                onClick = { finishAndExit() },
                                modifier = Modifier.testTag("note_editor_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Default.ArrowBack,
                                    contentDescription = "Save and Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            // Tappable Notebook Switcher Pill
                            if (notebooks.isNotEmpty()) {
                                Surface(
                                    onClick = { showMoveSheet = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = resolvedColors.chipTint,
                                    border = BorderStroke(1.dp, resolvedColors.borderTint),
                                    modifier = Modifier.testTag("note_editor_notebook_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Book,
                                            contentDescription = null,
                                            tint = resolvedColors.accentBar,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = currentNotebookTitle,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 92.dp)
                                        )
                                        Icon(
                                            Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Change Notebook",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            // Edit / Read Mode toggle pill
                            Surface(
                                onClick = { isReadPreviewMode = !isReadPreviewMode },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isReadPreviewMode) resolvedColors.accentBar else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("note_editor_mode_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isReadPreviewMode) Icons.Default.Edit else Icons.Default.Visibility,
                                        contentDescription = if (isReadPreviewMode) "Switch to Edit Mode" else "Switch to Read Preview",
                                        tint = if (isReadPreviewMode) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isReadPreviewMode) "Edit" else "Read",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isReadPreviewMode) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            if (!isReadPreviewMode) {
                                IconButton(
                                    onClick = { handleUndo() },
                                    enabled = undoStack.isNotEmpty(),
                                    modifier = Modifier.size(40.dp).testTag("note_editor_undo")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Default.Undo,
                                        contentDescription = "Undo",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (undoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                                IconButton(
                                    onClick = { handleRedo() },
                                    enabled = redoStack.isNotEmpty(),
                                    modifier = Modifier.size(40.dp).testTag("note_editor_redo")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Default.Redo,
                                        contentDescription = "Redo",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (redoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showReminderPicker = true },
                                modifier = Modifier.size(40.dp).testTag("note_editor_reminder")
                            ) {
                                Icon(
                                    if (reminderDate != null) Icons.Default.AlarmOn else Icons.Default.Alarm,
                                    contentDescription = "Set Reminder",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (reminderDate != null) resolvedColors.accentBar else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = { showColorPicker = true },
                                modifier = Modifier.size(40.dp).testTag("note_editor_color")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(resolvedColors.accentBar)
                                        .border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape)
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier.size(40.dp).testTag("note_editor_more")
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "More Options",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                AppThemedDropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    minWidth = 220.dp
                                ) {
                                    AppThemedDropdownItem(
                                        text = if (isPinned) "Unpin Note" else "Pin Note",
                                        leadingIcon = Icons.Default.PushPin,
                                        leadingIconTint = BrandAmber,
                                        onClick = {
                                            isPinned = !isPinned
                                            hasDirtyChanges = true
                                            showMenu = false
                                        }
                                    )
                                    AppThemedDropdownItem(
                                        text = "Find & Replace",
                                        leadingIcon = Icons.Default.FindInPage,
                                        leadingIconTint = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            showFindBar = true
                                            isReadPreviewMode = false
                                            showMenu = false
                                        }
                                    )
                                    AppThemedDropdownItem(
                                        text = "Insert Template",
                                        leadingIcon = Icons.Default.AutoAwesome,
                                        leadingIconTint = BrandViolet,
                                        onClick = {
                                            showTemplateSheet = true
                                            showMenu = false
                                        }
                                    )
                                    if (notebooks.size > 1) {
                                        AppThemedDropdownItem(
                                            text = "Move to Notebook",
                                            leadingIcon = Icons.AutoMirrored.Default.DriveFileMove,
                                            leadingIconTint = BrandCyan,
                                            onClick = {
                                                showMoveSheet = true
                                                showMenu = false
                                            }
                                        )
                                    }
                                    AppThemedDropdownItem(
                                        text = "Duplicate Note",
                                        leadingIcon = Icons.Default.ContentCopy,
                                        leadingIconTint = BrandIndigo,
                                        onClick = {
                                            onDuplicate(buildCurrentNote())
                                            feedbackBanner = "Note duplicated"
                                            showMenu = false
                                        }
                                    )
                                    AppThemedDropdownDivider()
                                    AppThemedDropdownItem(
                                        text = "Copy Clean Text",
                                        leadingIcon = Icons.Default.Assignment,
                                        leadingIconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        onClick = {
                                            val clean = convertNoteToCleanPlainText(title, contentValue.text)
                                            clipboardManager.setText(AnnotatedString(clean))
                                            feedbackBanner = "Copied clean text to clipboard"
                                            showMenu = false
                                        }
                                    )
                                    AppThemedDropdownItem(
                                        text = "Share Note",
                                        leadingIcon = Icons.Default.Share,
                                        leadingIconTint = BrandGreen,
                                        onClick = {
                                            showMenu = false
                                            shareNoteAsCleanText(context, title, contentValue.text)
                                        }
                                    )
                                    AppThemedDropdownDivider()
                                    AppThemedDropdownItem(
                                        text = "Delete Note",
                                        leadingIcon = Icons.Default.Delete,
                                        isDestructive = true,
                                        onClick = {
                                            showMenu = false
                                            showDeleteConfirmation = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Find & Replace Strip
                    AnimatedVisibility(
                        visible = showFindBar,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = findQuery,
                                        onValueChange = {
                                            findQuery = it
                                            activeMatchIndex = 0
                                        },
                                        placeholder = { Text("Find in note...", fontSize = 13.sp) },
                                        singleLine = true,
                                        textStyle = TextStyle(fontSize = 14.sp),
                                        modifier = Modifier.weight(1f).testTag("note_find_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    Text(
                                        text = if (findQuery.isBlank()) ""
                                        else if (findMatches.isEmpty()) "0/0"
                                        else "${activeMatchIndex + 1}/${findMatches.size}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (findMatches.isNotEmpty()) resolvedColors.accentBar
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = { jumpToMatch(activeMatchIndex - 1) },
                                        enabled = findMatches.isNotEmpty(),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous Match", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { jumpToMatch(activeMatchIndex + 1) },
                                        enabled = findMatches.isNotEmpty(),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next Match", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { showReplaceRow = !showReplaceRow },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FindReplace,
                                            contentDescription = "Toggle Replace",
                                            tint = if (showReplaceRow) resolvedColors.accentBar else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            showFindBar = false
                                            findQuery = ""
                                            showReplaceRow = false
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close Find", modifier = Modifier.size(18.dp))
                                    }
                                }

                                AnimatedVisibility(visible = showReplaceRow) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = replaceQuery,
                                            onValueChange = { replaceQuery = it },
                                            placeholder = { Text("Replace with...", fontSize = 13.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 14.sp),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                val target = activeSearchRange ?: return@FilledTonalButton
                                                val cur = contentValue.text
                                                val replaced = cur.substring(0, target.first) + replaceQuery + cur.substring(target.last + 1)
                                                updateContent(TextFieldValue(replaced, TextRange((target.first + replaceQuery.length).coerceAtMost(replaced.length))))
                                            },
                                            enabled = activeSearchRange != null,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text("One", fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = {
                                                if (findQuery.isBlank() || findMatches.isEmpty()) return@Button
                                                val replaced = contentValue.text.replace(findQuery, replaceQuery, ignoreCase = true)
                                                updateContent(TextFieldValue(replaced, TextRange(replaced.length)))
                                                feedbackBanner = "Replaced ${findMatches.size} matches"
                                            },
                                            enabled = findMatches.isNotEmpty(),
                                            colors = ButtonDefaults.buttonColors(containerColor = resolvedColors.accentBar),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text("All", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = resolvedColors.borderTint.copy(alpha = 0.5f))
                }
            }
        },
        bottomBar = {
            val imeBottom = rememberEffectiveImeBottom()
            val navBottom = rememberEffectiveNavBarBottom()
            val bottomDockPadding = if (imeBottom > 0.dp) imeBottom else navBottom + APP_SAFE_BOTTOM_GAP
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = bottomDockPadding)
                ) {
                    // Feedback toast banner if present
                    AnimatedVisibility(visible = feedbackBanner != null) {
                        Surface(
                            color = resolvedColors.accentBar,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackBanner ?: "",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 12.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (isReadPreviewMode) {
                        // Compact Read-Mode Status & Quick Actions Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${stats.wordCount} words · ${stats.charCount} chars" +
                                    if (stats.readTimeMinutes > 0) " · ${stats.readTimeMinutes}m read" else "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        val clean = convertNoteToCleanPlainText(title, contentValue.text)
                                        clipboardManager.setText(AnnotatedString(clean))
                                        feedbackBanner = "Copied clean text"
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Text", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { shareNoteAsCleanText(context, title, contentValue.text) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share Note", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        // Category Pills + Compact Word Count Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EditorToolbarGroup.values().forEach { group ->
                                    val selected = activeToolbarGroup == group
                                    Surface(
                                        onClick = { activeToolbarGroup = group },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) resolvedColors.chipTint else Color.Transparent,
                                        border = if (selected) BorderStroke(1.dp, resolvedColors.borderTint) else null
                                    ) {
                                        Text(
                                            text = group.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) resolvedColors.accentBar else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${stats.wordCount}w",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }

                        // Categorized Rich Formatting Icon Rail
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val showText = activeToolbarGroup == EditorToolbarGroup.ALL || activeToolbarGroup == EditorToolbarGroup.TEXT
                            val showBlocks = activeToolbarGroup == EditorToolbarGroup.ALL || activeToolbarGroup == EditorToolbarGroup.STRUCTURE
                            val showLists = activeToolbarGroup == EditorToolbarGroup.ALL || activeToolbarGroup == EditorToolbarGroup.LISTS
                            val showAlign = activeToolbarGroup == EditorToolbarGroup.ALL || activeToolbarGroup == EditorToolbarGroup.ALIGN
                            val showInsert = activeToolbarGroup == EditorToolbarGroup.ALL || activeToolbarGroup == EditorToolbarGroup.INSERT

                            if (showText) {
                                FormatIconAction(Icons.Default.FormatBold, "Bold") { insertTextAtSelection("**", "**") }
                                FormatIconAction(Icons.Default.FormatItalic, "Italics") { insertTextAtSelection("*", "*") }
                                FormatIconAction(Icons.Default.FormatUnderlined, "Underline") { insertTextAtSelection("<u>", "</u>") }
                                FormatIconAction(Icons.Default.FormatStrikethrough, "Strikethrough") { insertTextAtSelection("~~", "~~") }
                                FormatIconAction(Icons.Default.BorderColor, "Highlight", tint = Color(0xFFD97706)) { insertTextAtSelection("==", "==") }
                                FormatIconAction(Icons.Default.Code, "Inline Code") { insertTextAtSelection("`", "`") }
                            }

                            if (activeToolbarGroup == EditorToolbarGroup.ALL) ToolbarVerticalDivider()

                            if (showBlocks) {
                                FormatLabelAction("H1", "Heading 1") { insertLinePrefix("# ") }
                                FormatLabelAction("H2", "Heading 2") { insertLinePrefix("## ") }
                                FormatLabelAction("H3", "Heading 3") { insertLinePrefix("### ") }
                                FormatIconAction(Icons.Default.FormatQuote, "Blockquote") { insertLinePrefix("> ") }
                                FormatIconAction(Icons.Default.HorizontalRule, "Divider") { insertBlockDivider() }
                                FormatIconAction(Icons.Default.DataObject, "Code Block") { insertCodeBlock() }
                            }

                            if (activeToolbarGroup == EditorToolbarGroup.ALL) ToolbarVerticalDivider()

                            if (showLists) {
                                FormatIconAction(Icons.Default.CheckBox, "Checklist") { insertLinePrefix("[ ] ") }
                                FormatIconAction(Icons.Default.TaskAlt, "Toggle Checkbox") {
                                    updateContent(toggleCheckboxAtCursor(contentValue))
                                }
                                FormatIconAction(Icons.AutoMirrored.Default.FormatListBulleted, "Bullet List") { insertLinePrefix("• ") }
                                FormatIconAction(Icons.Default.FormatListNumbered, "Numbered List") { insertLinePrefix("1. ") }
                                FormatIconAction(Icons.AutoMirrored.Default.FormatIndentDecrease, "Clear Prefix") { insertLinePrefix("") }
                            }

                            if (activeToolbarGroup == EditorToolbarGroup.ALL) ToolbarVerticalDivider()

                            if (showAlign) {
                                FormatIconAction(Icons.AutoMirrored.Default.FormatAlignLeft, "Align Left") {
                                    insertTextAtSelection("<div align=\"left\">", "</div>")
                                }
                                FormatIconAction(Icons.Default.FormatAlignCenter, "Align Center") {
                                    insertTextAtSelection("<div align=\"center\">", "</div>")
                                }
                                FormatIconAction(Icons.AutoMirrored.Default.FormatAlignRight, "Align Right") {
                                    insertTextAtSelection("<div align=\"right\">", "</div>")
                                }
                            }

                            if (activeToolbarGroup == EditorToolbarGroup.ALL) ToolbarVerticalDivider()

                            if (showInsert) {
                                FormatIconAction(Icons.Default.GridOn, "Insert Table") { showTableSizeDialog = true }
                                FormatIconAction(Icons.Default.Schedule, "Insert Timestamp") {
                                    insertTextAtSelection(currentFriendlyDateTimeStamp())
                                }
                                FormatIconAction(Icons.Default.AutoAwesome, "Insert Template", tint = resolvedColors.accentBar) {
                                    showTemplateSheet = true
                                }
                            }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Metadata Pill Strip (Pin, Reminder, Checklist Progress, Stats)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPinned) {
                    Surface(
                        onClick = {
                            isPinned = false
                            hasDirtyChanges = true
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = BrandAmber.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(12.dp))
                            Text("Pinned", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandAmber)
                        }
                    }
                }

                if (reminderDate != null) {
                    Surface(
                        onClick = { showReminderPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        color = resolvedColors.chipTint,
                        border = BorderStroke(1.dp, resolvedColors.borderTint)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = null, tint = resolvedColors.accentBar, modifier = Modifier.size(12.dp))
                            Text(
                                text = "$reminderDate${if (!reminderTime.isNullOrBlank()) " · $reminderTime" else ""}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (stats.totalTasks > 0) {
                    val allDone = stats.checkedTasks == stats.totalTasks
                    val taskTint = if (allDone) Color(0xFF16A34A) else resolvedColors.accentBar
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = taskTint.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = taskTint, modifier = Modifier.size(12.dp))
                            Text(
                                text = "${stats.checkedTasks}/${stats.totalTasks} done",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = taskTint
                            )
                        }
                    }
                }

                Text(
                    text = if (stats.wordCount > 0) "${stats.wordCount} words · ${stats.charCount} chars · ${stats.readTimeMinutes}m read"
                    else "Updated ${note.updatedAt.take(16)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isReadPreviewMode) {
                // ==========================================
                // INTERACTIVE READ PREVIEW CANVAS
                // ==========================================
                Text(
                    text = title.ifBlank { "Untitled Note" },
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 32.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = resolvedColors.borderTint.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(16.dp))

                val readBlocks = remember(contentValue.text) { parseReadModeBlocks(contentValue.text) }
                if (readBlocks.isEmpty()) {
                    Text(
                        text = "Nothing written yet. Tap Edit above to start writing or insert a template.",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontStyle = FontStyle.Italic
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        readBlocks.forEach { block ->
                            NoteReadBlockView(
                                block = block,
                                isDark = isDark,
                                accentColor = resolvedColors.accentBar,
                                onToggleChecklist = { lineIdx ->
                                    val updated = toggleCheckboxAtLine(contentValue.text, lineIdx)
                                    updateContent(TextFieldValue(updated, TextRange(updated.length)))
                                },
                                onCopyCode = { code ->
                                    clipboardManager.setText(AnnotatedString(code))
                                    feedbackBanner = "Code snippet copied"
                                }
                            )
                        }
                    }
                }
            } else {
                // ==========================================
                // RICH LIVE EDIT CANVAS
                // ==========================================
                BasicTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        hasDirtyChanges = true
                    },
                    textStyle = TextStyle(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 31.sp
                    ),
                    cursorBrush = SolidColor(resolvedColors.accentBar),
                    decorationBox = { inner ->
                        Box {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Note Title",
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("note_editor_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(resolvedColors.accentBar.copy(alpha = 0.65f))
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Quick template prompt when brand new and empty
                if (title.isBlank() && contentValue.text.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BUILT_IN_NOTE_TEMPLATES.drop(1).take(4).forEach { tmpl ->
                            Surface(
                                onClick = {
                                    title = tmpl.defaultTitle
                                    val body = tmpl.contentBuilder()
                                    selectedColorHex = tmpl.cardColorHex
                                    hasDirtyChanges = true
                                    updateContent(TextFieldValue(body, TextRange(body.length)))
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(tmpl.icon, contentDescription = null, tint = resolvedColors.accentBar, modifier = Modifier.size(14.dp))
                                    Text(tmpl.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }

                val visualTransformation = remember(isDark, resolvedColors.accentBar, findMatches, activeSearchRange) {
                    MarkdownVisualTransformation(
                        isDarkTheme = isDark,
                        accentColor = resolvedColors.accentBar,
                        searchRanges = findMatches,
                        activeSearchRange = activeSearchRange
                    )
                }

                BasicTextField(
                    value = contentValue,
                    onValueChange = { updateContent(it) },
                    visualTransformation = visualTransformation,
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                        lineHeight = 24.sp
                    ),
                    cursorBrush = SolidColor(resolvedColors.accentBar),
                    decorationBox = { inner ->
                        Box {
                            if (contentValue.text.isEmpty()) {
                                Text(
                                    text = "Start writing... Use toolbar below for headings, checklists, highlights, tables & code.",
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 380.dp)
                        .testTag("note_editor_content_input")
                )
            }

            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // Dialogs & Sheets
    if (showColorPicker) {
        NoteColorPickerDialog(
            selectedHex = selectedColorHex,
            onSelect = { hex ->
                selectedColorHex = hex
                hasDirtyChanges = true
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }

    if (showReminderPicker) {
        NoteReminderDialog(
            initialDate = reminderDate,
            initialTime = reminderTime,
            accentColor = resolvedColors.accentBar,
            onSave = { d, t ->
                reminderDate = d
                reminderTime = t
                hasDirtyChanges = true
                showReminderPicker = false
                feedbackBanner = "Reminder set for $d · $t"
            },
            onClear = {
                reminderDate = null
                reminderTime = null
                hasDirtyChanges = true
                showReminderPicker = false
                feedbackBanner = "Reminder cleared"
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    if (showTableSizeDialog) {
        NoteTableBuilderDialog(
            accentColor = resolvedColors.accentBar,
            onInsert = { rows, cols ->
                insertTextAtSelection(buildHtmlTableMarkup(rows, cols))
                showTableSizeDialog = false
            },
            onDismiss = { showTableSizeDialog = false }
        )
    }

    if (showMoveSheet && notebooks.isNotEmpty()) {
        MoveNoteToNotebookDialog(
            notebooks = notebooks,
            currentNotebookId = currentNotebookId,
            onSelectNotebook = { targetId ->
                currentNotebookId = targetId
                hasDirtyChanges = true
                onMoveToNotebook(buildCurrentNote(), targetId)
                showMoveSheet = false
                feedbackBanner = "Moved to ${notebooks.firstOrNull { it.id == targetId }?.title ?: "notebook"}"
            },
            onDismiss = { showMoveSheet = false }
        )
    }

    if (showTemplateSheet) {
        NoteTemplatesDialog(
            onSelectTemplate = { tmpl ->
                val generated = tmpl.contentBuilder()
                if (title.isBlank() && tmpl.defaultTitle.isNotBlank()) {
                    title = tmpl.defaultTitle
                }
                if (contentValue.text.isBlank()) {
                    selectedColorHex = tmpl.cardColorHex
                    updateContent(TextFieldValue(generated, TextRange(generated.length)))
                } else if (generated.isNotBlank()) {
                    val combined = contentValue.text.trimEnd() + "\n\n" + generated
                    updateContent(TextFieldValue(combined, TextRange(combined.length)))
                }
                hasDirtyChanges = true
                showTemplateSheet = false
            },
            onDismiss = { showTemplateSheet = false }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Note?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete \"${title.ifBlank { "this note" }}\"? This action cannot be undone.") },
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
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

// ==========================================
// READ PREVIEW BLOCK RENDERER
// ==========================================

@Composable
private fun NoteReadBlockView(
    block: NoteReadBlock,
    isDark: Boolean,
    accentColor: Color,
    onToggleChecklist: (Int) -> Unit,
    onCopyCode: (String) -> Unit
) {
    when (block) {
        is NoteReadBlock.Heading -> {
            val fontSize = when (block.level) {
                1 -> 22.sp
                2 -> 19.sp
                else -> 16.5.sp
            }
            val color = if (block.level == 3) accentColor else MaterialTheme.colorScheme.onSurface
            Text(
                text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                fontSize = fontSize,
                fontWeight = if (block.level == 1) FontWeight.ExtraBold else FontWeight.Bold,
                color = color,
                lineHeight = (fontSize.value + 6).sp,
                modifier = Modifier.padding(top = if (block.level == 1) 6.dp else 4.dp)
            )
        }
        is NoteReadBlock.Checklist -> {
            Surface(
                onClick = { onToggleChecklist(block.lineIndex) },
                shape = RoundedCornerShape(10.dp),
                color = if (block.checked) Color(0xFF16A34A).copy(alpha = if (isDark) 0.14f else 0.08f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                border = BorderStroke(
                    1.dp,
                    if (block.checked) Color(0xFF16A34A).copy(alpha = 0.3f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = if (block.checked) "Completed" else "Incomplete",
                        tint = if (block.checked) Color(0xFF16A34A) else accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        is NoteReadBlock.Bullet -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 9.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is NoteReadBlock.Numbered -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = block.numberLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.widthIn(min = 22.dp)
                )
                Text(
                    text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is NoteReadBlock.Quote -> {
            Surface(
                shape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp, topStart = 4.dp, bottomStart = 4.dp),
                color = accentColor.copy(alpha = if (isDark) 0.14f else 0.08f)
            ) {
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                    Text(
                        text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                        fontSize = 15.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        NoteReadBlock.Divider -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                thickness = 1.dp,
                color = accentColor.copy(alpha = 0.35f)
            )
        }
        is NoteReadBlock.CodeBlock -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) Color(0xFF0F172A) else Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CODE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                        Text(
                            text = "Copy",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF93C5FD),
                            modifier = Modifier.clickable { onCopyCode(block.code) }
                        )
                    }
                    Text(
                        text = block.code,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        }
        is NoteReadBlock.Table -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.background(accentColor.copy(alpha = if (isDark) 0.22f else 0.14f))
                    ) {
                        block.headers.forEach { h ->
                            Text(
                                text = h,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .widthIn(min = 104.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                    block.rows.forEachIndexed { rIdx, row ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.background(
                                if (rIdx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                else Color.Transparent
                            )
                        ) {
                            row.forEach { cell ->
                                Text(
                                    text = cell,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .widthIn(min = 104.dp)
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        is NoteReadBlock.Paragraph -> {
            Text(
                text = parseMarkdownToAnnotatedString(block.text, isDark, accentColor),
                fontSize = 15.5.sp,
                lineHeight = 24.sp,
                textAlign = block.align,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ==========================================
// TOOLBAR MICRO-COMPONENTS
// ==========================================

@Composable
private fun FormatIconAction(
    icon: ImageVector,
    description: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp)
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun FormatLabelAction(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ToolbarVerticalDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
}

// ==========================================
// REUSABLE NOTE DIALOGS & SHEETS
// ==========================================

@Composable
fun NoteColorPickerDialog(
    selectedHex: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note Accent & Tint", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Adapts gracefully to Light & Dark mode.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NOTE_COLOR_OPTIONS.chunked(5).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowItems.forEach { option ->
                            val isSelected = selectedHex.equals(option.hex, ignoreCase = true)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelect(option.hex) }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(option.pastelColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.5.dp,
                                            color = if (isSelected) option.accentColor else option.accentColor.copy(alpha = 0.45f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = option.accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = option.name,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun NoteReminderDialog(
    initialDate: String?,
    initialTime: String?,
    accentColor: Color,
    onSave: (String, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedDate by remember(initialDate) {
        mutableStateOf(initialDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    var selectedTime by remember(initialTime) {
        mutableStateOf(initialTime ?: "09:00 AM")
    }

    fun applyQuickPreset(hoursOffset: Int?, tomorrowAtHour: Int?) {
        val cal = Calendar.getInstance()
        if (hoursOffset != null) {
            cal.add(Calendar.HOUR_OF_DAY, hoursOffset)
        } else if (tomorrowAtHour != null) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, tomorrowAtHour)
            cal.set(Calendar.MINUTE, 0)
        }
        selectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        selectedTime = SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
    }

    fun openDatePicker() {
        val cal = Calendar.getInstance()
        try {
            val parts = selectedDate.split("-")
            if (parts.size == 3) {
                cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
        } catch (_: Exception) {}
        DatePickerDialog(
            context,
            { _, y, m, d -> selectedDate = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d) },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun openTimePicker() {
        val cal = Calendar.getInstance()
        TimePickerDialog(
            context,
            { _, h, min ->
                val amPm = if (h >= 12) "PM" else "AM"
                val h12 = if (h % 12 == 0) 12 else h % 12
                selectedTime = String.format(Locale.US, "%02d:%02d %s", h12, min, amPm)
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            false
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note Reminder", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(onClick = { applyQuickPreset(1, null) }, label = { Text("In 1 hr", fontSize = 12.sp) })
                    AssistChip(onClick = { applyQuickPreset(3, null) }, label = { Text("In 3 hrs", fontSize = 12.sp) })
                    AssistChip(onClick = { applyQuickPreset(null, 9) }, label = { Text("Tomorrow 9 AM", fontSize = 12.sp) })
                }

                OutlinedTextField(
                    value = selectedDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date") },
                    trailingIcon = {
                        IconButton(onClick = { openDatePicker() }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { openDatePicker() }
                )
                OutlinedTextField(
                    value = selectedTime,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Time") },
                    trailingIcon = {
                        IconButton(onClick = { openTimePicker() }) {
                            Icon(Icons.Default.AccessTime, contentDescription = "Pick Time")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { openTimePicker() }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedDate, selectedTime) },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (initialDate != null) {
                    TextButton(onClick = onClear) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun NoteTableBuilderDialog(
    accentColor: Color,
    onInsert: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var rowsInput by remember { mutableStateOf("3") }
    var colsInput by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Table", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Quick presets:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2 to 2, 3 to 3, 4 to 3, 5 to 4).forEach { (r, c) ->
                        val selected = rowsInput == "$r" && colsInput == "$c"
                        FilterChip(
                            selected = selected,
                            onClick = {
                                rowsInput = "$r"
                                colsInput = "$c"
                            },
                            label = { Text("${r}×${c}", fontSize = 12.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rowsInput,
                        onValueChange = { rowsInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Rows") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = colsInput,
                        onValueChange = { colsInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cols") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onInsert(
                        rowsInput.toIntOrNull()?.coerceIn(1, 50) ?: 3,
                        colsInput.toIntOrNull()?.coerceIn(1, 26) ?: 3
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text("Insert Table")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun MoveNoteToNotebookDialog(
    notebooks: List<NotebookEntity>,
    currentNotebookId: String,
    onSelectNotebook: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Notebook", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notebooks, key = { it.id }) { nb ->
                    val isCurrent = nb.id == currentNotebookId
                    Surface(
                        onClick = { onSelectNotebook(nb.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) BrandViolet.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (isCurrent) BorderStroke(1.5.dp, BrandViolet) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp, 36.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            ) {
                                AbstractCanvasCover(preset = nb.coverPreset)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nb.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isCurrent) {
                                    Text("Current notebook", fontSize = 11.sp, color = BrandViolet)
                                }
                            }
                            if (isCurrent) {
                                Icon(Icons.Default.Check, contentDescription = "Current", tint = BrandViolet, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun NoteTemplatesDialog(
    onSelectTemplate: (NoteTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f || isSystemInDarkTheme()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BrandViolet)
                Text("Quick Templates", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BUILT_IN_NOTE_TEMPLATES, key = { it.id }) { tmpl ->
                    val colors = resolveNoteThemeColors(tmpl.cardColorHex, isDark, MaterialTheme.colorScheme.surface)
                    Surface(
                        onClick = { onSelectTemplate(tmpl) },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardTint,
                        border = BorderStroke(1.dp, colors.borderTint),
                        modifier = Modifier.testTag("note_template_${tmpl.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.chipTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tmpl.icon, contentDescription = null, tint = colors.accentBar, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tmpl.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tmpl.subtitle,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Default.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
