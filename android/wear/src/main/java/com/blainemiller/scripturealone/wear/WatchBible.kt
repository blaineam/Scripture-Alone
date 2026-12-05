package com.blainemiller.scripturealone.wear

import android.content.ComponentName
import android.content.Context
import android.os.LocaleList
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.blainemiller.scripturealone.companion.TranslationChoice
import com.blainemiller.scripturealone.companion.VerseSnapshot
import com.blainemiller.scripturealone.companion.LocaleBible
import com.blainemiller.scripturealone.companion.WatchEditionBuilder
import com.blainemiller.scripturealone.companion.WearFavorites
import com.blainemiller.scripturealone.companion.WearImports
import com.blainemiller.scripturealone.companion.WearLink
import com.blainemiller.scripturealone.data.VerseNumbering
import com.blainemiller.scripturealone.data.VerseRange
import com.blainemiller.scripturealone.data.canon.BookNames
import com.blainemiller.scripturealone.data.daily.DailyVerse
import com.blainemiller.scripturealone.data.daily.DailyVerseCatalog
import com.blainemiller.scripturealone.data.sabible.PublisherKeyring
import com.blainemiller.scripturealone.data.sabible.SealedKeys
import com.blainemiller.scripturealone.data.sabible.TranslationPackage
import com.blainemiller.scripturealone.data.sabible.WearableLicence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.time.Instant

/**
 * The Bible the watch reads, in whichever translation the reader chose — `WatchBible` on the Apple
 * Watch — and the favorites, highlights and notes the phone last sent.
 *
 * **Editions.** The watch carries one Bible of its own: the NASB 2020, sealed exactly as the phone ships
 * it (package, signing key and the build's secret seed), so it is what a new watch opens to, encrypted at
 * rest — the Apple Watch's `WatchBible` likewise. (A build without it — a developer's — carries the ASV's
 * compact edition instead.) Everything else comes from the phone over the Data Layer ([PhoneLink]) when
 * the reader uses it there, into [receivedDirectory]: the ASV and the NASB 1995 as the sealed packages
 * the phone downloaded, and the BSB, the KJV and the big-8 locales' Bibles (docs/localization.md) as
 * compact editions the phone writes, carrying their `kjv_map` and `meta.language`. Every translation the
 * reader imported on the phone arrives the same way, and leaves when the phone's list of imports no
 * longer has it ([phoneImports]).
 *
 * **Licensed off the watch.** A sealed package whose signed terms say `wearables: prohibited` never
 * opens here ([openSealed] asks [TranslationPackage.open] to refuse it), is never accepted from the phone
 * ([receiveEdition]), is deleted if found among the received files at launch, and — since it is never
 * among [editions] — is never the source of Verse of the Day on the tile, the complication or the home
 * screen, which fall back to the daily list's own text.
 *
 * **Which one is shown.** The most recent choice the watch can actually show wins: the reader picking
 * one here, or the phone reporting a switch there ([TranslationChoice]). A phone choice the watch has no
 * edition of — an online translation, or a locale Bible still on its way — is remembered, and applied
 * when its edition arrives.
 *
 * **Numbers and names.** A locale Bible keeps its own verse numbers; what is stored or handed over stays
 * in KJV keys ([WatchEdition.numbering]). Books are named in the edition's language, or the device's for
 * an English Bible — so a French watch reads "Jean 3" over the Segond, and over the ASV too.
 *
 * **The library.** On the Apple Watch, favorites and notes arrive through the same iCloud database as
 * the phone's. Android has no such store to share, so the phone sends its widget snapshot over the Data
 * Layer ([PhoneLinkService]); the watch shows it read-only.
 */
class WatchBible private constructor(private val app: Context) {

    data class Edition(
        val id: String,
        val name: String,
        val bundled: Boolean,
        /** `meta.language`; null for the English Bibles. */
        val language: String? = null,
        /** What the picker shows: "ASV", or an import's own abbreviation rather than its `IMPORT-…` id. */
        val abbreviation: String = id,
    )

