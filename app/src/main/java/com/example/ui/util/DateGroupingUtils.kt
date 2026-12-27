package com.example.ui.util

import android.content.Context
import android.content.Intent
import com.example.data.local.NoteEntity
import com.example.data.model.NoteContentCodec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TimeBucket {
    PINNED,
    TODAY,
    PREVIOUS_7_DAYS,
    OLDER
}

data class NoteGroup(
    val bucket: TimeBucket,
    val notes: List<NoteEntity>
)

object DateGroupingUtils {

    fun groupNotes(notes: List<NoteEntity>, isTrash: Boolean = false): List<NoteGroup> {
        if (notes.isEmpty()) return emptyList()

        val now = Calendar.getInstance()
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sevenDaysAgo = startOfToday - (6L * 24L * 60L * 60L * 1000L)

        val pinned = mutableListOf<NoteEntity>()
        val today = mutableListOf<NoteEntity>()
        val prev7 = mutableListOf<NoteEntity>()
        val older = mutableListOf<NoteEntity>()

        for (note in notes) {
            val referenceTime = if (isTrash) note.deletedAt ?: note.updatedAt else note.updatedAt
            when {
                !isTrash && note.isPinned -> pinned.add(note)
                referenceTime >= startOfToday -> today.add(note)
                referenceTime >= sevenDaysAgo -> prev7.add(note)
                else -> older.add(note)
            }
        }

        return buildList {
            if (pinned.isNotEmpty()) add(NoteGroup(TimeBucket.PINNED, pinned))
            if (today.isNotEmpty()) add(NoteGroup(TimeBucket.TODAY, today))
            if (prev7.isNotEmpty()) add(NoteGroup(TimeBucket.PREVIOUS_7_DAYS, prev7))
            if (older.isNotEmpty()) add(NoteGroup(TimeBucket.OLDER, older))
        }
    }

    fun formatListTimestamp(timestamp: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestamp }
        val isSameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        val isSameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)

        val diffDays = ((now.timeInMillis - timestamp) / (24L * 60L * 60L * 1000L)).toInt()

        return when {
            isSameDay -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
            diffDays in 0..1 -> "Yesterday"
            diffDays in 2..6 -> SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestamp))
            isSameYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatEditorTimestamp(timestamp: Long): String {
        return SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault())
            .format(Date(timestamp))
    }

    fun shareNote(context: Context, title: String, content: String) {
        val formatted = NoteContentCodec.buildShareText(title, content)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (title.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, title.trim())
            }
            putExtra(Intent.EXTRA_TEXT, formatted)
        }
        val chooser = Intent.createChooser(intent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
