package com.navidabbasian.kibord.core.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.games.forehead.ForeheadViewModel
import com.navidabbasian.kibord.games.gandegoo.model.GgPhase
import com.navidabbasian.kibord.games.gandegoo.viewmodel.GandeGooViewModel
import com.navidabbasian.kibord.games.spy.SpyViewModel
import com.navidabbasian.kibord.games.taboo.TabooGame
import com.navidabbasian.kibord.games.taboo.viewmodel.TabooViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TurnControlsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun tabooBackPausesAndCancellingDirectExitResumes() {
        val game = rule.runOnIdle {
            TabooViewModel(rule.activity.application).apply { startGame(); startTurn() }
        }
        rule.setContent { KiBordTheme { TabooGame({ fail("Unexpected exit") }, game) } }
        rule.onNodeWithContentDescription("توقف بازی").assertIsDisplayed()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("بازی متوقفه").assertIsDisplayed()
        rule.runOnIdle {
            val frozen = game.uiState.value
            assertTrue(frozen.paused)
            game.markFoul()
            game.skipCard()
            assertEquals(frozen, game.uiState.value)
        }
        rule.onNodeWithText("ادامهٔ بازی").performClick()
        rule.onNodeWithContentDescription("خروج از بازی").performClick()
        rule.onNodeWithText("نه، بمونم!").performClick()
        rule.runOnIdle { assertFalse(game.uiState.value.paused); game.leaveGame() }
    }

    @Test fun spyDiscussionCanPauseWithoutRevealingTheSpy() {
        rule.runOnIdle {
            val game = SpyViewModel(rule.activity.application)
            game.startGame()
            repeat(game.uiState.value.playerCount) { game.showRole(); game.hideRoleAndNext() }
            game.setPaused(true)
            val discussion = game.uiState.value
            assertTrue(discussion.paused)
            game.endDiscussion()
            assertEquals(discussion, game.uiState.value)
            game.setPaused(false)
            assertFalse(game.uiState.value.paused)
            game.leaveGame()
        }
    }

    @Test fun tiltAndReviewCannotScoreWhilePaused() {
        rule.runOnIdle {
            val forehead = ForeheadViewModel(rule.activity.application)
            forehead.selectCategory(forehead.uiState.value.categories.first().first)
            forehead.startTurn()
            forehead.setPaused(true)
            val word = forehead.uiState.value
            assertTrue(word.paused)
            forehead.markCorrect()
            forehead.markPass()
            assertEquals(word, forehead.uiState.value)
            forehead.leaveGame()

            val game = GandeGooViewModel(rule.activity.application)
            game.setClaim(1)
            game.startAttempt()
            game.setPaused(true)
            game.incrementCount()
            assertEquals(0, game.uiState.value.counted)
            game.setPaused(false)
            game.incrementCount()
            assertEquals(GgPhase.Review, game.uiState.value.phase)
            game.setPaused(true)
            game.decrementCount()
            game.confirmReview()
            assertEquals(1, game.uiState.value.counted)
            assertEquals(GgPhase.Review, game.uiState.value.phase)
            game.leaveGame()
        }
    }
}