    data class State(
        val translation: String,
        /** The phone's translation, even when the watch can't show it, for the picker to explain. */
        val phoneTranslation: String?,
        val snapshot: VerseSnapshot?,
        /** Bundled editions, then those the phone sent, in the picker's order. */
        val editions: List<Edition> = emptyList(),
        /** Whether [translation] is someone's choice rather than the fallback. */
        val chosen: Boolean = false,
        /** The reader's accent colour from the phone, 0xRRGGBB; null until the phone has said. */
        val accent: Int? = null,
        /**
         * Hearts tapped here that the phone's snapshot doesn't reflect yet: range → wanted state
         * ([WearFavorites]). Shown as asked until the phone's next snapshot agrees.
         */
        val pendingFavorites: Map<String, Boolean> = emptyMap(),
        /** The phone said its translation's licence keeps it off watches, for the picker to explain. */
        val phoneTranslationNotForWatch: Boolean = false,
        /** What the phone calls [phoneTranslation] ("NASB 1995", not "NASB1995"), for the picker's footer. */
        val phoneTranslationLabel: String? = null,
    ) {
        /** The favorites' ranges as the phone last sent them. */
        val snapshotFavorites: Set<String>
            get() = snapshot?.items(setOf(VerseSnapshot.Kind.FAVORITE)).orEmpty().map { it.range }.toSet()

        /** Whether the heart on [range] is filled: a pending tap, else the phone's library. */
        fun isFavorite(range: VerseRange): Boolean = WearFavorites.shown(range, snapshotFavorites, pendingFavorites)

        /**
         * The favorites list as the watch shows it: the phone's, less those just un-hearted here, plus
         * those just hearted here (newest first, as the phone orders them).
         */
        val favorites: List<VerseSnapshot.Item>
            get() {
                val phone = snapshot?.items(setOf(VerseSnapshot.Kind.FAVORITE)).orEmpty()
                    .filter { pendingFavorites[it.range] != false }
                val added = pendingFavorites.filter { (range, wanted) -> wanted && phone.none { it.range == range } }.keys
                    .mapNotNull(VerseRange::parse)
                    .map { range ->
                        VerseSnapshot.Item(
                            kind = VerseSnapshot.Kind.FAVORITE, range = range.storageString, startKey = range.start.key,
                            endKey = range.end.key, reference = range.display, text = "", date = Instant.EPOCH,
                        )
                    }
                return added + phone
            }

        val edition: Edition? get() = editions.firstOrNull { it.id == translation }

        /** The current translation's abbreviation, for the home row and messages. */
        val abbreviation: String get() = edition?.abbreviation ?: translation
    }

    private val prefs = app.getSharedPreferences("watch", Context.MODE_PRIVATE)
    private val opened = mutableMapOf<String, WatchEdition>()

    /** Bundled sealed packages whose headers keep them off wearables. Read once, without a key. */
    private val bundledProhibited: Set<String> by lazy {
        BUNDLED.filter { it in SEALED }.filter { id ->
            try {
                app.assets.open("$id$SEALED_SUFFIX").use { WearableLicence.unverifiedPolicy(it) }?.allowsWearables == false
            } catch (e: IOException) {
                false
            }
        }.toSet()
    }

    private val _state: MutableStateFlow<State>
    val state: StateFlow<State>

    init {
        removeProhibitedPackages()
        seedLocaleEdition()
        val editions = readEditions()
        val (translation, chosen) = resolve(editions)
        _state = MutableStateFlow(state(translation, editions, chosen))
        state = _state.asStateFlow()
        nameBooks()
    }

    /** Every edition the watch can show, in the picker's order. */
    val editions: List<Edition> get() = _state.value.editions

    val translation: String get() = _state.value.translation

    /** The reader picked a translation on the watch. */
    fun choose(id: String, now: Instant = Instant.now()) {
        prefs.edit().putString(Keys.CHOICE, id).putString(Keys.CHOICE_AT, (now.toEpochMilli() / 1000.0).toString()).apply()
        publish()
    }

