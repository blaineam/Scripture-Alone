package com.blainemiller.scripturealone.data

import android.content.Context
import com.blainemiller.scripturealone.BuildConfig
import com.blainemiller.scripturealone.data.assets.AssetLibrary
import com.blainemiller.scripturealone.data.assets.AssetPack
import com.blainemiller.scripturealone.data.layout.ChapterLayout
import com.blainemiller.scripturealone.data.rights.PublisherTerms
import com.blainemiller.scripturealone.data.rights.TranslationRights
import com.blainemiller.scripturealone.data.rights.rights
import com.blainemiller.scripturealone.data.sabible.ChapterRef
import com.blainemiller.scripturealone.data.sabible.ContentKey
import com.blainemiller.scripturealone.data.sabible.PublisherKeyring
import com.blainemiller.scripturealone.data.sabible.SealedTranslationKeys
import com.blainemiller.scripturealone.data.sabible.ScalarRange
import com.blainemiller.scripturealone.data.sabible.TranslationPackage
import com.blainemiller.scripturealone.data.search.SearchHit
import com.blainemiller.scripturealone.data.search.VerseSearch
import com.blainemiller.scripturealone.data.sql.BundledSqlSource
import com.blainemiller.scripturealone.data.sql.SqlSource
import com.blainemiller.scripturealone.data.translations.TranslationLibrary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Who a translation is, as the reader shows it: the abbreviation in the switcher, the copyright in the
 * footer — and what its terms let the reader do with it ([rights]: a signed package's own grant, then
 * the publisher's own published terms for a translation the app recognises, else the licence line's),
 * the one value the copy and share gates ask.
 */
data class TranslationInfo(
    val id: String,
    val name: String,
    val abbreviation: String,
    val copyright: String,
    val license: String = "",
    val rights: TranslationRights = TranslationRights.of(license, copyright, abbreviation = abbreviation, name = name),
    /** The language the text is written in (a BCP 47 tag, from `meta.language`), when the store says. */
    val language: String? = null,
) {
    /**
     * The publisher terms this translation is held to, when it is one the app knows. Only the bundled
     * ASV arrives as a signed package, and it is public domain, so a grant never needs to outrank these.
     */
    val publisherTerms: PublisherTerms? get() = TranslationRights.publisherTerms(license, copyright, abbreviation, name)

    /** The line that must travel with a quotation from this translation, or null when none is required. */
    val attributionNotice: String? get() = TranslationRights.attributionNotice(license, copyright, abbreviation, name)
}

/** One verse's text and its words-of-Christ ranges, still in **Unicode scalars** as stored. */
data class ChapterVerse(val ref: VerseRef, val text: String, val red: List<ScalarRange>)

/**
 * One chapter, ready to render: its parsed layout, plus the plain verse rows the layout was built
 * from (for copy, search and Listen later — the renderer itself draws only from [layout], as on iOS).
 *
 * [ref], the layout and the verses are in the translation's **own** numbering; [numbering] converts
 * to the KJV keys marks are stored under.
 */
data class Chapter(
    val translation: TranslationInfo,
    val ref: ChapterRef,
    val layout: ChapterLayout,
    val verses: List<ChapterVerse>,
    val numbering: VerseNumbering = VerseNumbering.IDENTITY,
) {
    /** The chapter's verse count, as this translation numbers it. */
    val verseCount: Int get() = verses.maxOfOrNull { it.ref.verse } ?: 0

    /** The KJV keys this chapter's verses hold — where its marks are stored. */
    val markKeys: IntRange get() = numbering.kjvKeyRange(ref.book, ref.chapter, verseCount)
}

/**
 * Anything the reader can draw a chapter from — `ChapterTextSource` on iOS. A plain SQLite store
 * and a sealed package answer the same questions, so the reader never branches on which it has.
 *
 * Calls may block on disk and decryption; callers keep them off the main thread.
 */
interface ChapterSource {
    val info: TranslationInfo
    fun contains(ref: ChapterRef): Boolean
    fun chapter(ref: ChapterRef): Chapter

    /**
     * Whether [search] can answer. On `ChapterTextSource` for the same reason as on iOS: the one place
     * in the app that searches shouldn't have to ask what kind of translation it holds.
     */
    val isSearchable: Boolean get() = true

