package com.example.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.sp

class MarkdownVisualTransformation(
    private val markerColor: Color
) : VisualTransformation {

    private val boldRegex = Regex("""\*\*(.+?)\*\*""")
    private val italicRegex = Regex("""(?<!\*)\*(?!\*)(.+?)(?<!\*)\*(?!\*)""")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val builder = AnnotatedString.Builder(raw)

        val markerStyle = SpanStyle(
            color = markerColor,
            fontSize = 11.sp
        )

        boldRegex.findAll(raw).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            if (end - start > 4) {
                builder.addStyle(markerStyle, start, start + 2)
                builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), start + 2, end - 2)
                builder.addStyle(markerStyle, end - 2, end)
            }
        }

        italicRegex.findAll(raw).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            if (end - start > 2) {
                builder.addStyle(markerStyle, start, start + 1)
                builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), start + 1, end - 1)
                builder.addStyle(markerStyle, end - 1, end)
            }
        }

        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

object InlineFormattingHelper {

    fun toggleMarker(value: TextFieldValue, marker: String): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)
        val mLen = marker.length

        return if (start == end) {
            // Insert empty marker pair and place cursor right in the middle
            val newText = text.substring(0, start) + marker + marker + text.substring(end)
            TextFieldValue(
                text = newText,
                selection = TextRange(start + mLen)
            )
        } else {
            val selected = text.substring(start, end)
            val alreadyWrappedInside = selected.length >= mLen * 2 &&
                selected.startsWith(marker) &&
                selected.endsWith(marker)
            val alreadyWrappedAround = start >= mLen &&
                end + mLen <= text.length &&
                text.substring(start - mLen, start) == marker &&
                text.substring(end, end + mLen) == marker

            when {
                alreadyWrappedInside -> {
                    val unwrapped = selected.substring(mLen, selected.length - mLen)
                    val newText = text.substring(0, start) + unwrapped + text.substring(end)
                    TextFieldValue(
                        text = newText,
                        selection = TextRange(start, start + unwrapped.length)
                    )
                }
                alreadyWrappedAround -> {
                    val newText = text.substring(0, start - mLen) +
                        selected +
                        text.substring(end + mLen)
                    TextFieldValue(
                        text = newText,
                        selection = TextRange(start - mLen, end - mLen)
                    )
                }
                else -> {
                    val wrapped = "$marker$selected$marker"
                    val newText = text.substring(0, start) + wrapped + text.substring(end)
                    TextFieldValue(
                        text = newText,
                        selection = TextRange(start + mLen, end + mLen)
                    )
                }
            }
        }
    }
}