    /**
     * The phone reported the translation the reader switched to, and when — and whether its licence
     * keeps it off watches, in which case it will never arrive and the picker says so.
     */
    fun phoneChose(id: String, at: Double, notForWatch: Boolean = false, label: String? = null) {
        val newer = (prefs.getString(Keys.PHONE_AT, null)?.toDoubleOrNull() ?: 0.0) < at || prefs.getString(Keys.PHONE, null) != id
        val edit = prefs.edit().putString(Keys.PHONE, id).putString(Keys.PHONE_AT, at.toString())
            .putBoolean(Keys.PHONE_NOT_FOR_WATCH, notForWatch)
            .putString(Keys.PHONE_LABEL, WearLink.label(label, id))
        // Choosing again on the phone a translation removed here asks for it back.
        if (newer) edit.remove(Keys.removed(id))
        edit.apply()
        publish()
    }

    /**
     * The reader tapped the heart on [range] here — `WatchVerseView.toggleFavorite`. Shown at once; the
     * request goes to the phone ([PhoneLink.sendFavorite]), whose library is the one that keeps it.
     * Returns the request to send.
     */
    fun toggleFavorite(range: VerseRange, now: Long = System.currentTimeMillis()): WearFavorites.Request {
        val wanted = !_state.value.isFavorite(range)
        val pending = pendingFavorites() + (range.storageString to wanted)
        savePending(pending)
        publish()
        return WearFavorites.Request(range, wanted, now)
    }

    private fun pendingFavorites(): Map<String, Boolean> =
        prefs.getStringSet(Keys.PENDING_FAVORITES, null).orEmpty().mapNotNull { entry ->
            val range = entry.substringBefore('=')
            VerseRange.parse(range)?.let { range to (entry.substringAfter('=') == "1") }
        }.toMap()

    private fun savePending(pending: Map<String, Boolean>) {
        prefs.edit().putStringSet(Keys.PENDING_FAVORITES, pending.map { (range, wanted) -> "$range=${if (wanted) 1 else 0}" }.toSet()).apply()
    }

    /**
     * Deletes any received package whose terms keep it off wearables, however it got here (an older
     * phone app, a restore), and forgets it. Opening would refuse it anyway; this keeps it off disk.
     */
    private fun removeProhibitedPackages() {
        val removed = WearableLicence.removeProhibitedPackages(receivedDirectory(app))
        for (file in removed) forget(file.name.removeSuffix(SEALED_SUFFIX))
    }

    private fun forget(id: String) {
        opened.remove(id)
        prefs.edit()
            .remove(Keys.name(id)).remove(Keys.language(id)).remove(Keys.abbreviation(id))
            .remove(Keys.digest(id)).remove(Keys.version(id)).remove(Keys.import(id))
            .apply()
    }

    /** The phone reported the reader's accent colour (0xRRGGBB, its dark-page value). */
    fun phoneAccent(hex: Int) {
        if (hex <= 0 || hex > 0xFFFFFF || hex == accent()) return
        prefs.edit().putInt(Keys.ACCENT, hex).apply()
        publish()
    }

    private fun accent(): Int? = prefs.getInt(Keys.ACCENT, 0).takeIf { it > 0 }

    /** The phone sent its library. A snapshot that doesn't decode is ignored, never half-applied. */
    fun receiveSnapshot(json: String) {
        val snapshot = VerseSnapshot.decode(json) ?: return
        // The phone has taken the hearts its snapshot now agrees with.
        val favorites = snapshot.items(setOf(VerseSnapshot.Kind.FAVORITE)).map { it.range }.toSet()
        pendingFavorites().let { pending -> WearFavorites.settle(pending, favorites).takeIf { it != pending }?.let(::savePending) }
        val partial = File(snapshotFile.parentFile, "${snapshotFile.name}.partial")
        try {
            partial.writeText(json)
            if (!partial.renameTo(snapshotFile)) {
                snapshotFile.delete()
                partial.renameTo(snapshotFile)
            }
        } catch (e: IOException) {
            return
        }
        publish()
    }

    /** Whether the edition of [id] the phone sent as the asset with [digest] is already here. */
    fun holdsEdition(id: String, digest: String?): Boolean =
        digest != null && prefs.getString(Keys.digest(id), null) == digest && receivedFile(id).exists()

