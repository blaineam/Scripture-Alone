package com.blainemiller.scripturealone.data.online

import com.blainemiller.scripturealone.data.VerseRef
import com.blainemiller.scripturealone.data.layout.ChapterLayout
import com.blainemiller.scripturealone.data.sabible.ChapterRef

/*
 * Reading a chapter from a publisher's API with its structure intact — ported from
 * `ScriptureAloneCore/ESV/OnlinePassageHTML.swift`.
 *
 * The app used to ask both APIs for plain text. Plain text is a *rendering* — what those services
 * produce for a terminal — and everything that makes scripture look like scripture is thrown away in
 * making it: the words of Christ, the poetry, the psalm titles, the paragraphs. Both services state
 * the structure outright if asked for HTML, so now they are.
 *
 * The blocks this produces are the reader's own [ChapterLayout.Block]s rather than a parallel type:
 * Swift's `ExtractedBlock` / `ExtractedFragment` / `StyledSpan` are field for field the layout's
 * `Block` / `Fragment` / `Span` (a heading's text is `Block.text`, span offsets are Unicode scalars in
 * both), so what the parser builds is exactly what [LayoutJson] encodes and [ChapterLayout.parse]
 * reads back.
 */

/**
 * A UTF-16 range into a verse's text — Swift's `NSRange`, and exactly Kotlin's string indices, so
 * `text.substring(location, location + length)` is the quoted words.
 */
data class Utf16Range(val location: Int, val length: Int) {
    val end: Int get() = location + length

    /**
     * True when this range lies inside [text] and neither end splits a surrogate pair — the Kotlin
     * form of Swift's `Range(nsRange, in: text) != nil`.
     */
    fun isValid(text: String): Boolean {
        if (location < 0 || length < 0 || end > text.length) return false
        fun splitsPair(i: Int) = i in 1 until text.length &&
            Character.isHighSurrogate(text[i - 1]) && Character.isLowSurrogate(text[i])
        return !splitsPair(location) && !splitsPair(end)
    }

    /** The covered text. Call [isValid] first when the range came from outside. */
    fun substring(text: String): String = text.substring(location, end)
}

/**
 * One verse's flat text — Swift's `VerseText`. [red] is the words of Christ as **UTF-16** ranges:
 * what search, quotation, listening and sharing all work from. The cache converts them to scalar
 * offsets on the way into SQLite (see [OnlineChapterCache.scalarSpans]).
 */
data class VerseText(val ref: VerseRef, val text: String, val red: List<Utf16Range> = emptyList())

/** A chapter fetched from a publisher's API, with its structure intact. Swift's `ParsedPassage`. */
data class ParsedPassage(
    /** Flat text per verse, with words of Christ as UTF-16 ranges. */
    val verses: List<VerseText> = emptyList(),
    /**
     * The chapter's shape: paragraphs, poetry lines, headings, psalm titles. A heading block carries
     * its words in `text` and no fragments, exactly as the bundled stores do.
     */
    val blocks: List<ChapterLayout.Block> = emptyList(),
) {
    val isEmpty: Boolean get() = verses.isEmpty()
}

// ---- A very small HTML scanner -------------------------------------------------------------------

/**
 * Just enough HTML to read two known documents. Not a general parser, and not trying to be: these
 * are two services emitting markup they generate themselves, and the alternative is a dependency to
 * walk a handful of tags.
 */
internal object PassageHTML {

    sealed class Token {
        data class Open(val tag: String, val classes: List<String>, val attributes: Map<String, String>) : Token()
        data class Close(val tag: String) : Token()
        data class Text(val text: String) : Token()
    }

