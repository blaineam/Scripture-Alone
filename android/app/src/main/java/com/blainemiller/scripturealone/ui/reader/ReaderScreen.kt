package com.blainemiller.scripturealone.ui.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import com.blainemiller.scripturealone.ui.system.SystemBars
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.style.TextOverflow
import com.blainemiller.scripturealone.data.userdata.Note
import com.blainemiller.scripturealone.data.userdata.Selection
import com.blainemiller.scripturealone.ui.notes.NotesPanel
import com.blainemiller.scripturealone.ui.notes.NotesScope
import java.util.UUID
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import com.blainemiller.scripturealone.data.VerseRef
import com.blainemiller.scripturealone.data.listen.AutoScroll
import com.blainemiller.scripturealone.ui.listen.ListenAndScrollControls
import com.blainemiller.scripturealone.ui.listen.ListenController
import com.blainemiller.scripturealone.ui.listen.NowPlayingBar
import com.blainemiller.scripturealone.ui.listen.rememberListenStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.res.stringResource
import com.blainemiller.scripturealone.R
import com.blainemiller.scripturealone.data.BundledTranslations
import com.blainemiller.scripturealone.data.Canon
import com.blainemiller.scripturealone.ui.navigation.GoToSheet
import com.blainemiller.scripturealone.ui.appearance.AppearanceSheet
import com.blainemiller.scripturealone.ui.export.NotesExportSheet
import com.blainemiller.scripturealone.ui.importnotes.NotesImportSheet
import com.blainemiller.scripturealone.ui.guide.GuideWelcome
import com.blainemiller.scripturealone.ui.guide.GuideWelcomeDialog
import com.blainemiller.scripturealone.ui.guide.UserGuideSheet
import com.blainemiller.scripturealone.ui.keepsake.KeepsakeBuilder
import com.blainemiller.scripturealone.ui.keepsake.KeepsakeImportSheet
import com.blainemiller.scripturealone.ui.keepsake.LegacyBanner
import com.blainemiller.scripturealone.ui.keepsake.LegacyNotesPanel
import com.blainemiller.scripturealone.ui.keepsake.LegacySettingsSheet
import com.blainemiller.scripturealone.ui.share.ShareDesigner
import com.blainemiller.scripturealone.ui.study.FullSheet
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/** The sheets that rise over the reader. */
enum class ReaderSheet { GO_TO, NOTES }

/**
 * The chapter reader: the rendered chapter full-bleed on the theme's page, with the chrome floating
 * over it in pills, as the iOS reader's Liquid Glass toolbars do. The passage title opens the Go To
 * sheet, the Notes button the Notes panel; tapping verses selects them and brings up the selection bar.
 *
 * [actions], [onStudy] and [onCompare] are the hooks for features built elsewhere — Listen, Original
 * Language, the Study panel and Compare. Until they are wired, their controls are present and inert.
 */
