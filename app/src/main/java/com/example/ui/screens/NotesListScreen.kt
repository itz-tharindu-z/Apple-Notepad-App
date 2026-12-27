package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.SystemFolders
import com.example.data.model.NoteContentCodec
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.NotepadSearchBar
import com.example.ui.components.SectionLabel
import com.example.ui.theme.NotepadTheme
import com.example.ui.util.DateGroupingUtils
import com.example.ui.util.TimeBucket
import com.example.ui.viewmodel.NotepadViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesListScreen(
    folderId: Long,
    initialTitle: String,
    viewModel: NotepadViewModel,
    onNavigateBack: () -> Unit,
    onOpenNote: (note: NoteEntity) -> Unit,
    onCreateNote: (targetFolderId: Long?, lockByDefault: Boolean) -> Unit,
    onRequestAuthForAction: (title: String, subtitle: String, onAuthenticated: () -> Unit) -> Unit
) {
    val isTrash = folderId == SystemFolders.TRASH_ID
    val isLockedFolder = folderId == SystemFolders.LOCKED_NOTES_ID
    val isAllNotes = folderId == SystemFolders.ALL_NOTES_ID

    val notes by viewModel.observeNotesForFolder(folderId).collectAsStateWithLifecycle(initialValue = emptyList())
    val allFolders by viewModel.allFolders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()
    val isLockedFolderUnlocked by viewModel.isLockedFolderUnlocked.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var noteToMove by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDeletePerm by remember { mutableStateOf<NoteEntity?>(null) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val extended = NotepadTheme.extendedColors

    val resolvedTitle = when (folderId) {
        SystemFolders.ALL_NOTES_ID -> stringResource(R.string.all_notes_title)
        SystemFolders.LOCKED_NOTES_ID -> stringResource(R.string.locked_notes_title)
        SystemFolders.TRASH_ID -> stringResource(R.string.trash_title)
        else -> allFolders.firstOrNull { it.id == folderId }?.name ?: initialTitle
    }

    val folderGateActive = isLockedFolder && settings.requireBiometricForLocked && !isLockedFolderUnlocked

    val filteredNotes = remember(notes, searchQuery, unlockedNoteIds, settings.requireBiometricForLocked) {
        val q = searchQuery.trim()
        if (q.isEmpty()) notes
        else notes.filter { note ->
            val titleMatch = note.title.contains(q, ignoreCase = true)
            val bodyVisible = !note.isLocked || !settings.requireBiometricForLocked || unlockedNoteIds.contains(note.id)
            val bodyMatch = bodyVisible && note.content.contains(q, ignoreCase = true)
            titleMatch || bodyMatch
        }
    }

    val groupedNotes = remember(filteredNotes, isTrash) {
        DateGroupingUtils.groupNotes(filteredNotes, isTrash = isTrash)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            )
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!folderGateActive) {
                            val countText = if (notes.size == 1) {
                                stringResource(R.string.note_count_singular, notes.size)
                            } else {
                                stringResource(R.string.note_count_plural, notes.size)
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("notes_list_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    if (isTrash && notes.isNotEmpty()) {
                        TextButton(
                            onClick = { showEmptyTrashDialog = true },
                            modifier = Modifier.testTag("empty_trash_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_empty_trash),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (!isTrash && !folderGateActive) {
                FloatingActionButton(
                    onClick = {
                        val targetFolder = folderId.takeIf { it > 0L }
                        onCreateNote(targetFolder, isLockedFolder)
                    },
                    containerColor = extended.fabContainer,
                    contentColor = extended.fabContent,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("notes_list_new_note_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = stringResource(R.string.action_new_note),
                        modifier = Modifier.size(26.dp)
                    )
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
            if (folderGateActive) {
                LockedFolderGateView(
                    onUnlockClick = {
                        onRequestAuthForAction(
                            context.getString(R.string.biometric_prompt_folder_title),
                            context.getString(R.string.biometric_prompt_folder_subtitle)
                        ) {
                            viewModel.markLockedFolderUnlocked(true)
                        }
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 104.dp
                    )
                ) {
                    item(key = "search_bar") {
                        NotepadSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.search_notes_hint),
                            testTag = "notes_search_input"
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    if (isTrash && notes.isNotEmpty()) {
                        item(key = "trash_banner") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = stringResource(R.string.trash_banner_info),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    if (groupedNotes.isEmpty()) {
                        item(key = "empty_state") {
                            val (icon, titleRes, subtitleRes) = when {
                                searchQuery.isNotBlank() -> Triple(
                                    Icons.Outlined.Description,
                                    R.string.empty_search_title,
                                    R.string.empty_search_subtitle
                                )
                                isTrash -> Triple(
                                    Icons.Outlined.DeleteOutline,
                                    R.string.empty_trash_title,
                                    R.string.empty_trash_subtitle
                                )
                                isLockedFolder -> Triple(
                                    Icons.Outlined.Lock,
                                    R.string.empty_locked_title,
                                    R.string.empty_locked_subtitle
                                )
                                else -> Triple(
                                    Icons.Outlined.Description,
                                    R.string.empty_notes_title,
                                    R.string.empty_notes_subtitle
                                )
                            }
                            EmptyStateView(
                                icon = icon,
                                title = stringResource(titleRes),
                                subtitle = stringResource(subtitleRes)
                            )
                        }
                    } else {
                        groupedNotes.forEach { group ->
                            item(key = "header_${group.bucket.name}") {
                                val labelRes = when (group.bucket) {
                                    TimeBucket.PINNED -> R.string.pinned_section
                                    TimeBucket.TODAY -> R.string.today_section
                                    TimeBucket.PREVIOUS_7_DAYS -> R.string.previous_7_days_section
                                    TimeBucket.OLDER -> R.string.older_section
                                }
                                SectionLabel(text = stringResource(labelRes).uppercase())
                            }

                            item(key = "group_card_${group.bucket.name}") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        group.notes.forEachIndexed { index, note ->
                                            val isRevealed = !note.isLocked ||
                                                !settings.requireBiometricForLocked ||
                                                unlockedNoteIds.contains(note.id)

                                            SwipeableNoteRow(
                                                note = note,
                                                isTrash = isTrash,
                                                isRevealed = isRevealed,
                                                showFolderTag = isAllNotes || isLockedFolder,
                                                folderName = allFolders.firstOrNull { it.id == note.folderId }?.name,
                                                onClick = { onOpenNote(note) },
                                                onTogglePin = {
                                                    val next = !note.isPinned
                                                    viewModel.setNotePinned(note.id, next)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(
                                                                if (next) R.string.msg_note_pinned
                                                                else R.string.msg_note_unpinned
                                                            )
                                                        )
                                                    }
                                                },
                                                onToggleLock = {
                                                    if (note.isLocked && settings.requireBiometricForLocked && !unlockedNoteIds.contains(note.id)) {
                                                        onRequestAuthForAction(
                                                            context.getString(R.string.biometric_prompt_action_title),
                                                            context.getString(R.string.biometric_prompt_unlock_action_subtitle)
                                                        ) {
                                                            viewModel.setNoteLocked(note.id, false)
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(
                                                                    context.getString(R.string.msg_note_unlocked)
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        val next = !note.isLocked
                                                        viewModel.setNoteLocked(note.id, next)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                context.getString(
                                                                    if (next) R.string.msg_note_locked
                                                                    else R.string.msg_note_unlocked
                                                                )
                                                            )
                                                        }
                                                    }
                                                },
                                                onMove = { noteToMove = note },
                                                onDeleteOrTrash = {
                                                    if (isTrash) {
                                                        noteToDeletePerm = note
                                                    } else {
                                                        viewModel.moveNoteToTrash(note.id)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                context.getString(R.string.msg_note_moved_to_trash)
                                                            )
                                                        }
                                                    }
                                                },
                                                onRestore = {
                                                    viewModel.restoreNoteFromTrash(note.id)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(R.string.msg_note_restored)
                                                        )
                                                    }
                                                }
                                            )
                                            if (index < group.notes.lastIndex) {
                                                HairlineDivider(startPaddingDp = 16)
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    noteToMove?.let { note ->
        MoveToFolderDialog(
            folders = allFolders,
            currentFolderId = note.folderId,
            onDismiss = { noteToMove = null },
            onSelectFolder = { targetId, targetName ->
                viewModel.moveNoteToFolder(note.id, targetId)
                noteToMove = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.msg_note_moved_to_folder, targetName)
                    )
                }
            }
        )
    }

    noteToDeletePerm?.let { note ->
        ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_delete_note_perm_title),
            message = stringResource(R.string.dialog_delete_note_perm_message),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onDismiss = { noteToDeletePerm = null },
            onConfirm = {
                viewModel.deleteNotePermanently(note.id)
                noteToDeletePerm = null
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_note_deleted_permanently))
                }
            }
        )
    }

    if (showEmptyTrashDialog) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_empty_trash_title),
            message = stringResource(R.string.dialog_empty_trash_message),
            confirmLabel = stringResource(R.string.action_empty_trash),
            onDismiss = { showEmptyTrashDialog = false },
            onConfirm = {
                viewModel.emptyTrash()
                showEmptyTrashDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_trash_emptied))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SwipeableNoteRow(
    note: NoteEntity,
    isTrash: Boolean,
    isRevealed: Boolean,
    showFolderTag: Boolean,
    folderName: String?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleLock: () -> Unit,
    onMove: () -> Unit,
    onDeleteOrTrash: () -> Unit,
    onRestore: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val extended = NotepadTheme.extendedColors

    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                if (isTrash) onRestore() else onTogglePin()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.EndToStart -> {
                onDeleteOrTrash()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd ->
                        if (isTrash) MaterialTheme.colorScheme.primary else extended.pinAccent
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                    else -> Color.Transparent
                },
                label = "swipe_bg"
            )
            val icon = when (direction) {
                SwipeToDismissBoxValue.StartToEnd ->
                    if (isTrash) Icons.Rounded.RestoreFromTrash else Icons.Rounded.PushPin
                SwipeToDismissBoxValue.EndToStart ->
                    if (isTrash) Icons.Rounded.DeleteForever else Icons.Rounded.Delete
                else -> null
            }
            val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 24.dp),
                contentAlignment = alignment
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    ) {
        val displayTitle = note.title.ifBlank { stringResource(R.string.untitled_note) }
        val preview = when {
            !isRevealed -> stringResource(R.string.locked_note_preview)
            else -> NoteContentCodec.buildPreviewText(note.content, maxLines = 1)
                .ifBlank { stringResource(R.string.no_additional_text) }
        }
        val timestampText = DateGroupingUtils.formatListTimestamp(
            if (isTrash) note.deletedAt ?: note.updatedAt else note.updatedAt
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = { menuExpanded = true }
                    )
                    .padding(start = 18.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                    .testTag("note_card_${note.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isTrash && note.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.cd_pinned_badge),
                                tint = extended.pinAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (note.isLocked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.cd_locked_badge),
                                tint = extended.lockAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = timestampText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!isRevealed) extended.lockAccent
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (showFolderTag && !folderName.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = folderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("note_menu_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (isTrash) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_restore)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRestore()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(R.string.action_delete_permanently),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteForever,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteOrTrash()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (note.isPinned) R.string.action_unpin
                                            else R.string.action_pin
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PushPin, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onTogglePin()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (note.isLocked) R.string.action_unlock
                                            else R.string.action_lock
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (note.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleLock()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_move)) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMove()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(R.string.action_delete),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteOrTrash()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedFolderGateView(
    onUnlockClick: () -> Unit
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
            text = stringResource(R.string.locked_folder_gate_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.locked_folder_gate_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onUnlockClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
            modifier = Modifier.testTag("unlock_folder_button")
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
