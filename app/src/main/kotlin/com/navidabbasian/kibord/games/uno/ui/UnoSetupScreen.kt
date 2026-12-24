package com.navidabbasian.kibord.games.uno.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.uno.UnoUiState
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.online.ui.Caption
import com.navidabbasian.kibord.protocol.GameKind

@Composable
fun UnoSetupScreen(
    state: UnoUiState,
    onName: (String) -> Unit,
    onMode: (UnoMode) -> Unit,
    onPlayers: (Int) -> Unit,
    onTarget: (Int) -> Unit,
    onStart: () -> Unit,
    onNetwork: () -> Unit,
) {
    DeskSetup(GameKind.UNO,state.playerName,onName,onStart,onNetwork) {
        UnoMatchOptions(state,onMode,onPlayers,onTarget)
    }
}

@Composable
fun UnoMatchOptions(
    state: UnoUiState,
    onMode: (UnoMode) -> Unit,
    onPlayers: (Int) -> Unit,
    onTarget: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
        DeskOption("چند نفره؟",listOf("۲ نفر","۳ نفر","۴ نفر"),state.players-2) { onPlayers(it+2) }
        val modes=listOf(UnoMode.CLASSIC,UnoMode.SEVEN_ZERO,UnoMode.MERCILESS)
        DeskOption("مدل بازی",listOf("کلاسیک","هفت‌صفر","بی‌رحم"),modes.indexOf(state.mode)) { onMode(modes[it]) }
        Caption(when(state.mode) {
            UnoMode.CLASSIC -> "هم‌رنگ یا هم‌شماره بازی کن و دستت رو خالی کن."
            UnoMode.SEVEN_ZERO -> "با ۷ دستت رو عوض کن. با ۰ همه دست‌ها می‌چرخن."
            UnoMode.MERCILESS -> "روی کارت جریمه، جریمهٔ دیگه بذار تا جمع بشن."
        })
        DeskTarget(UnoRules.TARGETS,state.target,onTarget)
    }
}