@Composable
fun ReaderScreen(
    model: ReaderViewModel,
    actions: SelectionActions = SelectionActions(),
    onStudy: () -> Unit = {},
    onCompare: () -> Unit = {},
    onManageTranslations: () -> Unit = {},
    onReadingPlans: () -> Unit = {},
    listen: ListenController? = null,
    /** Whether Study is showing — the Study button's On/Off, as iOS's `accessibilityValue`. */
    studyOpen: Boolean = false,
    /** Whether Study is up as the phone's bottom sheet, covering the lower part of the text. */
    studyCovers: Boolean = false,
    /** Study's back trail (⌥⌘[) and Maps & Timeline (⇧⌘M), for the keyboard shortcuts. */
    onStudyBack: () -> Unit = {},
    onMaps: () -> Unit = {},
    /** A plain launch on which the first-launch User Guide prompt may appear (`GuideWelcome.mayOffer`). */
    offerWelcome: Boolean = false,
) {
    val palette = model.theme.palette(isSystemInDarkTheme()).accented(model.accent)
    val style = model.style(palette)
    var sheet by rememberSaveable { mutableStateOf<ReaderSheet?>(null) }
    /** The Appearance sheet, from the AA button — the reader stays live behind it as the preview. */
    var appearance by rememberSaveable { mutableStateOf(false) }
    // The User Guide (ui/guide/), opened from Appearance or the first-launch prompt.
    var userGuide by rememberSaveable { mutableStateOf(false) }
    /** The first-launch prompt pointing at the guide (ui/guide/GuideWelcome.kt). */
    var welcome by rememberSaveable { mutableStateOf(false) }
    var welcomeChecked by rememberSaveable { mutableStateOf(false) }
    /** The note the Notes panel opens on — set by Add Note and by a marker's "Open Note". */
    var openNote by rememberSaveable { mutableStateOf<String?>(null) }
    /** What a search link or shortcut asked the Go To sheet to search for, and the scope a notes link asked for. */
    var searchSeed by rememberSaveable { mutableStateOf("") }
    var notesScope by rememberSaveable { mutableStateOf(NotesScope.NOTES) }
    /** Bumped by such a request, so a sheet already up starts over with it rather than keeping its own state. */
    var sheetGeneration by rememberSaveable { mutableIntStateOf(0) }
    val goTo = sheet != null
    val ownHighlights by model.userData.highlights.collectAsState()
    val ownNotes by model.userData.notes.collectAsState()
    val favorites by model.userData.favorites.collectAsState()
    // A keepsake being read: its owner's marks in place of the reader's own, read-only (ui/keepsake/).
    val keepsake = model.legacy.reading
    val highlights = remember(keepsake, ownHighlights) { keepsake?.let(KeepsakeBuilder::highlights) ?: ownHighlights }
    val notes = remember(keepsake, ownNotes) { keepsake?.let(KeepsakeBuilder::notes) ?: ownNotes }
    var bannerHeight by remember { mutableStateOf(0.dp) }
    /** The verse last tapped, kept above the Study sheet when it would open over it. */
    var tappedVerse by remember { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current

    fun showNote(id: UUID) {
        openNote = id.toString()
        sheet = ReaderSheet.NOTES
    }

    // Listen and auto-scroll — ReaderView.swift's `listenButton`, `autoScrollControl` and the Now
    // Playing bar. Auto-scroll is on only while the reader looks at it, as `@State autoScrolling` is.
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current.applicationContext
    val listenStart = listen?.let { rememberListenStart(it) }
    var autoScrolling by remember { mutableStateOf(false) }
    val listening = listen?.isPresented == true
    val speaking = if (listening) listen.speakingVerse else null
    // Reading moved on into the next chapter: the reader follows (`reader.show(next)`). Only a move made
    // after this screen appeared — a recreated activity must not replay an old one.
    var followed by rememberSaveable { mutableIntStateOf(listen?.advance?.first ?: 0) }
    LaunchedEffect(listen?.advance) {
        val (count, next) = listen?.advance ?: return@LaunchedEffect
        if (count == followed) return@LaunchedEffect
        followed = count
        if (next != model.location) model.show(next)
    }
    val selectionActions = if (listen == null || listenStart == null) actions else actions.copy(onListen = { ranges ->
        listenStart { scope.launch { listen.playSelection(model.translationId, model.rights, model.chapter?.translation?.language, model.verses(ranges)) } }
    })
    fun listenFromTop() {
        // Minimized, the Listen button is the player: it opens the bar again.
        if (listen?.isPresented == true && listen.isMinimized) {
            listen.expand()
            return
        }
        val chapter = model.chapter?.takeIf { it.ref == model.location && it.translation.id == model.translationId } ?: return
        val top = model.topVerse?.let(VerseRef::fromKey)
            ?.takeIf { it.book == chapter.ref.book && it.chapter == chapter.ref.chapter }?.verse ?: 1
        listenStart?.invoke { listen.toolbarAction(chapter, top) }
    }

    // Keyboard shortcuts (ReaderShortcuts.kt). With a sheet over the reader they wait — as on iOS, where
    // a sheet is modal and the reader's shortcuts are out of reach until it closes.
    val legacyState = model.legacy
    val modalUp by rememberUpdatedState(
        sheet != null || appearance || userGuide || welcome || legacyState.settingsOpen || legacyState.importing || legacyState.export != null ||
            legacyState.pendingFile != null || model.designer != null || model.sharedPassage != null,
    )
    LaunchedEffect(model) {
        model.commands.collect { command ->
            if (modalUp) return@collect
            when (command) {
                ReaderCommand.GO_TO, ReaderCommand.SEARCH -> sheet = ReaderSheet.GO_TO
                ReaderCommand.NOTES -> sheet = ReaderSheet.NOTES
                ReaderCommand.PREVIOUS_CHAPTER -> model.previous()
                ReaderCommand.NEXT_CHAPTER -> model.next()
                ReaderCommand.STUDY -> onStudy()
                ReaderCommand.STUDY_BACK -> onStudyBack()
                ReaderCommand.MAPS -> onMaps()
                ReaderCommand.FAVORITE -> if (model.selection.isNotEmpty() && keepsake == null) model.toggleFavoriteSelection()
                ReaderCommand.LARGER_TEXT -> model.stepFontSize(1)
                ReaderCommand.SMALLER_TEXT -> model.stepFontSize(-1)
                ReaderCommand.LISTEN_PLAYER -> listen?.takeIf { it.isPresented }?.let { if (it.isMinimized) it.expand() else it.minimize() }
            }
        }
    }
    // Links, shortcuts, App Actions and search results (ReaderViewModel.perform) — including one that
    // arrived before this screen did, at a cold launch. `ReaderView.perform` on iOS: uncover the text,
    // then open the sheet asked for.
    val studyIsOpen by rememberUpdatedState(studyOpen)
    LaunchedEffect(model.request) {
        val request = model.request ?: return@LaunchedEffect
        val kind = request.kind
        appearance = false
        userGuide = false
        welcome = false
        legacyState.settingsOpen = false
        legacyState.importing = false
        legacyState.export = null
        if (kind != ReaderRequest.Kind.Reader && studyIsOpen) onStudy()
        when (kind) {
            ReaderRequest.Kind.Reader -> {
                sheet = null
                openNote = null
            }
            is ReaderRequest.Kind.Search -> {
                searchSeed = kind.words
                sheetGeneration++
                sheet = ReaderSheet.GO_TO
            }
            is ReaderRequest.Kind.Note -> {
                notesScope = NotesScope.NOTES
                openNote = kind.id.toString()
                sheet = ReaderSheet.NOTES
            }
            ReaderRequest.Kind.Notes, ReaderRequest.Kind.Favorites -> {
                notesScope = if (kind == ReaderRequest.Kind.Favorites) NotesScope.FAVORITES else NotesScope.NOTES
                openNote = null
                sheetGeneration++
                sheet = ReaderSheet.NOTES
            }
            ReaderRequest.Kind.Plans -> {
                sheet = null
                openNote = null
                onReadingPlans()
            }
            ReaderRequest.Kind.PlayTodaysReading -> {
                // `StartTodaysReadingIntent`: open today's passage, then read it aloud; with no plan
                // started, the plans screen instead.
                sheet = null
                openNote = null
                val plans = com.blainemiller.scripturealone.data.plans.PlanServices.store(appContext)
                val reading = plans.todaysReading()
                if (reading == null || listen == null || listenStart == null) {
                    onReadingPlans()
                } else {
                    reading.passages.firstOrNull()?.let { model.open(com.blainemiller.scripturealone.data.sabible.ChapterRef(it.book.number, it.startChapter)) }
                    listenStart {
                        scope.launch {
                            if (!listen.playTodaysReading(plans, model.translationId)) {
                                listen.notice = com.blainemiller.scripturealone.text.AppText.get(R.string.plans_unavailable)
                            }
                        }
                    }
                }
            }
            is ReaderRequest.Kind.Listen -> {
                // The Listen shortcut / App Action: once the chapter is on screen, read it aloud.
                sheet = null
                openNote = null
                val chapter = kotlinx.coroutines.withTimeoutOrNull(15_000) {
                    androidx.compose.runtime.snapshotFlow {
                        model.chapter?.takeIf { it.ref == model.location && it.translation.id == model.translationId }
                    }.first { it != null }
                }
                if (chapter != null && listen != null && listenStart != null) {
                    val top = model.topVerse?.let(VerseRef::fromKey)
                        ?.takeIf { it.book == chapter.ref.book && it.chapter == chapter.ref.chapter }?.verse ?: 1
                    listenStart { listen.playChapter(chapter, kind.fromVerse ?: top) }
                }
            }
        }
        model.consumeRequest(request)
    }

    // The Listen app shortcut names the chapter being read ("Listen to John 3"), once the reader settles on it.
    val shortcutContext = LocalContext.current
    LaunchedEffect(model.location) {
        val ref = model.location
        val book = com.blainemiller.scripturealone.data.canon.BookID.of(ref.book) ?: return@LaunchedEffect
        kotlinx.coroutines.delay(1_500)
        val name = if (book.isSingleChapter) book.displayName else "${book.displayName} ${ref.chapter}"
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.blainemiller.scripturealone.ui.shortcuts.AppShortcuts.updateListen(shortcutContext, name)
        }
    }

    // The User Guide prompt, once per install: on a plain launch, after the first chapter has settled,
    // and only over a bare reader — never stacked on a sheet, a link's request, a keepsake or a shared
    // passage. Passed over on a launch where something else is up; the next plain launch offers it.
    val welcomeContext = LocalContext.current
    LaunchedEffect(offerWelcome) {
        if (!offerWelcome || welcomeChecked) return@LaunchedEffect
        welcomeChecked = true
        if (GuideWelcome.seen(welcomeContext)) return@LaunchedEffect
        withTimeoutOrNull(10_000) { snapshotFlow { model.chapter != null }.first { it } } ?: return@LaunchedEffect
        kotlinx.coroutines.delay(900)
        if (modalUp || model.request != null || model.selection.isNotEmpty() || model.legacy.reading != null) return@LaunchedEffect
        GuideWelcome.markSeen(welcomeContext)
        welcome = true
    }

    // Back — and Esc, which Android turns into Back when nothing takes it — clears a selection first,
    // as Esc does on iPad and Mac (`keyboardShortcut(.escape)` on the selection bar's Clear).
    BackHandler(enabled = model.selection.isNotEmpty() && !modalUp) { model.clearSelection() }

    // How far the Go To sheet has risen, 0…1. As on iOS, the reader behind a sheet recedes: it
    // scales back, rounds its corners and settles onto a black backdrop.
    val sheetProgress by animateFloatAsState(if (goTo) 1f else 0f, tween(320), label = "sheet")

    // Bar icons follow what is behind them, not the system theme: a Sepia page on a dark-mode phone
    // still needs dark icons, and with a sheet up the status bar sits over the black backdrop.
    val activity = LocalActivity.current as? ComponentActivity
    val lightStatusIcons = palette.isDark || goTo
    // MainActivity made the window edge to edge in onCreate; this only turns the icons.
    LaunchedEffect(lightStatusIcons, palette.isDark) {
        activity?.let { SystemBars.icons(it, lightStatusIcons = lightStatusIcons, lightNavigationIcons = palette.isDark) }
    }

    MaterialTheme(colorScheme = menuColors(palette)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // Columns side by side when the window is wide enough for two at a comfortable measure, as a
        // printed page is set (`ReaderColumns`); one scrolling column otherwise, while the page scrolls
        // itself, and while the phone's Study sheet covers the lower part of it — `ChapterPane` on iOS.
        // A side navigation bar or cutout narrows the page only where it is deeper than the margin.
        val sides = SystemBars.sideSafe
        val direction = LocalLayoutDirection.current
        val pageLayout = with(density) {
            val width = ReaderColumns.usableWidth(
                constraints.maxWidth.toDp().value, sides.getLeft(this, direction).toDp().value, sides.getRight(this, direction).toDp().value,
            )
            val height = constraints.maxHeight.toDp().value
            ReaderLayout.decide(
                width = width, height = height, fontSize = style.size * fontScale,
                enabled = model.columns, autoScrolling = autoScrolling, covered = studyCovers,
            )
        }
        val spreads = remember { Spreads() }
        // Changing between the two keeps the place: the other reader opens on the verse that was at the top.
        // Noticed here, while composing, so the reader coming in has the verse before its first frame —
        // from an effect it would already have reported its own top (verse 1) as the place.
        model.readerChanged(pageLayout.paged)

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - SHEET_RECEDE * sheetProgress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationY = SHEET_DROP.toPx() * sheetProgress
                    shape = RoundedCornerShape(SHEET_CORNER * sheetProgress)
                    clip = sheetProgress > 0f
                }
                // A sheet over the reader is modal to TalkBack, as an iOS sheet is to VoiceOver: the
                // text and bars behind it can't take focus through the sheet's edges.
                .then(if (modalUp) Modifier.clearAndSetSemantics {} else Modifier)
                .background(palette.page),
        ) {
            val chapter = model.chapter
            when {
                chapter != null && chapter.ref == model.location && chapter.translation.id == model.translationId ->
                    key(chapter.ref, chapter.translation.id) {
                        // Marks are stored under KJV keys and drawn on the translation's own verses.
                        val markers = remember(notes, chapter) {
                            Selection.noteMarkers(notes, chapter.ref, chapter.verseCount, chapter.numbering)
                        }
                        val colors = remember(highlights, chapter) {
                            Selection.highlightColors(highlights, chapter.ref, chapter.numbering, chapter.verseCount)
                        }
                        // Debug `hideChapterText`: the page draws blank under the bars, so the chrome can be
                        // screenshotted with no scripture in the picture (iOS's `-hideChapterText`).
                        Box(Modifier.graphicsLayer { alpha = if (model.hideChapterText) 0f else 1f }) {
                        if (pageLayout.paged) {
                            ColumnChapter(
                                // A phone held sideways: a short page, so a one-line chapter header.
                                rendered = remember(chapter, style, markers, pageLayout.compactHeight) {
                                    ChapterRenderer(style, ReaderTypography.fonts(style.size, style.family))
                                        .render(chapter.ref, chapter.layout, chapter.translation.copyright, markers, compactHeader = pageLayout.compactHeight)
                                },
                                columns = pageLayout.columns,
                                compactHeight = pageLayout.compactHeight,
                                spreads = spreads,
                                marks = VerseMarks(colors, model.selection, speaking),
                                markerSize = style.size,
                                onVerseTap = {
                                    if (keepsake == null) model.toggle(it)
                                    tappedVerse = it
                                },
                                onVerseLongPress = { if (keepsake == null) model.extendSelection(it) },
                                selectable = keepsake == null,
                                notesFor = { ids -> notes.filter { it.id.toString() in ids } },
                                onOpenNote = ::showNote,
                                palette = palette,
                                scrollTarget = model.scrollTarget,
                                onScrolledToTarget = model::scrolledToTarget,
                                onTopVerse = model::updateTopVerse,
                                onSwipe = { forward -> if (forward) model.next() else model.previous() },
                                onAction = { if (it == ReaderAction.NEXT_CHAPTER) model.next() },
                                revealVerse = speaking,
                                extraTop = if (keepsake != null) bannerHeight + 8.dp else 0.dp,
                            )
                        } else {
                        ChapterColumn(
                            rendered = remember(chapter, style, markers) {
                                ChapterRenderer(style, ReaderTypography.fonts(style.size, style.family))
                                    .render(chapter.ref, chapter.layout, chapter.translation.copyright, markers)
                            },
                            marks = VerseMarks(colors, model.selection, speaking),
                            markerSize = style.size,
                            // A keepsake is read-only: no selecting to highlight or annotate.
                            onVerseTap = {
                                if (keepsake == null) model.toggle(it)
                                tappedVerse = it
                            },
                            onVerseLongPress = { if (keepsake == null) model.extendSelection(it) },
                            selectable = keepsake == null,
                            notesFor = { ids -> notes.filter { it.id.toString() in ids } },
                            onOpenNote = ::showNote,
                            palette = palette,
                            scrollTarget = model.scrollTarget,
                            onScrolledToTarget = model::scrolledToTarget,
                            onTopVerse = model::updateTopVerse,
                            onSwipe = { forward -> if (forward) model.next() else model.previous() },
                            onAction = { if (it == ReaderAction.NEXT_CHAPTER) model.next() },
                            autoScrollSpeed = if (autoScrolling) model.autoScrollSpeed else 0.0,
                            onReachedEnd = { if (Canon.next(model.location) != null) model.next() else autoScrolling = false },
                            onUserScroll = { autoScrolling = false },
                            // The verse being read aloud; else, with the Study sheet over the lower part of
                            // the page, the one just tapped — kept in the part still showing above it.
                            revealVerse = speaking ?: tappedVerse.takeIf { studyCovers },
                            extraBottom = if (listening) NOW_PLAYING_ROOM else 0.dp,
                            coveredFraction = if (studyCovers) STUDY_SHEET_COVER else 0f,
                            extraTop = if (keepsake != null) bannerHeight + 8.dp else 0.dp,
                        )
                        }
                        }
                    }
                model.loadError == null -> CircularProgressIndicator(
                    // Only ever seen on a first launch, while a database is copied out of the APK.
                    color = palette.secondary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                )
                else -> Text(
                    stringResource(R.string.reader_load_error, model.loadError.orEmpty()),
                    color = palette.secondary,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
            }
            TopBar(
                model, palette, onGoTo = { sheet = ReaderSheet.GO_TO }, onNotes = { sheet = ReaderSheet.NOTES },
                onStudy = onStudy, onCompare = onCompare, onManageTranslations = onManageTranslations,
                onReadingPlans = onReadingPlans, onAppearance = { appearance = true }, studyOpen = studyOpen, fade = !pageLayout.paged,
            )
            if (keepsake == null) {
                TranslationDownloadBanner(
                    model, palette,
                    Modifier.align(Alignment.TopCenter).windowInsetsPadding(SystemBars.topSafe).padding(top = BAR_HEIGHT + 4.dp),
                )
            }
            keepsake?.let { reading ->
                LegacyBanner(
                    reading, palette, onClose = model::closeKeepsake,
                    modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(SystemBars.topSafe)
                        .padding(top = BAR_HEIGHT + 4.dp)
                        .onSizeChanged { bannerHeight = with(density) { it.height.toDp() } },
                )
            }
            BottomBar(model, palette, Modifier.align(Alignment.BottomCenter), spreads = spreads.takeIf { pageLayout.paged && it.active }) {
                ListenAndScrollControls(
                    palette,
                    autoScrolling = autoScrolling,
                    autoScrollSpeed = model.autoScrollSpeed,
                    onToggleAutoScroll = { autoScrolling = !autoScrolling },
                    onPickSpeed = {
                        model.autoScrollSpeed = it
                        autoScrolling = true
                    },
                    listening = listening && listen.isPlaying == true,
                    minimized = listening && listen.isMinimized == true,
                    muted = listen?.isMuted == true,
                    reference = listen?.nowPlayingTitle.orEmpty(),
                    onListen = ::listenFromTop,
                )
                // Reading plans, beside Listen: it was only a line in the translation menu.
                PillIcon(Icons.Rounded.CalendarMonth, stringResource(R.string.plans_title), palette, enabled = true, onClick = onReadingPlans)
            }
            // The Now Playing bar above the selection bar, both above the toolbar — iOS's bottom inset.
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(SystemBars.bottomSafe)
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp + 52.dp + 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimized, the bar folds into the bottom bar's Listen button and nothing floats over
                // the text; reading goes on (the verse stays marked, the columns keep turning).
                val minimized = listen?.isMinimized == true
                AnimatedVisibility(
                    listening && !minimized,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    listen?.let { CappedFontScale { NowPlayingBar(it, palette) } }
                }
                AnimatedVisibility(
                    model.selection.isNotEmpty(),
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    val ranges = model.selectedRanges
                    CappedFontScale {
                        SelectionBar(
                            model, palette,
                            isFavorite = Selection.isFavorite(ranges, favorites),
                            actions = selectionActions,
                            onNote = { showNote(model.newNoteFromSelection().id) },
                        )
                    }
                }
            }
        }

            // The Go To sheet or the Notes panel, over a dimmed reader, rising from the bottom as an
            // iOS sheet does. On iPhone the Notes panel is a sheet too.
            AnimatedVisibility(goTo, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.20f))
                        .takesTaps { sheet = null },
                )
            }
            // The last sheet shown stays composed while it slides away.
            var shown by remember { mutableStateOf(sheet) }
            LaunchedEffect(sheet) { if (sheet != null) shown = sheet }
            AnimatedVisibility(
                goTo,
                enter = slideInVertically(tween(320)) { it },
                exit = slideOutVertically(tween(240)) { it },
            ) {
              // Clear of a side navigation bar or cutout in landscape.
              Box(Modifier.windowInsetsPadding(SystemBars.sideSafe)) {
                when (shown) {
                    ReaderSheet.NOTES -> if (keepsake != null) LegacyNotesPanel(
                        model, keepsake, palette,
                        openNote = openNote,
                        onOpenNoteChange = { openNote = it },
                        onDismiss = {
                            sheet = null
                            openNote = null
                        },
                    ) else key(sheetGeneration) {
                        NotesPanel(
                            model, palette, notes, ownHighlights, favorites,
                            openNote = openNote,
                            onOpenNoteChange = { openNote = it },
                            onDismiss = {
                                sheet = null
                                openNote = null
                                notesScope = NotesScope.NOTES
                            },
                            initialScope = notesScope,
                        )
                    }
                    else -> key(sheetGeneration) {
                        GoToSheet(model, palette, initialQuery = searchSeed, onDismiss = {
                            sheet = null
                            searchSeed = ""
                        })
                    }
                }
              }
            }
            AppearanceSheet(model, palette, visible = appearance, onDismiss = { appearance = false }, onKeepsake = {
                appearance = false
                model.legacy.settingsOpen = true
            }, onUserGuide = {
                appearance = false
                userGuide = true
            })
            FullSheet(userGuide, onDismiss = { userGuide = false }) {
                UserGuideSheet(palette, onDone = { userGuide = false })
            }
            if (welcome) {
                GuideWelcomeDialog(palette, onRead = {
                    welcome = false
                    userGuide = true
                }, onSkip = { welcome = false })
            }

            // Keepsake & Export, a keepsake file being opened, a notes export and the notes import —
            // full-height sheets over the reader, in that order of depth.
            val legacy = model.legacy
            // Opening a keepsake from any of them steps back to the text so it can be read.
            LaunchedEffect(keepsake?.id) { if (keepsake != null) sheet = null }
            FullSheet(legacy.settingsOpen, onDismiss = { legacy.settingsOpen = false }) {
                LegacySettingsSheet(model, palette, onDone = { legacy.settingsOpen = false })
            }
            FullSheet(legacy.importing, onDismiss = { legacy.importing = false }) {
                NotesImportSheet(model, palette, onDone = { legacy.importing = false })
            }
            var exporting by remember { mutableStateOf(legacy.export) }
            LaunchedEffect(legacy.export) { legacy.export?.let { exporting = it } }
            FullSheet(legacy.export != null, onDismiss = { legacy.export = null }) {
                exporting?.let { request ->
                    key(request) { NotesExportSheet(request, model.translationId, palette, onDone = { legacy.export = null }) }
                }
            }
            var opening by remember { mutableStateOf(legacy.pendingFile) }
            LaunchedEffect(legacy.pendingFile) { legacy.pendingFile?.let { opening = it } }
            FullSheet(legacy.pendingFile != null, onDismiss = { legacy.pendingFile = null }) {
                opening?.let { uri -> key(uri) { KeepsakeImportSheet(model, uri, palette, onDone = { legacy.pendingFile = null }) } }
            }

            // The verse-image designer, over a dimmed reader.
            var designing by remember { mutableStateOf(model.designer) }
            LaunchedEffect(model.designer) { model.designer?.let { designing = it } }
            FullSheet(model.designer != null, onDismiss = model::closeDesigner) {
                // Keyed by the passage, so a new one starts at the top rather than where the last was scrolled.
                designing?.let { source -> key(source) { ShareDesigner(model, source, palette, onDone = model::closeDesigner) } }
            }

            model.sharedPassage?.let { payload ->
                SharedPassageCard(
                    payload, palette, onDismiss = model::dismissSharedPassage,
                    onDesign = { model.openDesigner(payload) },
                )
            }
        }
    }
}

