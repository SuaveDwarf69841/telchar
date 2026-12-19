package com.telchar.codex

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Taps through the app on a real Android build and saves a screenshot of each screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        // a screenshot is a record, not a check: a slow window capture must not fail the run
        runCatching { androidx.test.services.storage.TestStorage().openOutputFile("$name.png").use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    // section labels are drawn in capitals, so text is matched ignoring case
    /** Waits for some text, and if it never comes, fails with what is on screen instead. */
    private fun sees(text: String, substring: Boolean = false) {
        try {
            rule.waitUntil(30_000) { rule.onAllNodesWithText(text, substring = substring, ignoreCase = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            val screen = runCatching { rule.onAllNodes(isRoot()).printToString(maxDepth = 40) }.getOrElse { "(couldn't read the screen: $it)" }
            throw AssertionError("Never saw \"$text\". On screen:\n$screen", e)
        }
    }

    /** Scrolls the screen's list until a row with this text is composed. */
    private fun scrollTo(text: String) {
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true, ignoreCase = true))
        rule.waitForIdle()
    }

    private fun tap(text: String) {
        sees(text)
        rule.onAllNodesWithText(text, ignoreCase = true).onFirst().performClick()
    }

    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } }

    @Test fun hall() {
        // the recall, practice log and troubleshooter plates sit above the paths: scroll them into view
        sees("TELCHAR"); shot("01-hall"); scrollTo("Learning paths"); sees("Learning paths")
    }

    @Test fun techniqueAndBenchMode() {
        tap("Codex"); rule.waitForIdle(); shot("02-codex")
        tap("Silversmithing"); rule.waitForIdle()
        // new foundation skills come first, so scroll the list until Annealing is composed
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Annealing", substring = true))
        val first = rule.onAllNodesWithText("Annealing", substring = true)
        rule.waitUntil(10_000) { first.fetchSemanticsNodes().isNotEmpty() }
        first.onFirst().performClick()
        rule.waitForIdle(); shot("03-technique")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Bench mode ›"))
        tap("Bench mode ›"); sees("Step 1 of", substring = true)
        tap("Done, next ›"); sees("Step 2 of", substring = true); shot("04-bench-mode")
    }

    @Test fun skillTree() {
        tap("Tree"); sees("Skill tree"); sees("STATUS")
        rule.waitForIdle(); shot("07-skill-tree")
        // the quest board sits below the status and daily quest windows: scroll it into view first
        scrollTo("Choose a quest")
        tap("Wedding band"); sees("Objectives", substring = true); shot("08-goal-route")
        scrollTo("Next skills"); tap("Next skills"); sees("Your route"); tap("Abandon"); sees("Core skills"); shot("09-next-skills")
    }

    @Test fun fixIt() {
        sees("TELCHAR"); scrollTo("Something went wrong?"); tap("Something went wrong?")
        tap("Solder balls up and won't flow"); sees("Why:", substring = true); shot("10-fix-it")
    }

    @Test fun practiceLog() {
        tap("Codex"); tap("Silversmithing"); rule.waitForIdle()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Annealing", substring = true))
        rule.onAllNodesWithText("Annealing", substring = true).onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Log a practice attempt"))
        tap("Log a practice attempt"); sees("Practice log", substring = true)
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Save ›"))
        tap("Save ›"); sees("Logged"); shot("13-practice")
    }

    @Test fun glossary() {
        tap("Codex"); sees("Glossary ·", substring = true)
        rule.onAllNodesWithText("Glossary ·", substring = true).onFirst().performClick()
        sees("bench words", substring = true); sees("Alloy"); shot("14-glossary")
    }

    @Test fun recall() {
        // a fresh install has studied nothing, so the deck starts from the first learning path
        sees("Recall"); tap("Review ›"); sees("Card 1 of", substring = true)
        rule.onNodeWithTag("option-0").performClick(); sees("Next ›"); shot("10-recall")
    }

    @Test fun troubleshooter() {
        scrollTo("Diagnose ›"); tap("Diagnose ›"); sees("What went wrong?")
        tap("Solder won't flow"); sees("Likely causes", substring = true); shot("11-troubleshooter")
    }

    @Test fun stylesAtlas() {
        tap("Ages"); tap("Open ›"); sees("Identify the style"); shot("12-styles")
        tap("Quiz ›"); sees("Card 1 of", substring = true); rule.onNodeWithTag("option-0").performClick(); sees("Open style")
    }

    @Test fun comfortAndFocus() {
        sees("Your next move"); shot("15-next-move")
        rule.onAllNodes(hasContentDescription("Comfort settings")).onFirst().performClick()
        sees("Larger text"); shot("16-comfort")
        tap("Plain background"); tap("Plain background"); back()
        tap("Codex"); tap("Silversmithing"); rule.waitForIdle()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Annealing", substring = true))
        rule.onAllNodesWithText("Annealing", substring = true).onFirst().performClick()
        tap("◎ Focus mode"); sees("Tools, steps and safety only"); shot("17-focus-mode")
    }

    @Test fun agesAndSearch() {
        tap("Ages"); rule.waitForIdle(); shot("05-ages")
        tap("Hall"); rule.onAllNodes(hasText("Search") or hasContentDescription("Search")).onFirst().performClick()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("bezel")
        sees("Bezel", substring = true); shot("06-search")
    }
}
