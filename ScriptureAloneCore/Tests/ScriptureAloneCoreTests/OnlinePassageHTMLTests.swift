import Foundation
import Testing
@testable import ScriptureAloneCore

/// Reading a chapter from a publisher's API with its structure intact.
///
/// **The committed fixtures carry no licensed text.** They reproduce each service's *markup* —
/// which is the thing under test — around wording that is either public domain or invented. A
/// chapter of the ESV or the CSB pasted into a public AGPL repository would be redistribution, and
/// no test is worth that.
///
/// The real captured responses are checked too, by the suite at the bottom, from a directory
/// outside the repository. Those are what the parser was written against; these are what keeps it
/// honest afterwards.
@Suite struct OnlinePassageHTMLTests {

    // MARK: Crossway's ESV markup

    /// Red letters. This is the whole reason the app asks for HTML rather than text — the plain
    /// text endpoint marks the words of Christ not at all.
    @Test func esvWordsOfChristBecomeRedRanges() throws {
        let html = """
        <p class="starts-chapter"><b class="chapter-num">3:1&nbsp;</b>A ruler came by night. \
        <b class="verse-num woc">2&nbsp;</b><span class="woc">Truly, I say to you.</span> \
        <b class="verse-num">3&nbsp;</b>And he answered him.</p>
        """
        let passage = ESVPassageHTML.parse(html, in: ChapterRef(.john, 3))
        #expect(passage.verses.count == 3)
        #expect(passage.verses[0].red.isEmpty)
        #expect(passage.verses[1].text == "Truly, I say to you.")
        #expect(passage.verses[1].red.count == 1)

        // The range must actually cover the quoted words in that verse's own text.
        let verse = passage.verses[1]
        let range = try #require(Range(verse.red[0], in: verse.text))
        #expect(String(verse.text[range]) == "Truly, I say to you.")
        #expect(passage.verses[2].red.isEmpty)
    }

    @Test func esvPoetryBecomesLinesAndAPsalmTitle() {
        let html = """
        <h4 class="psalm-title">A Psalm of David.</h4>
        <p class="block-indent"><span class="begin-line-group"></span>
        <span class="line"><b class="chapter-num">23:1&nbsp;</b>&nbsp;&nbsp;The first line.</span><br />\
        <span class="indent line"><b class="verse-num inline">2&nbsp;</b>&nbsp;&nbsp;&nbsp;&nbsp;An indented line.</span><br />\
        <span class="line">&nbsp;&nbsp;A second line of verse two.</span>
        <span class="end-line-group"></span></p>
        """
        let passage = ESVPassageHTML.parse(html, in: ChapterRef(.psalms, 23))
        let kinds = passage.blocks.map(\.kind)
        #expect(kinds.contains(.title))
        #expect(kinds.contains(.poetry1))
        #expect(kinds.contains(.poetry2))
        // The superscription is a title, not verse text — it must not become part of verse 1.
        #expect(passage.verses.first?.text == "The first line.")
        // Verse 2 spans two poetry lines and reads as one verse.
        #expect(passage.verses.last?.text == "An indented line. A second line of verse two.")
    }

    /// Runs of non-breaking spaces are indentation, and the reader does its own indenting.
    @Test func esvIndentationDoesNotSurviveAsText() {
        let html = #"<p><b class="verse-num">1&nbsp;</b>&nbsp;&nbsp;&nbsp;Spaced&nbsp;&nbsp;out.</p>"#
        let passage = ESVPassageHTML.parse(html, in: ChapterRef(.john, 1))
        #expect(passage.verses.first?.text == "Spaced out.")
    }

    /// A words-of-Christ span ending in whitespace at a verse boundary — closed by its own tag, or
    /// still open when the next verse number arrives — must survive the fragment's trailing trim.
    /// Closing it before trimming left it one scalar past the verse text, and `finish()` dropped it.
    @Test func esvRedLettersEndingInWhitespaceSurviveTheVerseBoundary() throws {
        let closed = """
        <p><b class="verse-num">1&nbsp;</b>He said, <span class="woc">Follow me. </span>\
        <b class="verse-num">2&nbsp;</b>And they went.</p>
        """
        let passage = ESVPassageHTML.parse(closed, in: ChapterRef(.john, 1))
        #expect(passage.verses.count == 2)
        let first = try #require(passage.verses.first)
        #expect(first.text == "He said, Follow me.")
        let red = try #require(first.red.first, "the red span was dropped")
        let range = try #require(Range(red, in: first.text))
        #expect(String(first.text[range]) == "Follow me.")
        #expect(passage.verses[1].red.isEmpty)

        let open = """
        <p><b class="verse-num">1&nbsp;</b>He said, <span class="woc">Follow me. \
        <b class="verse-num">2&nbsp;</b>Come and see.</span> And they went.</p>
        """
        let carried = ESVPassageHTML.parse(open, in: ChapterRef(.john, 1))
        #expect(carried.verses.count == 2)
        for (verse, quoted) in zip(carried.verses, ["Follow me.", "Come and see."]) {
            let red = try #require(verse.red.first, "\(verse.ref) lost its red letters")
            let range = try #require(Range(red, in: verse.text))
            #expect(String(verse.text[range]) == quoted)
        }
    }

