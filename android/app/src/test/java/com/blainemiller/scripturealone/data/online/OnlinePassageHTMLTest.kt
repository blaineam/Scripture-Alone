package com.blainemiller.scripturealone.data.online

import com.blainemiller.scripturealone.data.VerseRef
import com.blainemiller.scripturealone.data.canon.BookID
import com.blainemiller.scripturealone.data.layout.ChapterLayout
import com.blainemiller.scripturealone.data.layout.ChapterLayout.Kind
import com.blainemiller.scripturealone.data.sabible.ChapterRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Reading a chapter from a publisher's API with its structure intact. One test per test in
 * `OnlinePassageHTMLTests.swift`, same fixtures, same expectations.
 *
 * **The fixtures carry no licensed text.** They reproduce each service's *markup* — the thing under
 * test — around wording that is public domain or invented. A chapter of the ESV or the CSB pasted
 * into a public AGPL repository would be redistribution, and no test is worth that. The real captured
 * responses are checked too, by the last two tests, from a directory outside the repository.
 */
class OnlinePassageHTMLTest {

    private fun chapter(book: BookID, chapter: Int) = ChapterRef(book.number, chapter)

    // ---- Crossway's ESV markup ----

    /**
     * Red letters. This is the whole reason the app asks for HTML rather than text — the plain text
     * endpoint marks the words of Christ not at all.
     */
    @Test fun esvWordsOfChristBecomeRedRanges() {
        val html = "<p class=\"starts-chapter\"><b class=\"chapter-num\">3:1&nbsp;</b>A ruler came by night. " +
            "<b class=\"verse-num woc\">2&nbsp;</b><span class=\"woc\">Truly, I say to you.</span> " +
            "<b class=\"verse-num\">3&nbsp;</b>And he answered him.</p>"
        val passage = ESVPassageHTML.parse(html, chapter(BookID.JOHN, 3))
        assertEquals(3, passage.verses.size)
        assertTrue(passage.verses[0].red.isEmpty())
        assertEquals("Truly, I say to you.", passage.verses[1].text)
        assertEquals(1, passage.verses[1].red.size)

        // The range must actually cover the quoted words in that verse's own text.
        val verse = passage.verses[1]
        assertTrue(verse.red[0].isValid(verse.text))
        assertEquals("Truly, I say to you.", verse.red[0].substring(verse.text))
        assertTrue(passage.verses[2].red.isEmpty())
    }

    @Test fun esvPoetryBecomesLinesAndAPsalmTitle() {
        val html = "<h4 class=\"psalm-title\">A Psalm of David.</h4>\n" +
            "<p class=\"block-indent\"><span class=\"begin-line-group\"></span>\n" +
            "<span class=\"line\"><b class=\"chapter-num\">23:1&nbsp;</b>&nbsp;&nbsp;The first line.</span><br />" +
            "<span class=\"indent line\"><b class=\"verse-num inline\">2&nbsp;</b>&nbsp;&nbsp;&nbsp;&nbsp;An indented line.</span><br />" +
            "<span class=\"line\">&nbsp;&nbsp;A second line of verse two.</span>\n" +
            "<span class=\"end-line-group\"></span></p>"
        val passage = ESVPassageHTML.parse(html, chapter(BookID.PSALMS, 23))
        val kinds = passage.blocks.map { it.kind }
        assertTrue(Kind.TITLE in kinds)
        assertTrue(Kind.POETRY1 in kinds)
        assertTrue(Kind.POETRY2 in kinds)
        // The superscription is a title, not verse text — it must not become part of verse 1.
        assertEquals("The first line.", passage.verses.firstOrNull()?.text)
        // Verse 2 spans two poetry lines and reads as one verse.
        assertEquals("An indented line. A second line of verse two.", passage.verses.lastOrNull()?.text)
    }

    /** Runs of non-breaking spaces are indentation, and the reader does its own indenting. */
    @Test fun esvIndentationDoesNotSurviveAsText() {
        val html = "<p><b class=\"verse-num\">1&nbsp;</b>&nbsp;&nbsp;&nbsp;Spaced&nbsp;&nbsp;out.</p>"
        val passage = ESVPassageHTML.parse(html, chapter(BookID.JOHN, 1))
        assertEquals("Spaced out.", passage.verses.firstOrNull()?.text)
    }

