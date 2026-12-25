package com.navidabbasian.kibord.games.hokm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.core.cards.TableGlowCyan
import com.navidabbasian.kibord.core.cards.TablePillBrown
import com.navidabbasian.kibord.core.cards.TablePillCream
import com.navidabbasian.kibord.core.cards.TablePillGold
import com.navidabbasian.kibord.core.cards.TableBadgeBlue
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.hokm.engine.HokmPhase
import com.navidabbasian.kibord.games.hokm.engine.HokmRules
import com.navidabbasian.kibord.games.hokm.engine.MordabadiRules

// ---------------------------------------------------------------- رنگ‌های میز چوبی (مشترک در TableUi)
internal val PillBrown = TablePillBrown
internal val PillGold = TablePillGold
internal val PillCream = TablePillCream
internal val BadgeBlue = TableBadgeBlue
internal val GlowCyan = TableGlowCyan
internal val CreditGreen = Color(0xFF6FE3A5)
internal val DebtRed = Color(0xFFFF9B8E)

@Composable
internal fun HokmPlayScreen(state:HokmUiState,viewModel:HokmViewModel) {
    val game=state.game?:return
    val me=state.mySeatInGame
    val seat=me.coerceAtLeast(0)
    val team=game.teamOf(seat)
    val other=if(team==0) 1 else 0
    val debt=state.debtorPick?.debtor==me
    val rawHand=game.hands.getOrNull(me).orEmpty()
    val myHand=remember(rawHand,game.trump) { rawHand.sortedForHand(game.trump) }
    val phase=when(game.phase) {
        HokmPhase.CHOOSE_TRUMP -> DeskPhase.TRUMP
        HokmPhase.PLAYING -> DeskPhase.PLAY
        else -> DeskPhase.WAIT
    }
    val turn=when {
        phase==DeskPhase.TRUMP -> game.hakem
        debt -> seat
        game.trickComplete -> game.trickLeader?:game.turn
        else -> game.turn
    }
    val enabled=me==turn && !game.trickComplete && state.exchangeFx==null && !state.collectionBanner
    val legal=when {
        debt -> myHand
        phase==DeskPhase.PLAY && enabled -> HokmRules.legalMoves(game,me)
        else -> emptyList()
    }
    val tricks=game.teamTricksAll
    val names=game.hands.indices.map(state::nameOf)
    val sideInfo=if(game.isMordabadi) game.hands.indices.associateWith { i ->
        "دست "+game.tricksWon[i].toPersianDigits()+" از "+game.quotaOf(i).toPersianDigits()+"\nبدهی "+game.totalDebts.getOrElse(i){0}.toPersianDigits()
    } else emptyMap()
    val draft = if (game.phase == HokmPhase.DRAFT) com.navidabbasian.kibord.protocol.DraftView(
        game.stock.size,game.stock.firstOrNull()?.takeIf { me == turn && game.peeked }) else null
    val desk=DeskState(
        draft=draft,actions=if(me<0) emptyList() else draftActions(draft),
        collected=publicTricks(game.played,game.playerCount,game.hakem,game.trump),
        game=CardGame.HOKM,me=seat,names=names,counts=game.hands.map { it.size },
        turn=turn,hand=remember(myHand) { myHand.map(::DeskCard) },legal=legal.mapTo(mutableSetOf()) { it.id },enabled=enabled,phase=phase,
        leftScore=if(game.isMordabadi) "" else "اونا "+tricks[other].toPersianDigits(),
        rightScore=if(game.isMordabadi) "" else "ما "+tricks[team].toPersianDigits(),
        subtitle=if(game.isMordabadi) "مردابادی · "+sideInfo[seat].orEmpty()
            else "ما "+game.scores[team].toPersianDigits()+" · اونا "+game.scores[other].toPersianDigits()+" · تا "+game.target.toPersianDigits(),
        caption=when {
            draft!=null -> "انتخاب برگ"
            phase==DeskPhase.TRUMP -> "انتخاب حکم"
            game.isMordabadi -> "مردابادی"
            else -> "تا ۷ دست"
        },
        status=when {
            me<0 -> "تماشای دوئل نهایی"
            draft!=null && enabled -> if (draft.first == null) "از هر جفت یک برگ بردار" else "اگه ردش کنی دومی مال توئه"
            debt -> "یک کارت به طلبکار بده"
            phase==DeskPhase.TRUMP && me==game.hakem -> "حکم رو انتخاب کن"
            phase==DeskPhase.TRUMP -> names[game.hakem]+" حکم می‌کنه"
            game.phase==HokmPhase.COLLECTION -> "وصول طلب‌ها"
            game.trickComplete -> "دست برای "+names[turn]
            else -> ""
        },
        dealer=game.hakem,trump=game.trump,trick=game.trick.map { Played(it.seat,DeskCard(it.card)) },
        fresh=setOfNotNull(state.receivedCard?.id),bubbles=sideInfo,note=state.notice
    )
    Box(Modifier.fillMaxSize()) {
        LocalDesk(desk) { key ->
            if(draft!=null) viewModel.draft(key)
            else if(phase==DeskPhase.TRUMP) viewModel.chooseTrump(Suit.valueOf(key))
            else Card.parse(key)?.let { if(debt) viewModel.giveDebtCard(it) else viewModel.playCard(it) }
        }
        state.exchangeFx?.let { SwapFlight(it.id,it.collector,it.debtor,me,names,
            it.collectorFace,it.debtorFace,Modifier.align(Alignment.Center)) }
        if(game.phase==HokmPhase.COLLECTION && MordabadiRules.collector(game)==state.mySeat &&
            state.debtorPick==null && !state.collectionBanner && state.exchangeFx==null) {
            CollectionSheet(state=state,game=game,me=state.mySeat,onExchange=viewModel::humanExchange)
        }
        if(game.phase==HokmPhase.HAND_OVER) {
            if(game.isMordabadi) MordabadiHandOverOverlay(state=state,game=game,onNext=viewModel::nextHand)
            else HandOverOverlay(state=state,game=game,onNext=viewModel::nextHand)
        }
    }
}


