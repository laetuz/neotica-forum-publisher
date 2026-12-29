package id.neotica.forumpublisher

import id.neotica.forumpublisher.domain.MarkdownEditing
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownEditingTest {

    @Test
    fun wrapsSelectionWithMarkers() {
        val result = MarkdownEditing.wrapSelection("Hello world", 6, 11, "**")
        assertEquals("Hello **world**", result.text)
        assertEquals(8, result.selectionStart)
        assertEquals(13, result.selectionEnd)
    }

    @Test
    fun wrapsEmptySelectionAtCursor() {
        val result = MarkdownEditing.wrapSelection("abc", 1, 1, "*")
        assertEquals("a**bc", result.text)
        assertEquals(2, result.selectionStart)
        assertEquals(2, result.selectionEnd)
    }

    @Test
    fun linkWrappingUsesDifferentSuffix() {
        val result = MarkdownEditing.wrapSelection("Read more", 0, 9, "[", "](https://)")
        assertEquals("[Read more](https://)", result.text)
        assertEquals(1, result.selectionStart)
        assertEquals(10, result.selectionEnd)
    }

    @Test
    fun togglesLinePrefixOnTouchedLines() {
        val added = MarkdownEditing.toggleLinePrefix("Title\nBody", 0, 0, "## ")
        assertEquals("## Title\nBody", added.text)

        val removed = MarkdownEditing.toggleLinePrefix(added.text, 0, 0, "## ")
        assertEquals("Title\nBody", removed.text)
    }

    @Test
    fun togglesPrefixAcrossBlockSelection() {
        val text = "One\nTwo"
        val added = MarkdownEditing.toggleLinePrefix(text, 0, text.length, "> ")
        assertEquals("> One\n> Two", added.text)
        val removed = MarkdownEditing.toggleLinePrefix(added.text, 0, added.text.length, "> ")
        assertEquals(text, removed.text)
    }

    @Test
    fun insertsAtCursorReplacingSelection() {
        val result = MarkdownEditing.insertAtCursor("abcXYZdef", 3, 6, "123")
        assertEquals("abc123def", result.text)
        assertEquals(6, result.selectionStart)
        assertEquals(6, result.selectionEnd)
    }
}
