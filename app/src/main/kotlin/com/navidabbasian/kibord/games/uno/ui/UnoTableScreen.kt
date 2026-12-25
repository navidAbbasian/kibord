package com.navidabbasian.kibord.games.uno.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ChoiceBubble
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.uno.UnoUiState
import com.navidabbasian.kibord.games.uno.UnoViewModel
import com.navidabbasian.kibord.games.uno.engine.UnoCard
import com.navidabbasian.kibord.games.uno.engine.UnoColor
import com.navidabbasian.kibord.games.uno.engine.UnoEngine
import com.navidabbasian.kibord.games.uno.engine.UnoMode
import com.navidabbasian.kibord.games.uno.engine.UnoPhase
import com.navidabbasian.kibord.games.uno.engine.UnoState

import com.navidabbasian.kibord.core.cards.*

@Composable
fun UnoTableScreen(state: UnoUiState,game: UnoState,viewModel: UnoViewModel) {
    val me=state.mySeat
    val hand=game.hands[me]
    val active=game.phase==UnoPhase.PLAYING && game.turn==me && !state.dealing && game.penalty==null
    val drawn=game.drawnCard
    var pendingWild by remember(game.turn,hand,game.phase) { mutableStateOf<UnoCard?>(null) }
    val startColor=game.phase==UnoPhase.CHOOSE_COLOR && game.turn==me && !state.dealing
    val mode=game.settings.mode.title
    val desk=DeskState(
        game=CardGame.UNO,me=me,pairedUno=game.paired,twoSided=game.settings.mode==UnoMode.ECLIPSE,names=game.hands.indices.map(state::seatName),penalty=game.penalty,
        counts=game.hands.map { it.size },turn=game.turn,
        hand=remember(hand) { hand.map { DeskCard(it) } },legal=UnoEngine.legalPlays(game,me).mapTo(mutableSetOf()) { it.id.toString() },
        enabled=active&&pendingWild==null,
        subtitle=mode+" · "+game.totals[me].toPersianDigits()+" امتیاز",
        caption=when {
            game.pendingDraw>0 -> "جریمه · "+game.pendingDraw.toPersianDigits()+" برگ"
            else -> game.drawPile.size.toPersianDigits()+" برگ در دسته"
        },
        status=when {
            state.dealing -> "پخش کارت‌ها"
            active && drawn!=null && game.settings.mode.mustPlay -> "کارت تازه رو بازی کن"
            active && game.pendingDraw>0 && game.settings.mode==UnoMode.MIXED_STACK -> "مثبت دو یا چهار بنداز یا جریمه رو بگیر"
            active && drawn!=null -> "کارت تازه رو بازی کن یا نگه دار"
            active && game.pendingDraw>0 -> "هم‌نوع بنداز یا جریمه رو قبول کن"
            else -> if(active && !game.paired) game.status(me) else ""
        },
        top=DeskCard(game.topCard),color=game.currentColor,direction=game.direction,handAnim=state.handAnim,
        draw=if(active && (game.pendingDraw>0 || UnoEngine.canDraw(game,me))) DeskAction("draw",when {
            game.pendingDraw>0 -> "قبول جریمه"
            game.settings.mode==UnoMode.DRAW_UNTIL -> "تا جور بشه"
            else -> "کارت بکش"
        }) else null,
        actions=when {
            active && drawn!=null && !game.settings.mode.mustPlay -> listOf(DeskAction("keep","نگه دار"))
            else -> emptyList()
        },
        note=state.toast.takeIf { game.penalty==null }
    )
    Box(Modifier.fillMaxSize()) {
        LocalDesk(desk) { key ->
            when(key) {
                "draw" -> viewModel.humanDrawTap()
                "keep" -> viewModel.humanKeepDrawn()
                else -> hand.find { it.id.toString()==key }?.let { card ->
                    when {
                        card.isWild -> pendingWild=card
                        drawn!=null -> viewModel.humanPlayDrawn()
                        else -> viewModel.humanPlay(card)
                    }
                }
            }
        }
        if(startColor||pendingWild!=null) ColorPickerDialog(
            title="رنگ بعدی رو انتخاب کن",
            onPick={ color ->
                when {
                    startColor -> viewModel.humanChooseStartColor(color)
                    drawn!=null -> viewModel.humanPlayDrawn(color)
                    else -> pendingWild?.let { viewModel.humanPlay(it,color) }
                }
                pendingWild=null
            },onDismiss={pendingWild=null},cancelable=!startColor
        )
        // ---------------- انتخاب هم‌بازی برای تعویض (۷) ----------------
        if (game.phase == UnoPhase.CHOOSE_SWAP && game.swapSeat == me) {
            Dialog(onDismissRequest = {}) {
                GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BobbingEmoji(emoji = "🔄", fontSize = 40.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "۷ زدی! دستت رو با کی عوض می‌کنی؟",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            state.opponentSeats(game.players).forEach { seat ->
                                ChoiceBubble(
                                    main = state.seatName(seat).take(6),
                                    size = 88.dp,
                                    mainFontSize = 16.sp,
                                    accent = unoColorOf(UnoColor.entries[seat % 4]),
                                    onClick = { viewModel.humanChooseSwap(seat) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------------- خلاصه‌ی دست / پایان مسابقه ----------------
        if (game.phase == UnoPhase.ROUND_OVER || (game.phase == UnoPhase.MATCH_OVER && !state.showFinal)) {
            var reveal by remember(game.roundNumber) { mutableStateOf(false) }
            LaunchedEffect(game.roundNumber) {
                kotlinx.coroutines.delay(2300)
                reveal = true
            }
            if (reveal && game.penalty == null) RoundOverOverlay(state = state, game = game, viewModel = viewModel)
        }
    }
}

@Composable
internal fun ColorPickerDialog(title:String,onPick:(UnoColor)->Unit,onDismiss:()->Unit,cancelable:Boolean) {
    Dialog(onDismissRequest={ if(cancelable) onDismiss() }) {
        Column(Modifier.fillMaxWidth().background(FeltInk,RoundedCornerShape(24.dp)).padding(18.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
            DeskText(title,18,lines=2)
            UnoColor.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    pair.forEach { color ->
                        Row(Modifier.weight(1f).background(Color.White.copy(.1f),RoundedCornerShape(14.dp))
                            .clickable { onPick(color) }.height(54.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(7.dp,Alignment.CenterHorizontally)) {
                            ColorShape(color,Modifier.size(20.dp))
                            DeskText(color.faName,15)
                        }
                    }
                }
            }
            if(cancelable) DeskButton("انصراف",Modifier.fillMaxWidth(),onTap=onDismiss)
        }
    }
}

/** خلاصه‌ی پایان دست: امتیاز دست + جمع کل + دکمه‌ی ادامه */
@Composable
private fun RoundOverOverlay(
    state: UnoUiState,
    game: UnoState,
    viewModel: UnoViewModel,
) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val winner = game.roundWinner ?: return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { },
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BobbingEmoji(emoji = if (game.allies(winner,state.mySeat)) "🎉" else "🃏", fontSize = 44.sp)
                Spacer(modifier = Modifier.height(8.dp))
                StickerTitle(
                    text = "${state.seatName(winner)} دستش رو خالی کرد!",
                    fontSize = 20.sp,
                    rotation = -1.5f,
                )
                Spacer(modifier = Modifier.height(16.dp))
                (0 until game.players).forEach { seat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.seatName(seat),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (game.allies(seat,winner)) accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "+${(game.roundScores?.get(seat) ?: 0).toPersianDigits()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Black,
                            color = if (game.allies(seat,winner)) extras.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "جمع: ${game.totals[seat].toPersianDigits()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (game.phase == UnoPhase.MATCH_OVER) {
                    KButton(text = "نتیجه‌ی مسابقه 🏆", onClick = { viewModel.showFinal() })
                } else {
                    KButton(text = "دست بعدی 🎴", onClick = { viewModel.nextRound() })
                }
            }
        }
    }
}