    /**
     * A words-of-Christ span ending in whitespace at a verse boundary — closed by its own tag, or
     * still open when the next verse number arrives — must survive the fragment's trailing trim.
     * Closing it before trimming left it one scalar past the verse text, and `finish()` dropped it.
     */
    @Test fun esvRedLettersEndingInWhitespaceSurviveTheVerseBoundary() {
        val closed = "<p><b class=\"verse-num\">1&nbsp;</b>He said, <span class=\"woc\">Follow me. </span>" +
            "<b class=\"verse-num\">2&nbsp;</b>And they went.</p>"
        val passage = ESVPassageHTML.parse(closed, chapter(BookID.JOHN, 1))
        assertEquals(2, passage.verses.size)
        val first = passage.verses.first()
        assertEquals("He said, Follow me.", first.text)
        val red = first.red.firstOrNull()
        assertTrue("the red span was dropped", red != null && red.isValid(first.text))
        assertEquals("Follow me.", red!!.substring(first.text))
        assertTrue(passage.verses[1].red.isEmpty())

        val open = "<p><b class=\"verse-num\">1&nbsp;</b>He said, <span class=\"woc\">Follow me. " +
            "<b class=\"verse-num\">2&nbsp;</b>Come and see.</span> And they went.</p>"
        val carried = ESVPassageHTML.parse(open, chapter(BookID.JOHN, 1))
        assertEquals(2, carried.verses.size)
        for ((verse, quoted) in carried.verses.zip(listOf("Follow me.", "Come and see."))) {
            val range = verse.red.firstOrNull()
            assertTrue("${verse.ref} lost its red letters", range != null && range.isValid(verse.text))
            assertEquals(quoted, range!!.substring(verse.text))
        }
    }

    // ---- API.Bible markup ----

