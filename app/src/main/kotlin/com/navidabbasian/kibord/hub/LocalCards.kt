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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.protocol.GameView
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import com.navidabbasian.kibord.core.session.*
import kotlinx.serialization.json.Json

@kotlinx.serialization.Serializable
private data class LocalDeal(val bots:Boolean,val seven:WickedSeven?,val penalty:PenaltyTable?)
private val dealFormat=Json { encodeDefaults=true;ignoreUnknownKeys=true }

@Composable
internal fun LocalCards(seven:Boolean, leave:()->Unit) {
    val choice=LocalPlayChoice.current
    val id=if(seven) "haft" else "jarime"
    val app=LocalContext.current.applicationContext
    var saved by remember(id) { mutableStateOf(if(LocalTable.consume(id))runCatching {
        dealFormat.decodeFromString(LocalDeal.serializer(),requireNotNull(SessionStore.load(app,"session_$id")))
    }.getOrNull() else null) }
    val bots=remember(id){saved?.bots ?: (choice.mode==PlayMode.BOT)}
    var count by remember { mutableIntStateOf(saved?.seven?.seats ?: saved?.penalty?.seats ?: choice.count.takeIf { it>0 } ?: 4) }
    var fine by remember { mutableIntStateOf(saved?.penalty?.fine ?: 1) }
    var decks by remember { mutableIntStateOf(saved?.penalty?.decks ?: 0) }
    var round by remember { mutableIntStateOf(if(saved==null)0 else 1) }
    var confirm by remember { mutableStateOf(false) }
    fun exit() { if(round==0) leave() else confirm=true }
    BackHandler { exit() }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("بازی رو ترک می‌کنی؟")},
        confirmButton={TextButton(onClick=leave){Text("خروج")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("ادامه")}})
    val playing=round!=0
    if(playing) DeskSystemBars()
    val base=if(playing) Modifier.background(FeltInk) else Modifier.verticalScroll(rememberScrollState()).padding(horizontal=14.dp)
    Column(Modifier.fillMaxSize().then(base).safeDrawingPadding(),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(if(playing) 0.dp else 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
            val title=playCatalog.first { it.id==id }.title
            if(playing) DeskText(title,19,Modifier.weight(1f))
            else Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
            TextButton(onClick=::exit) { Text("خروج",color=if(playing) FeltGold else MaterialTheme.colorScheme.primary) }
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
            Button(onClick={saved=null;round++},modifier=Modifier.fillMaxWidth()) { Text(if(bots) "بازی با ربات" else "شروع روی همین گوشی") }
            gameGuides.first { it.gameId==id }.steps.forEach { (title,text) ->
                Text(title,fontWeight=FontWeight.Bold)
                Text(text)
            }
        } else key(round) {
            val a=remember { if(seven) saved?.seven ?: WickedSeven(count) else null }
            val b=remember { if(!seven) saved?.penalty ?: PenaltyTable(count,if(decks==0) (count+3)/4 else decks,fine) else null }
            var tick by remember { mutableIntStateOf(0) }
            val received=remember { List(count) { mutableSetOf<String>() } }
            var covered by remember { mutableStateOf(!bots && seven) }
            val turn=a?.turn ?: b!!.turn
            val winner=a?.winner ?: b?.winner
            val bot=bots && turn!=0
            var review by remember { mutableStateOf(false) }
            var paying by remember { mutableStateOf<Int?>(null) }
            val outstanding=a?.debt ?: 0
            var locked by remember { mutableStateOf(b?.placed==true && b.ballot==null) }
            fun update() {
                review=false
                paying=turn.takeIf { outstanding>0 && a?.debt==0 }
                locked=(b?.pauseMs ?: 0)>0 || a?.transfer!=null || paying!=null
                if(a!=null) {
                    received[turn].clear()
                    a.transfer?.let { gift -> gift.card?.let { received[gift.to].add(it.id) } }
                }
                covered=!bots && seven && !locked && turn!=a?.turn
                tick++
            }
            val revision=tick
            LaunchedEffect(tick) {
                val data=dealFormat.encodeToString(LocalDeal.serializer(),LocalDeal(bots,a,b))
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    SessionStore.save(app,"session_$id",data)
                }
            }
            LaunchedEffect(revision) {
                if(locked && a!=null) {
                    delay(1750)
                    locked=false
                    covered=!bots && winner==null
                } else if(locked) {
                    val duration=b!!.pauseMs.toLong()
                    if(b.placed && b.motion?.to!=null && duration>=3000) {
                        delay(1000)
                        review=true
                        delay(duration-1000)
                    } else delay(duration)
                    locked=false
                    if(b.placed && b.ballot==null) {
                        b.finishTurn()
                        update()
                        return@LaunchedEffect
                    }
                }
                if(bot && winner==null && b?.ballot==null) {
                    delay(if(b==null) 850L else 1800L)
                    if(a!=null) a.auto() else b!!.auto()
                    update()
                }
            }
            CompositionLocalProvider(LocalContentColor provides FeltCream) {
                if(winner!=null && !locked) {
                    Column(Modifier.verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(if(winner<0) "مساوی" else "برنده • نفر ${winner+1}".toPersianDigits(),
                            style=MaterialTheme.typography.headlineMedium)
                        Text((a?.event ?: b!!.event).toPersianDigits())
                        if(b!=null) b.penalties.forEachIndexed { index,total ->
                            Text("نفر ${index+1}  •  $total جریمه".toPersianDigits())
                        }
                        Button(onClick={saved=null;round++}) { Text("دوباره") }
                        TextButton(onClick={round=0}) { Text("تغییر نفرات") }
                    }
                } else if(covered) {
                    Spacer(Modifier.weight(1f))
                    DeskBack(86.dp)
                    Text("گوشی رو بده به نفر ${turn+1}".toPersianDigits())
                    Button(onClick={covered=false}) { Text("نمایش دستم") }
                } else {
                    val names=List(count) { "نفر ${it+1}".toPersianDigits() }
                    val me=if(bots || b!=null) 0 else if(locked) a?.transfer?.from ?: paying ?: turn else turn
                    DeskText((a?.event ?: b!!.event).toPersianDigits(),13,FeltMuted,Modifier.padding(horizontal=10.dp),lines=2)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if(a!=null) SevenHand(a.face(me),!bot && !locked,names,me,received[me].toSet()) {
                            if(!locked && revision==tick) { a.perform(it); update() }
                        }
                        else {
                            val table=checkNotNull(b)
                            PenaltyBoard(table.face(),!bot && !locked && table.ballot==null,names,me,
                                socialEnabled=!locked || review,shared=!bots,social={ seat,key ->
                                    if((!locked || review) && tick==revision) {
                                        table.social(seat,key,if(bots) (1 until count).toSet() else emptySet())
                                        update()
                                    }
                                }) { key ->
                                if(!locked && tick==revision) { table.perform(key); update() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnlineTraditional(g:GameView,active:Boolean,modifier:Modifier,socialEnabled:Boolean,play:(String)->Unit) {
    val names=g.players.map { it.frame + it.name }
    key(g.id) {
        Box(modifier.fillMaxWidth()) {
            g.scene.seven?.let { SevenHand(it,active,names,g.seat,play=play) }
            g.scene.fineTable?.let { PenaltyBoard(it,active,names,g.seat,
                socialEnabled=socialEnabled,social={ _,key -> play(key) },play=play) }
        }
    }
}

@Composable
private fun SevenHand(game:SevenFace, active:Boolean, names:List<String>, me:Int, received:Set<String> = emptySet(), play:(String)->Unit) {
    var pending by remember(game,active) { mutableStateOf<Card?>(null) }
    val draw=active && game.legal.isEmpty()
    val forced=draw && game.debt>0
    val currentPlay by rememberUpdatedState(play)
    LaunchedEffect(forced,game.top,game.turn,game.debt) {
        if(forced) {
            delay(950)
            currentPlay("draw")
        }
    }
    var previous by remember(me) { mutableStateOf(game) }
    var payment by remember(me) { mutableStateOf("") }
    LaunchedEffect(game.turn,game.top,game.debt) {
        val old=previous
        previous=game
        payment=""
        if(old.debt>0 && game.debt==0) {
            payment=(names[old.turn]+" • ${old.debt} کارت جریمه و سوختن نوبت").toPersianDigits()
            delay(1900)
            payment=""
        }
    }
    val state=DeskState(
        game=CardGame.UNO, me=me, names=names, counts=List(names.size){null}, turn=game.turn,
        hand=game.hand.sorted().map { DeskCard(it) }, legal=game.legal.map { it.id }.toSet(),
        gift=game.gift, fresh=received+listOfNotNull(game.gift?.takeIf { it.to==me }?.card?.id),
        enabled=active && !forced, sevenDebt=game.debt,
        status=when {
            forced -> "هفت نداری • ${game.debt} کارت جریمه".toPersianDigits()
            active && game.debt>0 -> "فقط هفت • جریمهٔ بعدی ${game.debt+2} کارت".toPersianDigits()
            else -> payment
        }, top=DeskCard(game.top), sevenSuit=game.suit, direction=game.step,
        draw=if(draw && !forced) DeskAction("draw","بکش ×${game.debt.coerceAtLeast(1)}".toPersianDigits()) else null,
        caption=when {
            game.debt>0 -> "جریمه ${game.debt}".toPersianDigits()
            game.gift!=null -> game.gift!!.let { names[it.from]+" به "+names[it.to]+" هدیه داد" }
            received.isNotEmpty() -> "نقطهٔ طلایی · کارت هدیه"
            else -> ""
        }
    )
    CardDesk(state,Modifier.fillMaxSize()) { key ->
        val card=game.legal.find { it.id==key }
        if(card?.rank==Rank.JACK || card?.rank==Rank.TWO && game.hand.size>1) pending=card
        else play(key)
    }
    pending?.let { chosen ->
        var gift by remember(chosen) { mutableStateOf<Card?>(null) }
        val jack=chosen.rank==Rank.JACK
        fun submit(value:String) { pending=null; play(value) }
        AlertDialog(onDismissRequest={pending=null},containerColor=FeltInk,titleContentColor=FeltCream,
            title={Text(if(jack) "خال بعدی" else if(gift==null) "کارت هدیه رو انتخاب کن" else "هدیه رو به کی می‌دی؟")},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    when {
                        jack -> Suit.entries.forEach { suit ->
                            DeskButton(suit.symbol+"  "+suit.persian,Modifier.fillMaxWidth()) { submit("${chosen.id}:${suit.name}") }
                        }
                        gift==null -> game.hand.sorted().filter { it!=chosen }.chunked(4).forEach { group ->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                                group.forEach { card -> DeskFace(DeskCard(card),48.dp,Modifier.clickable { gift=card }) }
                            }
                        }
                        else -> {
                            DeskFace(DeskCard(checkNotNull(gift)),54.dp,Modifier.align(Alignment.CenterHorizontally))
                            names.indices.filter { it!=me }.forEach { i ->
                                DeskButton(names[i],Modifier.fillMaxWidth()) { submit("${chosen.id}:$i:${gift!!.id}") }
                            }
                        }
                    }
                }
            },confirmButton={TextButton(onClick={pending=null}){Text("انصراف",color=FeltGold)}})
    }
}

internal fun penaltySlots(count:Int) = List(count/Suit.entries.size) { deck ->
    Suit.entries.map { suit -> deck*Suit.entries.size+suit.ordinal }
}
