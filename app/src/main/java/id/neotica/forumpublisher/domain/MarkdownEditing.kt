package id.neotica.forumpublisher.domain

data class TextEditResult(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

/** Pure selection helpers used by the Markdown formatting toolbar. */
object MarkdownEditing {

    fun wrapSelection(text: String, selectionStart: Int, selectionEnd: Int, before: String, after: String = before): TextEditResult {
        val s = selectionStart.coerceIn(0, text.length)
        val e = selectionEnd.coerceIn(s, text.length)
        val selected = text.substring(s, e)
        val newText = text.substring(0, s) + before + selected + after + text.substring(e)
        val newStart = s + before.length
        val newEnd = newStart + selected.length
        return TextEditResult(newText, newStart, newEnd)
    }

    /** Adds (or removes, when every line already has it) a prefix on each touched line. */
    fun toggleLinePrefix(text: String, selectionStart: Int, selectionEnd: Int, prefix: String): TextEditResult {
        val s = selectionStart.coerceIn(0, text.length)
        val e = selectionEnd.coerceIn(s, text.length)
        val lineStart = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { idx ->
            if (s == 0) 0 else if (idx < 0) 0 else idx + 1
        }
        val searchFrom = e.coerceAtMost(text.length)
        val newlineAfter = text.indexOf('\n', searchFrom)
        val lineEnd = if (newlineAfter < 0) text.length else newlineAfter
        val block = text.substring(lineStart, lineEnd)
        val lines = block.split("\n")
        val allPrefixed = lines.filter { it.isNotEmpty() }.all { it.startsWith(prefix) }
        val transformed = if (allPrefixed) {
            lines.joinToString("\n") { if (it.startsWith(prefix)) it.removePrefix(prefix) else it }
        } else {
            lines.joinToString("\n") { line ->
                if (line.startsWith(prefix) || line.isEmpty()) line else prefix + line
            }
        }
        val newText = text.substring(0, lineStart) + transformed + text.substring(lineEnd)
        val delta = transformed.length - block.length
        val newStart = (s + delta).coerceIn(0, newText.length)
        val newEnd = (e + delta).coerceIn(0, newText.length)
        return TextEditResult(newText, newStart, newEnd)
    }

    fun insertAtCursor(text: String, selectionStart: Int, selectionEnd: Int, insertion: String): TextEditResult {
        val s = selectionStart.coerceIn(0, text.length)
        val e = selectionEnd.coerceIn(s, text.length)
        val newText = text.substring(0, s) + insertion + text.substring(e)
        val cursor = s + insertion.length
        return TextEditResult(newText, cursor, cursor)
    }
}
