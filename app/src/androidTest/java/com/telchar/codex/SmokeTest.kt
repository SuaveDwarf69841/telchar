package com.telchar.codex

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
        androidx.test.services.storage.TestStorage().openOutputFile("$name.png").use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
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

    private fun tap(text: String) {
        sees(text)
        rule.onAllNodesWithText(text, ignoreCase = true).onFirst().performClick()
    }

    /** Scrolls the sideways workshop row on the hall until [card] shows. */
    private fun workshop(card: String) {
        rule.waitUntil(30_000) { rule.onAllNodesWithTag("workshop").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        rule.onNodeWithTag("workshop").performScrollToNode(hasText(card))
    }

    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } }

    @Test fun hallAndWorkshop() {
        sees("TELCHAR"); shot("01-hall")
        tap("Bench Trials"); sees("1 / 10"); shot("02-quiz")
        rule.onAllNodesWithTag("quizOption").onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Next ›").fetchSemanticsNodes().isNotEmpty() }
        shot("03-quiz-answered")
        back()
        tap("Bench Journal"); sees("Log a piece"); tap("Log a piece")
        rule.onNodeWithText("What is it?").performTextInput("Test signet")
        tap("Save"); sees("Test signet"); shot("04-journal")
        back()
        tap("Bench Timers"); tap("Pickle after soldering"); sees("Running"); shot("05-timers")
        back()
    }

    @Test fun calculators() {
        tap("Tables"); sees("Bench calculators")
        tap("Ring size converter"); sees("N½"); shot("06-sizes")
        back()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Job quote"))
        tap("Job quote"); sees("Customer pays"); shot("07-quote")
    }

    @Test fun techniqueNotes() {
        tap("Codex"); rule.waitForIdle(); shot("08-codex")
        tap("Silversmithing")
        val first = rule.onAllNodesWithText("Annealing", substring = true)
        rule.waitUntil(10_000) { first.fetchSemanticsNodes().isNotEmpty() }
        first.onFirst().performClick()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Log a piece made with this ›"))
        sees("Your bench notes"); shot("09-technique-notes")
    }

    @Test fun flashcards() {
        tap("Tables")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Glossary of the bench"))
        tap("Glossary of the bench"); tap("Study these as flashcards ›")
        sees("1 / 15"); rule.onAllNodesWithTag("flashcard").onFirst().performClick()
        tap("Knew it"); sees("2 / 15"); shot("10-flashcards")
    }

    @Test fun benchStock() {
        sees("TELCHAR")
        workshop("Bench Stock")
        tap("Bench Stock"); tap("Start with the usual")
        sees("Sterling sheet 0.8 mm", substring = true); sees("Send this list ›"); shot("11-stock")
    }

    @Test fun commissions() {
        sees("TELCHAR")
        workshop("Commissions")
        tap("Commissions"); tap("New commission")
        rule.onNodeWithText("Piece").performTextInput("Test signet")
        rule.onNodeWithText("Due (YYYY-MM-DD)").performTextInput(java.time.LocalDate.now().plusDays(3).toString())
        tap("Save"); sees("Due in 3 days"); shot("12-commissions")
    }

    @Test fun benchMode() {
        tap("Codex"); tap("Silversmithing")
        val first = rule.onAllNodesWithText("Annealing", substring = true)
        rule.waitUntil(10_000) { first.fetchSemanticsNodes().isNotEmpty() }
        first.onFirst().performClick()
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Bench mode ›"))
        tap("Bench mode ›"); sees("Step 1 of", substring = true)
        tap("Done, next ›"); sees("Step 2 of", substring = true); shot("13-bench-mode")
    }
}