/**
 * The chapter as a lazy column of paragraphs. Horizontal insets follow `ChapterGeometry`: 22 pt on
 * a phone, 40 pt from 500 pt wide, and never a line longer than 700 pt. Top 20 and bottom 140 are
 * the iOS text container's insets, below the bars.
 *
 * Also the three things `ChapterTextView` does around the text: it scrolls a target verse to the top
 * (12 pt below the bars, as iOS leaves), reports the verse at the top as the reader scrolls, and
 * turns a horizontal swipe into the next or previous chapter.
 */
@Composable
private fun ChapterColumn(
    rendered: RenderedChapter,
    marks: VerseMarks,
    markerSize: Float,
    onVerseTap: (Int) -> Unit,
    onVerseLongPress: (Int) -> Unit,
    notesFor: (List<String>) -> List<Note>,
    onOpenNote: (UUID) -> Unit,
    palette: ReaderPalette,
    scrollTarget: Int?,
    onScrolledToTarget: () -> Unit,
    onTopVerse: (Int) -> Unit,
    onSwipe: (forward: Boolean) -> Unit,
    onAction: (ReaderAction) -> Unit,
    autoScrollSpeed: Double = 0.0,
    onReachedEnd: () -> Unit = {},
    onUserScroll: () -> Unit = {},
    revealVerse: Int? = null,
    extraBottom: Dp = 0.dp,
    /**
     * How much of the page, from the bottom, a sheet covers (Study on a phone). The chapter's end
     * scrolls clear of it, and a revealed verse is kept above it.
     */
    coveredFraction: Float = 0f,
    /** Room for the keepsake banner beneath the top bar. */
    extraTop: Dp = 0.dp,
    /** False while a keepsake is read: TalkBack offers no selecting either. */
    selectable: Boolean = true,
) {
    val state = rememberLazyListState()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    // Each paragraph's text layout, by index — not state: read only from effects, never to draw.
    val layouts = remember(rendered) { HashMap<Int, TextLayoutResult>() }
    val target by rememberUpdatedState(scrollTarget)
    val report by rememberUpdatedState(onTopVerse)

    LaunchedEffect(rendered, scrollTarget) {
        val key = scrollTarget ?: return@LaunchedEffect
        val (index, offset) = rendered.locate(key) ?: run {
            onScrolledToTarget()
            return@LaunchedEffect
        }
        state.scrollToItem(index)
        // The verse's line within its paragraph is known only once the paragraph has been laid out.
        withTimeoutOrNull(1_000) {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.any { it.index == index } }.first { it }
        }
        layouts[index]?.let { layout ->
            val lineTop = layout.getLineTop(layout.getLineForOffset(offset))
            val before = with(density) { rendered.paragraphs[index].spaceBefore.sp.toPx() }
            val lead = with(density) { 12.dp.toPx() }
            state.scrollToItem(index, (before + lineTop - lead).roundToInt().coerceAtLeast(0))
        }
        onScrolledToTarget()
    }

    // The verse at the top: the first verse beginning at or after the top line, as iOS reports it.
    LaunchedEffect(rendered) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .map { (index, offset) ->
                val before = with(density) { rendered.paragraphs.getOrNull(index)?.spaceBefore?.sp?.toPx() ?: 0f }
                topVerse(rendered, index, offset - before, layouts[index])
            }
            .distinctUntilChanged()
            .collect { key -> if (key != null && target == null) report(key) }
    }

    // Auto-scroll: the display-link stepper of `ChapterTextView`, a whole pixel at a time with the
    // fraction carried. At the end of the chapter it hands over (the next chapter starts at its top and
    // scrolling carries on); a finger on the page stops it.
    val speed by rememberUpdatedState(autoScrollSpeed)
    val reachedEnd by rememberUpdatedState(onReachedEnd)
    val userScrolled by rememberUpdatedState(onUserScroll)
    LaunchedEffect(rendered, autoScrollSpeed > 0) {
        if (autoScrollSpeed <= 0) return@LaunchedEffect
        val stepper = AutoScroll.Stepper(density.density)
        while (isActive) {
            val pixels = withFrameNanos { stepper.step(it, speed) }
            if (pixels <= 0 || state.layoutInfo.visibleItemsInfo.isEmpty()) continue
            if (!state.canScrollForward) {
                reachedEnd()
                break
            }
            try {
                state.scrollBy(pixels.toFloat())
            } catch (e: CancellationException) {
                // A drag took the list over; the drag itself stops auto-scroll.
                if (!isActive) throw e
            }
        }
    }
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if (it is DragInteraction.Start) userScrolled() }
    }

    // Listen keeps the spoken verse in view — `revealIfNeeded` / `reveal(verse:)`: only when it has left
    // the screen (above the top bar, or down behind the bottom bars), and then brought to 18% down.
    LaunchedEffect(rendered, revealVerse) {
        val key = revealVerse ?: return@LaunchedEffect
        if (target != null) return@LaunchedEffect
        val (index, offset) = rendered.locate(key) ?: return@LaunchedEffect
        if (state.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            state.scrollToItem(index)
            withTimeoutOrNull(1_000) { snapshotFlow { state.layoutInfo.visibleItemsInfo.any { it.index == index } }.first { it } }
        }
        val item = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return@LaunchedEffect
        val layout = layouts[index] ?: return@LaunchedEffect
        val line = layout.getLineForOffset(offset)
        val info = state.layoutInfo
        val before = with(density) { rendered.paragraphs[index].spaceBefore.sp.toPx() }
        val y = info.beforeContentPadding + item.offset + before + layout.getLineTop(line)
        val lineHeight = minOf(layout.getLineBottom(line) - layout.getLineTop(line), with(density) { 60.dp.toPx() })
        val top = with(density) { (status + BAR_HEIGHT + extraTop).toPx() }
        // Clear of the bottom bars by a margin; above a covering sheet, just clear of its edge.
        val bottom = if (coveredFraction > 0f) {
            info.viewportSize.height * (1f - coveredFraction) - with(density) { 24.dp.toPx() }
        } else {
            info.viewportSize.height - with(density) { (nav + 72.dp + extraBottom + 180.dp).toPx() }
        }
        if (y >= top && y + lineHeight <= maxOf(bottom, top + lineHeight)) return@LaunchedEffect
        state.animateScrollBy(y - (top + info.viewportSize.height * 0.18f))
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // Horizontal only past the touch slop, and only if the list hasn't already claimed the
            // gesture as a vertical scroll — so paging never fights reading.
            var travel = 0f
            val threshold = 64.dp.toPx()
            detectHorizontalDragGestures(
                onDragStart = { travel = 0f },
                onDragEnd = { if (abs(travel) > threshold) onSwipe(travel < 0) },
                onHorizontalDrag = { change, amount ->
                    travel += amount
                    change.consume()
                },
            )
        },
    ) {
        val margin = if (maxWidth < 500.dp) 22.dp else 40.dp
        val inset = maxOf(margin, (maxWidth - 700.dp) / 2)
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = inset, end = inset, top = status + BAR_HEIGHT + 20.dp + extraTop, bottom = nav + 140.dp + extraBottom + maxHeight * coveredFraction),
        ) {
            itemsIndexed(rendered.paragraphs) { index, paragraph ->
                Paragraph(
                    paragraph, palette, onAction, onLayout = { layouts[index] = it },
                    marks = marks, markerSize = markerSize, onVerseTap = onVerseTap, onVerseLongPress = onVerseLongPress,
                    notesFor = notesFor, onOpenNote = onOpenNote, selectable = selectable,
                )
            }
        }
    }
}