    /**
     * Whether the reader removed this very edition here ([removeReceived]): the phone's data item keeps
     * offering it at every launch, and it must not come back by itself. A changed edition (a new
     * digest), or choosing the translation again on the phone, brings it back.
     */
    fun declined(id: String, digest: String?): Boolean = digest != null && prefs.getString(Keys.removed(id), null) == digest

    /**
     * Removes an edition the phone sent — `WatchBible.removeReceived` (swipe to Remove in the Apple
     * Watch's picker). The bundled one stays. Returns whether anything was removed.
     */
    fun removeReceived(id: String): Boolean {
        if (id in BUNDLED || !WearLink.isSafeId(id)) return false
        synchronized(this) {
            val file = receivedFile(id)
            if (!file.exists()) return false
            opened.remove(id)
            file.delete()
            val digest = prefs.getString(Keys.digest(id), null)
            val edit = prefs.edit()
                .remove(Keys.name(id)).remove(Keys.language(id)).remove(Keys.abbreviation(id))
                .remove(Keys.digest(id)).remove(Keys.version(id)).remove(Keys.import(id))
            if (digest != null) edit.putString(Keys.removed(id), digest)
            edit.apply()
        }
        publish()
        return true
    }

    /**
     * The phone sent the watch edition of [id]. Written aside, checked — it opens, it is the Bible it
     * claims to be, it has Genesis 1 — and only then moved into place; anything else is dropped, and the
     * watch keeps what it had. Blocking; call off the main thread.
     */
    fun receiveEdition(id: String, input: InputStream, digest: String?, version: String? = null, isImport: Boolean = false): Boolean {
        if (!WearLink.isSafeId(id) || id in BUNDLED) return false
        if (isImport && !WearImports.accepts(id, offeredImports())) return false
        val dir = receivedDirectory(app).apply { mkdirs() }
        val partial = File(dir, ".${fileName(id)}.partial")
        try {
            partial.outputStream().use { input.copyTo(it, 1 shl 20) }
        } catch (e: IOException) {
            partial.delete()
            return false
        }
        // A package whose publisher keeps it off wearables is never kept, whoever sent it.
        if (id in SEALED && !WearableLicence.allowsWearables(partial)) {
            partial.delete()
            return false
        }
        val info = try {
            val edition = open(id, partial)
            try {
                if (edition.meta["id"] != id || edition.verseCount(1, 1) == 0) null else Triple(edition.name, edition.language, edition.meta["abbreviation"])
            } finally {
                edition.close()
            }
        } catch (e: Exception) {
            // A RuntimeException from a damaged edition, or a TranslationPackageException from a
            // package that won't open here (NotForWearables among them).
            null
        }
        if (info == null) {
            partial.delete()
            return false
        }
        synchronized(this) {
            // Dropped, not closed: a screen may be mid-query on it. The new file is a new inode, so the
            // old handle keeps reading the old copy until it is collected.
            opened.remove(id)
            val target = receivedFile(id)
            if (!partial.renameTo(target)) {
                target.delete()
                if (!partial.renameTo(target)) return false
            }
            prefs.edit()
                .putString(Keys.name(id), info.first)
                .putString(Keys.language(id), info.second.orEmpty())
                .putString(Keys.abbreviation(id), info.third.orEmpty())
                .putString(Keys.digest(id), digest)
                .putString(Keys.version(id), version)
                .putBoolean(Keys.import(id), isImport)
                .apply()
        }
        publish()
        return true
    }

    /**
     * The phone's list of the reader's imports arrived: forget any import the watch holds that the list
     * no longer has — `removeImports(notIn:)`. A language Bible the phone sent isn't governed by it.
     * Returns the ids removed.
     */
    fun phoneImports(offered: List<String>): Set<String> {
        val gone = synchronized(this) {
            prefs.edit().putStringSet(Keys.OFFERED, offered.toSet()).apply()
            val gone = WearImports.toRemove(receivedImports(), offered)
            for (id in gone) {
                opened.remove(id)
                receivedFile(id).delete()
                prefs.edit()
                    .remove(Keys.name(id)).remove(Keys.language(id)).remove(Keys.abbreviation(id))
                    .remove(Keys.digest(id)).remove(Keys.version(id)).remove(Keys.import(id))
                    .apply()
            }
            gone
        }
        if (gone.isNotEmpty()) publish()
        return gone
    }

