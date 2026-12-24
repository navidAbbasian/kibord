package com.navidabbasian.kibord.games.khaj

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.coroutines.delay

class KhajModel : ViewModel() {
    var game by mutableStateOf(KhajRules.start())
        private set
    var reviewing by mutableStateOf(false)
        private set
    fun continuePlay() { reviewing = false }
    fun play(card: Card, take: List<Card>) {
        if (reviewing) return
        game = KhajRules.play(game,card,take)
        reviewing = game.points.isNotEmpty() && game.winner==null
    }
    fun restart() { game = KhajRules.start(); reviewing = false }
}

@Composable
fun KhajGame(onExit: () -> Unit, model: KhajModel = viewModel()) {
    val game = model.game
    var exit by remember { mutableStateOf(false) }
    BackHandler { if(game.winner!=null) onExit() else exit=true }
    DeskSystemBars()
    val refill = game.last!=null && game.hands.all { it.size==4 }
    var dealing by remember(game) { mutableStateOf(refill) }
    LaunchedEffect(game) {
        if (refill) {
            delay(KhajRules.DEAL_MILLIS.toLong())
            dealing=false
        }
    }
    LaunchedEffect(game, exit, model.reviewing, dealing) {
        if (!model.reviewing && !dealing && !exit && game.turn==1 && game.winner==null) {
            delay(1250)
            val (card, take) = KhajRules.bot(game)
            model.play(card,take)
        }
    }
    if (model.reviewing) {
        KhajScore(game.view(),0,"ربات",Modifier.fillMaxSize().background(FeltInk).systemBarsPadding(),next=model::continuePlay)
    } else KhajDesk(game.view(), game.hands[0], 0, game.turn, listOf("تو","ربات"),
        game.turn==0 && game.winner==null && !exit && !dealing, local=true, dealing=dealing, play=model::play)
    if (exit || game.winner!=null) {
        AlertDialog(onDismissRequest={if(exit) exit=false else onExit()},
            title={Text(when(game.winner) { 0 -> "بردی!"; 1 -> "ربات برد"; else -> "از بازی خارج می‌شی؟" })},
            text={
                if(game.winner!=null) ScoreRows(game.view(),0,"ربات")
                else Text("تو "+game.scores[0].toPersianDigits()+" · ربات "+game.scores[1].toPersianDigits())
            },
            confirmButton={ TextButton(onClick={ if(exit) exit=false else model.restart() }) {
                Text(if(exit) "ادامه‌ی بازی" else "دوباره بازی کنیم")
            } },
            dismissButton={TextButton(onClick=onExit) { Text("خروج") }}
        )
    }
}

@Composable
internal fun KhajDesk(view: KhajView, hand: List<Card>, me: Int, turn: Int, names: List<String>,
                      enabled: Boolean, modifier: Modifier = Modifier, local: Boolean = false, dealing: Boolean = false,
                      play: (Card,List<Card>) -> Unit) {
    var choosing by remember(view.table,hand,turn,enabled) { mutableStateOf<Card?>(null) }
    val other = 1-me
    val desk = DeskState(
        game=CardGame.KHAJ,me=me,names=names,counts=view.counts,turn=turn,
        hand=hand.sortedForHand().map(::DeskCard),legal=hand.mapTo(mutableSetOf()) { it.id },
        enabled=enabled && choosing==null, khaj=view,
        leftScore="حریف "+view.scores[other].toPersianDigits(),
        rightScore="تو "+view.scores[me].toPersianDigits(),
        subtitle="دور "+view.round.toPersianDigits()+" · تا ۶۲ امتیاز",
        caption=if(view.stock==0) "پخش آخر" else "باقی‌مانده "+view.stock.toPersianDigits(),
        bubbles=mapOf(other to ("خاج "+view.clubs[other].toPersianDigits()+" · سور "+view.surs[other].toPersianDigits())),
        status=when {
            dealing -> if (view.stock==0) "پخش آخر · چهار کارت تازه" else "پخش چهار کارت تازه"
            view.points.isNotEmpty() -> "دست "+view.round.toPersianDigits()+" · "+if(turn==me) "شروع با توئه" else "شروع با "+names[turn]
            view.sur -> if(turn==me) "حریف سور زد · نوبت توئه" else "سور زدی! ۵ امتیاز"
            turn==me -> "نوبت توئه · جمع ۱۱ یا کارت هم‌تصویر"
            else -> "نوبت "+names[turn]
        }
    )
    val submit: (String)->Unit = { id ->
        hand.find { it.id==id }?.takeIf { enabled }?.let { card ->
            val choices = KhajRules.choices(card, view.table)
            if (choices.size==1) play(card,choices.first()) else choosing=card
        }
    }
    if (local) LocalDesk(desk,submit) else CardDesk(desk,modifier,submit)
    choosing?.let { card ->
        CapturePicker(card,view.table,close={choosing=null}) {
            choosing=null
            play(card,it)
        }
    }
}

@Composable
private fun CapturePicker(card: Card,table: List<Card>,close: ()->Unit, choose: (List<Card>)->Unit) {
    val choices = remember(card,table) { KhajRules.choices(card,table) }
    var selected by remember(card,table) { mutableStateOf(setOf<Card>()) }
    val legal = choices.firstOrNull { it.size==selected.size && selected.containsAll(it) }
    AlertDialog(
        onDismissRequest=close,
        title={Text("با "+card.persianName+" چی برمی‌داری؟")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(if(card.rank==Rank.QUEEN || card.rank==Rank.KING) "یه کارت هم‌تصویر انتخاب کن"
                    else "کارت‌هایی رو بزن که با کارت دستت بشن ۱۱.")
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cols = (maxWidth.value/56f).toInt().coerceIn(2,5)
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        table.chunked(cols).forEach { row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                                row.forEach { c ->
                                    val picked = c in selected
                                    val canPick = picked || choices.any { it.containsAll(selected) && c in it }
                                    val mod = Modifier.semantics {
                                        contentDescription=c.persianName
                                        this.selected=picked
                                    }.clickable(enabled=canPick) {
                                        selected=if(picked) selected-c else selected+c
                                    }
                                    Box(mod) {
                                        DeskFace(DeskCard(c),48.dp,Modifier.graphicsLayer {
                                            alpha=if(canPick) 1f else .32f
                                        },raised=picked,marked=picked)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton={TextButton(enabled=legal!=null,onClick={legal?.let(choose)}) { Text("برداشتن") }},
        dismissButton={TextButton(onClick=close) { Text("برگشت") }}
    )
}
