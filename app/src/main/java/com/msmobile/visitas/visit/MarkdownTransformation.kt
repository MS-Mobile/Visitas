package com.msmobile.visitas.visit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

/**
 * A `[label](url)` markdown link found in stored subject text.
 * [start] is inclusive and [end] exclusive, both in stored-text offsets.
 */
data class MarkdownLink(val start: Int, val end: Int, val label: String, val url: String)

// Non-empty label without nested brackets; non-empty URL without whitespace,
// ending at the first closing paren. Anything malformed stays plain text.
private val MARKDOWN_LINK_REGEX = Regex("""\[([^\[\]]+)\]\(([^)\s]+)\)""")

fun parseMarkdownLinks(text: String): List<MarkdownLink> =
    MARKDOWN_LINK_REGEX.findAll(text).map { match ->
        MarkdownLink(
            start = match.range.first,
            end = match.range.last + 1,
            label = match.groupValues[1],
            url = match.groupValues[2]
        )
    }.toList()

enum class MarkdownEmphasisType { BOLD, ITALIC, STRIKETHROUGH }

/**
 * An emphasis token such as `**bold**`, `*italic*` or `~~strikethrough~~` found in stored
 * subject text. [start] is inclusive and [end] exclusive, both in stored-text offsets and both
 * including the markers; each side carries [markerLength] marker characters.
 */
data class MarkdownEmphasis(
    val start: Int,
    val end: Int,
    val markerLength: Int,
    val type: MarkdownEmphasisType
) {
    val contentStart: Int get() = start + markerLength
    val contentEnd: Int get() = end - markerLength
}

// Content never starts or ends with whitespace, never starts with the marker itself and never
// spans lines; underscore markers must not touch a word character, so snake_case and URLs stay
// plain text. Asterisk content may end in `*` so `**bold *italic***` nests.
private val EMPHASIS_PATTERNS = listOf(
    MarkdownEmphasisType.BOLD to Regex("""(?<!\*)\*\*(?![\s*])(.+?)(?<!\s)\*\*(?!\*)"""),
    MarkdownEmphasisType.BOLD to Regex("""(?<![\w_])__(?![\s_])(.+?)(?<![\s_])__(?![\w_])"""),
    MarkdownEmphasisType.STRIKETHROUGH to Regex("""(?<!~)~~(?![\s~])(.+?)(?<![\s~])~~(?!~)"""),
    MarkdownEmphasisType.ITALIC to Regex("""(?<![\w*])\*(?![\s*])(.+?)(?<![\s*])\*(?!\w)"""),
    MarkdownEmphasisType.ITALIC to Regex("""(?<![\w_])_(?![\s_])(.+?)(?<![\s_])_(?![\w_])""")
)

/**
 * Finds emphasis tokens. Tokens may nest (`**bold and *italic***`), but a token that partially
 * overlaps another one, or overlaps a link token without fully containing it, is dropped, so link
 * URLs are never styled and the link offset mapping stays valid.
 */
fun parseMarkdownEmphasis(
    text: String,
    links: List<MarkdownLink> = parseMarkdownLinks(text)
): List<MarkdownEmphasis> {
    val accepted = mutableListOf<MarkdownEmphasis>()
    EMPHASIS_PATTERNS.forEach { (type, regex) ->
        regex.findAll(text).forEach { match ->
            val emphasis = MarkdownEmphasis(
                start = match.range.first,
                end = match.range.last + 1,
                markerLength = (match.value.length - match.groupValues[1].length) / 2,
                type = type
            )
            val clashesWithLink = links.any { link ->
                overlaps(emphasis.start, emphasis.end, link.start, link.end) &&
                    !(link.start >= emphasis.contentStart && link.end <= emphasis.contentEnd)
            }
            val crossesEmphasis = accepted.any { other ->
                overlaps(emphasis.start, emphasis.end, other.start, other.end) &&
                    !emphasis.nestsInside(other) && !other.nestsInside(emphasis)
            }
            if (!clashesWithLink && !crossesEmphasis) accepted += emphasis
        }
    }
    return accepted.sortedBy { it.start }
}

private fun MarkdownEmphasis.nestsInside(outer: MarkdownEmphasis): Boolean =
    start >= outer.contentStart && end <= outer.contentEnd

private fun overlaps(start: Int, end: Int, otherStart: Int, otherEnd: Int): Boolean =
    start < otherEnd && otherStart < end

// A `-`, `*` or `+` followed by a space at the start of a line (indentation allowed).
private val LIST_ITEM_REGEX = Regex("""(?m)^[ \t]*([-*+])[ \t]""")