    /** The phone's last list of imports, or null before one has arrived (an older phone app sends none). */
    fun offeredImports(): Set<String>? = prefs.getStringSet(Keys.OFFERED, null)

    /** The received editions that are imports, which the phone's list governs. */
    private fun receivedImports(): Set<String> =
        readEditions().filter { !it.bundled && prefs.getBoolean(Keys.import(it.id), false) }.map { it.id }.toSet()

    /** What the watch holds of what the phone sent, for the phone to send what's missing or out of date. */
    fun held(): WearImports.Held {
        val received = readEditions().filter { !it.bundled }.map { it.id }
        return WearImports.Held(
            ids = received.toSet(),
            versions = received.mapNotNull { id -> prefs.getString(Keys.version(id), null)?.let { id to it } }.toMap(),
        )
    }

    private fun state(translation: String, editions: List<Edition>, chosen: Boolean): State {
        val phone = prefs.getString(Keys.PHONE, null)
        val notForWatch = prefs.getBoolean(Keys.PHONE_NOT_FOR_WATCH, false)
        // A snapshot an older phone app sent with text in a translation licensed off wearables: shown as
        // references, its text drawn from the watch's own edition, until the phone sends a new one.
        val snapshot = readSnapshot()?.let { if (notForWatch && it.translation == phone) it.strippedOfText() else it }
        val label = phone?.let { WearLink.label(prefs.getString(Keys.PHONE_LABEL, null), it) }
        return State(
            translation, phone, snapshot, editions, chosen, accent(), pendingFavorites(),
            phoneTranslationNotForWatch = notForWatch, phoneTranslationLabel = label,
        )
    }

    private fun publish() {
        val before = _state.value
        val editions = readEditions()
        val (translation, chosen) = resolve(editions)
        _state.value = state(translation, editions, chosen)
        nameBooks()
        if (before.translation != translation || before.editions != editions) refreshSurfaces(app)
    }

    /**
     * Books are named in the language of the Bible being read, or the device's for a Bible without one
     * (docs/localization.md) — `BookNames.use(language: store?.language ?? …)` on the Apple Watch.
     */
    private fun nameBooks() {
        BookNames.use(_state.value.edition?.language ?: Locale.getDefault().toLanguageTag())
    }

    private fun resolve(editions: List<Edition>): Pair<String, Boolean> {
        val available = editions.map { it.id }
        val watch = pick(Keys.CHOICE, Keys.CHOICE_AT)
        val phone = pick(Keys.PHONE, Keys.PHONE_AT)
        // With nothing chosen anywhere, a reader whose language has a Bible of its own opens to it, not to
        // the English one in the APK (docs/localization.md: no English for the big 8).
        val local = LocaleBible.forPreferredLanguages(deviceLanguages())?.takeIf { it in available }
        val id = TranslationChoice.resolve(available = available, watch = watch, phone = phone, fallback = local ?: BUNDLED.first())
        return id to listOfNotNull(watch, phone).any { it.id == id }
    }

    private fun pick(id: String, at: String): TranslationChoice.Pick? {
        val value = prefs.getString(id, null) ?: return null
        return TranslationChoice.Pick(value, prefs.getString(at, null)?.toDoubleOrNull() ?: 0.0)
    }

    /** The device's languages, most preferred first, as BCP 47 tags. */
    private fun deviceLanguages(): List<String> {
        val locales = android.os.LocaleList.getDefault()
        return (0 until locales.size()).map { locales[it].toLanguageTag() }
    }