    fun scan(html: String): List<Token> {
        val tokens = mutableListOf<Token>()
        val text = StringBuilder()

        fun flushText() {
            if (text.isNotEmpty()) {
                tokens += Token.Text(decode(text.toString()))
                text.setLength(0)
            }
        }

        var index = 0
        while (index < html.length) {
            if (html[index] != '<') {
                text.append(html[index])
                index++
                continue
            }
            val end = html.indexOf('>', index)
            if (end < 0) {
                text.append(html, index, html.length)
                break
            }
            flushText()
            val inner = html.substring(index + 1, end)
            index = end + 1

            if (inner.startsWith("/")) {
                tokens += Token.Close(inner.substring(1).lowercase())
                continue
            }
            val selfClosing = inner.endsWith("/")
            val body = if (selfClosing) inner.dropLast(1) else inner
            val name = SwiftText.splitOnWhitespace(body).firstOrNull() ?: continue
            val attributes = attributes(body)
            val classes = SwiftText.splitOnWhitespace(attributes["class"] ?: "")
            tokens += Token.Open(name.lowercase(), classes, attributes)
            // `<br />` never has a closing tag; treating it as an open-only token keeps the
            // handlers from having to know which tags are void.
            if (selfClosing) tokens += Token.Close(name.lowercase())
        }
        flushText()
        return tokens
    }

    /**
     * `([\w-]+)\s*=\s*"([^"]*)"` as ICU (NSRegularExpression) reads it: `\w` and `\s` are Unicode
     * classes there, but ASCII-only in `java.util.regex` unless a flag Android does not honour is
     * set — so the classes are written out.
     */
    private val attribute = Regex(
        """([\p{L}\p{M}\p{Nd}\p{Nl}\p{Pc}\u200C\u200D-]+)[\t\n\u000B\f\r\u0085\p{Z}]*=[\t\n\u000B\f\r\u0085\p{Z}]*"([^"]*)"""",
    )

