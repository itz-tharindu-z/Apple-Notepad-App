package com.example.data.model

import java.util.UUID

enum class BlockType {
    TEXT,
    CHECKLIST,
    BULLET
}

data class NoteBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: BlockType = BlockType.TEXT,
    val text: String = "",
    val checked: Boolean = false
)

object NoteContentCodec {
    private const val UNCHECKED_PREFIX = "- [ ] "
    private const val CHECKED_PREFIX = "- [x] "
    private const val CHECKED_PREFIX_UPPER = "- [X] "
    private const val BULLET_PREFIX = "• "
    private const val BULLET_ALT_PREFIX = "- "

    fun parseToBlocks(content: String): List<NoteBlock> {
        if (content.isEmpty()) {
            return listOf(NoteBlock(type = BlockType.TEXT, text = ""))
        }

        val lines = content.split("\n")
        val result = mutableListOf<NoteBlock>()
        val textBuffer = StringBuilder()

        fun flushTextBuffer() {
            if (textBuffer.isNotEmpty()) {
                result.add(NoteBlock(type = BlockType.TEXT, text = textBuffer.toString()))
                textBuffer.setLength(0)
            }
        }

        for (line in lines) {
            when {
                line.startsWith(UNCHECKED_PREFIX) -> {
                    flushTextBuffer()
                    result.add(
                        NoteBlock(
                            type = BlockType.CHECKLIST,
                            text = line.removePrefix(UNCHECKED_PREFIX),
                            checked = false
                        )
                    )
                }
                line.startsWith(CHECKED_PREFIX) -> {
                    flushTextBuffer()
                    result.add(
                        NoteBlock(
                            type = BlockType.CHECKLIST,
                            text = line.removePrefix(CHECKED_PREFIX),
                            checked = true
                        )
                    )
                }
                line.startsWith(CHECKED_PREFIX_UPPER) -> {
                    flushTextBuffer()
                    result.add(
                        NoteBlock(
                            type = BlockType.CHECKLIST,
                            text = line.removePrefix(CHECKED_PREFIX_UPPER),
                            checked = true
                        )
                    )
                }
                line.startsWith(BULLET_PREFIX) -> {
                    flushTextBuffer()
                    result.add(
                        NoteBlock(
                            type = BlockType.BULLET,
                            text = line.removePrefix(BULLET_PREFIX)
                        )
                    )
                }
                line.startsWith(BULLET_ALT_PREFIX) -> {
                    flushTextBuffer()
                    result.add(
                        NoteBlock(
                            type = BlockType.BULLET,
                            text = line.removePrefix(BULLET_ALT_PREFIX)
                        )
                    )
                }
                else -> {
                    if (textBuffer.isNotEmpty()) {
                        textBuffer.append('\n')
                    }
                    textBuffer.append(line)
                }
            }
        }
        flushTextBuffer()

        return if (result.isEmpty()) {
            listOf(NoteBlock(type = BlockType.TEXT, text = ""))
        } else {
            result
        }
    }

    fun serializeBlocks(blocks: List<NoteBlock>): String {
        return blocks.joinToString("\n") { block ->
            when (block.type) {
                BlockType.TEXT -> block.text
                BlockType.CHECKLIST -> {
                    val prefix = if (block.checked) CHECKED_PREFIX else UNCHECKED_PREFIX
                    "$prefix${block.text}"
                }
                BlockType.BULLET -> "$BULLET_PREFIX${block.text}"
            }
        }
    }

    fun stripInlineMarkdown(text: String): String {
        return text
            .replace(Regex("""\*\*(.+?)\*\*"""), "$1")
            .replace(Regex("""(?<!\*)\*(?!\*)(.+?)(?<!\*)\*(?!\*)"""), "$1")
    }

    fun buildPreviewText(content: String, maxLines: Int = 2): String {
        if (content.isBlank()) return ""
        val cleanedLines = content
            .split("\n")
            .mapNotNull { raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) null
                else {
                    val formatted = when {
                        trimmed.startsWith(UNCHECKED_PREFIX) ->
                            "○ ${trimmed.removePrefix(UNCHECKED_PREFIX)}"
                        trimmed.startsWith(CHECKED_PREFIX) ->
                            "✓ ${trimmed.removePrefix(CHECKED_PREFIX)}"
                        trimmed.startsWith(CHECKED_PREFIX_UPPER) ->
                            "✓ ${trimmed.removePrefix(CHECKED_PREFIX_UPPER)}"
                        trimmed.startsWith(BULLET_PREFIX) ->
                            trimmed
                        trimmed.startsWith(BULLET_ALT_PREFIX) ->
                            "• ${trimmed.removePrefix(BULLET_ALT_PREFIX)}"
                        else -> trimmed
                    }
                    stripInlineMarkdown(formatted)
                }
            }
        return cleanedLines.take(maxLines).joinToString("  •  ")
    }

    fun buildShareText(title: String, content: String): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.append(title.trim())
            if (content.isNotBlank()) sb.append("\n\n")
        }
        val lines = content.split("\n").map { line ->
            val converted = when {
                line.startsWith(UNCHECKED_PREFIX) -> "☐ ${line.removePrefix(UNCHECKED_PREFIX)}"
                line.startsWith(CHECKED_PREFIX) -> "☑ ${line.removePrefix(CHECKED_PREFIX)}"
                line.startsWith(CHECKED_PREFIX_UPPER) -> "☑ ${line.removePrefix(CHECKED_PREFIX_UPPER)}"
                line.startsWith(BULLET_ALT_PREFIX) -> "• ${line.removePrefix(BULLET_ALT_PREFIX)}"
                else -> line
            }
            stripInlineMarkdown(converted)
        }
        sb.append(lines.joinToString("\n"))
        return sb.toString().trim()
    }
}
