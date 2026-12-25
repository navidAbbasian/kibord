package com.navidabbasian.kibord.games.shelem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.shelem.*
import com.navidabbasian.kibord.games.shelem.engine.*

@Composable
fun shelemTeamColor(team:Int):Color=if(team==0) kiExtras.teamColors[2] else kiExtras.teamColors[0]

@Composable
fun ShelemTableScreen(state:ShelemUiState,game:ShelemState,viewModel:ShelemViewModel) {
    val me=state.mySeat
    val phase=when(game.phase) {
        ShelemPhase.BIDDING -> DeskPhase.BID
        ShelemPhase.DISCARDING -> DeskPhase.BURY
        ShelemPhase.TRUMP -> DeskPhase.TRUMP
        ShelemPhase.PLAYING -> DeskPhase.PLAY
        else -> DeskPhase.WAIT
    }
    val turn=when(phase) {
        DeskPhase.BID -> game.bidTurn
        DeskPhase.BURY,DeskPhase.TRUMP -> game.declarer?:game.turn
        else -> game.turn
    }
    val mine=turn==me && !state.dealing && game.trickWinner==null
    val rawHand=game.hands[me]
    val hand=remember(rawHand,game.trump) { rawHand.sortedForHand(game.trump) }
    val ids=when(phase) {
        DeskPhase.BURY -> hand
        DeskPhase.PLAY -> ShelemEngine.legalPlaysFor(game,me)
        else -> emptyList()
    }.mapTo(mutableSetOf()) { it.id }
    val team=state.myTeam
    fun points(i:Int)=game.livePoints(i,includeKitty=game.declarer==me).toPersianDigits()
    val desk=DeskState(
        collected=publicTricks(game.playedCards,4,game.declarer?:0,game.trump),
        game=CardGame.SHELEM,me=me,names=game.hands.indices.map(state::seatName),counts=game.hands.map { it.size },
        turn=turn,hand=remember(hand) { hand.map(::DeskCard) },legal=ids,enabled=mine,phase=phase,
        leftScore="اونا "+points(1-team),rightScore="ما "+points(team),
        caption=when(phase) {
            DeskPhase.BID -> "مزایده"
            DeskPhase.BURY -> "ویدو · تعهد "+game.contract.toPersianDigits()
            DeskPhase.TRUMP -> "انتخاب حکم"
            else -> "تعهد "+(if(game.declarerTeam==team) "ما " else "اونا ")+game.contract.toPersianDigits()
        },
        status=when {
            state.dealing -> "پخش کارت‌ها"
            game.trickWinner!=null -> "دست برای "+state.seatName(requireNotNull(game.trickWinner))
            !mine -> ""
            phase==DeskPhase.BID -> "چند می‌بندی؟"
            phase==DeskPhase.BURY -> "۴ کارت رو انتخاب کن"
            phase==DeskPhase.TRUMP -> "حکم رو تعیین کن"
            else -> ""
        },
        subtitle="ما "+game.scores[team].toPersianDigits()+" · اونا "+game.scores[1-team].toPersianDigits()+" · تا "+game.settings.targetScore.toPersianDigits(),
        dealer=game.declarer,trump=game.trump,trick=game.trick.mapIndexed { i,c->Played(game.trickPlayer(i),DeskCard(c)) },
        highBid=game.highBid,bids=if(mine && phase==DeskPhase.BID) ShelemEngine.availableBids(game,me) else emptyList(),
        marked=state.selectedDiscards.mapTo(mutableSetOf()) { it.id },
        fresh=if(phase==DeskPhase.BURY && mine) game.kitty.mapTo(mutableSetOf()) { it.id } else emptySet(),
        bubbles=if(phase==DeskPhase.BID) state.bidBubbles else emptyMap(),
        actions=when {
            mine && phase==DeskPhase.BID && ShelemEngine.canPass(game,me) -> listOf(DeskAction("pass","پاس"))
            mine && phase==DeskPhase.BURY -> listOf(DeskAction("bury","خواباندن ۴ کارت"),DeskAction("clear","پاک کردن"))
            else -> emptyList()
        }
    )
    Box(Modifier.fillMaxSize()) {
        LocalDesk(desk) { key ->
            when(phase) {
                DeskPhase.BID -> if(key=="pass") viewModel.humanPass() else key.toIntOrNull()?.let(viewModel::humanBid)
                DeskPhase.TRUMP -> viewModel.humanChooseTrump(Suit.valueOf(key))
                DeskPhase.BURY -> when(key) {
                    "clear" -> state.selectedDiscards.forEach(viewModel::toggleDiscard)
                    "bury" -> viewModel.confirmDiscard()
                    else -> Card.parse(key)?.let(viewModel::toggleDiscard)
                }
                DeskPhase.PLAY -> Card.parse(key)?.let(viewModel::humanPlay)
                else -> Unit
            }
        }
        if (phase==DeskPhase.WAIT && game.handResult!=null) {
            ShelemHandEndOverlay(state,game,if(game.phase==ShelemPhase.HAND_OVER) viewModel::nextHand else viewModel::showFinal)
        }
    }
}
