package com.blainemiller.scripturealone.app

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.concurrent.thread

/**
 * [AppTest.assertShown] waits for what isn't on screen yet. A Compose node collection keeps the node
 * ids of its first fetch, so polling one that first came up empty never finds anything: the helper has
 * to query afresh on every look.
 */
@RunWith(AndroidJUnit4::class)
class AssertShownTest : AppTest() {
    @get:Rule override val rule = createComposeRule()

    @Test fun itFindsWhatArrivesAfterTheFirstLook() {
        var arrived by mutableStateOf(false)
        rule.setContent { if (arrived) Text("late line") }
        val load = thread {
            Thread.sleep(2_000)
            arrived = true
        }
        assertShown("the late line") { text("late line") }
        load.join()
    }
}
