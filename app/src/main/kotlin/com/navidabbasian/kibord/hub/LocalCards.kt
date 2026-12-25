package com.navidabbasian.kibord.hub

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.protocol.GameView
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.coroutines.delay

@Composable
internal fun LocalCards(seven:Boolean, leave:()->Unit) {
    val choice=LocalPlayChoice.current
    val bots=choice.mode==PlayMode.BOT
    val id=if(seven) "haft" else "jarime"
    var count by remember { mutableIntStateOf(choice.count.takeIf { it>0 } ?: 4) }
    var fine by remember { mutableIntStateOf(1) }
    var decks by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    fun exit() { if(round==0) leave() else confirm=true }
    BackHandler { exit() }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("بازی رو ترک می‌کنی؟")},
        confirmButton={TextButton(onClick=leave){Text("خروج")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("ادامه")}})
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=14.dp)
        .verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(playCatalog.first { it.id==id }.title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
            TextButton(onClick=::exit) { Text("خروج") }
        }
        if(round==0) {
            Poster(playCatalog.first { it.id==id },Modifier.fillMaxWidth().aspectRatio(2f))
            Row(verticalAlignment=Alignment.CenterVertically) {
                OutlinedButton(onClick={count--},enabled=count>2){Text("−")}
                Text(("  $count نفر  ").toPersianDigits(),style=MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick={count++},enabled=count<(if(seven) 6 else 10)){Text("+")}
            }
            if(!seven) {
                Text("تعداد بسته‌های ورق")
                Segments(listOf("خودکار","۱","۲","۳","۴"),decks){decks=it}
                Text("جریمه از هر نفر • آخرین کارت محفوظ می‌مونه")
                Segments(listOf("۱ کارت","۲ کارت","۳ کارت"),fine-1){fine=it+1}
            }
            Button(onClick={round++},modifier=Modifier.fillMaxWidth()) { Text(if(bots) "بازی با ربات" else "شروع روی همین گوشی") }
            gameGuides.first { it.gameId==id }.steps.forEach { (title,text) ->
                Text(title,fontWeight=FontWeight.Bold)
                Text(text)
            }
        } else key(round) {
            val a=remember { if(seven) WickedSeven(count) else null }
            val b=remember { if(!seven) PenaltyTable(count,if(decks==0) (count+3)/4 else decks,fine) else null }
            var tick by remember { mutableIntStateOf(0) }
            var covered by remember { mutableStateOf(!bots && seven) }
            val turn=a?.turn ?: b!!.turn
            val winner=a?.winner ?: b?.winner
            val bot=bots && turn!=0
            fun update() {
                covered=!bots && seven && turn!=a?.turn
                tick++
            }
            val revision=tick
            LaunchedEffect(revision) {
                if(bot && winner==null) {
                    delay(850)
                    if(a!=null) a.auto() else b!!.auto()
                    update()
                }
            }
            if(winner!=null) {
                Text(if(winner<0) "مساوی" else "برنده • نفر ${winner+1}".toPersianDigits(),
                    style=MaterialTheme.typography.headlineMedium)
                Text((a?.event ?: b!!.event).toPersianDigits())
                if(b!=null) b.penalties.forEachIndexed { index,total ->
                    Text("نفر ${index+1}  •  $total جریمه".toPersianDigits())
                }
                Button(onClick={round++}) { Text("دوباره") }
                TextButton(onClick={round=0}) { Text("تغییر نفرات") }
            } else if(covered) {
                DeskBack(86.dp)
                Text("گوشی رو بده به نفر ${turn+1}".toPersianDigits())
                Button(onClick={covered=false}) { Text("نمایش دستم") }
            } else {
                Text(("نوبت نفر ${turn+1}" + if(bot) " • ربات" else "").toPersianDigits(),
                    style=MaterialTheme.typography.titleMedium)
                Text((a?.event ?: b!!.event).toPersianDigits())
                key(revision) {
                    if(a!=null) SevenHand(a.face(turn),!bot) { a.perform(it); update() }
                    else PenaltyBoard(b!!.face(),!bot) { b.perform(it); update() }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun OnlineTraditional(g:GameView,active:Boolean,modifier:Modifier,play:(String)->Unit) {
    val names=g.players.map { it.name }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(g.scene.text.toPersianDigits())
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            names.forEachIndexed { i,name ->
                Text(("${i+1} • "+name+if(g.seat==i) " (تو)" else "").toPersianDigits(),
                    color=if(i==g.turn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
        key(g.id,g.seq) {
            g.scene.seven?.let { SevenHand(it,active,names,play) }
            g.scene.fineTable?.let { PenaltyBoard(it,active,g.seat,play) }
        }
    }
}

@Composable
private fun SevenHand(game:SevenFace, active:Boolean, names:List<String> = emptyList(), play:(String)->Unit) {
    var selected by remember { mutableStateOf<Card?>(null) }
    var giving by remember { mutableStateOf(false) }
    var gift by remember { mutableStateOf<Card?>(null) }
    val hand=game.hand
    val chosen=selected
    Row(Modifier.fillMaxWidth().background(Color(0xff10534c),RoundedCornerShape(54.dp)).padding(24.dp),
        horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
        DeskBack(62.dp)
        DeskFace(DeskCard(game.top),72.dp)
        Text(game.suit.symbol + if(game.step==1) " ↻" else " ↺",color=Color.White,
            style=MaterialTheme.typography.headlineMedium)
    }
    if(!active && names.isEmpty()) return
    if(!active) Text("دست تو") else
    if(game.legal.isEmpty()) {
        Button(onClick={play("draw")}) {
            Text("کشیدن ${game.debt.coerceAtLeast(1)} کارت".toPersianDigits())
        }
    } else if(giving && chosen!=null) {
        Text(if(gift==null) "کارت هدیه رو انتخاب کن" else "هدیه رو به کی می‌دی؟")
        if(gift!=null) Row(Modifier.horizontalScroll(rememberScrollState())) {
            (0 until game.seats).filter { it!=game.turn }.forEach { i ->
                TextButton(onClick={play("${chosen.id}:$i:${gift!!.id}")}) { Text(names.getOrNull(i) ?: "نفر ${i+1}".toPersianDigits()) }
            }
        }
        TextButton(onClick={giving=false; gift=null}) { Text("انصراف") }
    } else if(chosen?.rank==Rank.JACK) {
        Row { Suit.entries.forEach { suit ->
            TextButton(onClick={play("${chosen.id}:${suit.name}")}) { Text(suit.symbol+" "+suit.persian) }
        } }
    } else Text("لمس اول انتخاب، لمس دوم بازی")
    hand.sorted().chunked(5).forEach { row ->
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            row.forEach { card ->
                val enabled=active && (if(giving) card!=selected else card in game.legal)
                val offset by androidx.compose.animation.core.animateDpAsState(
                    if(card==selected || card==gift) (-8).dp else 0.dp,label="selection")
                DeskFace(DeskCard(card),50.dp,Modifier.offset { androidx.compose.ui.unit.IntOffset(0,offset.roundToPx()) }.clickable(enabled=enabled) {
                    when {
                        giving -> gift=card
                        selected!=card -> selected=card
                        card.rank==Rank.TWO && hand.size>1 -> giving=true
                        card.rank!=Rank.JACK -> { play(card.id) }
                    }
                },raised=card==selected || card==gift,marked=enabled)
            }
        }
    }
}

@Composable
private fun PenaltyBoard(game:PenaltyFace, active:Boolean, me:Int=game.turn, play:(String)->Unit) {
    val card=game.drawn
    val enabled=active && card!=null
    Column(Modifier.fillMaxWidth().background(Color(0xff10534c),RoundedCornerShape(24.dp)).padding(8.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Text("وسط میز • آس تا شاه",color=Color.White)
        game.center.indices.chunked(4).forEach { row ->
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    val level=game.center[index]
                    val suit=Suit.entries[index%4]
                    Box(Modifier.padding(2.dp).size(48.dp,68.dp).border(1.dp,Color.White.copy(.5f),RoundedCornerShape(6.dp))
                        .clickable(enabled=enabled){play((-1-index).toString())}, contentAlignment=Alignment.Center) {
                        if(level==0) Text("A"+suit.symbol,color=Color.White)
                        else DeskFace(DeskCard(Card(suit,if(level==1) Rank.ACE else Rank.entries[level-2])),46.dp)
                    }
                }
            }
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        if(card==null) {
            DeskBack(54.dp)
            Button(onClick={play("draw")},enabled=active) { Text("کارت بکش") }
        } else {
            var show by remember { mutableStateOf(false) }
            LaunchedEffect(Unit){show=true}
            Box(Modifier.size(60.dp,86.dp)){
                androidx.compose.animation.AnimatedVisibility(show,enter=fadeIn()+slideInHorizontally(tween(250)) { it }) {
                    DeskFace(DeskCard(card),58.dp)
                }
            }
            Text(if(active) "مقصد رو لمس کن" else "در حال انتخاب مقصد")
        }
    }
    game.shown.indices.chunked(5).forEach { row ->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            row.forEach { seat ->
                Column(Modifier.background(if(seat==game.turn) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(10.dp))
                    .clickable(enabled=enabled){play(seat.toString())}.padding(4.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Text((if(seat==me) "خودم" else "نفر ${seat+1}").toPersianDigits())
                    val top=game.shown[seat]
                    if(top==null) DeskBack(42.dp) else DeskFace(DeskCard(top),42.dp)
                }
            }
        }
    }
}