    /**
     * Full-text search in canonical order, at most [limit] hits: every word, the last as a prefix, a
     * quoted query as a phrase. A plain store answers from FTS5, the sealed ASV from its sealed index,
     * an online translation at its provider.
     */
    fun search(query: String, limit: Int = VerseSearch.DEFAULT_LIMIT): List<SearchHit>

    /**
     * How this source's verse numbers line up with the KJV keys marks are stored under
     * ([VerseNumbering]). [chapter] is in the source's own numbering. Sources without a `kjv_map` —
     * packages, imports, the online cache — number as the KJV does.
     */
    val numbering: VerseNumbering get() = VerseNumbering.IDENTITY

    /**
     * How many verses [ref] has, when the source can say without reading the chapter — a store's
     * `chapters` table — else 0. The whole-book and share-of-a-book quotation rules read it.
     */
    fun verseCount(ref: ChapterRef): Int = 0
}

/**
 * The decoding both sources share, kept free of Android types so the JVM tests run the exact code
 * the app does against the shipped databases (the tests read rows through JDBC; the app through the
 * bundled SQLite driver — the SQL is two trivial selects, the decoding is what could diverge).
 */
object ChapterRows {
    /** `verses.red` — JSON `[[start, length], …]` in scalars, or NULL. A malformed pair is skipped, as in Swift. */
    fun parseRed(json: String?): List<ScalarRange> {
        if (json.isNullOrBlank()) return emptyList()
        val root = try {
            Json.parseToJsonElement(json)
        } catch (e: IllegalArgumentException) {
            return emptyList()
        }
        return (root as? JsonArray)?.mapNotNull { pair ->
            val numbers = (pair as? JsonArray)?.map { (it as? JsonPrimitive)?.intOrNull } ?: return@mapNotNull null
            if (numbers.size != 2 || numbers.any { it == null }) null else ScalarRange(numbers[0]!!, numbers[1]!!)
        } ?: emptyList()
    }
}

/**
 * The reads every plain store answers. Bundled, imported, and an online translation's cache all share
 * one schema — `meta(key, value)`, `chapters(book, chapter, verses, layout)`, `verses(id, text, red)` —
 * so one reader serves all three. Over [SqlSource], so the JVM tests run this exact code against real
 * files through JDBC.
 */
object StoreChapters {
    fun meta(db: SqlSource): Map<String, String> =
        db.query("SELECT key, value FROM meta") { it.text(0) to it.text(1) }.toMap()

    fun info(db: SqlSource, fallbackId: String): TranslationInfo {
        val meta = meta(db)
        val id = meta["id"] ?: fallbackId
        return TranslationInfo(
            id, meta["name"].orEmpty(), meta["abbreviation"] ?: id, meta["copyright"].orEmpty(), meta["license"].orEmpty(),
            language = meta["language"],
        )
    }

