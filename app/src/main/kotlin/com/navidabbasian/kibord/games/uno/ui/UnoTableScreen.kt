package com.navidabbasian.kibord.games.uno.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.graphicsLayer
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
    val myCall=game.unoPending==me
    val active=game.phase==UnoPhase.PLAYING && game.turn==me && game.unoPending==null && !state.dealing
    val drawn=game.drawnCard
    var pendingWild by remember(game.turn,hand,game.phase) { mutableStateOf<UnoCard?>(null) }
    val startColor=game.phase==UnoPhase.CHOOSE_COLOR && game.turn==me && !state.dealing
    val mode=when(game.settings.mode) {
        UnoMode.CLASSIC -> "کلاسیک"
        UnoMode.SEVEN_ZERO -> "هفت ـ صفر"
        UnoMode.MERCILESS -> "بی‌رحم"
    }
    val desk=DeskState(
        game=CardGame.UNO,me=me,names=game.hands.indices.map(state::seatName),
        counts=game.hands.map { it.size },turn=game.unoPending?:game.turn,
        hand=hand.map { DeskCard(it) },legal=if(myCall) emptySet() else UnoEngine.legalPlays(game,me).mapTo(mutableSetOf()) { it.id.toString() },
        enabled=(active||myCall)&&pendingWild==null,
        subtitle=mode+" · "+game.totals[me].toPersianDigits()+" امتیاز",
        caption=when {
            game.pendingDraw>0 -> "جریمه · "+game.pendingDraw.toPersianDigits()+" برگ"
            else -> game.drawPile.size.toPersianDigits()+" برگ در دسته"
        },
        status=when {
            state.dealing -> "پخش کارت‌ها"
            myCall -> "وقتشه بگی اونو!"
            active && drawn!=null -> "کارت تازه رو بازی کن یا نگه دار"
            active && game.pendingDraw>0 -> "جریمه رو بکش یا کارت بذار"
            else -> ""
        },
        top=DeskCard(game.topCard),color=game.currentColor,direction=game.direction,
        draw=if(active && drawn==null && !myCall) DeskAction("draw",if(game.pendingDraw>0) "جریمه بکش" else "کارت بکش") else null,
        actions=when {
            myCall -> listOf(DeskAction("call","اونو!"))
            active && drawn!=null -> listOf(DeskAction("keep","نگه دار"))
            else -> emptyList()
        },
        bubbles=state.unoBubbleSeat?.let { mapOf(it to "اونو!") }.orEmpty(),note=state.toast
    )
    Box(Modifier.fillMaxSize()) {
        LocalDesk(desk) { key ->
            when(key) {
                "draw" -> viewModel.humanDrawTap()
                "keep" -> viewModel.humanKeepDrawn()
                "call" -> viewModel.humanCallUno()
                else -> hand.find { it.id.toString()==key }?.let { card ->
                    when {
                        card.isWild -> pendingWild=card
                        drawn!=null -> viewModel.humanPlayDrawn()
                        else -> viewModel.humanPlay(card)
                    }
                }
            }
        }
        state.handAnim?.let { anim -> HandFlyOverlay(anim.id, anim.moves, game.players, me) }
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
                                    sub = "${game.hands[seat].size.toPersianDigits()} برگ",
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
            RoundOverOverlay(state = state, game = game, viewModel = viewModel)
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

@Composable
private fun HandFlyOverlay(animId: Int, moves: List<Pair<Int, Int>>, players: Int, me: Int) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        fun anchor(seat: Int): Pair<Float, Float> =
            if (seat == me) {
                0.5f to 0.86f
            } else {
                val k = players - 1
                val slot = (seat - me + players) % players
                (slot.toFloat() / (k + 1)) to 0.10f
            }

        val progress = remember(animId) { Animatable(0f) }
        LaunchedEffect(animId) { progress.animateTo(1f, tween(durationMillis = 850)) }
        val t = progress.value

        moves.forEach { (from, to) ->
            val (fx, fy) = anchor(from)
            val (tx, ty) = anchor(to)
            val x = w * (fx + (tx - fx) * t) - 22.dp
            // کمی قوس تا پرواز طبیعی به نظر برسد
            val arc = -0.08f * (1f - (2f * t - 1f) * (2f * t - 1f))
            val y = h * (fy + (ty - fy) * t + arc)
            UnoCardBack(
                width = 44.dp,
                modifier = Modifier
                    .offset(x = x, y = y)
                    .graphicsLayer { rotationZ = 360f * t * if (from % 2 == 0) 1f else -1f },
            )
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
                BobbingEmoji(emoji = if (winner == state.mySeat) "🎉" else "🃏", fontSize = 44.sp)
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
                            color = if (seat == winner) accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "+${(game.roundScores?.get(seat) ?: 0).toPersianDigits()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Black,
                            color = if (seat == winner) extras.success else MaterialTheme.colorScheme.onSurfaceVariant,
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
