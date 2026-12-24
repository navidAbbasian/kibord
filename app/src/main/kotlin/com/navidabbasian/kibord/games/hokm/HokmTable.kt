package com.navidabbasian.kibord.games.hokm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
import com.navidabbasian.kibord.games.hokm.engine.HokmVariant
import com.navidabbasian.kibord.games.hokm.engine.MordabadiRules
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- رنگ‌های میز چوبی (مشترک در TableUi)
internal val PillBrown = TablePillBrown
internal val PillGold = TablePillGold
internal val PillCream = TablePillCream
internal val BadgeBlue = TableBadgeBlue
internal val GlowCyan = TableGlowCyan
internal val CreditGreen = Color(0xFF6FE3A5)
internal val DebtRed = Color(0xFFFF9B8E)

/** جای هر صندلی دور میز */
internal enum class TablePos { BOTTOM, RIGHT, TOP, LEFT }

/** جای صندلی [seat] وقتی صندلی [me] پایینِ صفحه نشسته (منفی = تماشاگر، از دید صندلی ۰) */
internal fun tablePos(variant: HokmVariant, seat: Int, me: Int): TablePos {
    val n = variant.playerCount
    val anchor = if (me in 0 until n) me else 0
    val idx = ((seat - anchor) % n + n) % n
    return when (variant) {
        HokmVariant.FOUR -> listOf(TablePos.BOTTOM, TablePos.RIGHT, TablePos.TOP, TablePos.LEFT)[idx]
        HokmVariant.THREE -> listOf(TablePos.BOTTOM, TablePos.RIGHT, TablePos.LEFT)[idx]
        HokmVariant.TWO -> listOf(TablePos.BOTTOM, TablePos.TOP)[idx]
    }
}

/** جای کارت هر صندلی وسط میز (نسبت به مرکز، dp) */
internal fun farOffset(pos: TablePos): Pair<Float, Float> = when (pos) {
    TablePos.BOTTOM -> 0f to 320f
    TablePos.RIGHT -> 250f to -60f
    TablePos.TOP -> 0f to -260f
    TablePos.LEFT -> -250f to -60f
}


@Composable
internal fun HokmPlayScreen(state:HokmUiState,viewModel:HokmViewModel) {
    val game=state.game?:return
    val me=state.mySeatInGame
    val seat=me.coerceAtLeast(0)
    val team=game.teamOf(seat)
    val other=if(team==0) 1 else 0
    val debt=state.debtorPick?.debtor==me
    val myHand=game.hands.getOrNull(me).orEmpty().sortedForHand(game.trump)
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
        game.tricksWon[i].toPersianDigits()+" از "+game.quotaOf(i).toPersianDigits()+" · بدهی "+game.totalDebts.getOrElse(i){0}.toPersianDigits()
    } else emptyMap()
    val desk=DeskState(
        game=CardGame.HOKM,me=seat,names=names,counts=game.hands.map { it.size },
        turn=turn,hand=myHand.map(::DeskCard),legal=legal.mapTo(mutableSetOf()) { it.id },enabled=enabled,phase=phase,
        leftScore=if(game.isMordabadi) "" else "اونا "+tricks[other].toPersianDigits(),
        rightScore=if(game.isMordabadi) "" else "ما "+tricks[team].toPersianDigits(),
        subtitle=if(game.isMordabadi) "مردابادی · "+sideInfo[seat].orEmpty()
            else "ما "+game.scores[team].toPersianDigits()+" · اونا "+game.scores[other].toPersianDigits()+" · تا "+game.target.toPersianDigits(),
        caption=when {
            phase==DeskPhase.TRUMP -> "انتخاب حکم"
            game.isMordabadi -> "مردابادی"
            else -> "تا ۷ دست"
        },
        status=when {
            me<0 -> "تماشای دوئل نهایی"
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
            if(phase==DeskPhase.TRUMP) viewModel.chooseTrump(Suit.valueOf(key))
            else Card.parse(key)?.let { if(debt) viewModel.giveDebtCard(it) else viewModel.playCard(it) }
        }
        state.exchangeFx?.let { ExchangeFlight(it,game.variant,me,Modifier.align(Alignment.Center)) }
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

// ---------------------------------------------------------------- پرواز تبادل وصول

/**
 * انیمیشن یک تبادلِ وصول: دو کارت بین صندلی طلبکار و بدهکار پرواز می‌کنند.
 * کارت‌ها پشت‌به‌بالا هستند مگر خودِ بازیکن یک طرف تبادل باشد (کارتِ خودش رو دیده می‌شود).
 */
@Composable
private fun ExchangeFlight(
    fx: ExchangeFx,
    variant: HokmVariant,
    me: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(280.dp, 240.dp), contentAlignment = Alignment.Center) {
        FlyingSwapCard(
            from = tablePos(variant, fx.collector, me),
            to = tablePos(variant, fx.debtor, me),
            face = fx.collectorFace?.takeIf { fx.collector == me },
            fxId = fx.id,
            startDelayMs = 0,
        )
        FlyingSwapCard(
            from = tablePos(variant, fx.debtor, me),
            to = tablePos(variant, fx.collector, me),
            face = fx.debtorFace?.takeIf { fx.debtor == me },
            fxId = fx.id,
            startDelayMs = 320,
        )
    }
}

@Composable
private fun FlyingSwapCard(from: TablePos, to: TablePos, face: Card?, fxId: Long, startDelayMs: Int) {
    val t = remember(fxId, startDelayMs) { Animatable(0f) }
    LaunchedEffect(fxId, startDelayMs) {
        t.snapTo(0f)
        delay(startDelayMs.toLong())
        t.animateTo(1f, tween(1150, easing = FastOutSlowInEasing))
    }
    val (ax, ay) = farOffset(from)
    val (bx, by) = farOffset(to)
    val p = t.value
    val x = ax + (bx - ax) * p
    val y = ay + (by - ay) * p
    val a = when {
        p < 0.1f -> p / 0.1f
        p > 0.88f -> ((1f - p) / 0.12f)
        else -> 1f
    }
    Box(modifier = Modifier.offset(x = x.dp, y = y.dp).alpha(a.coerceIn(0f, 1f))) {
        if (face != null) {
            DeskFace(DeskCard(face),58.dp)
        } else {
            DeskBack(44.dp)
        }
    }
}