    fun hasTable(db: SqlSource, name: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", name) { true }.isNotEmpty()

    /**
     * The store's `kjv_map` — a table newer than the store format's first release, absent from the
     * English Bibles, imports and the online cache, which is exactly "numbers as the KJV does".
     */
    fun numbering(db: SqlSource): VerseNumbering {
        if (!hasTable(db, "kjv_map")) return VerseNumbering.IDENTITY
        val rows = db.query("SELECT id, kjv, kjv_last FROM kjv_map") { r ->
            VerseNumbering.Row(r.long(0).toInt(), r.long(1).toInt(), r.long(2).toInt())
        }
        return VerseNumbering(rows)
    }

    /** `meta.tokenizer` is `trigram`: Chinese, Japanese and Korean search by substring. */
    fun searchesBySubstring(db: SqlSource): Boolean = meta(db)["tokenizer"] == "trigram"

    /** Book names as this translation prints them ("Genèse", "创世记"), by book number; empty for an English store. */
    fun bookNames(db: SqlSource): Map<Int, String> {
        if (meta(db)["language"] == null || !hasTable(db, "books")) return emptyMap()
        return db.query("SELECT book, name FROM books") { it.long(0).toInt() to it.text(1) }.toMap()
    }

    fun layoutJson(db: SqlSource, ref: ChapterRef): String? =
        db.query("SELECT layout FROM chapters WHERE book = ? AND chapter = ?", ref.book, ref.chapter) { it.text(0) }
            .firstOrNull()

    /** The chapter's highest verse number, from the `chapters` table; 0 when the store lacks the chapter. */
    fun verseCount(db: SqlSource, ref: ChapterRef): Int =
        db.query("SELECT verses FROM chapters WHERE book = ? AND chapter = ?", ref.book, ref.chapter) { it.long(0).toInt() }
            .firstOrNull() ?: 0

    /** Verses with keys in `first..last`, in order. */
    fun verses(db: SqlSource, first: Int, last: Int): List<ChapterVerse> =
        db.query("SELECT id, text, red FROM verses WHERE id BETWEEN ? AND ? ORDER BY id", first, last) { r ->
            val red = if (r.isNull(2)) null else r.text(2)
            ChapterVerse(VerseRef.fromKey(r.long(0).toInt()), r.text(1), ChapterRows.parseRed(red))
        }

    fun chapter(
        db: SqlSource,
        info: TranslationInfo,
        ref: ChapterRef,
        numbering: VerseNumbering = VerseNumbering.IDENTITY,
    ): Chapter {
        val json = layoutJson(db, ref) ?: throw NoSuchElementException("${info.id} has no $ref")
        val range = VerseRef.chapterRange(ref.book, ref.chapter)
        return Chapter(info, ref, ChapterLayout.parse(json), verses(db, range.first, range.last), numbering)
    }
}

/** A plain bundled store — BSB.sqlite, KJV.sqlite — read through [BundledDatabase]. */
class SqliteChapterSource(private val context: Context, private val assetName: String) : ChapterSource {

    private fun <T> read(block: (SqlSource) -> T): T =
        BundledDatabase.withConnection(context, assetName) { block(BundledSqlSource(it)) }

    override val info: TranslationInfo by lazy { read { StoreChapters.info(it, assetName.substringBefore('.')) } }

    override val numbering: VerseNumbering by lazy { read(StoreChapters::numbering) }

    private val substring: Boolean by lazy { read(StoreChapters::searchesBySubstring) }

    override fun contains(ref: ChapterRef): Boolean = read { StoreChapters.layoutJson(it, ref) } != null

    override fun chapter(ref: ChapterRef): Chapter {
        val info = info
        val numbering = numbering
        return read { StoreChapters.chapter(it, info, ref, numbering) }
    }

    override fun search(query: String, limit: Int): List<SearchHit> {
        val substring = substring
        val numbering = numbering
        return read { VerseSearch(it, substring, numbering).search(query, limit) }
    }
}

/**
 * A sealed `.sabible` translation — the bundled ASV. Each call decrypts one chapter and keeps
 * nothing, so the package's "never a whole Bible in the clear" property holds through this layer.
 */
class PackageChapterSource(private val pkg: TranslationPackage) : ChapterSource {

    override val info: TranslationInfo = pkg.translation.let {
        // A package's rights are its signed policy's, never derived from the licence line.
        TranslationInfo(
            it.id, it.name, it.abbreviation.ifEmpty { it.id }, it.copyright, it.license,
            rights = runCatching { pkg.policy.rights() }.getOrDefault(TranslationRights.LICENSED_DEFAULT.copy(maxQuotationVerses = 0)),
        )
    }

    override fun contains(ref: ChapterRef): Boolean = pkg.contains(ref)

    override val isSearchable: Boolean get() = pkg.isSearchable

    /** The package's sealed index — the same verses the store's FTS5 index finds for the same query. */
    override fun search(query: String, limit: Int): List<SearchHit> = pkg.search(query, limit)

    override fun chapter(ref: ChapterRef): Chapter {
        val packaged = pkg.chapter(ref)
        return Chapter(
            translation = info,
            ref = ref,
            layout = ChapterLayout.parse(packaged.layoutJson),
            verses = packaged.verses.map { ChapterVerse(it.ref, it.text, it.red) },
        )
    }
}

/**
 * Every translation the reader can open, in the switcher's order: the three that ship with the app,
 * then any the reader imported, then the online ones their keys unlock. ASV first: it is the default
 * on both platforms, and exists only as the sealed package.
 *
 * The name is historical. This is the seam the reader lists and opens translations through, so
 * imported and online translations come through it too — [TranslationLibrary] holds those — and the
 * reader needs no branch for them.
 */
object BundledTranslations {
    /**
     * The licensed translations this build carries (docs/lockman/README.md): the NASB 2020 and the
     * NASB 1995, each under its own agreement, when their packages were in the release build.
     */
    val LICENSED: List<String> = BuildConfig.LICENSED_TRANSLATIONS.toList()

