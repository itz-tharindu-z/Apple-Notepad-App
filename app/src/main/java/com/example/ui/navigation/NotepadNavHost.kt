package com.example.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.SystemFolders
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricAuthResult
import com.example.ui.components.BiometricUnavailableDialog
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.NotepadViewModel

object NotepadRoutes {
    const val FOLDERS = "folders"
    const val NOTES_LIST = "notes/{folderId}?title={title}"
    const val EDITOR = "editor/{noteId}"
    const val SETTINGS = "settings"

    fun notesList(folderId: Long, title: String): String {
        return "notes/$folderId?title=${Uri.encode(title)}"
    }

    fun editor(noteId: Long): String = "editor/$noteId"
}

@Composable
fun NotepadNavHost(
    activity: FragmentActivity,
    viewModel: NotepadViewModel,
    onAuthPromptStateChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()
    val isLockedFolderUnlocked by viewModel.isLockedFolderUnlocked.collectAsStateWithLifecycle()

    var showBiometricUnavailableDialog by remember { mutableStateOf(false) }

    fun runBiometricPrompt(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit
    ) {
        onAuthPromptStateChange(true)
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = title,
            subtitle = subtitle
        ) { result ->
            onAuthPromptStateChange(false)
            when (result) {
                BiometricAuthResult.Success -> onSuccess()
                BiometricAuthResult.Unavailable -> {
                    showBiometricUnavailableDialog = true
                }
                is BiometricAuthResult.Canceled -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.biometric_auth_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is BiometricAuthResult.Error -> {
                    Toast.makeText(
                        context,
                        result.message.ifBlank { context.getString(R.string.biometric_auth_failed) },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun openNoteWithLockCheck(note: NoteEntity) {
        val requiresAuth = note.isLocked &&
            settings.requireBiometricForLocked &&
            !unlockedNoteIds.contains(note.id)
        if (requiresAuth) {
            runBiometricPrompt(
                title = context.getString(R.string.biometric_prompt_note_title),
                subtitle = context.getString(R.string.biometric_prompt_note_subtitle)
            ) {
                viewModel.markNoteUnlocked(note.id)
                navController.navigate(NotepadRoutes.editor(note.id))
            }
        } else {
            navController.navigate(NotepadRoutes.editor(note.id))
        }
    }

    fun openLockedFolderWithCheck() {
        val title = context.getString(R.string.locked_notes_title)
        if (settings.requireBiometricForLocked && !isLockedFolderUnlocked) {
            runBiometricPrompt(
                title = context.getString(R.string.biometric_prompt_folder_title),
                subtitle = context.getString(R.string.biometric_prompt_folder_subtitle)
            ) {
                viewModel.markLockedFolderUnlocked(true)
                navController.navigate(NotepadRoutes.notesList(SystemFolders.LOCKED_NOTES_ID, title))
            }
        } else {
            navController.navigate(NotepadRoutes.notesList(SystemFolders.LOCKED_NOTES_ID, title))
        }
    }

    NavHost(
        navController = navController,
        startDestination = NotepadRoutes.FOLDERS,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(260)
            ) + fadeIn(tween(220))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(240)
            ) + fadeOut(tween(180))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(240)
            ) + fadeIn(tween(200))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260)
            ) + fadeOut(tween(200))
        }
    ) {
        composable(route = NotepadRoutes.FOLDERS) {
            FoldersScreen(
                viewModel = viewModel,
                onOpenFolder = { folderId, folderName ->
                    navController.navigate(NotepadRoutes.notesList(folderId, folderName))
                },
                onOpenLockedFolder = { openLockedFolderWithCheck() },
                onOpenNote = { note -> openNoteWithLockCheck(note) },
                onCreateNote = {
                    viewModel.createNote(folderId = null, isLocked = false) { newId ->
                        navController.navigate(NotepadRoutes.editor(newId))
                    }
                },
                onOpenSettings = {
                    navController.navigate(NotepadRoutes.SETTINGS)
                }
            )
        }

        composable(
            route = NotepadRoutes.NOTES_LIST,
            arguments = listOf(
                navArgument("folderId") { type = NavType.LongType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val folderId = backStackEntry.arguments?.getLong("folderId") ?: SystemFolders.ALL_NOTES_ID
            val titleArg = backStackEntry.arguments?.getString("title").orEmpty()
            NotesListScreen(
                folderId = folderId,
                initialTitle = Uri.decode(titleArg),
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenNote = { note -> openNoteWithLockCheck(note) },
                onCreateNote = { targetFolderId, lockByDefault ->
                    viewModel.createNote(
                        folderId = targetFolderId,
                        isLocked = lockByDefault
                    ) { newId ->
                        navController.navigate(NotepadRoutes.editor(newId))
                    }
                },
                onRequestAuthForAction = { promptTitle, promptSubtitle, onAuthenticated ->
                    runBiometricPrompt(promptTitle, promptSubtitle, onAuthenticated)
                }
            )
        }

        composable(
            route = NotepadRoutes.EDITOR,
            arguments = listOf(
                navArgument("noteId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getLong("noteId") ?: return@composable
            NoteEditorScreen(
                noteId = noteId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onRequestAuthForAction = { promptTitle, promptSubtitle, onAuthenticated ->
                    runBiometricPrompt(promptTitle, promptSubtitle, onAuthenticated)
                }
            )
        }

        composable(route = NotepadRoutes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }

    if (showBiometricUnavailableDialog) {
        BiometricUnavailableDialog(
            onDismiss = { showBiometricUnavailableDialog = false },
            onOpenSettings = { BiometricAuthHelper.openDeviceSecuritySettings(context) }
        )
    }
}
