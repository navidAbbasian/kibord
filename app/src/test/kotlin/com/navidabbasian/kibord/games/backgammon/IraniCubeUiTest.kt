package com.navidabbasian.kibord.games.backgammon

import com.navidabbasian.kibord.games.backgammon.engine.BgEngine
import com.navidabbasian.kibord.games.backgammon.engine.BgMatchRules
import com.navidabbasian.kibord.games.backgammon.engine.BgPhase
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer.WHITE
import com.navidabbasian.kibord.games.backgammon.engine.BgRules
import com.navidabbasian.kibord.games.backgammon.engine.BgVariant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** این تست به وضعیت UI اپ (BgUiState) وابسته است، پس در ماژول اپ مانده؛ بقیه‌ی تست‌های ایرانی در :engine هستند */
class IraniCubeUiTest {

    /** در ایرانی پیشنهاد دوبل هرگز فعال نمی‌شود؛ استاندارد سرِ جایش است */
    @Test
    fun `cube - never offerable in irani`() {
        val rolling = BgEngine(BgRules.IRANI).createGame()
            .copy(turn = WHITE, phase = BgPhase.ROLLING)
        val irani = BgUiState(
            stage = BgStage.Playing,
            variant = BgVariant.IRANI,
            game = rolling,
            match = BgMatchRules.newMatch(length = 5),
        )
        assertFalse(irani.cubeAllowed)
        assertFalse(irani.canOfferDouble)

        val stdRolling = BgEngine(BgRules.STANDARD).createGame()
            .copy(turn = WHITE, phase = BgPhase.ROLLING)
        val standard = irani.copy(variant = BgVariant.STANDARD, game = stdRolling)
        assertTrue(standard.cubeAllowed)
        assertTrue(standard.canOfferDouble)
    }
}