/**
 * The verse to report for a scroll position: in paragraph [index], the first verse starting at or
 * after the line at [y] (px into the paragraph's text); failing that, the next paragraph's first
 * verse; and past the last verse (the footer), the last one.
 */
private fun topVerse(rendered: RenderedChapter, index: Int, y: Float, layout: TextLayoutResult?): Int? {
    val paragraphs = rendered.paragraphs
    val here = paragraphs.getOrNull(index) ?: return null
    val lineStart = if (layout != null && y > 0) layout.getLineStart(layout.getLineForVerticalPosition(y)) else 0
    here.verses.firstOrNull { it.offset >= lineStart }?.let { return it.key }
    for (i in index + 1 until paragraphs.size) paragraphs[i].verses.firstOrNull()?.let { return it.key }
    return paragraphs.lastOrNull { it.verses.isNotEmpty() }?.verses?.last()?.key
}

/**
 * One rendered paragraph: its text, the marks drawn behind it, taps on verses, footnote letters and
 * note markers, and its TalkBack verse nodes. The scrolling reader shows each paragraph once; the
 * column reader ([ColumnChapter]) shows a paragraph that runs from one column into the next twice,
 * each clipped to its own lines — [visibleLines] says which, so TalkBack reads only those verses there.
 */
@Composable
internal fun Paragraph(
    p: RenderedParagraph,
    palette: ReaderPalette,
    onAction: (ReaderAction) -> Unit,
    onLayout: (TextLayoutResult) -> Unit,
    marks: VerseMarks,
    markerSize: Float,
    onVerseTap: (Int) -> Unit,
    onVerseLongPress: (Int) -> Unit,
    notesFor: (List<String>) -> List<Note>,
    onOpenNote: (UUID) -> Unit,
    selectable: Boolean = true,
    visibleLines: IntRange? = null,
) {
    val density = LocalDensity.current
    fun Float.spDp(): Dp = with(density) { this@spDp.sp.toDp() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var popover by remember { mutableStateOf<Popover?>(null) }
    val footnotes = remember(p.text) { p.text.getStringAnnotations(ChapterRenderer.FOOTNOTE_TAG, 0, p.text.length) }
    val noteMarkers = remember(p.text) { p.text.getStringAnnotations(ChapterRenderer.NOTE_TAG, 0, p.text.length) }
    // Only what this paragraph's verses carry, so selecting a verse repaints just its paragraph.
    val keys = remember(p.verseSpans) { p.verseSpans.map { it.key }.toSet() }
    val ownMarks = VerseMarks(marks.highlights.filterKeys { it in keys }, marks.selection.intersect(keys), marks.speaking?.takeIf { it in keys })
    val tap by rememberUpdatedState(onVerseTap)
    val longPress by rememberUpdatedState(onVerseLongPress)

    var modifier = Modifier
        .fillMaxWidth()
        .padding(top = p.spaceBefore.spDp(), bottom = p.spaceAfter.spDp(), end = p.endIndent.spDp())
    p.action?.let { action ->
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
        ) {
            onAction(action)
        }
    }
    // TalkBack: verses are read by the nodes laid over them (VerseNodes), so the paragraph's own text
    // is hidden; headings are headings; the chapter numeral is folded into the heading above it.
    modifier = when {
        p.role == ParagraphRole.HIDDEN -> modifier.clearAndSetSemantics {}
        p.verseSpans.isNotEmpty() -> modifier.clearAndSetSemantics {}
        else -> modifier.semantics(mergeDescendants = true) {
            if (p.role == ParagraphRole.HEADING) heading()
            p.accessibilityLabel?.let { contentDescription = it }
        }
    }
    if (footnotes.isNotEmpty() || noteMarkers.isNotEmpty() || p.verseSpans.isNotEmpty()) {
        modifier = modifier.pointerInput(p.text, p.verseSpans) {
            // The letters and markers are small; a tap anywhere within a finger's reach of one opens it.
            val reach = 18.dp.toPx()
            val slack = 8.dp.toPx()
            fun near(ranges: List<AnnotatedString.Range<String>>, at: Offset, text: TextLayoutResult) =
                ranges.map { it to text.getBoundingBox(it.start) }
                    .filter { (_, box) -> box.inflate(reach).contains(at) }
                    .minByOrNull { (_, box) -> (box.center - at).getDistanceSquared() }
            detectTapGestures(
                onTap = { at ->
                    val text = layout ?: return@detectTapGestures
                    val footnote = near(footnotes, at, text)
                    val marker = near(noteMarkers, at, text)
                    when {
                        footnote != null -> popover = Popover.Footnote(footnote.first.item, footnote.second)
                        marker != null -> popover = Popover.Notes(marker.first.item.split(','), marker.second)
                        else -> verseAt(text, p.verseSpans, at, slack)?.let(tap)
                    }
                },
                onLongPress = { at ->
                    val text = layout ?: return@detectTapGestures
                    verseAt(text, p.verseSpans, at, slack)?.let(longPress)
                },
            )
        }
    }
    modifier = modifier.verseMarks({ layout }, p.verseSpans, ownMarks, palette)
    Box(Modifier.semantics { isTraversalGroup = true }) {
        Text(
            text = p.text,
            modifier = modifier,
            inlineContent = if (noteMarkers.isEmpty()) emptyMap() else noteMarkerContent(markerSize, palette),
            onTextLayout = {
                layout = it
                onLayout(it)
            },
            style = paragraphTextStyle(p, palette),
        )
        if (p.verseSpans.isNotEmpty()) {
            VerseNodes(
                p, layout, topInset = with(density) { p.spaceBefore.sp.toPx() }, marks = ownMarks, selectable = selectable,
                visibleLines = visibleLines,
                onTap = { tap(it) }, onLongPress = { longPress(it) },
                onFootnote = { note -> layout?.let { popover = Popover.Footnote(note.text, it.getBoundingBox(note.offset)) } },
                onNotes = { ids, at -> layout?.let { popover = Popover.Notes(ids, it.getBoundingBox(at)) } },
            )
        }
        popover?.let { shown ->
            val top = with(density) { p.spaceBefore.sp.toPx() }
            val anchor = shown.anchor.translate(0f, top)
            when (shown) {
                is Popover.Footnote -> ReaderPopover(anchor, palette, dismissOnTap = true, onDismiss = { popover = null }) {
                    Text(shown.text, color = palette.ink, fontSize = 16.sp, lineHeight = 21.sp)
                }
                is Popover.Notes -> ReaderPopover(anchor, palette, dismissOnTap = false, onDismiss = { popover = null }) {
                    NotesPopoverContent(notesFor(shown.ids), palette) { id ->
                        popover = null
                        onOpenNote(id)
                    }
                }
            }
        }
    }
}

