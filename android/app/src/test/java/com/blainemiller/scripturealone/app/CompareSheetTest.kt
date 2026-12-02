package com.blainemiller.scripturealone.app

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Compare Translations while its rows change under it: the list's content is built lazily, after the
 * sheet has moved on to a different load, so it must never assume the state it was composed from.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CompareSheetTest : AppTest() {
    @get:Rule override val rule = createEmptyComposeRule()

    @Test fun switchingTheOtherTranslationWhileRowsAreShownDoesNotCrash() {
        launch()
        tapDesc("Translation,")
        tapText("Compare Translations")
        waitFor("the chapter side by side") { desc("Compare ASV with").exists() }
        // Let the first load's rows reach the screen, then change the other side so the sheet
        // goes back to Loading while the list is still composed.
        waitFor("the first rows") { text("In the beginning was the Word").exists() }
        var picked = 0
        for (id in listOf("KJV", "BSB", "WEB")) {
            tapDesc("Compare ASV with")
            if (!text(id, substring = false).exists()) continue
            tapText(id, substring = false)
            picked++
            settle()
        }
        // Two picks at least, so one of them is certainly not the side already showing.
        assertTrue("The other translation was never switched. On screen:\n${screen()}", picked >= 2)
        assertTrue("Compare is still open. On screen:\n${screen()}", desc("Compare ASV with").exists())
    }
}
