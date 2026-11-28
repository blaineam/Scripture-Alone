package com.blainemiller.scripturealone.ui.reader

import android.app.Application
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.blainemiller.scripturealone.data.VerseRef
import com.blainemiller.scripturealone.data.prefs.ReaderKeys
import com.blainemiller.scripturealone.data.prefs.readerDataStore
import com.blainemiller.scripturealone.data.sabible.ChapterRef
import com.blainemiller.scripturealone.testing.FakeAndroidKeyStore
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The first load starts while the view model is being built. Its reads are on another thread, and one
 * that finishes before the caller suspends lets `withContext` return at once — and then the whole load
 * runs inside the constructor, where a property declared further down the class is still null. A
 * dispatcher that runs inline makes that happen every time.
 */
@RunWith(RobolectricTestRunner::class)
class ReaderViewModelStartupTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val uncaught = mutableListOf<Throwable>()
    private var handler: Thread.UncaughtExceptionHandler? = null

    private object Inline : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
    }

    @Before fun freshInstall() {
        FakeAndroidKeyStore.install()
        settings {}
        // What a coroutine of the view model's throws arrives here, not out of the constructor.
        handler = Thread.currentThread().uncaughtExceptionHandler
        Thread.currentThread().setUncaughtExceptionHandler { _, error -> uncaught += error }
    }

    @After fun restore() {
        Thread.currentThread().uncaughtExceptionHandler = handler
        settings {}
    }

    private fun settings(write: (MutablePreferences) -> Unit) {
        runBlocking { application.readerDataStore.edit { it.clear(); write(it) } }
    }

    private fun build(): ReaderViewModel {
        val model = ReaderViewModel(application, Inline)
        assertEquals(emptyList<Throwable>(), uncaught.map { it.cause ?: it })
        return model
    }

    @Test fun aLoadThatNeverSuspendsPublishesItsChapter() {
        settings { it[ReaderKeys.TRANSLATION] = "ASV" }
        val model = build()
        assertEquals(null, model.loadError)
        assertNotNull(model.chapter)
        val chapter = model.chapter!!
        assertEquals(ChapterRef(43, 1), chapter.ref)
        assertEquals(chapter.verses.maxOf { it.ref.verse }, model.verseCount(chapter.ref))
        assertEquals(true, model.isSearchable)
    }

    /** French Exodus 7:26 is English 8:1: landing moves the chapter, which clears the selection. */
    @Test fun aSavedPlaceInAnotherChapterOfTheTranslationLandsDuringConstruction() {
        settings {
            it[ReaderKeys.TRANSLATION] = "LSG"
            it[ReaderKeys.POSITION] = VerseRef(2, 8, 1).key
        }
        val model = build()
        assertEquals(ChapterRef(2, 7), model.location)
        assertEquals(VerseRef(2, 7, 26).key, model.scrollTarget)
        assertEquals(emptySet<Int>(), model.selection)
        assertEquals(ChapterRef(2, 7), model.chapter?.ref)
    }
}