/**
 * How a paragraph's text is set — one place, so the column reader measures a paragraph exactly as
 * [Paragraph] lays it out.
 */
internal fun paragraphTextStyle(p: RenderedParagraph, palette: ReaderPalette) = TextStyle(
    color = palette.ink,
    textAlign = p.align,
    lineHeight = p.lineHeight.sp,
    textIndent = TextIndent(firstLine = p.firstLineIndent.sp, restLine = p.restLineIndent.sp),
    // Every line the same height, the space shared above and below the glyphs, and nothing
    // trimmed at a paragraph's edges — so the gaps between paragraphs are exactly the
    // spacing the renderer asked for, as in TextKit.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** The room a note marker takes in the line: 1.1 × 0.82 × the text size wide, 0.82 × tall. */
internal fun noteMarkerPlaceholder(size: Float): Placeholder {
    val side = size * 0.82f
    return Placeholder((side * 1.1f).sp, side.sp, PlaceholderVerticalAlign.TextCenter)
}

/** The `text.bubble.fill` attachment, in the accent, 0.82 × the text size — Swift's `noteMarker`. */
private fun noteMarkerContent(size: Float, palette: ReaderPalette): Map<String, InlineTextContent> {
    return mapOf(
        ChapterRenderer.NOTE_MARKER to InlineTextContent(noteMarkerPlaceholder(size)) {
            Icon(ReaderIcons.TextBubbleFill, stringResource(R.string.reader_note_marker), tint = palette.accent, modifier = Modifier.fillMaxSize())
        },
    )
}

/**
 * A marker's popover — `ReaderPopoverView`'s notes case: each note's title, passages and the start of
 * its body, with Open Note.
 */
@Composable
private fun NotesPopoverContent(notes: List<Note>, palette: ReaderPalette, onOpen: (UUID) -> Unit) {
    Column(
        Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        for (note in notes) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(note.displayTitle, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(note.anchorSummary, color = palette.secondary, fontSize = 12.sp)
                if (note.body.isNotEmpty()) {
                    Text(note.body, color = palette.ink, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 10, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    stringResource(R.string.reader_open_note), color = palette.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { onOpen(note.id) }.padding(vertical = 2.dp),
                )
            }
        }
    }
}

/** What a tap inside the text opened, anchored to the tapped letter's or marker's box. */
private sealed class Popover(val anchor: Rect) {
    class Footnote(val text: String, anchor: Rect) : Popover(anchor)
    class Notes(val ids: List<String>, anchor: Rect) : Popover(anchor)
}

/**
 * A footnote, or a marker's notes, in a small rounded card beside its letter, with an arrow pointing at it — the iOS popover,
 * which on a phone is still a popover (`presentationCompactAdaptation(.popover)`). Below the letter
 * when it fits, above when it doesn't; at most 320 wide, the popover's ideal width. Any tap outside
 * dismisses it.
 *
 * The card sits inside a transparent margin because a popup's window is exactly as large as its
 * content: without room around the card, its shadow is clipped away and it melts into a light page.
 */
@Composable
private fun ReaderPopover(
    anchor: Rect,
    palette: ReaderPalette,
    dismissOnTap: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val gap = with(density) { 4.dp.roundToPx() }
    val margin = with(density) { 12.dp.roundToPx() }
    val shade = with(density) { SHADOW_ROOM.roundToPx() }
    /** Where the provider put the popup: the arrow's x within it, and whether the card is below. */
    var placement by remember { mutableStateOf(0f to true) }
    val position = remember(anchor) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
            ): IntOffset {
                val cardHeight = popupContentSize.height - 2 * shade
                val centerX = anchorBounds.left + anchor.center.x.roundToInt()
                val x = (centerX - popupContentSize.width / 2)
                    .coerceIn(margin - shade, maxOf(margin - shade, windowSize.width - popupContentSize.width - margin + shade))
                val belowTop = anchorBounds.top + anchor.bottom.roundToInt() + gap
                val aboveTop = anchorBounds.top + anchor.top.roundToInt() - gap - cardHeight
                val below = belowTop + cardHeight <= windowSize.height - margin * 8 || aboveTop < margin * 8
                placement = (centerX - x).toFloat() to below
                return IntOffset(x, (if (below) belowTop else aboveTop) - shade)
            }
        }
    }
    val surface = SheetColors.popover(palette)
    val edge = (if (palette.isDark) Color.White else Color.Black).copy(alpha = 0.10f)
    val shape = RoundedCornerShape(14.dp)
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Box(
            Modifier
                .padding(SHADOW_ROOM)
                .widthIn(max = 320.dp)
                .drawBehind {
                    // The arrow, drawn under the card so the card's hairline doesn't cross it.
                    val (arrowX, below) = placement
                    val x = (arrowX - SHADOW_ROOM.toPx()).coerceIn(20.dp.toPx(), size.width - 20.dp.toPx())
                    val w = 9.dp.toPx()
                    val h = ARROW.toPx()
                    val path = Path().apply {
                        if (below) {
                            moveTo(x - w, h + 1f); lineTo(x, 0f); lineTo(x + w, h + 1f)
                        } else {
                            moveTo(x - w, size.height - h - 1f); lineTo(x, size.height); lineTo(x + w, size.height - h - 1f)
                        }
                        close()
                    }
                    drawPath(path, surface)
                    drawPath(path, edge, style = Stroke(width = 0.5.dp.toPx()))
                }
                .padding(top = if (placement.second) ARROW else 0.dp, bottom = if (placement.second) 0.dp else ARROW)
                .drawBehind {
                    // A blurred shadow painted under the card. An elevation shadow inside a popup
                    // window is lit as if from far above and comes out faint on a light page; iOS's
                    // popover shadow is soft, wide and plainly visible, so draw that one directly.
                    val radius = 14.dp.toPx()
                    drawIntoCanvas { canvas ->
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = surface.toArgb() // opaque: a transparent paint casts no shadow
                            setShadowLayer(18.dp.toPx(), 0f, 6.dp.toPx(),
                                Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.22f).toArgb())
                        }
                        canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, radius, radius, paint)
                    }
                }
                .clip(shape)
                .background(surface)
                .border(0.5.dp, edge, shape)
                .takesTaps { if (dismissOnTap) onDismiss() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            content()
        }
    }
}