/** Stored-text offsets of the `-`, `*` or `+` marker of each unordered list item. */
fun parseMarkdownListMarkers(text: String): List<Int> =
    LIST_ITEM_REGEX.findAll(text).map { match -> match.groups[1]!!.range.first }.toList()

private const val LIST_BULLET = '•'

private fun MarkdownEmphasisType.toSpanStyle(): SpanStyle = when (this) {
    MarkdownEmphasisType.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    MarkdownEmphasisType.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    MarkdownEmphasisType.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
}

private fun linkSpanStyle(linkColor: Color) =
    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)

/**
 * Styles [text] in stored-text offsets (same length as [text]): list markers become bullets,
 * emphasis content gets its style, and link labels get the link style — or, when
 * [onLinkClicked] is set, a [LinkAnnotation.Clickable]. When [markerColor] is specified,
 * emphasis markers are tinted with it so they recede while staying editable.
 */
private fun styleMarkdown(
    text: String,
    links: List<MarkdownLink>,
    emphasis: List<MarkdownEmphasis>,
    listMarkers: List<Int>,
    linkColor: Color,
    markerColor: Color,
    onLinkClicked: ((String) -> Unit)?
): AnnotatedString = buildAnnotatedString {
    val chars = text.toCharArray()
    listMarkers.forEach { index -> chars[index] = LIST_BULLET }
    append(String(chars))

    emphasis.forEach { token ->
        addStyle(token.type.toSpanStyle(), token.contentStart, token.contentEnd)
        if (markerColor != Color.Unspecified) {
            addStyle(SpanStyle(color = markerColor), token.start, token.contentStart)
            addStyle(SpanStyle(color = markerColor), token.contentEnd, token.end)
        }
    }
    links.forEach { link ->
        val labelStart = link.start + 1
        val labelEnd = labelStart + link.label.length
        if (onLinkClicked == null) {
            addStyle(linkSpanStyle(linkColor), labelStart, labelEnd)
        } else {
            addLink(
                LinkAnnotation.Clickable(
                    tag = link.url,
                    styles = TextLinkStyles(style = linkSpanStyle(linkColor))
                ) { onLinkClicked(link.url) },
                labelStart,
                labelEnd
            )
        }
    }
}

/** Stored-text ranges of a link token's syntax: `[` and `](url)`, leaving only the label. */
private fun MarkdownLink.syntaxRanges(): List<IntRange> = listOf(
    start until start + 1,
    start + 1 + label.length until end
)

private fun MarkdownEmphasis.markerRanges(): List<IntRange> = listOf(
    start until contentStart,
    contentEnd until end
)

/** Drops the characters in [hidden] from [styled], keeping the styles of everything else. */
private fun removeRanges(styled: AnnotatedString, hidden: List<IntRange>): AnnotatedString {
    if (hidden.isEmpty()) return styled
    return buildAnnotatedString {
        var consumed = 0
        hidden.sortedBy { it.first }.forEach { range ->
            if (range.first > consumed) append(styled.subSequence(consumed, range.first))
            consumed = maxOf(consumed, range.last + 1)
        }
        if (consumed < styled.length) append(styled.subSequence(consumed, styled.length))
    }
}

/**
 * Editable-field rendering of subject markdown. The stored text is never modified; this is
 * display-only:
 * - each `[label](url)` token renders as just its label, styled as a hyperlink
 * - bold, italic and strikethrough content is styled, with its markers kept visible (tinted with
 *   [markerColor] when specified) so they can still be edited
 * - unordered list markers (`-`, `*`, `+`) render as bullets
 *
 * Only link syntax is hidden, so offsets map exactly as for links alone.
 */
class MarkdownVisualTransformation(
    private val linkColor: Color,
    private val markerColor: Color = Color.Unspecified
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val links = parseMarkdownLinks(raw)
        val emphasis = parseMarkdownEmphasis(raw, links)
        val listMarkers = parseMarkdownListMarkers(raw)
        if (links.isEmpty() && emphasis.isEmpty() && listMarkers.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val styled = styleMarkdown(
            text = raw,
            links = links,
            emphasis = emphasis,
            listMarkers = listMarkers,
            linkColor = linkColor,
            markerColor = markerColor,
            onLinkClicked = null
        )
        val transformed = removeRanges(styled, links.flatMap { it.syntaxRanges() })
        val offsetMapping =
            if (links.isEmpty()) OffsetMapping.Identity else MarkdownLinkOffsetMapping(links)
        return TransformedText(transformed, offsetMapping)
    }
}

