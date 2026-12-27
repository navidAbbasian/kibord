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
import com.navidabbasian.kibord.core.session.*
import kotlinx.serialization.json.Json
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.coroutines.delay
import com.navidabbasian.kibord.protocol.*

class KhajModel : ViewModel() {
    var started by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
    var players by mutableIntStateOf(2)
    var game by mutableStateOf(KhajRules.start())
        private set
    var reviewing by mutableStateOf(false)
        private set
    fun restore(game:KhajState) {
        this.game=game
        players=game.hands.size
        reviewing=game.points.isNotEmpty() && game.winner==null
        started=true
    }
    fun continuePlay() { reviewing = false }
    fun play(card: Card, take: List<Card>) {
        if (reviewing) return
        started=true
        game = KhajRules.play(game,card,take)
        reviewing = game.points.isNotEmpty() && game.winner==null
    }
    fun restart() { game = KhajRules.start(players=players); reviewing = false; started=true }
}

@Composable
fun KhajGame(onExit: () -> Unit, model: KhajModel = viewModel()) {
    val app=androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(model) {
        if(LocalTable.consume("khaj")) SessionStore.load(app,"session_khaj")?.let {
            runCatching { Json.decodeFromString(KhajState.serializer(),it) }.getOrNull()?.let(model::restore)
        }
    }
    if (!model.started) {
        DeskSetup(GameKind.KHAJ,model.name,{model.name=it.take(14)},model::restart,null) {
            DeskOption("چند نفره؟",listOf("۲ نفر","۴ نفر · تیمی"),if (model.players==4) 1 else 0) {
                model.players = if (it==1) 4 else 2
            }
            Text(if (model.players==4) "یار روبه‌رو با تو هم‌تیمه. خاج، سور و امتیازها رو با هم جمع می‌کنید."
                else "تک به تک با ربات · تا ۶۲ امتیاز")
        }
        return
    }
    val game = model.game
    LaunchedEffect(game) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SessionStore.save(app,"session_khaj",Json.encodeToString(KhajState.serializer(),game))
        }
    }
    val four = game.hands.size == 4
    val names = listOf(model.name.ifBlank { "تو" }) + if (four) listOf("نیما","سارا","رضا") else listOf("ربات")
    var last by remember(game) { mutableStateOf(game.lastPlay) }
    LaunchedEffect(game) {
        if (last!=null) {
            delay(KhajRules.LAST_PLAY_MILLIS.toLong())
            last=null
        }
    }
    var exit by remember { mutableStateOf(false) }
    BackHandler { if(game.winner!=null) onExit() else exit=true }
    DeskSystemBars()
    val refill = game.last!=null && game.hands.all { it.size==4 }
    var dealing by remember(game) { mutableStateOf(refill) }
    LaunchedEffect(game) {
        if (refill) {
            delay(KhajRules.dealMillis(game.stock.size).toLong())
            dealing=false
        }
    }
    LaunchedEffect(game, exit, model.reviewing, dealing) {
        if (!model.reviewing && !dealing && !exit && game.turn!=0 && game.winner==null) {
            delay(1250)
            val (card, take) = KhajRules.bot(game)
            model.play(card,take)
        }
    }
    val finalPlay = last
    if (model.reviewing && finalPlay==null) {
        KhajScore(game.view(),0,if(four) "حریف" else "ربات",Modifier.fillMaxSize().background(FeltInk).systemBarsPadding(),next=model::continuePlay)
    } else KhajDesk(finalPlay ?: game.view(), if (finalPlay!=null) emptyList() else game.hands[0], 0, game.turn, names,
        finalPlay==null && game.turn==0 && game.winner==null && !exit && !dealing, local=true, dealing=dealing,
        play=model::play)
    if (exit || game.winner!=null && last==null) {
        AlertDialog(onDismissRequest={if(exit) exit=false else onExit()},
            title={Text(when(game.winner) { 0 -> if(four) "تیم شما برد!" else "بردی!"; 1 -> if(four) "تیم حریف برد" else "ربات برد"; else -> "از بازی خارج می‌شی؟" })},
            text={
                if(game.winner!=null) Column(Modifier.verticalScroll(rememberScrollState())) {
                    ScoreRows(game.view(),0,if (four) "حریف" else "ربات")
                }
                else Text((if (four) "ما " else "تو ")+game.scores[0].toPersianDigits()+" · حریف "+game.scores[1].toPersianDigits())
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
    val side = me%2
    val other = 1-side
    val four = names.size==4
    val number=view.dealNumber.toPersianDigits()
    val dealLabel=if(view.stock==0) "دست آخر · $number از $number · بدون سور"
        else "دست $number از "+view.totalDeals.toPersianDigits()
    val desk = DeskState(
        game=CardGame.KHAJ,me=me,names=names,counts=view.counts,turn=turn,
        hand=remember(hand) { hand.sortedForHand().map(::DeskCard) },legal=hand.mapTo(mutableSetOf()) { it.id },
        enabled=enabled && choosing==null, khaj=view,
        leftScore="حریف "+view.scores[other].toPersianDigits(),
        rightScore=(if(four) "ما " else "تو ")+view.scores[side].toPersianDigits(),
        subtitle="دور "+view.round.toPersianDigits()+" · تا ۶۲ امتیاز",
        caption=if (four) "یار تو "+names[(me+2)%4]+" · "+dealLabel else dealLabel,
        bubbles=mapOf((if(four) (me+1)%4 else other) to ("سور "+view.surs[other].toPersianDigits())),
        status=when {
            view.counts.all { it==0 } -> "آخرین برگ"
            dealing -> dealLabel
            view.sur -> if((turn+names.size-1)%2 == side) "سور برای ما! ۵ امتیاز" else "حریف سور زد"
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