    /**
     * A watch with no phone paired has only the English Bible in its APK, so a Korean reader would see
     * Scripture in English under a Korean interface. The APK also carries the eight locale Bibles'
     * compact editions ([LOCALE_ASSETS]); the one for the device's language is copied into the received
     * editions once — as though the phone had sent it, and replaced when it does — unless the reader
     * removed it ([Keys.seeded]). Blocking; runs at launch, off the main thread like the rest of init.
     */
    private fun seedLocaleEdition() {
        val id = LocaleBible.forPreferredLanguages(deviceLanguages()) ?: return
        if (id in BUNDLED || prefs.getBoolean(Keys.seeded(id), false)) return
        val asset = "$LOCALE_ASSETS/$id.watchdb"
        try {
            val target = receivedFile(id)
            if (!target.exists()) {
                val dir = target.parentFile ?: return
                dir.mkdirs()
                val partial = File(dir, ".${target.name}.partial")
                app.assets.open(asset).use { input -> partial.outputStream().use { input.copyTo(it, 1 shl 20) } }
                if (!partial.renameTo(target)) {
                    partial.delete()
                    return
                }
            }
            prefs.edit().putBoolean(Keys.seeded(id), true).apply()
        } catch (e: IOException) {
            // No such asset in this build, or no room: the phone's copy will do.
        }
    }

    /** The bundled editions, then the received ones by id. */
    private fun readEditions(): List<Edition> {
        // A bundled package licensed off wearables is not offered (the build refuses to carry one; this
        // is the second line).
        val bundled = BUNDLED.filter { it !in bundledProhibited }.map { Edition(it, NAMES.getValue(it), bundled = true) }
        val suffix = WatchEditionBuilder.fileName("")
        val received = receivedDirectory(app).listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") && (it.name.endsWith(suffix) || it.name.endsWith(SEALED_SUFFIX)) }
            .mapNotNull { file ->
                val id = file.name.removeSuffix(suffix).removeSuffix(SEALED_SUFFIX)
                if (!WearLink.isSafeId(id) || id in BUNDLED || file.name != fileName(id)) return@mapNotNull null
                val name = prefs.getString(Keys.name(id), null)
                if (name != null) {
                    return@mapNotNull Edition(
                        id, name, bundled = false, language = prefs.getString(Keys.language(id), null)?.ifEmpty { null },
                        abbreviation = prefs.getString(Keys.abbreviation(id), null)?.ifEmpty { null } ?: id,
                    )
                }
                // A file put here some other way (a restore, a debug push): read its meta once.
                try {
                    val edition = open(id, file)
                    try {
                        val abbreviation = edition.meta["abbreviation"]?.ifEmpty { null } ?: id
                        val result = Edition(id, edition.name, bundled = false, language = edition.language, abbreviation = abbreviation)
                        prefs.edit()
                            .putString(Keys.name(id), result.name).putString(Keys.language(id), result.language.orEmpty())
                            .putString(Keys.abbreviation(id), abbreviation)
                            .apply()
                        result
                    } finally {
                        edition.close()
                    }
                } catch (e: RuntimeException) {
                    null
                }
            }
            .sortedBy { it.id }
        return bundled + received
    }

    private fun receivedFile(id: String): File = File(receivedDirectory(app), fileName(id))

    /** A sealed translation is kept as its package, anything else as a compact edition. */
    private fun fileName(id: String): String = if (id in SEALED) "$id$SEALED_SUFFIX" else WatchEditionBuilder.fileName(id)

    /** Opens a received or bundled file as what it is: a sealed package, or a compact edition. */
    private fun open(id: String, file: File): WatchEdition =
        if (file.name.removeSuffix(".partial").endsWith(SEALED_SUFFIX)) WatchEdition(id, openSealed(id, file)) else WatchEdition(id, AndroidEditionRows(file))

    /**
     * Opens a sealed package as the phone does, against the one key it was signed with: the ASV's
     * (`bundled-signing.pub`, published seed) or a licensed edition's own (`<id>-signing.pub`, this
     * build's secret seed). The content key is derived in memory and dropped once the package holds it.
     */
    private fun openSealed(id: String, file: File): TranslationPackage {
        val licensed = id != "ASV"
        val publisher = app.assets.open(if (licensed) "$id-signing.pub" else "bundled-signing.pub").use { it.readBytes() }
        val seed = if (licensed) {
            checkNotNull(SealedKeys.unmask(BuildConfig.CONTENT_KEY_SEED_MASKED)) { "this build carries no content-key seed" }
        } else {
            SealedKeys.BUNDLED_SEED
        }
        val contentKey = SealedKeys.derive(seed, id)
        seed.fill(0)
        return try {
            // forWearable: this is a watch, so a package licensed off wearables is refused after its
            // signature proves the term is the publisher's.
            TranslationPackage.open(file, PublisherKeyring(listOf(publisher)), contentKey, forWearable = true)
        } finally {
            contentKey.fill(0)
        }
    }