/**
 * Piecewise mapping between stored markdown offsets and displayed label offsets.
 * Original interior offsets snap to the label end so the caret never renders inside
 * a link; transformed interior offsets map inside the original token on purpose —
 * [interceptMarkdownLinkEdit] reads that as a tap on the link and snaps the caret out.
 */
private class MarkdownLinkOffsetMapping(private val links: List<MarkdownLink>) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int {
        var removed = 0
        for (link in links) {
            val labelLength = link.label.length
            if (offset <= link.start) break
            if (offset < link.end) return link.start - removed + labelLength
            removed += (link.end - link.start) - labelLength
        }
        return offset - removed
    }

    override fun transformedToOriginal(offset: Int): Int {
        var removed = 0
        for (link in links) {
            val labelStart = link.start - removed
            val labelEnd = labelStart + link.label.length
            if (offset <= labelStart) break
            if (offset < labelEnd) return link.start + 1 + (offset - labelStart)
            removed += (link.end - link.start) - link.label.length
        }
        return offset + removed
    }
}

/**
 * Read-only counterpart of [MarkdownVisualTransformation] for plain
 * [androidx.compose.material3.Text]: all markdown syntax is hidden. Emphasis renders styled without
 * its markers, list markers render as bullets, and each `[label](url)` token becomes its label,
 * styled as a hyperlink and carrying a [LinkAnnotation.Clickable] that invokes [onLinkClicked] with
 * the url. Taps outside link labels are not consumed, so an enclosing clickable (e.g. a card) still
 * receives them.
 */
fun annotateMarkdown(
    text: String,
    linkColor: Color,
    onLinkClicked: (String) -> Unit
): AnnotatedString {
    val links = parseMarkdownLinks(text)
    val emphasis = parseMarkdownEmphasis(text, links)
    val listMarkers = parseMarkdownListMarkers(text)
    if (links.isEmpty() && emphasis.isEmpty() && listMarkers.isEmpty()) return AnnotatedString(text)

    val styled = styleMarkdown(
        text = text,
        links = links,
        emphasis = emphasis,
        listMarkers = listMarkers,
        linkColor = linkColor,
        markerColor = Color.Unspecified,
        onLinkClicked = onLinkClicked
    )
    val hidden = links.flatMap { it.syntaxRanges() } + emphasis.flatMap { it.markerRanges() }
    return removeRanges(styled, hidden)
}

/** Result of [interceptMarkdownLinkEdit]: the value to apply and an optional tapped URL. */
data class MarkdownLinkEditResult(val value: TextFieldValue, val clickedUrl: String?)

/**
 * Gives markdown link tokens their atomic behavior. Call first thing in onValueChange:
 * - a single-character deletion inside a token becomes a whole-token deletion
 * - a caret landing strictly inside a token (only reachable by tapping the rendered
 *   label) is treated as a click: the URL is returned and the caret snaps to the end
 * Everything else passes through untouched.
 */
fun interceptMarkdownLinkEdit(
    previous: TextFieldValue,
    proposed: TextFieldValue
): MarkdownLinkEditResult {
    val links = parseMarkdownLinks(previous.text)
    if (links.isEmpty()) return MarkdownLinkEditResult(proposed, null)

    singleCharDeletionIndex(previous.text, proposed.text)?.let { index ->
        val link = links.firstOrNull { index >= it.start && index < it.end }
        if (link != null) {
            return MarkdownLinkEditResult(
                TextFieldValue(
                    text = previous.text.removeRange(link.start, link.end),
                    selection = TextRange(link.start)
                ),
                clickedUrl = null
            )
        }
    }

    if (proposed.text == previous.text &&
        proposed.selection.collapsed &&
        proposed.selection != previous.selection
    ) {
        val caret = proposed.selection.start
        val link = links.firstOrNull { caret > it.start && caret < it.end }
        if (link != null) {
            return MarkdownLinkEditResult(
                proposed.copy(selection = TextRange(link.end)),
                clickedUrl = link.url
            )
        }
    }

    return MarkdownLinkEditResult(proposed, null)
}

/** Index of the removed character when [proposed] is [previous] minus one char, else null. */
private fun singleCharDeletionIndex(previous: String, proposed: String): Int? {
    if (proposed.length != previous.length - 1) return null
    val index = previous.indices.firstOrNull { i ->
        i >= proposed.length || previous[i] != proposed[i]
    } ?: return null
    return if (previous.removeRange(index, index + 1) == proposed) index else null
}
