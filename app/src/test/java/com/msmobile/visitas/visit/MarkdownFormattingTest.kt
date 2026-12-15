package com.msmobile.visitas.visit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.Test

class MarkdownFormattingTest {
    private val linkColor = Color.Blue
    private val markerColor = Color.Gray
    private val transformation = MarkdownVisualTransformation(linkColor, markerColor)

    @Test
    fun `parses bold italic and strikethrough tokens`() {
        val result = parseMarkdownEmphasis("**a** *b* _c_ __d__ ~~e~~")

        assertEquals(
            listOf(
                MarkdownEmphasis(0, 5, 2, MarkdownEmphasisType.BOLD),
                MarkdownEmphasis(6, 9, 1, MarkdownEmphasisType.ITALIC),
                MarkdownEmphasis(10, 13, 1, MarkdownEmphasisType.ITALIC),
                MarkdownEmphasis(14, 19, 2, MarkdownEmphasisType.BOLD),
                MarkdownEmphasis(20, 25, 2, MarkdownEmphasisType.STRIKETHROUGH)
            ),
            result
        )
    }

    @Test
    fun `nested emphasis is kept`() {
        val result = parseMarkdownEmphasis("**bold and *italic***")

        assertEquals(
            listOf(
                MarkdownEmphasis(0, 21, 2, MarkdownEmphasisType.BOLD),
                MarkdownEmphasis(11, 19, 1, MarkdownEmphasisType.ITALIC)
            ),
            result
        )
    }

    @Test
    fun `malformed or intraword markers stay plain text`() {
        listOf(
            "** not bold **",
            "* not italic *",
            "snake_case_name",
            "2 * 3 * 4",
            "~~ not struck ~~",
            "**unclosed",
            "**across\nlines**"
        ).forEach { text ->
            assertTrue(text, parseMarkdownEmphasis(text).isEmpty())
        }
    }

    @Test
    fun `emphasis inside a link token is ignored`() {
        val text = "[my_page_name](https://example.com/a_b_c)"

        assertTrue(parseMarkdownEmphasis(text).isEmpty())
    }

    @Test
    fun `emphasis wrapping a whole link token is kept`() {
        val result = parseMarkdownEmphasis("**[Maps](https://m.co)**")

        assertEquals(listOf(MarkdownEmphasis(0, 24, 2, MarkdownEmphasisType.BOLD)), result)
    }

    @Test
    fun `parses unordered list markers at line start`() {
        val result = parseMarkdownListMarkers("- one\n* two\n  + three\nnot-a-list\n-no space")

        assertEquals(listOf(0, 6, 14), result)
    }

    @Test
    fun `editable field keeps emphasis markers and tints them`() {
        val transformed = transformation.filter(AnnotatedString("say **hi** now"))

        assertEquals("say **hi** now", transformed.text.text)
        val spans = transformed.text.spanStyles
        val bold = spans.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals(6, bold.start)
        assertEquals(8, bold.end)
        val markers = spans.filter { it.item.color == markerColor }.map { it.start to it.end }
        assertEquals(listOf(4 to 6, 8 to 10), markers)
    }

    @Test
    fun `editable field renders list markers as bullets with identity offsets`() {
        val transformed = transformation.filter(AnnotatedString("- milk\n- bread"))

        assertEquals("• milk\n• bread", transformed.text.text)
        assertEquals(4, transformed.offsetMapping.originalToTransformed(4))
        assertEquals(4, transformed.offsetMapping.transformedToOriginal(4))
    }

    @Test
    fun `editable field still hides link syntax next to emphasis`() {
        val transformed =
            transformation.filter(AnnotatedString("*see* [Maps](https://m.co) ~~old~~"))

        assertEquals("*see* Maps ~~old~~", transformed.text.text)
        val spans = transformed.text.spanStyles
        val italic = spans.single { it.item.fontStyle == FontStyle.Italic }
        assertEquals(1 to 4, italic.start to italic.end)
        val link = spans.single { it.item.color == linkColor }
        assertEquals(6 to 10, link.start to link.end)
        val struck = spans.single { it.item.textDecoration == TextDecoration.LineThrough }
        assertEquals(13 to 16, struck.start to struck.end)
        // Offsets after the link shift by the hidden syntax only.
        assertEquals(10, transformed.offsetMapping.originalToTransformed(26))
    }

    @Test
    fun `read-only text hides all markers`() {
        val result = annotateMarkdown("- **bold**, *italic* and ~~gone~~", linkColor) {}

        assertEquals("• bold, italic and gone", result.text)
        val spans = result.spanStyles
        val bold = spans.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals(2 to 6, bold.start to bold.end)
        val italic = spans.single { it.item.fontStyle == FontStyle.Italic }
        assertEquals(8 to 14, italic.start to italic.end)
        val struck = spans.single { it.item.textDecoration == TextDecoration.LineThrough }
        assertEquals(19 to 23, struck.start to struck.end)
    }

    @Test
    fun `read-only text keeps clickable link inside emphasis`() {
        var clicked: String? = null
        val result = annotateMarkdown("**[Maps](https://m.co)**", linkColor) { clicked = it }

        assertEquals("Maps", result.text)
        val bold = result.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals(0 to 4, bold.start to bold.end)
        val link = result.getLinkAnnotations(0, result.length).single()
        assertEquals(0 to 4, link.start to link.end)
        val annotation = link.item as LinkAnnotation.Clickable
        annotation.linkInteractionListener?.onClick(annotation)
        assertEquals("https://m.co", clicked)
    }
}
