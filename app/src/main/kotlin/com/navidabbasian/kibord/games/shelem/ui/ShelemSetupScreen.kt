package com.navidabbasian.kibord.games.shelem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.shelem.ShelemUiState
import com.navidabbasian.kibord.games.shelem.engine.*
import com.navidabbasian.kibord.online.ui.Caption
import com.navidabbasian.kibord.protocol.GameKind

@Composable
fun ShelemSetupScreen(
    state: ShelemUiState,
    onName: (String) -> Unit,
    onTarget: (Int) -> Unit,
    onShelemBonus: (Boolean) -> Unit,
    onStart: () -> Unit,
    onNetwork: () -> Unit,
) {
    DeskSetup(GameKind.SHELEM,state.playerName,onName,onStart,onNetwork) {
        ShelemMatchOptions(state,onTarget,onShelemBonus)
    }
}

@Composable
fun ShelemMatchOptions(state: ShelemUiState, onTarget: (Int) -> Unit, onShelemBonus: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Caption("تو و یارت مقابل دو ربات · ۴ نفره",true)
        DeskTarget(ShelemRules.TARGETS,state.target,onTarget)
        DeskOption("پاداش شلم",listOf("فعال","غیرفعال"),if(state.shelemBonus) 0 else 1) { onShelemBonus(it==0) }
        Caption("با پاداش شلم، تیمی که همهٔ ۱۶۵ امتیاز رو بگیره، ۳۳۰ امتیاز می‌بره.")
    }
}