    // MARK: API.Bible markup

    @Test func apiBibleWordsOfJesusBecomeRedRanges() throws {
        let html = """
        <p class="p"><span data-number="16" data-sid="JHN 3:16" class="v">16</span>\
        <span class="wj">For God loved the world.</span></p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.john, 3))
        let verse = try #require(passage.verses.first)
        #expect(verse.ref == VerseRef(.john, 3, 16))
        #expect(verse.text == "For God loved the world.")
        let range = try #require(Range(verse.red.first ?? NSRange(), in: verse.text))
        #expect(String(verse.text[range]) == "For God loved the world.")
    }

    @Test func apiBibleRedLettersEndingInWhitespaceSurvive() throws {
        let html = """
        <p class="p"><span data-number="16" data-sid="JHN 3:16" class="v">16</span>\
        <span class="wj">For God loved the world. </span></p>\
        <p class="p"><span data-number="17" data-sid="JHN 3:17" class="v">17</span>Next. </p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.john, 3))
        let verse = try #require(passage.verses.first)
        #expect(verse.text == "For God loved the world.")
        let red = try #require(verse.red.first, "the red span was dropped")
        let range = try #require(Range(red, in: verse.text))
        #expect(String(verse.text[range]) == "For God loved the world.")
    }

    /// A heading's words go on the block, the way the bundled stores keep them — not in fragments,
    /// which the layout writer never writes for a heading.
    @Test func apiBibleHeadingsCarryTheirWordsOnTheBlock() throws {
        let html = """
        <p class="s1">A Heading</p><p class="p">\
        <span data-number="1" data-sid="JHN 1:1" class="v">1</span>In the beginning.</p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.john, 1))
        let heading = try #require(passage.blocks.first)
        #expect(heading.kind == .heading)
        #expect(heading.heading == "A Heading")
        #expect(heading.fragments.isEmpty)
    }

    /// The markers are USFM, which is the vocabulary this app's own layout already speaks.
    @Test func apiBibleClassesMapOntoTheAppsBlockKinds() {
        let html = """
        <p class="s1">The Good Shepherd</p><p class="d">A psalm of David.</p>\
        <p class="q1"><span data-number="1" data-sid="PSA 23:1" class="v">1</span>The first line; </p>\
        <p data-vid="PSA 23:1" class="q">the rest of verse one. </p>\
        <p class="b"></p>\
        <p class="q1"><span data-number="2" data-sid="PSA 23:2" class="v">2</span>Verse two. </p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.psalms, 23))
        let kinds = passage.blocks.map(\.kind)
        #expect(kinds.contains(.heading))
        #expect(kinds.contains(.title))
        #expect(kinds.contains(.poetry1))
        #expect(kinds.contains(.stanzaBreak))
        // `data-vid` is how an unnumbered continuation line says which verse it belongs to.
        // Without honouring it that line would be attributed to no verse at all.
        #expect(passage.verses.first?.text == "The first line; the rest of verse one.")
        #expect(passage.verses.count == 2)
    }

    @Test func apiBibleHeadingsAreNotVerseText() {
        let html = """
        <p class="s1">A Heading</p><p class="p">\
        <span data-number="1" data-sid="JHN 1:1" class="v">1</span>In the beginning.</p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.john, 1))
        #expect(passage.verses.count == 1)
        #expect(passage.verses[0].text == "In the beginning.")
        #expect(!passage.verses[0].text.contains("Heading"))
    }

    /// USFM's unnumbered `s` is `s1`: a heading between two verses belongs to neither.
    @Test func apiBibleUnnumberedMarkersAreNotVerseText() {
        let html = """
        <p class="mt">The Gospel According to John</p><p class="s">The Eternal Word</p>\
        <p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five.</p>\
        <p class="s">John’s Witness</p><p class="s3">A Smaller One</p><p class="p">\
        <span data-number="6" data-sid="JHN 1:6" class="v">6</span>Verse six.</p>
        """
        let passage = APIBiblePassageHTML.parse(html, in: ChapterRef(.john, 1))
        #expect(passage.verses.map(\.text) == ["Verse five.", "Verse six."])
        #expect(passage.blocks.compactMap(\.heading) == ["The Eternal Word", "John’s Witness", "A Smaller One"])
        #expect(APIBiblePassageHTML.blockKind(for: "q") == .poetry1)
        #expect(APIBiblePassageHTML.blockKind(for: "li") == .list1)
        #expect(APIBiblePassageHTML.blockKind(for: "pi1") == .embedded)
        #expect(APIBiblePassageHTML.blockKind(for: "s2") == .subheading)
    }

    /// John 1:5 and 1:6 with `middle` between them, the way a heading sits in a chapter.
    private func betweenVerses(_ middle: String) -> ParsedPassage {
        APIBiblePassageHTML.parse("""
        <p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five.</p>\
        \(middle)\
        <p class="p"><span data-number="6" data-sid="JHN 1:6" class="v">6</span>Verse six.</p>
        """, in: ChapterRef(.john, 1))
    }

    /// Every USFM 3 paragraph marker whose words are not verse text, at every level. None of them may
    /// reach a verse, which is what gets selected, copied, shared, searched and read aloud.
    @Test(arguments: [
        ("s", "s1"), ("s1", "s1"), ("s2", "s2"), ("s3", "s2"), ("s4", "s2"), ("s5", "s2"), ("ss", "s2"), ("sp", "s2"),
        ("ms", "ms"), ("ms1", "ms"), ("ms2", "ms"), ("ms3", "ms"), ("ms4", "ms"),
        ("mr", "r"), ("sr", "r"), ("r", "r"), ("rq", "r"), ("qa", "qa"),
        ("d", "d"), ("cd", "d"), ("lit", "d"), ("iex", "d"), ("sd", "b"), ("sd1", "b"), ("sd2", "b"),
    ])
    func apiBibleHeadingMarkersNeverReachAVerse(marker: String, kind: String) {
        let passage = betweenVerses("<p class=\"\(marker)\">Not Scripture</p>")
        #expect(passage.verses.map(\.text) == ["Verse five.", "Verse six."])
        #expect(passage.blocks.map(\.kind.rawValue) == ["p", kind, "p"])
    }

    /// Titles the reader already shows, and the book's introduction, are left out altogether.
    @Test(arguments: ["mt", "mt1", "mt4", "mte", "mte3", "c", "cl", "cp", "h", "h1", "toc1", "toca2", "rem", "sts",
                      "imt", "imt1", "imte", "is", "is2", "ip", "ipi", "im", "imq", "iq1", "ib", "ili2", "iot", "io1", "ie"])
    func apiBibleTitlesAndIntroductionsAreLeftOut(marker: String) {
        let passage = betweenVerses("<p class=\"\(marker)\">Not Scripture</p>")
        #expect(passage.verses.map(\.text) == ["Verse five.", "Verse six."])
        #expect(passage.blocks.map(\.kind) == [.paragraph, .paragraph])
    }

    /// The other half of the rule: markers that do carry verse text keep it, whatever their level,
    /// and so does a marker nobody has heard of.
    @Test(arguments: [
        ("p", "p"), ("po", "p"), ("pr", "p"), ("cls", "p"), ("lh", "p"), ("lf", "p"), ("zz", "p"),
        ("m", "m"), ("nb", "m"), ("pc", "pc"), ("qc", "pc"), ("qr", "qr"), ("qd", "qr"),
        ("pi", "pmo"), ("pi3", "pmo"), ("mi", "pmo"), ("pm", "pmo"), ("pmo", "pmo"), ("pmc", "pmo"), ("pmr", "pmo"),
        ("q", "q1"), ("q1", "q1"), ("q2", "q2"), ("q4", "q2"), ("qm", "q1"), ("qm3", "q2"),
        ("li", "li1"), ("li1", "li1"), ("li4", "li2"), ("lim", "li1"), ("lim2", "li2"), ("ph1", "li1"),
    ])
    func apiBibleTextMarkersKeepTheirVerse(marker: String, kind: String) {
        let passage = betweenVerses("<p class=\"\(marker)\" data-vid=\"JHN 1:5\">And more of it.</p>")
        #expect(passage.verses.map(\.text) == ["Verse five. And more of it.", "Verse six."])
        #expect(passage.blocks.map(\.kind.rawValue) == ["p", kind, "p"])
    }

    /// API.Bible's stylesheet describes its headings as `h2` to `h5`; the class says what they are.
    @Test func apiBibleHeadingTagsAreHeadings() {
        let passage = betweenVerses(#"<h3 class="s">A Heading</h3><h5 class="r">(Genesis 1:1)</h5><h4>Another</h4>"#)
        #expect(passage.verses.map(\.text) == ["Verse five.", "Verse six."])
        #expect(passage.blocks.map(\.kind) == [.paragraph, .heading, .parallel, .heading, .paragraph])
    }

    /// A heading can stand in the middle of a verse, and may carry that verse's id itself.
    @Test(arguments: [#" data-vid="JHN 1:5""#, ""])
    func apiBibleAVerseGoesOnAfterAHeading(vid: String) {
        let passage = betweenVerses("<p class=\"s\"\(vid)>A <span class=\"nd\">Lord</span>ly Heading</p><p class=\"p\"\(vid)>And more of it.</p>")
        #expect(passage.verses.map(\.text) == ["Verse five. And more of it.", "Verse six."])
        #expect(passage.blocks.compactMap(\.heading) == ["A Lordly Heading"])
        #expect(passage.blocks.flatMap(\.fragments).map(\.numbered) == [true, false, true])
    }

    /// A table has no paragraph of its own. Right after a heading, its verses used to be taken for
    /// more of the heading, and were lost.
    @Test func apiBibleATableAfterAHeadingKeepsItsVerses() {
        let passage = APIBiblePassageHTML.parse("""
        <p class="s1">The Offerings</p><table><tbody>\
        <tr><td class="th1">Day</td><td class="thr2">Leader</td></tr>\
        <tr><td class="tc1"><span data-number="12" data-sid="NUM 7:12" class="v">12</span>First</td><td class="tcr2">Nahshon</td></tr>\
        <tr><td class="tc1"><span data-number="18" data-sid="NUM 7:18" class="v">18</span>Second</td><td class="tcr2">Nethanel</td></tr>\
        </tbody></table>
        """, in: ChapterRef(.numbers, 7))
        #expect(passage.verses.map(\.ref.verse) == [12, 18])
        #expect(passage.verses.map(\.text) == ["First Nahshon", "Second Nethanel"])
        #expect(passage.blocks.map(\.kind) == [.heading, .parallel, .list1, .list1])
        #expect(passage.blocks.compactMap(\.heading) == ["The Offerings", "Day Leader"])
    }

    /// A verse number always means scripture, even in a paragraph marked as something else.
    @Test(arguments: ["s1", "r", "mt1", "ip", "sd"])
    func apiBibleAVerseInsideAHeadingIsStillAVerse(marker: String) {
        let passage = betweenVerses("""
        <p class="\(marker)">Words <span data-number="5" data-sid="JHN 1:5" class="v">5</span>More of five.</p>
        """)
        #expect(passage.verses.map(\.text) == ["Verse five. More of five.", "Verse six."])
    }

    /// Bibles numbered as in Hebrew count a psalm's superscription as its first verse or two.
    @Test func apiBibleAPsalmTitleThatIsAVerseIsNotLost() {
        let hebrew = APIBiblePassageHTML.parse("""
        <p class="d"><span data-number="1" data-sid="PSA 51:1" class="v">1</span>Ein Psalm Davids, \
        <span data-number="2" data-sid="PSA 51:2" class="v">2</span>als Nathan kam.</p>\
        <p class="q1"><span data-number="3" data-sid="PSA 51:3" class="v">3</span>Sei mir gnädig.</p>
        """, in: ChapterRef(.psalms, 51))
        #expect(hebrew.verses.map(\.text) == ["Ein Psalm Davids,", "als Nathan kam.", "Sei mir gnädig."])
        #expect(hebrew.blocks.map(\.kind) == [.title, .continuation, .poetry1])

        // Where the verse goes on below its title, the title is only the superscription, and the
        // number it didn't print moves to the verse's first line.
        let english = APIBiblePassageHTML.parse("""
        <p class="d"><span data-number="1" data-sid="PSA 23:1" class="v">1</span>A psalm of David.</p>\
        <p class="q1" data-vid="PSA 23:1">The first line,</p><p class="q2" data-vid="PSA 23:1">and the second.</p>
        """, in: ChapterRef(.psalms, 23))
        #expect(english.verses.map(\.text) == ["The first line, and the second."])
        #expect(english.blocks.flatMap(\.fragments).map(\.numbered) == [false, true, false])
    }

    /// The words of Jesus run on after an italic or small-capital word inside them. A closing tag
    /// used to end every open style at once, so the rest of the sentence lost its red.
    @Test func apiBibleRedLettersRunOnPastANestedStyle() throws {
        let passage = APIBiblePassageHTML.parse("""
        <p class="p"><span class="wj"><span data-number="6" data-sid="JHN 14:6" class="v">6</span>\
        I <span class="add">am</span> the <span class="nd">Lord</span> of it,</span> he said.</p>
        """, in: ChapterRef(.john, 14))
        let verse = try #require(passage.verses.first)
        #expect(verse.text == "I am the Lord of it, he said.")
        #expect(verse.red.count == 1)
        let range = try #require(Range(verse.red.first ?? NSRange(), in: verse.text))
        #expect(String(verse.text[range]) == "I am the Lord of it,")
        let spans = passage.blocks.flatMap(\.fragments).flatMap(\.spans)
        #expect(spans.filter { $0.style == .supplied }.map(\.length) == [2])
        #expect(spans.filter { $0.style == .smallCaps }.map(\.length) == [4])
    }

    /// Verses printed together carry a range. It was read as no number at all, and the whole range
    /// became part of the verse before it.
    @Test(arguments: [#"data-number="6-7" data-sid="JHN 1:6-7""#, #"data-sid="JHN 1:6-7""#])
    func apiBibleVersesPrintedTogetherAreNotTheVerseBefore(attributes: String) {
        let passage = APIBiblePassageHTML.parse("""
        <p class="p"><span data-number="5" data-sid="JHN 1:5" class="v">5</span>Verse five. \
        <span \(attributes) class="v">6-7</span>Six and seven. \
        <span data-number="8" data-sid="JHN 1:8" class="v">8</span>Verse eight.</p>
        """, in: ChapterRef(.john, 1))
        #expect(passage.verses.map(\.ref.verse) == [5, 6, 8])
        #expect(passage.verses.map(\.text) == ["Verse five.", "Six and seven.", "Verse eight."])
    }

    // MARK: The real responses

    /// Captured from both services and kept outside the repository, because they are licensed
    /// text. Present on the machine that captured them; skipped everywhere else.
    static let captures = URL(fileURLWithPath: NSHomeDirectory())
        .appending(path: ".scripture-alone-import/online")

    static func capture(_ name: String) -> String? {
        try? String(contentsOf: captures.appending(path: name), encoding: .utf8)
    }

    @Test func theRealESVResponsesParse() throws {
        guard let john = Self.capture("esv-JHN3.html"),
              let psalm = Self.capture("esv-PSA23.html"),
              let matthew = Self.capture("esv-MAT5.html") else { return }

        let john3 = ESVPassageHTML.parse(john, in: ChapterRef(.john, 3))
        #expect(john3.verses.count == 36)
        #expect(john3.verses.contains { !$0.red.isEmpty })
        // Every red range must be a valid range in the verse it belongs to.
        for verse in john3.verses {
            for range in verse.red { #expect(Range(range, in: verse.text) != nil) }
        }
        // No markup may reach a reader.
        for verse in john3.verses {
            #expect(!verse.text.contains("<"))
            #expect(!verse.text.contains("&nbsp;"))
        }

        let psalm23 = ESVPassageHTML.parse(psalm, in: ChapterRef(.psalms, 23))
        #expect(psalm23.verses.count == 6)
        #expect(psalm23.blocks.contains { $0.kind == .title })
        #expect(psalm23.blocks.contains { $0.kind == .poetry1 })

        // The Sermon on the Mount is nearly all red.
        let matthew5 = ESVPassageHTML.parse(matthew, in: ChapterRef(.matthew, 5))
        #expect(matthew5.verses.count == 48)
        let reddened = matthew5.verses.filter { !$0.red.isEmpty }.count
        #expect(reddened > 40, "only \(reddened) of \(matthew5.verses.count) verses carry red")
    }

    @Test func theRealAPIBibleResponsesParse() throws {
        guard let john = Self.capture("apibible-JHN3.html"),
              let psalm = Self.capture("apibible-PSA23.html") else { return }

        let john3 = APIBiblePassageHTML.parse(john, in: ChapterRef(.john, 3))
        #expect(john3.verses.count == 36)
        #expect(john3.verses.contains { !$0.red.isEmpty })
        for verse in john3.verses {
            #expect(!verse.text.contains("<"))
            for range in verse.red { #expect(Range(range, in: verse.text) != nil) }
        }

        let psalm23 = APIBiblePassageHTML.parse(psalm, in: ChapterRef(.psalms, 23))
        #expect(psalm23.verses.count == 6)
        #expect(psalm23.blocks.contains { $0.kind == .title })
        #expect(psalm23.blocks.contains { $0.kind == .poetry1 })
        // Every verse must have landed somewhere; a dropped continuation line is silent data loss.
        #expect(psalm23.verses.allSatisfy { !$0.text.isEmpty })
    }
}