    private val snapshotFile: File get() = File(app.filesDir, VerseSnapshot.FILE_NAME)

    private fun readSnapshot(): VerseSnapshot? = try {
        snapshotFile.takeIf { it.exists() }?.readText()?.let(VerseSnapshot::decode)
    } catch (e: IOException) {
        null
    }

    /**
     * The edition for [id] (the current translation by default). The first open of a bundled one copies
     * it out of the APK — Android can't open an asset in place — so call off the main thread.
     */
    @Synchronized
    fun edition(id: String = translation): WatchEdition = opened.getOrPut(id) {
        val received = receivedFile(id)
        if (id !in BUNDLED && received.exists()) {
            open(id, received)
        } else {
            val own = if (id in BUNDLED) id else BUNDLED.first()
            // The APK's own Bible is sealed (the NASB 2020) — except a developer's build, whose ASV is the
            // compact edition: the ASV is sealed only when the phone sends it.
            open(own, copyOut(if (own in SEALED && own != "ASV") "$own$SEALED_SUFFIX" else WatchEditionBuilder.fileName(own)))
        }
    }

    /** The edition of [id] if the watch has it, else null. Call off the main thread. */
    fun editionIfPresent(id: String): WatchEdition? = if (editions.any { it.id == id }) edition(id) else null

    /**
     * The translation Verse of the Day shows ([WatchVerseOfDay.translation]): the one being read, unless
     * that is English on a device whose language has a Bible of its own — the reader sees no English. One
     * the daily list lacks but the watch holds (an import the phone sent) is shown from its own edition.
     */
    fun dailyTranslation(catalog: DailyVerseCatalog?): String = WatchVerseOfDay.translation(
        current = translation,
        available = catalog?.translations.orEmpty(),
        languages = LocaleList.getDefault().toLanguageTags().split(','),
        hasOwnText = editions.any { it.id == translation },
    )

    /** Today's passage as the app, the tile and the complication show it. Call off the main thread. */
    fun verseOfDay(at: Instant = Instant.now()): WatchVerseOfDay? {
        val catalog = WatchDaily.catalog(app)
        val shown = dailyTranslation(catalog)
        return WatchVerseOfDay.at(catalog, at, shown, numbering = numbering(shown), ownText = ownText(shown))
    }

    /** Today and the next days, for the complication's timeline. Call off the main thread. */
    fun verseOfDayWeek(from: Instant = Instant.now()): List<Triple<Instant, Instant, WatchVerseOfDay>> {
        val catalog = WatchDaily.catalog(app)
        val shown = dailyTranslation(catalog)
        return WatchVerseOfDay.week(catalog, from, shown, numbering = numbering(shown), ownText = ownText(shown))
    }

    /** The passage (KJV keys) from the watch's edition of [id], for a translation the daily list lacks. */
    private fun ownText(id: String): (VerseRange) -> String? = { range ->
        try {
            editionIfPresent(id)?.text(range)
        } catch (e: RuntimeException) {
            null
        }
    }

    /** [id]'s numbering if the watch holds a locale edition of it; the English Bibles number as the KJV. */
    private fun numbering(id: String): VerseNumbering =
        if (id in BUNDLED) VerseNumbering.IDENTITY else editionIfPresent(id)?.numbering ?: VerseNumbering.IDENTITY

    /** Copies an asset into no-backup storage once per build, written aside and moved into place. */
    private fun copyOut(asset: String): File {
        val dir = File(app.noBackupFilesDir, "editions").apply { mkdirs() }
        val target = File(dir, asset)
        val stamp = File(dir, "$asset.version")
        val version = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toString()
        if (target.exists() && stamp.exists() && stamp.readText() == version) return target
        val partial = File(dir, "$asset.partial")
        app.assets.open(asset).use { input -> partial.outputStream().use { input.copyTo(it, 1 shl 20) } }
        if (!partial.renameTo(target)) {
            target.delete()
            check(partial.renameTo(target)) { "Could not move $asset into place" }
        }
        stamp.writeText(version)
        return target
    }

