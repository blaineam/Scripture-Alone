package com.blainemiller.scripturealone.wear

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Play vitals (1.4.0, 1000034, Galaxy Watch8 Classic): "Input dispatching timed out (No focused
 * window)". The launch built [WatchBible] on the main thread, so a slow read of the watch's storage —
 * its own, or one the tile or the phone link had already started, which holds the same lock — kept the
 * activity from reaching its window. It must reach resume however long the library takes.
 */
@RunWith(AndroidJUnit4::class)
class LaunchMainThreadTest {
    private val shared = WatchBible::class.java.getDeclaredField("shared").apply { isAccessible = true }
    private var activity: ActivityController<MainActivity>? = null

    @Before fun freshWatch() = shared.set(null, null)

    @After fun close() = destroy()

    private fun destroy() {
        activity?.pause()?.stop()?.destroy()
        activity = null
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun theLaunchDoesNotWaitForTheLibrary() {
        val main = Thread.currentThread()
        val held = CountDownLatch(1)
        val launched = CountDownLatch(1)
        var mainWaited = false
        // A library read that doesn't finish: another thread inside WatchBible.get. It lets go once the
        // launch is through, or as soon as the main thread is seen waiting for it — so a launch that
        // waits fails here instead of hanging the suite, and a merely slow machine doesn't.
        val slowRead = thread {
            synchronized(WatchBible) {
                held.countDown()
                while (!mainWaited && !launched.await(20, TimeUnit.MILLISECONDS)) {
                    mainWaited = main.state == Thread.State.BLOCKED &&
                        main.stackTrace.firstOrNull()?.let { it.className == LIBRARY_LOCK && it.methodName == "get" } == true
                }
            }
        }
        held.await()

        activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        // Gone again while the library is still being read, so its screens are never drawn here
        // (WatchAppTest draws them). Drawing them would leave this process's Compose busy for the tests
        // that follow, and under a Compose test rule the loading thread draws them itself.
        destroy()
        launched.countDown()
        slowRead.join()

        assertFalse("the launch waited on the main thread for the library", mainWaited)
        // And the library is still read once storage answers.
        val end = System.currentTimeMillis() + 60_000
        while (shared.get(null) == null && System.currentTimeMillis() < end) Thread.sleep(20)
        assertNotNull("the library was read after the launch", shared.get(null))
    }

    private companion object {
        /** Where a thread waits for [WatchBible.get]'s lock. */
        val LIBRARY_LOCK: String = WatchBible.Companion::class.java.name
    }
}
