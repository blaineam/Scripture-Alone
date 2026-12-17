package com.blainemiller.scripturealone.ui.widget

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.blainemiller.scripturealone.data.BundledTranslations
import com.blainemiller.scripturealone.data.assets.AssetLibrary
import com.blainemiller.scripturealone.testing.FakeAndroidKeyStore
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Play vitals crash: `WidgetSync.refresh` threw `AssetPackMissingException` on a device whose
 * on-demand pack for the snapshot's translation (the ASV in a build without the licensed Bibles,
 * or a locale Bible the reader chose) was not downloaded. The snapshot must fall back to a
 * translation that is on the device — the BSB, an install-time pack — instead of throwing.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetSnapshotMissingPackTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        FakeAndroidKeyStore.install()
        AssetLibrary.attach(app)
    }

    @Test fun absentDefaultFallsBackToBsb() {
        val snapshot = WidgetSnapshots.build(app, WidgetLibrary.EMPTY, "NOT_OFFLINE", onDevice = { it == "BSB" })
        assertEquals("BSB", snapshot.translation)
    }

    @Test fun absentReaderTranslationFallsBackToBsb() {
        val snapshot = WidgetSnapshots.build(app, WidgetLibrary.EMPTY, "LSG", onDevice = { it == "BSB" })
        assertEquals("BSB", snapshot.translation)
    }

    @Test fun presentReaderTranslationIsKept() {
        val snapshot = WidgetSnapshots.build(app, WidgetLibrary.EMPTY, "BSB", onDevice = { true })
        assertEquals("BSB", snapshot.translation)
        assertEquals(true, BundledTranslations.bundled.contains("BSB"))
    }
}