    fun attributes(tag: String): Map<String, String> {
        val found = mutableMapOf<String, String>()
        for (match in attribute.findAll(tag)) {
            found[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return found
    }

    private val numericEntity = Regex("&#(x?)([0-9A-Fa-f]{1,6});")

    /** Applied one after another, in this order — which is why `&amp;lt;` comes out as `<`, as in Swift. */
    private val namedEntities = listOf(
        "&nbsp;" to " ", "&amp;" to "&", "&lt;" to "<", "&gt;" to ">",
        "&quot;" to "\"", "&apos;" to "'", "&rsquo;" to "’",
        "&lsquo;" to "‘", "&ldquo;" to "“", "&rdquo;" to "”",
        "&mdash;" to "—", "&ndash;" to "–", "&hellip;" to "…",
    )

    /**
     * Entities, including numeric ones. `&nbsp;` becomes an ordinary space: both services use runs
     * of it for indentation, which the reader lays out itself.
     */
    fun decode(text: String): String {
        var out = text
        if (out.contains("&#")) {
            val result = StringBuilder()
            var last = 0
            for (match in numericEntity.findAll(out)) {
                val hex = match.groupValues[1].isNotEmpty()
                val value = match.groupValues[2].toIntOrNull(if (hex) 16 else 10) ?: continue
                // `Unicode.Scalar(_:)` refuses surrogates and anything past U+10FFFF; such an
                // entity is left as written.
                if (value > 0x10FFFF || value in 0xD800..0xDFFF) continue
                result.append(out, last, match.range.first).appendCodePoint(value)
                last = match.range.last + 1
            }
            result.append(out, last, out.length)
            out = result.toString()
        }
        for ((entity, character) in namedEntities) out = out.replace(entity, character)
        return out
    }
}

// ---- Building blocks and verses ------------------------------------------------------------------

/**
 * Accumulates fragments as tags come and go, then hands back a passage.
 *
 * Shared by both dialects because the bookkeeping is the same either way: which verse we are in,
 * whether its number has been printed yet, which styles are open, and where one block ends.
 */
internal class PassageBuilder(private val chapter: ChapterRef) {
    private class OpenStyle(val style: ChapterLayout.Span.Style, val start: Int)

    private val blocks = mutableListOf<ChapterLayout.Block>()
    private var kind = ChapterLayout.Kind.PARAGRAPH
    private val fragments = mutableListOf<ChapterLayout.Fragment>()
    private var text = ""
    private val spans = mutableListOf<ChapterLayout.Span>()
    private val openStyles = mutableListOf<OpenStyle>()
    private var verse = 0
    private var numbered = false
    /** The verse a psalm's title opened with, while that title is still open. */
    private var titleVerse: Int? = null
    /** Verses whose words have so far stood only in a title, by number. */
    private val titleVerses = mutableMapOf<Int, String>()

    /** Scalar count, because span offsets are Unicode scalars (not Kotlin's UTF-16 length). */
    private val cursor: Int get() = text.codePointCount(0, text.length)

    fun beginBlock(kind: ChapterLayout.Kind) {
        endFragment()
        endBlock()
        this.kind = kind
    }

    fun startVerse(number: Int, numbered: Boolean = true) {
        // A verse number inside a heading, or after the words of a psalm's title, means scripture
        // starts here: it gets a block of its own, because neither of those holds verse text.
        val titled = kind == ChapterLayout.Kind.TITLE && (fragments.isNotEmpty() || text.any { it != ' ' })
        if (kind.isHeading || titled) beginBlock(ChapterLayout.Kind.CONTINUATION)
        endFragment()
        // "Ein Psalm Davids" *as* verse 1, which is how Hebrew numbering counts a superscription.
        titleVerse = if (kind == ChapterLayout.Kind.TITLE) number else null
        verse = number
        this.numbered = numbered
    }

    /**
     * Continues a verse whose number was printed in an earlier block — API.Bible marks these with
     * `data-vid`, and without it a poetry line would be attributed to no verse at all.
     */
    fun continueVerse(number: Int) {
        if (verse != number || text.isNotEmpty()) endFragment()
        verse = number
        // A title prints no number, so a verse that opened in one prints it on its first line here.
        numbered = number in titleVerses
    }

    fun append(piece: String) {
        if (piece.isEmpty()) return
        // Collapse the runs of spaces both services use for indentation; the reader indents.
        var cleaned = piece.replace('\u00A0', ' ')
        cleaned = WHITESPACE_RUN.replace(cleaned, " ")
        if (text.isEmpty()) cleaned = cleaned.trimStart(' ')
        if (cleaned.isEmpty()) return
        if (text.endsWith(" ") && cleaned.startsWith(" ")) cleaned = cleaned.substring(1)
        text += cleaned
    }

    fun openStyle(style: ChapterLayout.Span.Style) {
        openStyles += OpenStyle(style, cursor)
    }

    fun closeStyle(style: ChapterLayout.Span.Style) {
        val index = openStyles.indexOfLast { it.style == style }
        if (index < 0) return
        val opened = openStyles.removeAt(index)
        val length = cursor - opened.start
        if (length > 0) spans += ChapterLayout.Span(opened.start, length, style)
    }

    fun endFragment() {
        // Words of Christ are a *character* style, and USX allows one to run across a verse or a
        // paragraph boundary. Neither service does that in the chapters captured so far — both
        // close and reopen around a verse number — but a style that legally spans a boundary must
        // not be silently lost when it does. So anything still open is closed here, and carried
        // into the next fragment at its start.
        val carried = openStyles.map { it.style }
        // Trim *before* closing anything. Trimming the head would shift every span; only a trailing
        // trim is safe here, and the leading side is already handled in `append`. A style closed
        // first would end past the trimmed text, and `finish()` — rightly refusing a range outside
        // the verse — would drop the whole span: red letters silently lost.
        val blank = text.all(SwiftText::isHorizontalWhitespace)
        text = text.trimEnd(' ')
        for (open in openStyles.toList().asReversed()) closeStyle(open.style)
        openStyles.clear()
        // A span closed earlier by its own tag can end in the whitespace just trimmed, too
        // (`<span class="woc">…me. </span>` before the next verse number). Clamp it to the text.
        val length = cursor
        val clamped = spans.mapNotNull { span ->
            val end = minOf(span.start + span.length, length)
            if (end > span.start) ChapterLayout.Span(span.start, end - span.start, span.style) else null
        }
        spans.clear()
        spans += clamped

        // A heading or a psalm's superscription belongs to no verse. The bundled stores encode
        // those as verse 0 — the ASV's Psalm 23 carries "A Psalm of David" exactly that way — so the
        // same convention is used here, and `finish()` keeps such blocks out of the verse text while
        // the layout still draws them.
        val belongsToNoVerse = kind.isHeading || kind == ChapterLayout.Kind.TITLE
        if (!blank && (verse > 0 || belongsToNoVerse)) {
            val number = if (belongsToNoVerse) 0 else verse
            val titled = titleVerse
            if (titled != null) {
                titleVerses[titled] = listOfNotNull(titleVerses[titled], text).joinToString(" ")
            } else if (!belongsToNoVerse) {
                // The verse goes on below its title, so the title was only its superscription.
                titleVerses.remove(verse)
            }
            fragments += ChapterLayout.Fragment(number, numbered && !belongsToNoVerse, text, spans.toList())
            numbered = false
        }

        text = ""
        spans.clear()
        // Still open, now at the head of what follows.
        carried.mapTo(openStyles) { OpenStyle(it, 0) }
    }

    fun endBlock() {
        endFragment()
        val kind = kind
        // The block is over, so its kind is too. Left standing, a heading's kind would claim
        // whatever came next without a marker of its own, and that text would leave its verse.
        this.kind = ChapterLayout.Kind.PARAGRAPH
        titleVerse = null
        if (fragments.isEmpty()) return
        blocks += if (kind.isHeading) {
            // A heading is stored the way the bundled Bibles store one — `{"k":"s1","t":"Jesus and
            // Nicodemus"}`, its words on the block and no fragments. `ChapterLayout` reads a
            // heading's text from `t` alone, and the layout writer writes only `text`, so words
            // left in the fragments were written as `"t":""` and the reader drew nothing.
            ChapterLayout.Block(kind, text = fragments.joinToString(" ") { it.text })
        } else {
            ChapterLayout.Block(kind, fragments = fragments.toList())
        }
        fragments.clear()
    }

    /** A block with no text of its own — a stanza break. */
    fun emptyBlock(kind: ChapterLayout.Kind) {
        endFragment()
        endBlock()
        blocks += ChapterLayout.Block(kind)
    }

    fun finish(): ParsedPassage {
        endBlock()

        // One `VerseText` per verse: the fragments joined, with the styles converted from scalar
        // offsets within a fragment to UTF-16 ranges within the whole verse — which is what
        // `VerseText.red` is, and what the reader's renderer expects.
        val pieces = linkedMapOf<Int, MutableList<ChapterLayout.Fragment>>()
        for (block in blocks) {
            if (block.kind.isHeading || block.kind == ChapterLayout.Kind.TITLE) continue
            for (fragment in block.fragments) {
                if (fragment.verse > 0) pieces.getOrPut(fragment.verse) { mutableListOf() } += fragment
            }
        }
        val verses = pieces.map { (number, parts) ->
            val whole = StringBuilder()
            val red = mutableListOf<Utf16Range>()
            for (part in parts) {
                if (whole.isNotEmpty()) whole.append(' ')
                val offset = whole.length
                val scalars = part.text.codePointCount(0, part.text.length)
                for (span in part.spans) {
                    if (span.style != ChapterLayout.Span.Style.WORDS_OF_CHRIST) continue
                    // Scalar offsets to UTF-16, by measuring rather than assuming they agree — they
                    // do not, for anything outside the basic plane.
                    if (span.start > scalars || span.start + span.length > scalars) continue
                    val before = part.text.offsetByCodePoints(0, span.start)
                    val after = part.text.offsetByCodePoints(0, span.start + span.length)
                    red += Utf16Range(offset + before, after - before)
                }
                whole.append(part.text)
            }
            VerseText(VerseRef(chapter.book, chapter.chapter, number), whole.toString(), red)
        }
        // A verse that is only its title still has to be there to quote, share and listen to.
        val titles = titleVerses.filterKeys { it !in pieces }
            .map { (number, text) -> VerseText(VerseRef(chapter.book, chapter.chapter, number), text) }
        return ParsedPassage((verses + titles).sortedBy { it.ref.key }, blocks.toList())
    }

    private companion object {
        val WHITESPACE_RUN = Regex("[ \t\n]+")
    }
}

// ---- Crossway's ESV ------------------------------------------------------------------------------

/**
 * Reads `api.esv.org/v3/passage/html`.
 *
 * Its shape, from a real response: paragraphs are `<p>`; poetry is a `<p class="block-indent">`
 * holding `<span class="line">` and `<span class="indent line">` separated by `<br />`; a psalm's
 * superscription is `<h4 class="psalm-title">`; verse numbers are `<b class="verse-num">` (and
 * `<b class="chapter-num">` for the first verse of the chapter); and the words of Christ are
 * `<span class="woc">`, which also wraps the verse number when a red-letter passage runs through it.
 */
object ESVPassageHTML {
    fun parse(html: String, chapter: ChapterRef): ParsedPassage {
        val builder = PassageBuilder(chapter)
        var suppressText = false

        for (token in PassageHTML.scan(html)) {
            when (token) {
                is PassageHTML.Token.Open -> {
                    val classes = token.classes
                    when {
                        token.tag == "p" -> builder.beginBlock(
                            if ("block-indent" in classes) ChapterLayout.Kind.POETRY1 else ChapterLayout.Kind.PARAGRAPH,
                        )
                        token.tag == "h4" || token.tag == "h3" -> builder.beginBlock(
                            if ("psalm-title" in classes) ChapterLayout.Kind.TITLE else ChapterLayout.Kind.HEADING,
                        )
                        token.tag == "span" && "line" in classes -> builder.beginBlock(
                            if ("indent" in classes) ChapterLayout.Kind.POETRY2 else ChapterLayout.Kind.POETRY1,
                        )
                        token.tag == "span" && "woc" in classes -> builder.openStyle(ChapterLayout.Span.Style.WORDS_OF_CHRIST)
                        token.tag == "b" && ("verse-num" in classes || "chapter-num" in classes) -> suppressText = true
                        // `<br>`: line breaks inside poetry are handled by the line spans themselves.
                        else -> Unit
                    }
                }
                is PassageHTML.Token.Close -> when (token.tag) {
                    "p", "h4", "h3" -> builder.endBlock()
                    // A woc span and a line span both close here; closing a style that is not open
                    // is a no-op, so this stays simple.
                    "span" -> builder.closeStyle(ChapterLayout.Span.Style.WORDS_OF_CHRIST)
                    "b" -> suppressText = false
                }
                is PassageHTML.Token.Text -> if (suppressText) {
                    // "3 " or "23:1 " — the trailing number is the verse.
                    trailingNumber(token.text)?.let { builder.startVerse(it) }
                } else {
                    builder.append(token.text)
                }
            }
        }
        return builder.finish()
    }

    /**
     * `text.split(whereSeparator: { !$0.isNumber }).compactMap { Int($0) }.last`: the last run of
     * numeric characters that is also a plain ASCII integer. A run holding any other numeral fails
     * `Int(_:)` in Swift and is skipped, so it is skipped here.
     */
    private fun trailingNumber(text: String): Int? {
        var last: Int? = null
        var start = -1
        var i = 0
        while (i <= text.length) {
            val cp = if (i < text.length) text.codePointAt(i) else -1
            val numeric = cp >= 0 && SwiftText.isNumber(cp)
            if (numeric && start < 0) start = i
            if (!numeric && start >= 0) {
                SwiftText.int(text.substring(start, i))?.let { last = it }
                start = -1
            }
            i += if (cp >= 0) Character.charCount(cp) else 1
        }
        return last
    }
}

// ---- API.Bible -----------------------------------------------------------------------------------

/**
 * Reads `api.scripture.api.bible` with `content-type=html`.
 *
 * Its markup is USFM with the markers as class names, which is the same vocabulary this app's own
 * layout uses — `p`, `m`, `q1`, `q2`, `s1`, `d`, `b` map across directly. Verses are
 * `<span class="v" data-number="3">`, a paragraph continuing an earlier verse carries
 * `data-vid="PSA 23:1"`, and the words of Jesus are `<span class="wj">`.
 */
object APIBiblePassageHTML {
    fun parse(html: String, chapter: ChapterRef): ParsedPassage {
        val builder = PassageBuilder(chapter)
        var suppressText = false
        var skipping = false // inside a paragraph that isn't scripture
        var inHeaderCells = false // a table row's column headings
        // What each open `<span>` is doing, innermost last. They nest: the words of Jesus run on after
        // an italic word inside them, so a closing tag ends only the span it belongs to.
        val open = mutableListOf<Span>()

        for (token in PassageHTML.scan(html)) {
            when (token) {
                is PassageHTML.Token.Open -> {
                    val classes = token.classes
                    when {
                        token.tag in paragraphTags -> {
                            val marker = classes.firstOrNull() ?: if (token.tag == "p") "p" else "s"
                            val kind = blockKind(marker)
                            if (kind == null) {
                                builder.endBlock()
                                skipping = true
                            } else if (kind == ChapterLayout.Kind.STANZA_BREAK) {
                                builder.emptyBlock(kind)
                                skipping = marker != "b" // a printed division ("* * *") isn't verse text
                            } else {
                                builder.beginBlock(kind)
                                // An unnumbered continuation line names the verse it belongs to.
                                if (!kind.isHeading && kind != ChapterLayout.Kind.TITLE) {
                                    token.attributes["data-vid"]?.let(::verseNumber)?.let(builder::continueVerse)
                                }
                            }
                        }
                        // A census or an offering list. Each row reads as one line, its cells a space
                        // apart; the column headings above it are headings like any other.
                        token.tag == "tr" -> {
                            builder.beginBlock(ChapterLayout.Kind.LIST1)
                            inHeaderCells = false
                        }
                        token.tag == "td" || token.tag == "th" -> {
                            val header = token.tag == "th" || classes.firstOrNull()?.startsWith("th") == true
                            if (header != inHeaderCells) {
                                builder.beginBlock(if (header) ChapterLayout.Kind.PARALLEL else ChapterLayout.Kind.LIST1)
                            }
                            inHeaderCells = header
                            builder.append(" ")
                        }
                        token.tag == "span" && "v" in classes -> {
                            open += Span.VerseNumber
                            val number = token.attributes["data-number"]?.let(::leadingNumber)
                                ?: token.attributes["data-sid"]?.let(::verseNumber)
                            if (skipping) {
                                // Whatever the paragraph was called, a verse number in it means scripture.
                                skipping = false
                                builder.beginBlock(ChapterLayout.Kind.PARAGRAPH)
                            }
                            if (number != null) builder.startVerse(number)
                            suppressText = true // the span's text is the number itself
                        }
                        token.tag == "span" -> {
                            val style = when {
                                "wj" in classes -> ChapterLayout.Span.Style.WORDS_OF_CHRIST
                                "nd" in classes -> ChapterLayout.Span.Style.SMALL_CAPS
                                "add" in classes || "it" in classes -> ChapterLayout.Span.Style.SUPPLIED
                                else -> null
                            }
                            style?.let(builder::openStyle)
                            open += if (style != null) Span.Styled(style) else Span.Plain
                        }
                        else -> Unit
                    }
                }
                is PassageHTML.Token.Close -> when (token.tag) {
                    in paragraphTags, "tr", "table" -> {
                        builder.endBlock()
                        skipping = false
                    }
                    "span" -> when (val span = open.removeLastOrNull()) {
                        is Span.Styled -> builder.closeStyle(span.style)
                        Span.VerseNumber -> suppressText = false
                        Span.Plain, null -> Unit
                    }
                }
                is PassageHTML.Token.Text -> if (!suppressText && !skipping) builder.append(token.text)
            }
        }
        return builder.finish()
    }

    private sealed interface Span {
        data object VerseNumber : Span
        data class Styled(val style: ChapterLayout.Span.Style) : Span
        data object Plain : Span
    }

    private val paragraphTags = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6")

    /**
     * The app's block kind for a USFM paragraph marker, or null when its words are not part of the
     * chapter: book titles, chapter labels, file bookkeeping and the book's introduction.
     *
     * API.Bible passes each translation's own markers through, and USFM numbers most of them by
     * level, with level one free to drop its number (`s` is `s1`). So a marker is read as its name and
     * its level, and every paragraph marker USFM 3 defines is named here: a heading that falls through
     * to PARAGRAPH is read as part of the verse still open. Only a marker USFM doesn't have gets there
     * now, because showing a stray heading as text is better than losing a verse.
     */
    internal fun blockKind(marker: String): ChapterLayout.Kind? {
        val name = marker.takeWhile { it !in '0'..'9' }
        val firstLevel = (marker.substring(name.length).toIntOrNull() ?: 1) <= 1
        return when (name) {
            // Headings
            "s" -> if (firstLevel) ChapterLayout.Kind.HEADING else ChapterLayout.Kind.SUBHEADING
            "ss", "sp" -> ChapterLayout.Kind.SUBHEADING
            "ms" -> ChapterLayout.Kind.MAJOR_SECTION
            "r", "sr", "mr", "rq" -> ChapterLayout.Kind.PARALLEL
            "qa" -> ChapterLayout.Kind.ACROSTIC
            // Words that stand with the text but belong to no verse: a psalm's superscription, a
            // chapter's description, a liturgical note, an explanation between passages.
            "d", "cd", "lit", "iex" -> ChapterLayout.Kind.TITLE
            "b", "sd" -> ChapterLayout.Kind.STANZA_BREAK
            // Verse text
            "q", "qm" -> if (firstLevel) ChapterLayout.Kind.POETRY1 else ChapterLayout.Kind.POETRY2
            "qr", "qd" -> ChapterLayout.Kind.SELAH
            "qc", "pc" -> ChapterLayout.Kind.CENTERED
            "li", "lim", "ph" -> if (firstLevel) ChapterLayout.Kind.LIST1 else ChapterLayout.Kind.LIST2
            "pi", "mi", "pm", "pmo", "pmc", "pmr" -> ChapterLayout.Kind.EMBEDDED
            "m", "nb" -> ChapterLayout.Kind.CONTINUATION
            // The reader already names the book and the chapter.
            "mt", "mte", "c", "cl", "cp", "h", "toc", "toca", "id", "ide", "usfm", "rem", "sts", "restore", "periph" -> null
            // Every other marker that starts with "i" is the book's introduction.
            else -> if (name.startsWith("i")) null else ChapterLayout.Kind.PARAGRAPH
        }
    }

    /** "PSA 23:1" → 1, and "JHN 1:6-7" → 6. */
    internal fun verseNumber(sid: String): Int? = SwiftText.split(sid, ':').lastOrNull()?.let(::leadingNumber)

    /** "6" → 6. Verses printed together ("6-7") are filed under the first, as in the bundled Bibles. */
    internal fun leadingNumber(text: String): Int? =
        SwiftText.int(text.trim(SwiftText::isHorizontalWhitespace).takeWhile { it in '0'..'9' })
}