private val SHADOW_ROOM = 20.dp

/** The reader behind an open sheet, as iOS draws it: 8% smaller, 10 dp lower, corners rounded. */
private const val SHEET_RECEDE = 0.08f
private val SHEET_DROP = 10.dp
private val SHEET_CORNER = 12.dp
private val ARROW = 8.dp

/** The top bar's height below the status bar — the same as the column reader's [COLUMN_TOP_CHROME]. */
private val BAR_HEIGHT = COLUMN_TOP_CHROME

/** Room kept under the text for the Now Playing bar while it is up (the bar and its gap). */
private val NOW_PLAYING_ROOM = 72.dp

/** The part of the page the phone's Study sheet covers at rest: it rises to 45% (`StudySheet`). */
private const val STUDY_SHEET_COVER = 0.45f

/** Below this the top bar is a phone's: the translation button is an icon, not "NASB 2020". */
private val COMPACT_BAR = 600.dp

/**
 * The top chrome, in the iOS arrangement: Notes and Study in one pill on the left with the passage
 * beside it, the translation and appearance in one pill on the right. A fade from the page colour
 * lets the text pass beneath it legibly, standing in for the scroll-edge effect of iOS 26's glass.
 */
@Composable
private fun TopBar(
    model: ReaderViewModel,
    palette: ReaderPalette,
    onGoTo: () -> Unit,
    onNotes: () -> Unit,
    onStudy: () -> Unit,
    onCompare: () -> Unit,
    onManageTranslations: () -> Unit,
    onReadingPlans: () -> Unit,
    onAppearance: () -> Unit,
    studyOpen: Boolean,
    /** The fade the scrolling text passes under; columns never reach the bar, so they go without. */
    fade: Boolean = true,
) = CappedFontScale {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .then(if (fade) Modifier.background(Brush.verticalGradient(0f to palette.page, 0.75f to palette.page, 1f to palette.page.copy(alpha = 0f))) else Modifier)
            .windowInsetsPadding(SystemBars.topSafe)
            .height(BAR_HEIGHT + 12.dp),
    ) {
        // iOS's compact size class: on a phone "NASB 2020" crowded the passage title out of the bar.
        val compact = maxWidth < COMPACT_BAR
        Row(
            Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pill(palette) {
                PillIcon(ReaderIcons.NoteText, stringResource(R.string.reader_notes), palette, enabled = true, tint = palette.ink, iconSize = 26.dp, onClick = onNotes)
                PillIcon(
                    Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.reader_study), palette, enabled = true, tint = palette.ink, iconSize = 26.dp,
                    // iOS: value On/Off, hint "Shows cross references and commentary for the verse you tap."
                    state = stringResource(if (studyOpen) R.string.reader_state_on else R.string.reader_state_off),
                    actionLabel = stringResource(R.string.reader_study_action),
                    onClick = onStudy,
                )
            }
            BoxWithConstraints(Modifier.weight(1f)) {
            val goToLabel = stringResource(R.string.reader_go_to_label, Canon.display(model.location))
            // The room the title has between the pills, less its padding and chevron.
            val roomPx = with(LocalDensity.current) { (maxWidth - TITLE_CHROME).roundToPx() }
            Row(
                Modifier
                    .padding(start = 4.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onGoTo)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .clearAndSetSemantics { contentDescription = goToLabel },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The full name when it fits the room between the pills, else the book's abbreviation
                // ("1 Thess 5", "Song 2") — iOS's `ChapterRef.shortDisplay`. Measured rather than tried
                // in turn, so there is always a title to tap for Go To. Keyed on the language books are
                // named in (`BookNames`), so the title follows it.
                val measurer = rememberTextMeasurer()
                val title = remember(model.location, model.bookNamesLanguage, roomPx, measurer) {
                    val full = Canon.display(model.location)
                    val fullWidth = measurer.measure(full, TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false).size.width
                    passageTitle(full, Canon.shortDisplay(model.location), fullWidth, roomPx)
                }
                // Then shrinks to fit before it truncates — the iOS title's `minimumScaleFactor` — so
                // "Ps 119" survives a larger system font size.
                var titleScale by remember(title) { mutableStateOf(1f) }
                Text(
                    title,
                    color = palette.ink,
                    fontSize = 19.sp * titleScale,
                    softWrap = false,
                    onTextLayout = { if (it.didOverflowWidth && titleScale > 0.7f) titleScale -= 0.05f },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = if (titleScale > 0.7f) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = palette.secondary, modifier = Modifier.size(22.dp))
            }
            }
            Pill(palette) {
                TranslationButton(model, palette, compact, onCompare, onManageTranslations, onReadingPlans)
                AppearanceButton(palette, onAppearance)
            }
        }
    }
}

