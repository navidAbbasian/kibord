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
        if(state.mode==UnoMode.RELAY) Caption("۴ نفر • دو تیم") else DeskOption("چند نفره؟",listOf("۲ نفر","۳ نفر","۴ نفر"),state.players-2) { onPlayers(it+2) }
        Caption("مدل بازی")
        UnoMode.entries.chunked(3).forEach { group ->
            com.navidabbasian.kibord.hub.Segments(group.map { it.title },group.indexOf(state.mode)) { onMode(group[it]) }
        }
        Caption(state.mode.hint)
        DeskTarget(UnoRules.TARGETS,state.target,onTarget)
    }
}
