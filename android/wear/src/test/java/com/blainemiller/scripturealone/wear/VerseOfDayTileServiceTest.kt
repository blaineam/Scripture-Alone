package com.blainemiller.scripturealone.wear

import android.content.Intent
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.tiles.TileCallback
import androidx.wear.tiles.TileData
import androidx.wear.tiles.TileProvider
import androidx.wear.tiles.TileRequestData
import androidx.wear.tiles.TileService
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The Verse of the Day tile when the system lets the service go with a request still on its way.
 * [TileService]'s binder only posts a request to the main thread, so one the system sent while bound can
 * run after `onDestroy` (Google Play: RejectedExecutionException in onTileRequest).
 */
@RunWith(AndroidJUnit4::class)
class VerseOfDayTileServiceTest {
    @Test fun aRequestDeliveredAfterDestroyIsStillAnswered() {
        val controller = Robolectric.buildService(VerseOfDayTileService::class.java).create()
        val binder = controller.get().onBind(Intent(TileService.ACTION_BIND_TILE_PROVIDER))
        val answered = CountDownLatch(1)
        val callback = object : TileCallback.Stub() {
            override fun updateTileData(tileData: TileData) = answered.countDown()
        }

        // Queued on the (paused) main looper, as from the system; the service goes before it runs.
        // An empty protobuf is a request with every field at its default.
        (binder as TileProvider.Stub).onTileRequest(1, TileRequestData(ByteArray(0), TileRequestData.VERSION_PROTOBUF), callback)
        controller.destroy()

        // The tile is built off the main thread and sent back through it.
        val end = System.currentTimeMillis() + 15_000
        while (answered.count > 0 && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            answered.await(20, TimeUnit.MILLISECONDS)
        }
        assertTrue("the tile was sent back", answered.count == 0L)
    }
}
