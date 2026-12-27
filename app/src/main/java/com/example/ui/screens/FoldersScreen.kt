package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteEntity
import com.example.data.local.SystemFolders
import com.example.data.model.NoteContentCodec
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FolderEditorDialog
import com.example.ui.components.FolderRowItem
import com.example.ui.components.GroupedCardContainer
import com.example.ui.components.HairlineDivider
import com.example.ui.components.NotepadSearchBar
import com.example.ui.components.SectionLabel
import com.example.ui.theme.NotepadTheme
import com.example.ui.util.DateGroupingUtils
import com.example.ui.util.FolderIcons
import com.example.ui.viewmodel.NotepadViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FoldersScreen(
    viewModel: NotepadViewModel,
    onOpenFolder: (folderId: Long, folderName: String) -> Unit,
    onOpenLockedFolder: () -> Unit,
    onOpenNote: (note: NoteEntity) -> Unit,
    onCreateNote: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val folders by viewModel.foldersWithCount.collectAsStateWithLifecycle()
    val allNotesCount by viewModel.allNotesCount.collectAsStateWithLifecycle()
    val lockedNotesCount by viewModel.lockedNotesCount.collectAsStateWithLifecycle()
    val trashCount by viewModel.trashCount.collectAsStateWithLifecycle()
    val allActiveNotes by viewModel.allActiveNotes.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderWithCount?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderWithCount?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val extended = NotepadTheme.extendedColors

    val filteredFolders = remember(folders, searchQuery) {
        if (searchQuery.isBlank()) folders
        else folders.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }

    val searchMatchingNotes = remember(allActiveNotes, searchQuery, unlockedNoteIds) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else allActiveNotes.filter { note ->
            val titleMatch = note.title.contains(q, ignoreCase = true)
            val bodyAllowed = !note.isLocked || unlockedNoteIds.contains(note.id)
            val bodyMatch = bodyAllowed && note.content.contains(q, ignoreCase = true)
            titleMatch || bodyMatch
        }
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
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateNote,
                containerColor = extended.fabContainer,
                contentColor = extended.fabContent,
                shape = RoundedCornerShape(18.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("folders_new_note_fab")
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = stringResource(R.string.action_new_note),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 104.dp
                )
            ) {
                // Header row: "Folders" + quick actions
                item(key = "header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 0.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.folders_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showNewFolderDialog = true },
                            modifier = Modifier.testTag("header_new_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = stringResource(R.string.action_new_folder),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("header_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.action_settings),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Search bar
                item(key = "search") {
                    NotepadSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.search_folders_hint),
                        testTag = "folders_search_input"
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }

                if (searchQuery.isNotBlank()) {
                    // Instant search results
                    if (filteredFolders.isNotEmpty()) {
                        item(key = "search_folders_label") {
                            SectionLabel(text = stringResource(R.string.my_folders_header))
                        }
                        item(key = "search_folders_card") {
                            GroupedCardContainer {
                                filteredFolders.forEachIndexed { index, folder ->
                                    FolderRowItem(
                                        title = folder.name,
                                        count = folder.noteCount,
                                        icon = FolderIcons.iconFor(folder.iconName),
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        onClick = { onOpenFolder(folder.id, folder.name) },
                                        testTag = "search_folder_${folder.id}",
                                        trailingContent = {
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    )
                                    if (index < filteredFolders.lastIndex) {
                                        HairlineDivider()
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }

                    if (searchMatchingNotes.isNotEmpty()) {
                        item(key = "search_notes_label") {
                            SectionLabel(text = stringResource(R.string.search_results_header))
                        }
                        item(key = "search_notes_card") {
                            GroupedCardContainer {
                                searchMatchingNotes.forEachIndexed { index, note ->
                                    QuickSearchNoteRow(
                                        note = note,
                                        isRevealed = !note.isLocked || unlockedNoteIds.contains(note.id),
                                        onClick = { onOpenNote(note) }
                                    )
                                    if (index < searchMatchingNotes.lastIndex) {
                                        HairlineDivider(startPaddingDp = 16)
                                    }
                                }
                            }
                        }
                    }

                    if (filteredFolders.isEmpty() && searchMatchingNotes.isEmpty()) {
                        item(key = "search_empty") {
                            EmptyStateView(
                                icon = Icons.Outlined.FolderOpen,
                                title = stringResource(R.string.empty_search_title),
                                subtitle = stringResource(R.string.empty_search_subtitle)
                            )
                        }
                    }
                } else {
                    // Default System Folders Card
                    item(key = "system_label") {
                        SectionLabel(text = stringResource(R.string.quick_access_header))
                    }
                    item(key = "system_card") {
                        val allNotesTitle = stringResource(R.string.all_notes_title)
                        val trashTitle = stringResource(R.string.trash_title)
                        GroupedCardContainer {
                            FolderRowItem(
                                title = allNotesTitle,
                                count = allNotesCount,
                                icon = Icons.Outlined.Description,
                                iconTint = MaterialTheme.colorScheme.primary,
                                onClick = { onOpenFolder(SystemFolders.ALL_NOTES_ID, allNotesTitle) },
                                testTag = "folder_all_notes",
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            )
                            HairlineDivider()
                            FolderRowItem(
                                title = stringResource(R.string.locked_notes_title),
                                count = lockedNotesCount,
                                icon = Icons.Outlined.Lock,
                                iconTint = extended.lockAccent,
                                onClick = onOpenLockedFolder,
                                testTag = "folder_locked_notes",
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            )
                            HairlineDivider()
                            FolderRowItem(
                                title = trashTitle,
                                count = trashCount,
                                icon = Icons.Outlined.DeleteOutline,
                                iconTint = extended.trashAccent,
                                onClick = { onOpenFolder(SystemFolders.TRASH_ID, trashTitle) },
                                testTag = "folder_trash",
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    // Custom Folders section header
                    item(key = "custom_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel(
                                text = stringResource(R.string.my_folders_header),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showNewFolderDialog = true },
                                modifier = Modifier.testTag("inline_new_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_new_folder),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    if (folders.isEmpty()) {
                        item(key = "custom_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                EmptyStateView(
                                    icon = Icons.Outlined.FolderOpen,
                                    title = stringResource(R.string.empty_folders_title),
                                    subtitle = stringResource(R.string.empty_folders_subtitle),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    } else {
                        item(key = "custom_folders_card") {
                            GroupedCardContainer {
                                folders.forEachIndexed { index, folder ->
                                    CustomFolderRow(
                                        folder = folder,
                                        onClick = { onOpenFolder(folder.id, folder.name) },
                                        onRename = { folderToRename = folder },
                                        onDelete = { folderToDelete = folder }
                                    )
                                    if (index < folders.lastIndex) {
                                        HairlineDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        FolderEditorDialog(
            title = stringResource(R.string.dialog_new_folder_title),
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name, iconKey ->
                viewModel.createFolder(name, iconKey)
                showNewFolderDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_folder_created))
                }
            }
        )
    }

    folderToRename?.let { target ->
        FolderEditorDialog(
            title = stringResource(R.string.dialog_rename_folder_title),
            initialName = target.name,
            initialIconKey = target.iconName,
            showIconPicker = false,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { folderToRename = null },
            onConfirm = { newName, _ ->
                viewModel.renameFolder(target.id, newName)
                folderToRename = null
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_folder_renamed))
                }
            }
        )
    }

    folderToDelete?.let { target ->
        ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_delete_folder_title),
            message = stringResource(R.string.dialog_delete_folder_message, target.name),
            confirmLabel = stringResource(R.string.action_delete),
            onDismiss = { folderToDelete = null },
            onConfirm = {
                viewModel.deleteFolder(target.id)
                folderToDelete = null
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_folder_deleted))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomFolderRow(
    folder: FolderWithCount,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true }
                )
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                .testTag("custom_folder_${folder.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = FolderIcons.iconFor(folder.iconName),
                contentDescription = stringResource(R.string.cd_folder_icon),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = folder.noteCount.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp)
            )
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("folder_menu_${folder.id}")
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
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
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
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSearchNoteRow(
    note: NoteEntity,
    isRevealed: Boolean,
    onClick: () -> Unit
) {
    val extended = NotepadTheme.extendedColors
    val displayTitle = note.title.ifBlank { stringResource(R.string.untitled_note) }
    val preview = if (!isRevealed) {
        stringResource(R.string.locked_note_preview)
    } else {
        NoteContentCodec.buildPreviewText(note.content, maxLines = 1)
            .ifBlank { stringResource(R.string.no_additional_text) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.cd_pinned_badge),
                        tint = extended.pinAccent,
                        modifier = Modifier
                            .size(15.dp)
                            .padding(end = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = DateGroupingUtils.formatListTimestamp(note.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (note.isLocked) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = stringResource(R.string.cd_locked_badge),
                tint = extended.lockAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