/** The title's own padding (4 dp before, 8 dp each side) and its chevron (22 dp). */
private val TITLE_CHROME = 4.dp + 16.dp + 22.dp

/** The passage title: [full] when it is no wider than [room] (both in pixels), else [short]. */
internal fun passageTitle(full: String, short: String, fullWidth: Int, room: Int): String =
    if (fullWidth <= room) full else short

/**
 * The bottom chrome: the chapter arrows either side of Auto-Scroll and Listen. While the chapter is read
 * in columns ([spreads]) the arrows turn the spread, and change the chapter only past either end.
 */
@Composable
private fun BottomBar(
    model: ReaderViewModel,
    palette: ReaderPalette,
    modifier: Modifier,
    spreads: Spreads? = null,
    center: @Composable () -> Unit = {},
) = CappedFontScale {
    Box(
        modifier
            .fillMaxWidth()
            // Columns never pass beneath the bar, so it needs no fade over them.
            .then(
                if (spreads != null) Modifier else
                    Modifier.background(Brush.verticalGradient(0f to palette.page.copy(alpha = 0f), 0.35f to palette.page.copy(alpha = 0.85f), 1f to palette.page)),
            )
            .windowInsetsPadding(SystemBars.bottomSafe)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        val previousPage = spreads?.hasPrevious == true
        val nextPage = spreads?.hasNext == true
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Pill(palette) {
                PillIcon(
                    Icons.Rounded.ChevronLeft,
                    stringResource(if (previousPage) R.string.reader_previous_page else R.string.reader_previous_chapter),
                    palette, enabled = previousPage || Canon.previous(model.location) != null,
                ) {
                    if (spreads != null) spreads.turn(forward = false) else model.previous()
                }
            }
            // Auto-Scroll and Listen, between the arrows, as in the iPhone's bottom toolbar.
            Pill(palette) { center() }
            Pill(palette) {
                PillIcon(
                    Icons.Rounded.ChevronRight,
                    stringResource(if (nextPage) R.string.reader_next_page else R.string.reader_next_chapter),
                    palette, enabled = nextPage || Canon.next(model.location) != null,
                ) {
                    if (spreads != null) spreads.turn(forward = true) else model.next()
                }
            }
        }
    }
}

