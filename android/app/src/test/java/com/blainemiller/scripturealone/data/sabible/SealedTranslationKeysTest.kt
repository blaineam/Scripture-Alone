package com.blainemiller.scripturealone.data.sabible

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.blainemiller.scripturealone.testing.FakeAndroidKeyStore
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The app's key lookup against a Keystore that misbehaves, as some devices' do. */
@RunWith(RobolectricTestRunner::class)
class SealedTranslationKeysTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val seed = ByteArray(32) { 0x5C }
    private val expected = ContentKey.derive(seed, "ASV")

    private fun contentKey() = SealedTranslationKeys.contentKey(context, "ASV", seed)

    @Before
    fun setUp() {
        FakeAndroidKeyStore.install()
        FakeAndroidKeyStore.clear()
    }

    @After
    fun tearDown() = FakeAndroidKeyStore.clear()

    @Test
    fun aLostDeviceKeyIsSealedAfresh() {
        assertArrayEquals(expected, contentKey())
        FakeAndroidKeyStore.clear()
        assertArrayEquals(expected, contentKey())
    }

    /** The Play crash: the freshly re-sealed blob won't open either (AEADBadTagException). */
    @Test
    fun aKeystoreThatCannotOpenWhatItSealedStillYieldsTheKey() {
        FakeAndroidKeyStore.faults = FakeAndroidKeyStore.Faults.CANNOT_OPEN
        assertArrayEquals(expected, contentKey())
        assertArrayEquals("and again, over the blob left behind", expected, contentKey())
    }

    @Test
    fun anUnavailableKeystoreStillYieldsTheKey() {
        FakeAndroidKeyStore.faults = FakeAndroidKeyStore.Faults.UNAVAILABLE
        assertArrayEquals(expected, contentKey())
    }
}
