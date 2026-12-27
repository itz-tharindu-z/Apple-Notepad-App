package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.model.BlockType
import com.example.data.model.NoteBlock
import com.example.data.model.NoteContentCodec
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.editor.InlineFormattingHelper
import com.example.ui.editor.MarkdownVisualTransformation
import com.example.ui.theme.NotepadTheme
import com.example.ui.util.DateGroupingUtils
import com.example.ui.viewmodel.NotepadViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long,
    viewModel: NotepadViewModel,
    onNavigateBack: () -> Unit,
    onRequestAuthForAction: (title: String, subtitle: String, onAuthenticated: () -> Unit) -> Unit
) {
    val noteState by viewModel.observeNoteById(noteId).collectAsStateWithLifecycle(initialValue = null)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val extended = NotepadTheme.extendedColors

    var loadedNote by remember(noteId) { mutableStateOf<NoteEntity?>(null) }
    var isInitialized by remember(noteId) { mutableStateOf(false) }

    var title by remember(noteId) { mutableStateOf("") }
    val blocks = remember(noteId) { mutableStateListOf<NoteBlock>() }
    val fieldValues = remember(noteId) { mutableStateMapOf<String, TextFieldValue>() }
    val focusRequesters = remember(noteId) { mutableStateMapOf<String, FocusRequester>() }
    var focusedBlockId by remember(noteId) { mutableStateOf<String?>(null) }
    var pendingFocusBlockId by remember(noteId) { mutableStateOf<String?>(null) }

    var hasUserEdited by remember(noteId) { mutableStateOf(false) }
    var showSavedIndicator by remember { mutableStateOf(false) }
    var showDeletePermDialog by remember { mutableStateOf(false) }

    // Initialize local editor state once note arrives from Room
    LaunchedEffect(noteState) {
        val note = noteState ?: return@LaunchedEffect
        if (!isInitialized) {
            loadedNote = note
            title = note.title
            val parsed = NoteContentCodec.parseToBlocks(note.content)
            blocks.clear()
            blocks.addAll(parsed)
            fieldValues.clear()
            parsed.forEach { block ->
                fieldValues[block.id] = TextFieldValue(block.text)
            }
            focusedBlockId = parsed.firstOrNull()?.id
            isInitialized = true
        } else {
            // Keep metadata flags (pin/lock/deleted) synced with Room updates
            loadedNote = note
        }
    }

    // Request focus cleanly after inserting a new checklist/bullet block
    LaunchedEffect(pendingFocusBlockId) {
        val targetId = pendingFocusBlockId ?: return@LaunchedEffect
        delay(40)
        focusRequesters[targetId]?.let { requester ->
            runCatching { requester.requestFocus() }
        }
        focusedBlockId = targetId
        pendingFocusBlockId = null
    }

    fun currentSerializedContent(): String {
        val syncedBlocks = blocks.map { b ->
            val tfv = fieldValues[b.id]
            if (tfv != null) b.copy(text = tfv.text) else b
        }
        return NoteContentCodec.serializeBlocks(syncedBlocks)
    }

    fun persistNow() {
        val base = loadedNote ?: return
        if (!isInitialized || base.isDeleted) return
        val contentStr = currentSerializedContent()
        if (title != base.title || contentStr != base.content) {
            val updated = base.copy(title = title, content = contentStr)
            loadedNote = updated
            viewModel.saveNote(updated)
        }
    }

    // Auto-save debounce
    val contentSnapshot = blocks.joinToString("\u0000") { b ->
        "${b.id}|${b.type}|${b.checked}|${fieldValues[b.id]?.text ?: b.text}"
    }
    LaunchedEffect(title, contentSnapshot, isInitialized) {
        if (!isInitialized || !hasUserEdited) return@LaunchedEffect
        delay(350)
        persistNow()
        showSavedIndicator = true
        delay(1400)
        showSavedIndicator = false
    }

    // Save or clean up empty note when exiting
    fun finishAndGoBack() {
        val base = loadedNote
        if (base != null && isInitialized) {
            val contentStr = currentSerializedContent()
            if (base.isDeleted) {
                onNavigateBack()
                return
            }
            if (title.isBlank() && contentStr.isBlank()) {
                viewModel.cleanupIfEmpty(base.id, title, contentStr)
            } else {
                persistNow()
            }
        }
        onNavigateBack()
    }

    BackHandler {
        finishAndGoBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            val base = loadedNote
            if (base != null && isInitialized && !base.isDeleted) {
                val contentStr = currentSerializedContent()
                if (title != base.title || contentStr != base.content) {
                    viewModel.saveNote(base.copy(title = title, content = contentStr))
                }
            }
        }
    }

    val currentNote = loadedNote
    val isLockedHidden = currentNote != null &&
        currentNote.isLocked &&
        settings.requireBiometricForLocked &&
        !unlockedNoteIds.contains(currentNote.id)
    val isReadOnlyTrash = currentNote?.isDeleted == true

    val markerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val markdownTransformation = remember(markerColor) {
        MarkdownVisualTransformation(markerColor = markerColor)
    }

    // Formatting toolbar action helpers
    fun applyInlineStyle(marker: String) {
        if (isReadOnlyTrash || isLockedHidden) return
        val targetId = focusedBlockId ?: blocks.lastOrNull()?.id ?: return
        val current = fieldValues[targetId] ?: return
        fieldValues[targetId] = InlineFormattingHelper.toggleMarker(current, marker)
        hasUserEdited = true
    }

    fun toggleBlockType(targetType: BlockType) {
        if (isReadOnlyTrash || isLockedHidden) return
        val targetId = focusedBlockId ?: blocks.lastOrNull()?.id
        val index = blocks.indexOfFirst { it.id == targetId }
        if (index == -1) {
            val newBlock = NoteBlock(type = targetType, text = "", checked = false)
            blocks.add(newBlock)
            fieldValues[newBlock.id] = TextFieldValue("")
            pendingFocusBlockId = newBlock.id
            hasUserEdited = true
            return
        }

        val existing = blocks[index]
        val currentText = fieldValues[existing.id]?.text ?: existing.text

        if (existing.type == targetType) {
            // Convert back to plain text block
            blocks[index] = existing.copy(type = BlockType.TEXT, text = currentText, checked = false)
        } else if (existing.type == BlockType.TEXT && currentText.contains("\n")) {
            // Split paragraph lines into individual list items at the last line
            val tfv = fieldValues[existing.id] ?: TextFieldValue(currentText)
            val cursor = tfv.selection.start.coerceIn(0, currentText.length)
            val lineStart = currentText.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)) + 1
            val before = currentText.substring(0, lineStart).trimEnd('\n')
            val activeLine = currentText.substring(lineStart)

            val newListBlock = NoteBlock(type = targetType, text = activeLine, checked = false)
            if (before.isNotEmpty()) {
                blocks[index] = existing.copy(text = before)
                fieldValues[existing.id] = TextFieldValue(before)
                blocks.add(index + 1, newListBlock)
            } else {
                blocks[index] = newListBlock
                fieldValues.remove(existing.id)
            }
            fieldValues[newListBlock.id] = TextFieldValue(
                text = activeLine,
                selection = TextRange(activeLine.length)
            )
            pendingFocusBlockId = newListBlock.id
        } else {
            blocks[index] = existing.copy(
                type = targetType,
                text = currentText,
                checked = if (targetType == BlockType.CHECKLIST) existing.checked else false
            )
            pendingFocusBlockId = existing.id
        }
        hasUserEdited = true
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.ime)
                )
            )
        },
        topBar = {
            TopAppBar(
                title = {
                    AnimatedVisibility(
                        visible = showSavedIndicator && !isLockedHidden,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = stringResource(R.string.msg_saved_locally),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { finishAndGoBack() },
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    if (currentNote != null && !isLockedHidden) {
                        if (isReadOnlyTrash) {
                            IconButton(
                                onClick = {
                                    viewModel.restoreNoteFromTrash(currentNote.id)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.msg_note_restored)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("editor_restore_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestoreFromTrash,
                                    contentDescription = stringResource(R.string.action_restore),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { showDeletePermDialog = true },
                                modifier = Modifier.testTag("editor_delete_perm_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = stringResource(R.string.action_delete_permanently),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            // Lock / Unlock toggle
                            IconButton(
                                onClick = {
                                    val nextLocked = !currentNote.isLocked
                                    persistNow()
                                    viewModel.setNoteLocked(
                                        noteId = currentNote.id,
                                        locked = nextLocked,
                                        keepUnlockedInSession = nextLocked
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(
                                                if (nextLocked) R.string.msg_note_locked
                                                else R.string.msg_note_unlocked
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("editor_lock_button")
                            ) {
                                Icon(
                                    imageVector = if (currentNote.isLocked) Icons.Rounded.Lock else Icons.Outlined.LockOpen,
                                    contentDescription = stringResource(
                                        if (currentNote.isLocked) R.string.action_unlock
                                        else R.string.action_lock
                                    ),
                                    tint = if (currentNote.isLocked) extended.lockAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Pin toggle
                            IconButton(
                                onClick = {
                                    val nextPinned = !currentNote.isPinned
                                    persistNow()
                                    viewModel.setNotePinned(currentNote.id, nextPinned)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(
                                                if (nextPinned) R.string.msg_note_pinned
                                                else R.string.msg_note_unpinned
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("editor_pin_button")
                            ) {
                                Icon(
                                    imageVector = if (currentNote.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = stringResource(
                                        if (currentNote.isPinned) R.string.action_unpin
                                        else R.string.action_pin
                                    ),
                                    tint = if (currentNote.isPinned) extended.pinAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Share button
                            IconButton(
                                onClick = {
                                    DateGroupingUtils.shareNote(
                                        context = context,
                                        title = title,
                                        content = currentSerializedContent()
                                    )
                                },
                                modifier = Modifier.testTag("editor_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Delete (move to Trash)
                            IconButton(
                                onClick = {
                                    viewModel.moveNoteToTrash(currentNote.id)
                                    onNavigateBack()
                                },
                                modifier = Modifier.testTag("editor_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (currentNote != null && !isLockedHidden && !isReadOnlyTrash) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                ) {
                    Column {
                        HorizontalDivider(thickness = 0.6.dp, color = extended.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { applyInlineStyle("**") },
                                    modifier = Modifier.testTag("toolbar_bold_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FormatBold,
                                        contentDescription = stringResource(R.string.format_bold),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { applyInlineStyle("*") },
                                    modifier = Modifier.testTag("toolbar_italic_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FormatItalic,
                                        contentDescription = stringResource(R.string.format_italic),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { toggleBlockType(BlockType.CHECKLIST) },
                                    modifier = Modifier.testTag("toolbar_checklist_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.format_checklist),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { toggleBlockType(BlockType.BULLET) },
                                    modifier = Modifier.testTag("toolbar_bullet_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                        contentDescription = stringResource(R.string.format_bullet),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = { focusManager.clearFocus() },
                                modifier = Modifier.testTag("toolbar_hide_keyboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardHide,
                                    contentDescription = stringResource(R.string.format_hide_keyboard),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                currentNote == null -> Unit
                isLockedHidden -> {
                    LockedNoteOverlay(
                        onUnlock = {
                            onRequestAuthForAction(
                                context.getString(R.string.biometric_prompt_note_title),
                                context.getString(R.string.biometric_prompt_note_subtitle)
                            ) {
                                viewModel.markNoteUnlocked(currentNote.id)
                            }
                        }
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        if (isReadOnlyTrash) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = stringResource(R.string.msg_note_in_trash_readonly),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        // Subtle last-edited timestamp
                        Text(
                            text = DateGroupingUtils.formatEditorTimestamp(currentNote.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            textAlign = TextAlign.Center
                        )

                        // Title input
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.note_title_hint),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = {
                                    title = it.replace("\n", "")
                                    hasUserEdited = true
                                },
                                readOnly = isReadOnlyTrash,
                                textStyle = MaterialTheme.typography.headlineMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Body blocks
                        blocks.forEachIndexed { index, block ->
                            val tfv = fieldValues[block.id] ?: TextFieldValue(block.text)
                            val requester = focusRequesters.getOrPut(block.id) { FocusRequester() }

                            when (block.type) {
                                BlockType.TEXT -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        if (tfv.text.isEmpty() && index == 0 && blocks.size == 1) {
                                            Text(
                                                text = stringResource(R.string.note_body_hint),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            )
                                        }
                                        BasicTextField(
                                            value = tfv,
                                            onValueChange = { newValue ->
                                                fieldValues[block.id] = newValue
                                                hasUserEdited = true
                                            },
                                            readOnly = isReadOnlyTrash,
                                            visualTransformation = markdownTransformation,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(requester)
                                                .onFocusChanged { fs ->
                                                    if (fs.isFocused) focusedBlockId = block.id
                                                }
                                                .testTag("editor_text_block_$index")
                                        )
                                    }
                                }

                                BlockType.CHECKLIST -> {
                                    ChecklistBlockRow(
                                        block = block,
                                        value = tfv,
                                        readOnly = isReadOnlyTrash,
                                        focusRequester = requester,
                                        visualTransformation = markdownTransformation,
                                        onFocused = { focusedBlockId = block.id },
                                        onToggleCheck = {
                                            if (!isReadOnlyTrash) {
                                                blocks[index] = block.copy(checked = !block.checked)
                                                hasUserEdited = true
                                            }
                                        },
                                        onValueChange = { newValue ->
                                            val insertedNewline = newValue.text.contains("\n")
                                            if (insertedNewline) {
                                                val clean = newValue.text.replace("\n", "")
                                                if (clean.isEmpty()) {
                                                    // Enter on empty item converts back to plain text
                                                    blocks[index] = block.copy(
                                                        type = BlockType.TEXT,
                                                        text = "",
                                                        checked = false
                                                    )
                                                    fieldValues[block.id] = TextFieldValue("")
                                                } else {
                                                    val splitPos = newValue.text.indexOf('\n')
                                                    val firstPart = newValue.text.substring(0, splitPos)
                                                    val secondPart = newValue.text.substring(splitPos + 1).replace("\n", "")
                                                    blocks[index] = block.copy(text = firstPart)
                                                    fieldValues[block.id] = TextFieldValue(firstPart)
                                                    val nextBlock = NoteBlock(
                                                        type = BlockType.CHECKLIST,
                                                        text = secondPart,
                                                        checked = false
                                                    )
                                                    blocks.add(index + 1, nextBlock)
                                                    fieldValues[nextBlock.id] = TextFieldValue(
                                                        text = secondPart,
                                                        selection = TextRange(0)
                                                    )
                                                    pendingFocusBlockId = nextBlock.id
                                                }
                                            } else {
                                                fieldValues[block.id] = newValue
                                            }
                                            hasUserEdited = true
                                        },
                                        onRemove = {
                                            if (!isReadOnlyTrash) {
                                                if (blocks.size > 1) {
                                                    blocks.removeAt(index)
                                                    fieldValues.remove(block.id)
                                                } else {
                                                    blocks[index] = block.copy(type = BlockType.TEXT, checked = false)
                                                }
                                                hasUserEdited = true
                                            }
                                        }
                                    )
                                }

                                BlockType.BULLET -> {
                                    BulletBlockRow(
                                        value = tfv,
                                        readOnly = isReadOnlyTrash,
                                        focusRequester = requester,
                                        visualTransformation = markdownTransformation,
                                        onFocused = { focusedBlockId = block.id },
                                        onValueChange = { newValue ->
                                            val insertedNewline = newValue.text.contains("\n")
                                            if (insertedNewline) {
                                                val clean = newValue.text.replace("\n", "")
                                                if (clean.isEmpty()) {
                                                    blocks[index] = block.copy(type = BlockType.TEXT, text = "")
                                                    fieldValues[block.id] = TextFieldValue("")
                                                } else {
                                                    val splitPos = newValue.text.indexOf('\n')
                                                    val firstPart = newValue.text.substring(0, splitPos)
                                                    val secondPart = newValue.text.substring(splitPos + 1).replace("\n", "")
                                                    blocks[index] = block.copy(text = firstPart)
                                                    fieldValues[block.id] = TextFieldValue(firstPart)
                                                    val nextBlock = NoteBlock(
                                                        type = BlockType.BULLET,
                                                        text = secondPart
                                                    )
                                                    blocks.add(index + 1, nextBlock)
                                                    fieldValues[nextBlock.id] = TextFieldValue(
                                                        text = secondPart,
                                                        selection = TextRange(0)
                                                    )
                                                    pendingFocusBlockId = nextBlock.id
                                                }
                                            } else {
                                                fieldValues[block.id] = newValue
                                            }
                                            hasUserEdited = true
                                        },
                                        onRemove = {
                                            if (!isReadOnlyTrash) {
                                                if (blocks.size > 1) {
                                                    blocks.removeAt(index)
                                                    fieldValues.remove(block.id)
                                                } else {
                                                    blocks[index] = block.copy(type = BlockType.TEXT)
                                                }
                                                hasUserEdited = true
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Generous writing tap zone below blocks
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clickable(
                                    enabled = !isReadOnlyTrash,
                                    interactionSource = null,
                                    indication = null
                                ) {
                                    val last = blocks.lastOrNull()
                                    if (last != null && last.type == BlockType.TEXT) {
                                        pendingFocusBlockId = last.id
                                    } else {
                                        val newBlock = NoteBlock(type = BlockType.TEXT, text = "")
                                        blocks.add(newBlock)
                                        fieldValues[newBlock.id] = TextFieldValue("")
                                        pendingFocusBlockId = newBlock.id
                                    }
                                }
                        )
                    }
                }
            }
        }
    }

    if (showDeletePermDialog && currentNote != null) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_delete_note_perm_title),
            message = stringResource(R.string.dialog_delete_note_perm_message),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onDismiss = { showDeletePermDialog = false },
            onConfirm = {
                showDeletePermDialog = false
                viewModel.deleteNotePermanently(currentNote.id)
                onNavigateBack()
            }
        )
    }
}

@Composable
private fun ChecklistBlockRow(
    block: NoteBlock,
    value: TextFieldValue,
    readOnly: Boolean,
    focusRequester: FocusRequester,
    visualTransformation: MarkdownVisualTransformation,
    onFocused: () -> Unit,
    onToggleCheck: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    if (block.checked) MaterialTheme.colorScheme.primary
                    else androidx.compose.ui.graphics.Color.Transparent
                )
                .border(
                    width = 1.8.dp,
                    color = if (block.checked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    shape = CircleShape
                )
                .clickable(enabled = !readOnly, onClick = onToggleCheck)
                .testTag("checklist_toggle_${block.id}"),
            contentAlignment = Alignment.Center
        ) {
            if (block.checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.cd_checklist_checkbox),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.text.isEmpty()) {
                Text(
                    text = stringResource(R.string.checklist_item_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = readOnly,
                visualTransformation = visualTransformation,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFocused() }
            )
        }
        if (!readOnly && value.text.isEmpty()) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BulletBlockRow(
    value: TextFieldValue,
    readOnly: Boolean,
    focusRequester: FocusRequester,
    visualTransformation: MarkdownVisualTransformation,
    onFocused: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(14.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused) onFocused() }
        )
        if (!readOnly && value.text.isEmpty()) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LockedNoteOverlay(
    onUnlock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.biometric_prompt_note_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.locked_note_preview),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onUnlock,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
            modifier = Modifier.testTag("editor_unlock_note_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_authenticate),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