    @Test fun apiBibleWordsOfJesusBecomeRedRanges() {
        val html = "<p class=\"p\"><span data-number=\"16\" data-sid=\"JHN 3:16\" class=\"v\">16</span>" +
            "<span class=\"wj\">For God loved the world.</span></p>"
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.JOHN, 3))
        val verse = passage.verses.first()
        assertEquals(VerseRef(BookID.JOHN.number, 3, 16), verse.ref)
        assertEquals("For God loved the world.", verse.text)
        // Swift falls back to an empty NSRange, which slices to ""; a missing range fails either way.
        val range = verse.red.firstOrNull() ?: Utf16Range(0, 0)
        assertTrue(range.isValid(verse.text))
        assertEquals("For God loved the world.", range.substring(verse.text))
    }

    @Test fun apiBibleRedLettersEndingInWhitespaceSurvive() {
        val html = "<p class=\"p\"><span data-number=\"16\" data-sid=\"JHN 3:16\" class=\"v\">16</span>" +
            "<span class=\"wj\">For God loved the world. </span></p>" +
            "<p class=\"p\"><span data-number=\"17\" data-sid=\"JHN 3:17\" class=\"v\">17</span>Next. </p>"
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.JOHN, 3))
        val verse = passage.verses.first()
        assertEquals("For God loved the world.", verse.text)
        val range = verse.red.firstOrNull()
        assertTrue("the red span was dropped", range != null && range.isValid(verse.text))
        assertEquals("For God loved the world.", range!!.substring(verse.text))
    }

    /**
     * A heading's words go on the block, the way the bundled stores keep them — not in fragments,
     * which the layout writer never writes for a heading.
     */
    @Test fun apiBibleHeadingsCarryTheirWordsOnTheBlock() {
        val html = "<p class=\"s1\">A Heading</p><p class=\"p\">" +
            "<span data-number=\"1\" data-sid=\"JHN 1:1\" class=\"v\">1</span>In the beginning.</p>"
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.JOHN, 1))
        val heading = passage.blocks.first()
        assertEquals(Kind.HEADING, heading.kind)
        assertEquals("A Heading", heading.text)
        assertTrue(heading.fragments.isEmpty())
    }

    /** USFM's unnumbered `s` is `s1`: a heading between two verses belongs to neither. */
    @Test
    fun apiBibleUnnumberedMarkersAreNotVerseText() {
        val html = """<p class="mt">The Gospel According to John</p><p class="s">The Eternal Word</p>""" +
            """<p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five.</p>""" +
            """<p class="s">John’s Witness</p><p class="s3">A Smaller One</p><p class="p">""" +
            """<span data-number="6" data-sid="JHN 1:6" class="v">6</span>Verse six.</p>"""
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.JOHN, 1))
        assertEquals(listOf("Verse five.", "Verse six."), passage.verses.map { it.text })
        assertEquals(listOf("The Eternal Word", "John’s Witness", "A Smaller One"), passage.blocks.mapNotNull { it.text })
        assertEquals(Kind.POETRY1, APIBiblePassageHTML.blockKind("q"))
        assertEquals(Kind.LIST1, APIBiblePassageHTML.blockKind("li"))
        assertEquals(Kind.EMBEDDED, APIBiblePassageHTML.blockKind("pi1"))
        assertEquals(Kind.SUBHEADING, APIBiblePassageHTML.blockKind("s2"))
    }

    /** The markers are USFM, which is the vocabulary this app's own layout already speaks. */
    @Test fun apiBibleClassesMapOntoTheAppsBlockKinds() {
        val html = "<p class=\"s1\">The Good Shepherd</p><p class=\"d\">A psalm of David.</p>" +
            "<p class=\"q1\"><span data-number=\"1\" data-sid=\"PSA 23:1\" class=\"v\">1</span>The first line; </p>" +
            "<p data-vid=\"PSA 23:1\" class=\"q\">the rest of verse one. </p>" +
            "<p class=\"b\"></p>" +
            "<p class=\"q1\"><span data-number=\"2\" data-sid=\"PSA 23:2\" class=\"v\">2</span>Verse two. </p>"
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.PSALMS, 23))
        val kinds = passage.blocks.map { it.kind }
        assertTrue(Kind.HEADING in kinds)
        assertTrue(Kind.TITLE in kinds)
        assertTrue(Kind.POETRY1 in kinds)
        assertTrue(Kind.STANZA_BREAK in kinds)
        // `data-vid` is how an unnumbered continuation line says which verse it belongs to. Without
        // honouring it that line would be attributed to no verse at all.
        assertEquals("The first line; the rest of verse one.", passage.verses.firstOrNull()?.text)
        assertEquals(2, passage.verses.size)
    }

    @Test fun apiBibleHeadingsAreNotVerseText() {
        val html = "<p class=\"s1\">A Heading</p><p class=\"p\">" +
            "<span data-number=\"1\" data-sid=\"JHN 1:1\" class=\"v\">1</span>In the beginning.</p>"
        val passage = APIBiblePassageHTML.parse(html, chapter(BookID.JOHN, 1))
        assertEquals(1, passage.verses.size)
        assertEquals("In the beginning.", passage.verses[0].text)
        assertFalse(passage.verses[0].text.contains("Heading"))
    }

    /** John 1:5 and 1:6 with [middle] between them, the way a heading sits in a chapter. */
    private fun betweenVerses(middle: String) = APIBiblePassageHTML.parse(
        """<p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five.</p>""" + middle +
            """<p class="p"><span data-number="6" data-sid="JHN 1:6" class="v">6</span>Verse six.</p>""",
        chapter(BookID.JOHN, 1),
    )

    /**
     * Every USFM 3 paragraph marker whose words are not verse text, at every level. None of them may
     * reach a verse, which is what gets selected, copied, shared, searched and read aloud.
     */
    @Test fun apiBibleHeadingMarkersNeverReachAVerse() {
        for ((marker, kind) in listOf(
            "s" to "s1", "s1" to "s1", "s2" to "s2", "s3" to "s2", "s4" to "s2", "s5" to "s2", "ss" to "s2", "sp" to "s2",
            "ms" to "ms", "ms1" to "ms", "ms2" to "ms", "ms3" to "ms", "ms4" to "ms",
            "mr" to "r", "sr" to "r", "r" to "r", "rq" to "r", "qa" to "qa",
            "d" to "d", "cd" to "d", "lit" to "d", "iex" to "d", "sd" to "b", "sd1" to "b", "sd2" to "b",
        )) {
            val passage = betweenVerses("<p class=\"$marker\">Not Scripture</p>")
            assertEquals(marker, listOf("Verse five.", "Verse six."), passage.verses.map { it.text })
            assertEquals(marker, listOf("p", kind, "p"), passage.blocks.map { it.kind.code })
        }
    }

    /** Titles the reader already shows, and the book's introduction, are left out altogether. */
    @Test fun apiBibleTitlesAndIntroductionsAreLeftOut() {
        for (marker in listOf(
            "mt", "mt1", "mt4", "mte", "mte3", "c", "cl", "cp", "h", "h1", "toc1", "toca2", "rem", "sts",
            "imt", "imt1", "imte", "is", "is2", "ip", "ipi", "im", "imq", "iq1", "ib", "ili2", "iot", "io1", "ie",
        )) {
            val passage = betweenVerses("<p class=\"$marker\">Not Scripture</p>")
            assertEquals(marker, listOf("Verse five.", "Verse six."), passage.verses.map { it.text })
            assertEquals(marker, listOf(Kind.PARAGRAPH, Kind.PARAGRAPH), passage.blocks.map { it.kind })
        }
    }

    /**
     * The other half of the rule: markers that do carry verse text keep it, whatever their level, and
     * so does a marker nobody has heard of.
     */
    @Test fun apiBibleTextMarkersKeepTheirVerse() {
        for ((marker, kind) in listOf(
            "p" to "p", "po" to "p", "pr" to "p", "cls" to "p", "lh" to "p", "lf" to "p", "zz" to "p",
            "m" to "m", "nb" to "m", "pc" to "pc", "qc" to "pc", "qr" to "qr", "qd" to "qr",
            "pi" to "pmo", "pi3" to "pmo", "mi" to "pmo", "pm" to "pmo", "pmo" to "pmo", "pmc" to "pmo", "pmr" to "pmo",
            "q" to "q1", "q1" to "q1", "q2" to "q2", "q4" to "q2", "qm" to "q1", "qm3" to "q2",
            "li" to "li1", "li1" to "li1", "li4" to "li2", "lim" to "li1", "lim2" to "li2", "ph1" to "li1",
        )) {
            val passage = betweenVerses("<p class=\"$marker\" data-vid=\"JHN 1:5\">And more of it.</p>")
            assertEquals(marker, listOf("Verse five. And more of it.", "Verse six."), passage.verses.map { it.text })
            assertEquals(marker, listOf("p", kind, "p"), passage.blocks.map { it.kind.code })
        }
    }

    /** API.Bible's stylesheet describes its headings as `h2` to `h5`; the class says what they are. */
    @Test fun apiBibleHeadingTagsAreHeadings() {
        val passage = betweenVerses("""<h3 class="s">A Heading</h3><h5 class="r">(Genesis 1:1)</h5><h4>Another</h4>""")
        assertEquals(listOf("Verse five.", "Verse six."), passage.verses.map { it.text })
        assertEquals(
            listOf(Kind.PARAGRAPH, Kind.HEADING, Kind.PARALLEL, Kind.HEADING, Kind.PARAGRAPH), passage.blocks.map { it.kind },
        )
    }

    /** A heading can stand in the middle of a verse, and may carry that verse's id itself. */
    @Test fun apiBibleAVerseGoesOnAfterAHeading() {
        for (vid in listOf(" data-vid=\"JHN 1:5\"", "")) {
            val passage = betweenVerses(
                "<p class=\"s\"$vid>A <span class=\"nd\">Lord</span>ly Heading</p><p class=\"p\"$vid>And more of it.</p>",
            )
            assertEquals(listOf("Verse five. And more of it.", "Verse six."), passage.verses.map { it.text })
            assertEquals(listOf("A Lordly Heading"), passage.blocks.mapNotNull { it.text })
            assertEquals(listOf(true, false, true), passage.blocks.flatMap { it.fragments }.map { it.numbered })
        }
    }

    /**
     * A table has no paragraph of its own. Right after a heading, its verses used to be taken for more
     * of the heading, and were lost.
     */
    @Test fun apiBibleATableAfterAHeadingKeepsItsVerses() {
        val passage = APIBiblePassageHTML.parse(
            """<p class="s1">The Offerings</p><table><tbody>""" +
                """<tr><td class="th1">Day</td><td class="thr2">Leader</td></tr>""" +
                """<tr><td class="tc1"><span data-number="12" data-sid="NUM 7:12" class="v">12</span>First</td><td class="tcr2">Nahshon</td></tr>""" +
                """<tr><td class="tc1"><span data-number="18" data-sid="NUM 7:18" class="v">18</span>Second</td><td class="tcr2">Nethanel</td></tr>""" +
                """</tbody></table>""",
            chapter(BookID.NUMBERS, 7),
        )
        assertEquals(listOf(12, 18), passage.verses.map { it.ref.verse })
        assertEquals(listOf("First Nahshon", "Second Nethanel"), passage.verses.map { it.text })
        assertEquals(listOf(Kind.HEADING, Kind.PARALLEL, Kind.LIST1, Kind.LIST1), passage.blocks.map { it.kind })
        assertEquals(listOf("The Offerings", "Day Leader"), passage.blocks.mapNotNull { it.text })
    }

    /** A verse number always means scripture, even in a paragraph marked as something else. */
    @Test fun apiBibleAVerseInsideAHeadingIsStillAVerse() {
        for (marker in listOf("s1", "r", "mt1", "ip", "sd")) {
            val passage = betweenVerses(
                """<p class="$marker">Words <span data-number="5" data-sid="JHN 1:5" class="v">5</span>More of five.</p>""",
            )
            assertEquals(marker, listOf("Verse five. More of five.", "Verse six."), passage.verses.map { it.text })
        }
    }

    /** Bibles numbered as in Hebrew count a psalm's superscription as its first verse or two. */
    @Test fun apiBibleAPsalmTitleThatIsAVerseIsNotLost() {
        val hebrew = APIBiblePassageHTML.parse(
            """<p class="d"><span data-number="1" data-sid="PSA 51:1" class="v">1</span>Ein Psalm Davids, """ +
                """<span data-number="2" data-sid="PSA 51:2" class="v">2</span>als Nathan kam.</p>""" +
                """<p class="q1"><span data-number="3" data-sid="PSA 51:3" class="v">3</span>Sei mir gnädig.</p>""",
            chapter(BookID.PSALMS, 51),
        )
        assertEquals(listOf("Ein Psalm Davids,", "als Nathan kam.", "Sei mir gnädig."), hebrew.verses.map { it.text })
        assertEquals(listOf(Kind.TITLE, Kind.CONTINUATION, Kind.POETRY1), hebrew.blocks.map { it.kind })

        // Where the verse goes on below its title, the title is only the superscription, and the
        // number it didn't print moves to the verse's first line.
        val english = APIBiblePassageHTML.parse(
            """<p class="d"><span data-number="1" data-sid="PSA 23:1" class="v">1</span>A psalm of David.</p>""" +
                """<p class="q1" data-vid="PSA 23:1">The first line,</p><p class="q2" data-vid="PSA 23:1">and the second.</p>""",
            chapter(BookID.PSALMS, 23),
        )
        assertEquals(listOf("The first line, and the second."), english.verses.map { it.text })
        assertEquals(listOf(false, true, false), english.blocks.flatMap { it.fragments }.map { it.numbered })
    }

    /**
     * The words of Jesus run on after an italic or small-capital word inside them. A closing tag used to
     * end every open style at once, so the rest of the sentence lost its red.
     */
    @Test fun apiBibleRedLettersRunOnPastANestedStyle() {
        val passage = APIBiblePassageHTML.parse(
            """<p class="p"><span class="wj"><span data-number="6" data-sid="JHN 14:6" class="v">6</span>""" +
                """I <span class="add">am</span> the <span class="nd">Lord</span> of it,</span> he said.</p>""",
            chapter(BookID.JOHN, 14),
        )
        val verse = passage.verses.first()
        assertEquals("I am the Lord of it, he said.", verse.text)
        assertEquals(listOf("I am the Lord of it,"), verse.red.map { it.substring(verse.text) })
        val spans = passage.blocks.flatMap { it.fragments }.flatMap { it.spans }
        assertEquals(listOf(2), spans.filter { it.style == ChapterLayout.Span.Style.SUPPLIED }.map { it.length })
        assertEquals(listOf(4), spans.filter { it.style == ChapterLayout.Span.Style.SMALL_CAPS }.map { it.length })
    }

    /**
     * Verses printed together carry a range. It was read as no number at all, and the whole range became
     * part of the verse before it.
     */
    @Test fun apiBibleVersesPrintedTogetherAreNotTheVerseBefore() {
        for (attributes in listOf("""data-number="6-7" data-sid="JHN 1:6-7"""", """data-sid="JHN 1:6-7"""")) {
            val passage = APIBiblePassageHTML.parse(
                """<p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five. """ +
                    """<span $attributes class="v">6-7</span>Six and seven. """ +
                    """<span data-number="8" data-sid="JHN 1:8" class="v">8</span>Verse eight.</p>""",
                chapter(BookID.JOHN, 1),
            )
            assertEquals(listOf(5, 6, 8), passage.verses.map { it.ref.verse })
            assertEquals(listOf("Verse five.", "Six and seven.", "Verse eight."), passage.verses.map { it.text })
        }
    }

    // ---- The real responses ----

    /**
     * Captured from both services and kept outside the repository, because they are licensed text.
     * Present on the machine that captured them; skipped (as an assumption, so it shows) elsewhere.
     */
    private val captures = File(System.getProperty("user.home"), ".scripture-alone-import/online")

    private fun capture(name: String): String? = File(captures, name).takeIf { it.isFile }?.readText()

    @Test fun theRealESVResponsesParse() {
        val john = capture("esv-JHN3.html")
        val psalm = capture("esv-PSA23.html")
        val matthew = capture("esv-MAT5.html")
        assumeTrue("no captured ESV responses in $captures", john != null && psalm != null && matthew != null)

        val john3 = ESVPassageHTML.parse(john!!, chapter(BookID.JOHN, 3))
        assertEquals(36, john3.verses.size)
        assertTrue(john3.verses.any { it.red.isNotEmpty() })
        // Every red range must be a valid range in the verse it belongs to.
        for (verse in john3.verses) for (range in verse.red) assertTrue(range.isValid(verse.text))
        // No markup may reach a reader.
        for (verse in john3.verses) {
            assertFalse(verse.text.contains("<"))
            assertFalse(verse.text.contains("&nbsp;"))
        }

        val psalm23 = ESVPassageHTML.parse(psalm!!, chapter(BookID.PSALMS, 23))
        assertEquals(6, psalm23.verses.size)
        assertTrue(psalm23.blocks.any { it.kind == Kind.TITLE })
        assertTrue(psalm23.blocks.any { it.kind == Kind.POETRY1 })

        // The Sermon on the Mount is nearly all red.
        val matthew5 = ESVPassageHTML.parse(matthew!!, chapter(BookID.MATTHEW, 5))
        assertEquals(48, matthew5.verses.size)
        val reddened = matthew5.verses.count { it.red.isNotEmpty() }
        assertTrue("only $reddened of ${matthew5.verses.size} verses carry red", reddened > 40)
    }

    @Test fun theRealAPIBibleResponsesParse() {
        val john = capture("apibible-JHN3.html")
        val psalm = capture("apibible-PSA23.html")
        assumeTrue("no captured API.Bible responses in $captures", john != null && psalm != null)

        val john3 = APIBiblePassageHTML.parse(john!!, chapter(BookID.JOHN, 3))
        assertEquals(36, john3.verses.size)
        assertTrue(john3.verses.any { it.red.isNotEmpty() })
        for (verse in john3.verses) {
            assertFalse(verse.text.contains("<"))
            for (range in verse.red) assertTrue(range.isValid(verse.text))
        }

        val psalm23 = APIBiblePassageHTML.parse(psalm!!, chapter(BookID.PSALMS, 23))
        assertEquals(6, psalm23.verses.size)
        assertTrue(psalm23.blocks.any { it.kind == Kind.TITLE })
        assertTrue(psalm23.blocks.any { it.kind == Kind.POETRY1 })
        // Every verse must have landed somewhere; a dropped continuation line is silent data loss.
        assertTrue(psalm23.verses.all { it.text.isNotEmpty() })
    }
}