    /**
     * The translations the app ships — in its base module or as asset packs: the English three, then a
     * Bible for each of the big-8 locales (docs/localization.md), in the Translations screen's order.
     */
    val bundled: List<String> =
        LICENSED + listOf(FALLBACK) + AssetPack.translations.mapNotNull { it.translationId }

    /** The licensed NASB 2020, the default in builds that carry it. */
    const val LICENSED_NASB = "NASB2020"

    /** The public-domain ASV, which every build carries. */
    const val FALLBACK = "ASV"

    /** What a fresh install opens to: the NASB 2020 when this build ships it, else the ASV. */
    val DEFAULT: String = if (LICENSED_NASB in LICENSED) LICENSED_NASB else FALLBACK

    /**
     * Whether [id] can be opened without a download: anything not delivered as an asset pack (imports,
     * online, the licensed NASB 2020 in the base module), or a pack that is on the device. Cheap.
     */
    fun isOnDevice(context: Context, id: String): Boolean {
        val pack = AssetPack.forTranslation(id) ?: return true
        if (!AssetLibrary.isAttached) AssetLibrary.attach(context)
        return AssetLibrary.isOnDevice(pack)
    }

    /** Everything the reader can switch to right now: [bundled], then imported, then online. */
    val ids: List<String> get() = bundled + TranslationLibrary.addedIds

    private val open = mutableMapOf<String, ChapterSource>()

    /**
     * Opens a sealed package. A downloaded copy that won't open — signed with a key this build no
     * longer pins (the ASV was re-signed for 1.1.1), or damaged — is removed, so choosing the
     * translation downloads it again instead of failing the same way for ever (iOS's
     * `SealedTranslations.open`).
     */
    private inline fun <T> openDownloaded(file: java.io.File, open: () -> T): T = try {
        open()
    } catch (e: Exception) {
        AssetPack.forFile(file.name)?.let(AssetLibrary::remove)
        throw e
    }

    /**
     * Opens (once) and returns the source for [id]. Blocks on the first call; call off the main
     * thread. An online translation's source goes to the network for a chapter it hasn't cached.
     */
    @Synchronized
    fun source(context: Context, id: String): ChapterSource {
        if (id !in bundled) return TranslationLibrary.source(context, id)
        return open.getOrPut(id) {
            val app = context.applicationContext
            when (id) {
                "ASV" -> {
                    // The publisher key stays in the base module: a trust anchor that came down the
                    // same channel as the package it vouches for (the ASV's asset pack) would vouch
                    // for nothing.
                    val publisher = app.assets.open("bundled-signing.pub").use { it.readBytes() }
                    val file = BundledDatabase.file(app, "ASV.sabible")
                    // Derived from the seed and sealed to this device on first use; afterwards only
                    // the Keystore-wrapped blob is on disk. Zeroed once the package holds its copy.
                    val contentKey = SealedTranslationKeys.contentKey(app, "ASV", ContentKey.BUNDLED_SEED)
                    try {
                        openDownloaded(file) { PackageChapterSource(TranslationPackage.open(file, PublisherKeyring(listOf(publisher)), contentKey)) }
                    } finally {
                        contentKey.fill(0)
                    }
                }
                in LICENSED -> {
                    // Its own signing key and only that one, and a content key from the build's
                    // secret seed rather than the ASV's published one.
                    val publisher = app.assets.open("$id-signing.pub").use { it.readBytes() }
                    val file = BundledDatabase.file(app, "$id.sabible")
                    val seed = checkNotNull(ContentKey.licensedSeed()) { "this build carries no content-key seed" }
                    val contentKey = try {
                        SealedTranslationKeys.contentKey(app, id, seed)
                    } finally {
                        seed.fill(0)
                    }
                    try {
                        openDownloaded(file) { PackageChapterSource(TranslationPackage.open(file, PublisherKeyring(listOf(publisher)), contentKey)) }
                    } finally {
                        contentKey.fill(0)
                    }
                }
                else -> SqliteChapterSource(app, "$id.sqlite")
            }
        }
    }
}
