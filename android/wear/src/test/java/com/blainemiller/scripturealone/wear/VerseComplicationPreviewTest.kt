package com.blainemiller.scripturealone.wear

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.watchface.complications.data.ComplicationType
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Play vitals ANR in VerseComplicationService: the platform calls getPreviewData on the main thread,
 * and it read the Verse of the Day catalog (storage + a lock a data request may hold). The preview
 * must come back however long another thread keeps that lock.
 */
@RunWith(AndroidJUnit4::class)
class VerseComplicationPreviewTest {
    @Test fun previewDoesNotWaitForTheCatalogLock() {
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holder = thread {
            synchronized(WatchDaily) { held.countDown(); release.await(10, TimeUnit.SECONDS) }
        }
        held.await()
        try {
            val service = Robolectric.setupService(VerseComplicationService::class.java)
            var result: Any? = null
            val caller = thread { result = service.getPreviewData(ComplicationType.SHORT_TEXT) }
            caller.join(3000)
            assertTrue("getPreviewData blocked on the catalog lock", !caller.isAlive)
            assertNotNull(result)
        } finally {
            release.countDown()
            holder.join()
        }
    }
}
