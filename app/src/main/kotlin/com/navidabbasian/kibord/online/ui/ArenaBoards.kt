package com.navidabbasian.kibord.online.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.*
import com.navidabbasian.kibord.games.backgammon.engine.BgPhase
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer
import com.navidabbasian.kibord.games.ludo.LudoMoveAnim
import com.navidabbasian.kibord.games.ludo.LudoPlayerChip
import com.navidabbasian.kibord.games.ludo.ui.LudoBoard
import com.navidabbasian.kibord.games.ludo.ui.LudoDie
import com.navidabbasian.kibord.games.ludo.ui.paint
import com.navidabbasian.kibord.protocol.GameView
import kotlinx.coroutines.delay

/** The commitment changes even for consecutive identical rolls. A restored board starts at rest. */
@Composable
private fun freshRoll(g: GameView): Boolean {
    val proof = g.scene.proof?.commitment
    var previous by remember(g.id) { mutableStateOf(proof) }
    val fresh = remember(g.id,proof) { proof != null && previous != proof }
    SideEffect { previous = proof }
    return fresh
}

@Composable
internal fun BoardPlayers(g: GameView) {
    val game = g.scene.ludo
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        g.players.forEachIndexed { index, p ->
            val clock=g.clocks.getOrNull(index)?.let { "%d:%02d".format(it/60,it%60).toPersianDigits()+" " }.orEmpty()
            val name = clock+p.frame + p.name + if (index == g.seat) " (تو)" else ""
            val active = g.turn == index && g.result == null
            if (game != null) {
                val color = game.activeColors[index]
                LudoPlayerChip(color,name,p.username.isBlank(),game.inGoal(color),
                    game.finished.indexOf(color).takeIf { it >= 0 }?.plus(1),active,Modifier.weight(1f),avatar=p.avatar)
            } else {
                val side = BgPlayer.entries[index]
                val score = requireNotNull(g.scene.cube)
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if(p.avatar.isBlank()) BgAvatar(side,p.name,active,true)
                    else PlayerAvatar(p.avatar,Modifier.size(44.dp).border(2.5.dp,
                        if(active) AccentGold else if(side==BgPlayer.WHITE) BgCheckerWhite else BgCheckerBlackRing,
                        CircleShape).padding(4.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name,color=Color.White,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=13.sp)
                        Text("${score.away(side).coerceAtLeast(0).toPersianDigits()} مونده",
                            color=if (active) AccentGold else TextDim,fontSize=13.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArenaLudo(g: GameView, enabled: Boolean, width: Dp, play: (String) -> Unit) {
    val game = requireNotNull(g.scene.ludo)
    val proof = g.scene.proof
    val fresh = freshRoll(g)
    val rollKey = remember(proof?.commitment) { if (fresh) g.seq else 0 }
    var rolling by remember(rollKey) { mutableStateOf(fresh) }
    LaunchedEffect(rollKey) {
        if (rolling) { delay(650); rolling = false }
    }
    val last = game.lastMove
    var previous by remember(g.id) { mutableStateOf(last) }
    val anim = remember(g.id,last) {
        if (last == null || last == previous) null
        else LudoMoveAnim(g.seq,last.move,last.captured,SystemClock.elapsedRealtime())
    }
    SideEffect { previous = last }
    val turnPaint = game.turn.paint()
    val value = game.die ?: proof?.dice?.singleOrNull()
    val roll = g.scene.moves.any { it.key=="roll" }
    val canRoll = enabled && roll && !rolling
    val tokens = g.scene.moves.mapNotNull { it.key.toIntOrNull() }.toSet()
    LudoBoard(game,anim,if (enabled && !rolling) tokens else emptySet(),null,{ play(it.toString()) },
        Modifier.widthIn(max = width).semantics { contentDescription = "صفحهٔ منچ" })
    if (g.result != null) return
    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        LudoDie(value,rollKey,rolling,turnPaint,canRoll,{ play("roll") },
            modifier=Modifier.semantics {
                contentDescription = value?.let { "تاس منچ ${it.toPersianDigits()}" } ?: "تاس منچ"
            },size=62.dp)
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
            when {
                roll -> KButton("تاس بریز",{ play("roll") },enabled=canRoll,accent=turnPaint)
                tokens.isNotEmpty() -> Caption("مهرهٔ روشن رو لمس کن",true)
                else -> Caption("منتظر حرکت ${g.players[g.turn].name}")
            }
            if (value != null && !rolling) {
                Text((if (game.die == null) "آخرین تاس" else "تاس") + " · ${value.toPersianDigits()}",
                    color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (tokens.isNotEmpty()) Wrap {
        g.scene.moves.forEach { move ->
            Small(move.label.toPersianDigits(),enabled && !rolling) { play(move.key) }
        }
    }
}

@Composable
internal fun ArenaBackgammon(g: GameView, enabled: Boolean, width: Dp, play: (String)->Unit) {
    val cube = requireNotNull(g.scene.cube)
    val board = requireNotNull(g.scene.bg)
    val proof = g.scene.proof
    val fresh = freshRoll(g)
    val activity = LocalActivity.current
    val view = LocalView.current
    DisposableEffect(activity,view) {
        val bars = activity?.let { WindowCompat.getInsetsController(it.window,view) }
        val original = bars?.isAppearanceLightStatusBars
        val nav = bars?.isAppearanceLightNavigationBars
        bars?.isAppearanceLightStatusBars = false
        bars?.isAppearanceLightNavigationBars = false
        onDispose {
            if (original!=null) bars.isAppearanceLightStatusBars = original
            if (nav!=null) bars.isAppearanceLightNavigationBars = nav
        }
    }
    var selected by remember(g.id,g.seq) {
        mutableStateOf(g.scene.moves.firstOrNull { it.from==25 }?.from)
    }
    var showMoves by remember(g.id,g.seq) { mutableStateOf(false) }
    val actions = if (enabled) g.scene.moves else emptyList()
    val from = actions.mapNotNull { it.from }.toSet()
    val targets = actions.filter { it.from != null && it.from == selected }
    fun hit(n: Int) {
        val dest = targets.firstOrNull { it.to==n }
        if (dest != null) play(dest.key)
        else if(!board.rules.touchMove || selected==null) selected = n.takeIf { it in from && selected != n }
    }
    // A blocked roll can immediately pass the turn. Keep the last pair on its owner's side.
    val shown = if (board.phase==BgPhase.ROLLING && board.dice.isEmpty() && proof!=null && board.turn!=null)
        board.copy(dice=proof.dice,turn=board.turn?.opponent) else board
    BgBoardWithDice(shown,proof?.commitment,Modifier.widthIn(max=width),animateRoll=fresh,
        reversed=g.seat==1,onRoll=if(actions.any { it.key=="roll" }) ({play("roll")}) else null) {
        key(g.seq,selected,enabled) {
            BackgammonBoard(state=board,reverse=g.seat==1,sourcesAbs=from,selectedAbs=selected,
                destsAbs=targets.mapNotNull { it.to }.toSet(),offIsDest=targets.any { it.to==0 },
                cubeValue=cube.cubeValue,cubeOwner=cube.cubeOwner,crawford=cube.crawford,
                showCube=board.rules.usesCube,cubeGlow=actions.any { it.key=="double" },onTapPoint=::hit,onTapEntry={ hit(25) },
                onTapOff={ hit(0) },onTapCube={ if (actions.any { it.key=="double" }) play("double") },
                modifier=Modifier.semantics { contentDescription="صفحهٔ تخته‌نرد" })
        }
    }
    if (g.result != null) return
    val caption = when {
        cube.doubleOfferedBy!=null -> "پیشنهاد کوبهٔ ${cube.cubeValue * 2}"
        board.openingTie -> "تاس‌ها برابر شدن، دوباره تاس بریز"
        board.phase==BgPhase.OPENING_ROLL -> "تاس شروع · عدد بزرگ‌تر شروع می‌کنه"
        board.openingDieWhite!=null && board.phase!=BgPhase.OPENING_ROLL && selected==null ->
            "سفید "+board.openingDieWhite+" · سیاه "+board.openingDieBlack+" · شروع با "+(if(board.turn==BgPlayer.WHITE)"سفید" else "سیاه")
        board.phase==BgPhase.MOVING && selected!=null -> "مقصد روشن رو لمس کن"
        board.phase==BgPhase.MOVING && enabled -> "مهره رو انتخاب کن، بعد مقصد روشن رو بزن"
        board.phase==BgPhase.MOVING -> "تاس باقی‌مانده  " + board.remainingDice.joinToString(" و ")
        proof!=null -> "آخرین تاس  " + proof.dice.joinToString(" و ")
        else -> "نوبت پرتاب تاس"
    }
    Text(caption.toPersianDigits(),color=TextDim,fontSize=14.sp)
    if (from.isNotEmpty()) {
        BgPillButton("فهرست حرکت‌ها",false) { showMoves=true }
        if (showMoves) AlertDialog(
            onDismissRequest={showMoves=false},title={Text("حرکت‌های مجاز")},
            text={
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (if(board.rules.touchMove && selected!=null) targets else actions).forEach { move ->
                        TextButton(onClick={ showMoves=false; play(move.key) },modifier=Modifier.fillMaxWidth()) {
                            Text(move.label.toPersianDigits())
                        }
                    }
                }
            },
            confirmButton={ TextButton(onClick={showMoves=false}) { Text("بازگشت به تخته") } },
        )
    } else if (actions.isNotEmpty()) Wrap {
        actions.filterNot { it.key=="roll" }.forEach { move ->
            BgPillButton(move.label.toPersianDigits(), move.key=="roll" || move.key=="take") { play(move.key) }
        }
    }
}