    private object Keys {
        const val CHOICE = "watch.translation.choice"
        const val CHOICE_AT = "watch.translation.choiceAt"
        const val PHONE = "watch.translation.phone"
        const val PHONE_AT = "watch.translation.phoneAt"
        const val PHONE_NOT_FOR_WATCH = "watch.translation.phoneNotForWatch"
        const val PHONE_LABEL = "watch.translation.phoneLabel"
        const val ACCENT = "watch.accent"
        fun name(id: String) = "watch.edition.$id.name"
        fun language(id: String) = "watch.edition.$id.language"
        fun digest(id: String) = "watch.edition.$id.digest"
        fun abbreviation(id: String) = "watch.edition.$id.abbreviation"
        fun version(id: String) = "watch.edition.$id.version"
        /** The APK's own copy of a locale Bible was put among the received editions (once, so a removal sticks). */
        fun seeded(id: String) = "watch.edition.$id.seeded"
        fun import(id: String) = "watch.edition.$id.import"
        /** The digest of an edition the reader removed here, so the same copy isn't taken again. */
        fun removed(id: String) = "watch.edition.$id.removed"
        /** Hearts tapped here the phone hasn't confirmed: "range=1" / "range=0". */
        const val PENDING_FAVORITES = "watch.favorites.pending"
        /** The phone's last list of imports. */
        const val OFFERED = "watch.imports.offered"
    }

    companion object {
        /**
         * The translation in the watch's APK: the sealed NASB 2020, or — in a build without it, a
         * developer's — the ASV's compact edition (`watchBundled` in the build script).
         */
        val BUNDLED = listOf(BuildConfig.WATCH_BUNDLED)
        private val NAMES = mapOf(
            "NASB2020" to "New American Standard Bible — NASB 2020",
            "ASV" to "American Standard Version",
        )

        /** Translations the phone sends, and the watch keeps, as their sealed package. */
        val SEALED = setOf("ASV", "NASB1995", "NASB2020")
        private const val SEALED_SUFFIX = ".sabible"

        /** Where the APK carries the eight locale Bibles' compact editions (`buildWatchLocaleEditions`). */
        private const val LOCALE_ASSETS = "locale-editions"

        /**
         * Where editions the phone sent are kept: the app's files, not its cache, which the system may
         * clear — `WatchBible.receivedDirectory` (Documents) on the Apple Watch.
         */
        fun receivedDirectory(context: Context): File = File(context.filesDir, "editions")

        @Volatile private var shared: WatchBible? = null

        /** The library if this process has already read it, without touching storage. */
        fun ifReady(): WatchBible? = shared

        /** Reads the library on first use: storage work, so call off the main thread. */
        fun get(context: Context): WatchBible = shared ?: synchronized(this) {
            shared ?: WatchBible(context.applicationContext).also { shared = it }
        }

        /** Asks the tile and the complication to redraw — after a translation change. */
        fun refreshSurfaces(context: Context) {
            TileService.getUpdater(context).requestUpdate(VerseOfDayTileService::class.java)
            ComplicationDataSourceUpdateRequester
                .create(context, ComponentName(context, VerseComplicationService::class.java))
                .requestUpdateAll()
        }
    }
}

/** The bundled Verse of the Day list, decoded once — `DailyVerseLibrary.swift`. */
object WatchDaily {
    @Volatile private var cached: DailyVerseCatalog? = null

    /** The catalog if it has already been read, without touching storage or the lock — safe on the main thread. */
    fun ifReady(): DailyVerseCatalog? = cached

    fun catalog(context: Context): DailyVerseCatalog? = cached ?: synchronized(this) {
        cached ?: try {
            context.assets.open(DailyVerseCatalog.ASSET_NAME).use { it.readBytes().decodeToString() }
                .let(DailyVerseCatalog::parse).also { cached = it }
        } catch (e: IOException) {
            null
        }
    }

    fun verse(context: Context, at: Instant = Instant.now()): DailyVerse? = catalog(context)?.verse(at)
}