/**
 * One capsule of controls. A single translucent fill and one hairline — never a background inside a
 * background — lifted off the page the way glass reads over it.
 */
@Composable
private fun Pill(palette: ReaderPalette, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier
            .height(52.dp)
            .glass(palette, CircleShape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun PillIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: ReaderPalette,
    enabled: Boolean,
    tint: Color = palette.accent,
    iconSize: Dp = 30.dp,
    state: String? = null,
    actionLabel: String? = null,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(width = 48.dp, height = 44.dp).clip(RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                state?.let { stateDescription = it }
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (enabled) tint else palette.secondary.copy(alpha = 0.5f), modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun TranslationButton(model: ReaderViewModel, palette: ReaderPalette, compact: Boolean, onCompare: () -> Unit, onManageTranslations: () -> Unit, onReadingPlans: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val translationLabel = stringResource(R.string.reader_translation_label, model.translationAbbreviation)
    Box {
        Box(
            Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.DropdownList) { open = true }
                .clearAndSetSemantics { contentDescription = translationLabel }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            // iOS's books.vertical on a phone, so the button stays one size whatever the translation;
            // the translation in use is checked in the menu and read by TalkBack ("Translation, NASB 2020").
            if (compact) {
                Icon(Icons.AutoMirrored.Outlined.LibraryBooks, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            } else {
                Text(model.translationAbbreviation, color = palette.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (id in model.translationChoices()) {
                MenuChoice(model.translationLabel(id), selected = id == model.translationId, palette) {
                    open = false
                    model.selectTranslation(id)
                }
            }
            HorizontalDivider(color = palette.secondary.copy(alpha = 0.25f))
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_compare_translations), color = palette.ink, fontSize = 15.sp) },
                onClick = {
                    open = false
                    onCompare()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_manage_translations), color = palette.ink, fontSize = 15.sp) },
                onClick = {
                    open = false
                    onManageTranslations()
                },
            )
            HorizontalDivider(color = palette.secondary.copy(alpha = 0.25f))
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_reading_plans), color = palette.ink, fontSize = 15.sp) },
                onClick = {
                    open = false
                    onReadingPlans()
                },
            )
        }
    }
}

/** The AA button: opens the Appearance sheet. */
@Composable
private fun AppearanceButton(palette: ReaderPalette, onClick: () -> Unit) {
    val label = stringResource(R.string.reader_appearance)
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp)
            .clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.Bottom,
    ) {
        Text("A", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 11.dp))
        Text("A", color = palette.accent, fontSize = 23.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 7.dp))
    }
}

@Composable
private fun MenuChoice(title: String, selected: Boolean, palette: ReaderPalette, swatch: Color? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (swatch != null) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(swatch))
                    Spacer(Modifier.width(10.dp))
                }
                Text(title, color = palette.ink, fontSize = 15.sp)
            }
        },
        trailingIcon = { if (selected) Icon(Icons.Rounded.Check, stringResource(R.string.reader_selected), tint = palette.accent) },
        onClick = onClick,
    )
}

/** Material's menus, recoloured to the reader's page so they read as the same surface. */
private fun menuColors(palette: ReaderPalette) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.accent, surface = lerpToward(palette.page, Color.White, 0.08f), onSurface = palette.ink,
        surfaceContainer = lerpToward(palette.page, Color.White, 0.08f), background = palette.page,
    )
} else {
    lightColorScheme(
        primary = palette.accent, surface = lerpToward(palette.page, Color.Black, 0.02f), onSurface = palette.ink,
        surfaceContainer = lerpToward(palette.page, Color.Black, 0.02f), background = palette.page,
    )
}

private fun lerpToward(from: Color, to: Color, amount: Float) = to.copy(alpha = amount).compositeOver(from)
