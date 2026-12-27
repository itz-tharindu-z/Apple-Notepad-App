package com.example.ui.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector

data class FolderIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object FolderIcons {
    val options: List<FolderIconOption> = listOf(
        FolderIconOption("folder", "Folder", Icons.Outlined.Folder),
        FolderIconOption("work", "Work", Icons.Outlined.WorkOutline),
        FolderIconOption("personal", "Home", Icons.Outlined.Home),
        FolderIconOption("ideas", "Ideas", Icons.Outlined.Lightbulb),
        FolderIconOption("checklist", "Lists", Icons.Outlined.Checklist),
        FolderIconOption("travel", "Travel", Icons.Outlined.Flight),
        FolderIconOption("bookmark", "Saved", Icons.Outlined.BookmarkBorder)
    )

    fun iconFor(key: String): ImageVector {
        return options.firstOrNull { it.key == key }?.icon ?: Icons.Outlined.Folder
    }
}
