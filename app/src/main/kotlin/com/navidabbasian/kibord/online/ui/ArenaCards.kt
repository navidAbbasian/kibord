package com.navidabbasian.kibord.online.ui

import androidx.compose.runtime.*
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.navidabbasian.kibord.games.hokm.engine.HokmPhase
import com.navidabbasian.kibord.games.hokm.engine.MordabadiRules
import com.navidabbasian.kibord.games.khaj.KhajDesk
import com.navidabbasian.kibord.games.khaj.KhajScore
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.uno.UnoHandAnim
import com.navidabbasian.kibord.games.uno.engine.UnoColor
import com.navidabbasian.kibord.games.uno.engine.UnoKind
import com.navidabbasian.kibord.games.uno.ui.ColorPickerDialog
import com.navidabbasian.kibord.protocol.*

internal val GameKind.cardTable get() = traditional || this==GameKind.UNO || this==GameKind.HOKM || this==GameKind.SHELEM || this==GameKind.KHAJ

/** The deployed protocol exposes typed cards plus public captions for seat and score information.
 * Only moves in the current snapshot can be submitted. Captions never authorize an action. */
internal class PublicTable(private val g:GameView) {
    private val scene=g.scene
    private val text=scene.text
    private val keys=scene.moves.map { it.key }
    val shelem=g.game==GameKind.SHELEM
    val phase=when {
        text.contains("خواباندن") || "undo" in keys -> DeskPhase.BURY
        text.contains("خواندن") || "pass" in keys -> DeskPhase.BID
        text.contains("انتخاب حکم") || keys.any { k->Suit.entries.any { it.name==k } } -> DeskPhase.TRUMP
        else -> DeskPhase.PLAY
    }
    val trump=Suit.entries.find { text.contains("حکم "+it.persian) }
    private fun after(tag:String)=text.substringAfter(tag,"").trimStart().takeWhile(Char::isDigit).toIntOrNull()
    val bid=after("تعهد")?:after("بیشترین پیشنهاد")
    val tricks=if(shelem) after("·  دست ") else null
    private fun pair(tag:String):List<Int> = text.substringAfter(tag,"").lineSequence().first().trim().split(" و ").mapNotNull { it.trim().toIntOrNull() }
    val scores=pair("امتیاز تیم‌ها")
    val won=pair("دست‌ها")
    fun count(i:Int):Int? {
        if(i==g.seat) return scene.cards.size
        if(phase==DeskPhase.TRUMP && !shelem) return if(i==g.turn) 5 else 0
        if(phase==DeskPhase.BURY && i==g.turn) return 16
        val n=if(shelem) 12-(tricks?:0) else 13-won.sum()
        return (n-if(trick.any{it.seat==i}) 1 else 0).coerceIn(0,17)
    }
    val trick=scene.played.mapIndexed { i,c ->
        val seat=scene.table.getOrNull(i)?.substringBefore(" ·")?.toIntOrNull()?.minus(1)
        val n=g.players.size.coerceAtLeast(1)
        Played(seat?.takeIf { it in g.players.indices }?:(g.turn-scene.played.size+i).mod(n),DeskCard(c))
    }
    val previous=if(scene.table.firstOrNull()=="دست قبل") scene.table.drop(1).mapNotNull { line ->
        val seat=line.substringBefore(" ·").toIntOrNull()?.minus(1)?.takeIf { it in g.players.indices }?:return@mapNotNull null
        val face=line.substringAfter("·").trim()
        val suit=Suit.entries.find { face.startsWith(it.symbol) }?:return@mapNotNull null
        val card=Card.parse(suit.name.first()+face.substringAfter(' '))?:return@mapNotNull null
        Played(seat,DeskCard(card))
    } else emptyList()
    val bubbles=if(phase==DeskPhase.BID) scene.table.mapIndexedNotNull { i,line->
        line.substringAfter("·","").trim().takeIf { it.isNotBlank() }?.let { i to it }
    }.toMap() else emptyMap()
}

internal val LocalSeatBacks = androidx.compose.runtime.compositionLocalOf { emptyList<String>() }
internal val LocalSeatFrames = androidx.compose.runtime.compositionLocalOf { emptyList<String>() }

@Composable
internal fun ArenaCardDesk(g:GameView,mayPlay:Boolean,modifier:Modifier,canVote:Boolean,play:(String,String)->Unit) {
    val seats=g.scene.hokm?.seats ?: g.players.indices.toList()
    val busy = remember(g.id) { mutableStateOf(false) }
    var displayed by remember(g.id) { mutableIntStateOf(g.appearanceSeat ?: g.turn) }
    val hold=g.breakMillis>0 || g.paused!=null || g.scene.fineTable?.ballot!=null
    val target = g.appearanceSeat ?: g.turn
    LaunchedEffect(g.id, target, hold, g.seq) {
        if (!hold && displayed != target) {
            // Deal and capture effects can wait for hand layout before adding flights.
            repeat(3) { withFrameNanos { } }
            snapshotFlow { busy.value }.first { !it }
            displayed = target
        }
    }
    val owner = g.players.getOrNull(displayed)
    CompositionLocalProvider(
        LocalDeskBusy provides busy,
        com.navidabbasian.kibord.core.cards.LocalFeltSkin provides owner?.felt.orEmpty(),
        com.navidabbasian.kibord.core.cards.LocalBackSkin provides owner?.back.orEmpty(),
        com.navidabbasian.kibord.core.cards.LocalMarks provides seats.map { com.navidabbasian.kibord.core.cards.trimTone(g.players[it].trim) },
        LocalSeatAvatars provides seats.map { g.players[it].avatar },
        LocalSeatBacks provides seats.map { g.players[it].back },
        LocalSeatFrames provides seats.map { g.players[it].frame }) {
        if(g.game.traditional) com.navidabbasian.kibord.hub.OnlineTraditional(
            g,mayPlay && g.scene.moves.isNotEmpty(),modifier,canVote
        ) { play(it,"") }
        else CardDeskContent(g,mayPlay,modifier,play)
    }
}

@Composable
private fun CardDeskContent(g:GameView,mayPlay:Boolean,modifier:Modifier,play:(String,String)->Unit) {
    val scene=g.scene
    val keys=scene.moves.map { it.key }
    val names=g.players.map { it.frame + it.name }
    if (scene.hasReport) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { CardReport(g) }
        return
    }
    scene.khaj?.let { view ->
        if (g.breakMillis>0 && view.points.size==2 && scene.transition.isEmpty()) {
            KhajScore(view,g.seat%2,if(names.size==4) "حریف" else names[1-g.seat],modifier,g.breakMillis)
            return
        }
        KhajDesk(view, scene.cards, g.seat, g.turn, names, mayPlay, modifier, dealing=g.breakMillis>0 && scene.transition.isEmpty()) { card, take ->
            play(card.id, take.joinToString(",") { it.id })
        }
        return
    }
    scene.hokm?.let { view ->
        OnlineHokmDesk(g,view,mayPlay,modifier) { play(it,"") }
        return
    }
    if(g.game==GameKind.UNO) {
        if(g.breakMillis>0 && scene.transition.isEmpty() && scene.unoScores.size==names.size) {
            Column(modifier.verticalScroll(rememberScrollState())) {
                DeskText("امتیازهای پایان دست "+(scene.unoRound-1).toPersianDigits(),20,FeltGold,Modifier.fillMaxWidth())
                names.forEachIndexed { index,name ->
                    DeskText(unoLine(name,scene,index),17,Modifier.fillMaxWidth())
                }
                DeskText("دست بعدی تا "+((g.breakMillis+999)/1000).toPersianDigits()+" ثانیهٔ دیگه",15,FeltMuted,Modifier.fillMaxWidth())
            }
            return
        }
        // Older servers can still emit a turn with no actual choice.
        val forcedPenalty = keys.singleOrNull() == "penaltyDraw"
        LaunchedEffect(g.id,g.seq,mayPlay) {
            if (mayPlay && "call" in keys) play("call","")
            else if (mayPlay && forcedPenalty) play("penaltyDraw","")
        }
        var wild by remember(g.seq) { mutableStateOf<Int?>(null) }
        val legal=keys.mapNotNull { k->k.substringBefore(':').toIntOrNull()?.toString() }.toSet()
        val draw=keys.find { it=="draw" || it=="penaltyDraw" && !forcedPenalty }
        val swaps=scene.moves.filter { it.key.startsWith("swap/") }
        val startColor=UnoColor.entries.any { it.name in keys }
        val color=UnoColor.entries.find { scene.text.contains("رنگ "+it.faName) }?:scene.top?.color
        val cards=remember(scene.colors,scene.hand) {
            scene.colors.mapIndexed { i,c->DeskCard(c,scene.hand.getOrNull(i)?.toPersianDigits()) }
        }
        // The server's legacy glyph encodes the seat step, not the physical direction on screen.
        val direction=if(scene.text.contains("↺")) -1 else 1
        val zero=scene.top?.takeIf { g.variant==GameVariant.SEVEN_ZERO && it.kind==UnoKind.NUMBER &&
            it.number==0 && g.breakMillis==0 }
        val desk=DeskState(
            game=CardGame.UNO,me=g.seat,pairedUno=g.variant==GameVariant.RELAY,twoSided=g.variant==GameVariant.ECLIPSE,turn=g.turn,names=names,
            counts=names.indices.map { i->scene.table.getOrNull(i)?.substringAfter("·")?.trim()?.substringBefore(" ")?.toIntOrNull() },
            hand=cards,top=scene.top?.let { DeskCard(it) },color=color,
            direction=direction,legal=legal,enabled=mayPlay && wild==null,penalty=scene.unoPenalty,
            handAnim=zero?.let { card -> UnoHandAnim(card.id,names.indices.map { it to (it+direction).mod(names.size) }) },
            draw=draw?.let { DeskAction(it,if(it!="draw") "قبول جریمه" else if(g.variant==GameVariant.DRAW_UNTIL) "تا جور بشه" else "کارت بکش") },
            actions=scene.moves.filter { it.key=="keep" }.map { DeskAction(it.key,it.label) },
            status=when {
                swaps.isNotEmpty() -> "دستت رو با یکی عوض کن"
                forcedPenalty -> "در حال پخش جریمه"
                scene.pendingDraw>0 && g.variant==GameVariant.MIXED_STACK -> scene.pendingDraw.toPersianDigits()+" جریمه · مثبت دو یا چهار بنداز یا قبول کن"
                scene.pendingDraw>0 && legal.isNotEmpty() -> scene.pendingDraw.toPersianDigits()+" جریمه · هم‌نوع بنداز یا قبول کن"
                "keep" in keys -> "کارت تازه رو بازی کن یا نگه دار"
                g.variant==GameVariant.RELAY -> "یار تو • "+names[(g.seat+2)%4]
                scene.ability.isNotEmpty() -> scene.ability
                else -> ""
            }
        )
        key(scene.unoRound) { CardDesk(desk,modifier) { key ->
            val card=scene.colors.find { it.id.toString()==key }
            if(card?.isWild==true) wild=card.id else play(key,"")
        } }
        if (mayPlay && swaps.isNotEmpty()) AlertDialog(
            onDismissRequest={},title={Text("با کی دست عوض می‌کنی؟")},
            text={
                Column {
                    swaps.forEach { move ->
                        val seat = requireNotNull(move.to)
                        Action(names[seat]) { play(move.key,"") }
                    }
                }
            },confirmButton={})
        if(mayPlay && (startColor||wild!=null)) ColorPickerDialog("انتخاب رنگ",onPick={ hue ->
            val key=if(startColor) hue.name else wild.toString()+":"+hue.name
            wild=null
            play(key,"")
        },onDismiss={wild=null},cancelable=!startColor)
        return
    }

    val p=remember(g.seq,scene) { PublicTable(g) }
    val ids=scene.cards.map { it.id }
    val stage=p.phase
    val mine=g.turn==g.seat
    val bury=stage==DeskPhase.BURY && mine
    var marked by remember(g.id,bury) { mutableStateOf(emptyList<String>()) }
    var sending by remember(g.id,bury) { mutableStateOf(false) }
    var sentAt by remember(g.id,bury) { mutableIntStateOf(-1) }
    val remaining=marked.filter { it in ids }
    val accepted=if(bury) (16-ids.size).coerceIn(0,4) else 0
    // Each discard is acknowledged as a distinct move. Don't resend on a timer tick or chat event.
    LaunchedEffect(sending,mayPlay,g.seq,remaining,keys) {
        if(!sending || !mayPlay || !bury || sentAt==g.seq) return@LaunchedEffect
        val next=remaining.firstOrNull()
        if(remaining.size+accepted==4 && next!=null && next in keys) {
            sentAt=g.seq
            play(next,"")
        } else sending=false
    }
    var declarer by rememberSaveable(g.id) { mutableIntStateOf(-1) }
    var previousHand by remember(g.id) { mutableStateOf(emptyList<String>()) }
    var bid by rememberSaveable(g.id) { mutableIntStateOf(0) }
    val side=g.seat%2
    LaunchedEffect(g.seq,stage) {
        if(stage==DeskPhase.BID) previousHand=ids
        if(stage==DeskPhase.BURY || stage==DeskPhase.TRUMP) declarer=g.turn
        if(stage==DeskPhase.BID) declarer=-1
        if(stage==DeskPhase.BID || stage==DeskPhase.PLAY) bid=p.bid?:0
        scene.shelem?.let {
            declarer=it.declarer ?: -1
            if (it.contract > 0) bid=it.contract
        }
    }
    val scores=if(p.shelem) scene.shelem?.live.orEmpty() else p.won
    val actions=when {
        stage==DeskPhase.BID && "pass" in keys -> listOf(DeskAction("pass","پاس"))
        bury && sending -> listOf(DeskAction("stop","توقف ثبت"))
        bury -> buildList {
            add(DeskAction("bury","خواباندن ۴ کارت"))
            if(accepted>0 && "undo" in keys) add(DeskAction("undo","برگشت"))
            else add(DeskAction("clear","پاک کردن"))
        }
        else -> emptyList()
    }
    val caption=when(stage) {
        DeskPhase.BID -> "مزایده"
        DeskPhase.TRUMP -> "انتخاب حکم"
        DeskPhase.BURY -> if(bid>0) "ویدو · تعهد "+bid.toPersianDigits() else "ویدو"
        else -> if(p.shelem) "تعهد "+when {
            declarer<0 -> ""
            declarer%2==side -> "ما "
            else -> "اونا "
        }+(p.bid?:bid).toPersianDigits() else "تا ۷ دست"
    }
    val desk=DeskState(
        game=if(p.shelem) CardGame.SHELEM else CardGame.HOKM,
        piles=scene.shelem?.tricks ?: p.won,
        names=names,me=g.seat,counts=names.indices.map(p::count),turn=g.turn,
        hand=remember(scene.cards,p.trump) { scene.cards.sortedForHand(p.trump).map(::DeskCard) },
        legal=if(sending) emptySet() else ids.intersect(keys.toSet()),enabled=mayPlay,phase=stage,
        trump=p.trump,caption=caption,
        subtitle=if (p.scores.size==2) "ما "+p.scores[side].toPersianDigits()+" · اونا "+
            p.scores[1-side].toPersianDigits()+" · تا "+g.goal.toPersianDigits() else "",
        rightScore="ما "+(scores.getOrNull(side)?.toPersianDigits()?:"–"),
        leftScore="اونا "+(scores.getOrNull(1-side)?.toPersianDigits()?:"–"),
        trick=p.trick,lastTrick=p.previous,dealer=declarer.takeIf { it>=0 },bubbles=p.bubbles,
        highBid=p.bid?.takeIf{it>0},bids=if(stage==DeskPhase.BID) keys.mapNotNull(String::toIntOrNull) else emptyList(),
        actions=actions,marked=remaining.toSet(),buried=accepted,
        fresh=if(bury && previousHand.size==12) ids.toSet()-previousHand.toSet() else emptySet(),
        status=when {
            !mine -> ""
            sending -> "در حال ثبت کارت‌ها"
            bury -> "۴ کارت رو انتخاب کن"
            stage==DeskPhase.TRUMP -> "حکم رو انتخاب کن"
            stage==DeskPhase.BID -> "چند می‌بندی؟"
            p.shelem && stage==DeskPhase.PLAY && p.trump==null -> "خال اولین کارتت حکم می‌شه"
            else -> ""
        }
    )
    CardDesk(desk,modifier) { key ->
        when {
            key=="stop" -> { sending=false;sentAt=-1 }
            key=="clear" -> marked=emptyList()
            key=="undo" -> { sending=false;marked=emptyList();play(key,"") }
            key=="bury" && remaining.size+accepted==4 -> {
                sending=true
            }
            bury && key in ids && !sending -> marked=when {
                key in remaining -> remaining-key
                remaining.size+accepted<4 -> remaining+key
                else -> remaining
            }
            !bury -> play(key,"")
        }
    }
}

@Composable
private fun OnlineHokmDesk(g: GameView, h: HokmView, mayPlay: Boolean, modifier: Modifier, play: (String)->Unit) {
    val me = h.seats.indexOf(g.seat)
    val seat = me.coerceAtLeast(0)
    val turn = h.seats.indexOf(g.turn)
    val names = h.seats.map { g.players[it].let { p -> p.frame + p.name } }
    val collect = h.phase == HokmPhase.COLLECTION && !h.giving
    val phase = when {
        h.draft != null -> DeskPhase.WAIT
        h.phase == HokmPhase.CHOOSE_TRUMP -> DeskPhase.TRUMP
        collect -> DeskPhase.WAIT
        else -> DeskPhase.PLAY
    }
    val triple = h.seats.size == 3
    val info = if (!triple) emptyMap() else h.seats.indices.associateWith { i ->
        "دست "+h.tricks[i].toPersianDigits()+" از "+h.quotas[i].toPersianDigits()+"\nبدهی "+h.debts[i].toPersianDigits()
    }
    val desk = DeskState(
        draft=h.draft,actions=if (me >= 0) draftActions(h.draft) else emptyList(),
        game=CardGame.HOKM, me=seat, names=names, counts=h.counts, turn=turn,
        piles=h.tricks,
        hand=remember(g.scene.cards,h.trump) { g.scene.cards.sortedForHand(h.trump).map(::DeskCard) },
        legal=g.scene.moves.mapTo(mutableSetOf()) { it.key }, enabled=mayPlay && me>=0, phase=phase,
        leftScore=if(triple) "" else "اونا "+h.tricks[1-seat%2].toPersianDigits(),
        rightScore=if(triple) "" else "ما "+h.tricks[seat%2].toPersianDigits(),
        caption=when {
            h.draft!=null -> "انتخاب برگ"
            triple -> "دست تو "+h.tricks[seat].toPersianDigits()+" از "+h.quotas[seat].toPersianDigits()
            g.players.size==3 -> "دوئل نهایی"
            phase==DeskPhase.TRUMP -> "انتخاب حکم"
            else -> "تا ۷ دست"
        },
        status=when {
            me < 0 -> "تماشای دوئل نهایی · "+names[seat]+" و "+names[1-seat]
            h.draft?.picked!=null -> g.scene.transition
            h.draft!=null && me==turn -> if (h.draft?.first == null) "از هر جفت یک برگ بردار" else "اگه ردش کنی دومی مال توئه"
            g.breakMillis>0 && h.trick.isNotEmpty() && g.scene.trickWinner!=null -> "دست برای "+g.players[requireNotNull(g.scene.trickWinner)].name
            h.giving && me==turn -> "از این خال نداری، یک کارت به طلبکار بده"
            h.phase==HokmPhase.COLLECTION -> "وصول طلب‌ها"
            phase==DeskPhase.TRUMP && me==turn -> "حکم رو انتخاب کن"
            else -> ""
        },
        dealer=h.hakem, trump=h.trump, bubbles=info,
        trick=h.trick.map { Played(it.seat,DeskCard(it.card)) },
        lastTrick=h.previous.map { Played(it.seat,DeskCard(it.card)) }
    )
    key(h.seats) {
        Box(modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
            CardDesk(desk,Modifier.fillMaxSize(),play)
            h.exchange?.let { fx ->
                SwapFlight(g.seq.toLong(),fx.collector,fx.debtor,me,names,fx.gave,fx.took)
            }
        }
    }
    if (collect && mayPlay && me==turn) {
        var open by remember(g.seq) { mutableStateOf(true) }
        if (open) AlertDialog(
            onDismissRequest={ open=false },
            title={ Text("وصول طلب · "+h.balances[me].toPersianDigits()) },
            text={
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    g.scene.moves.groupBy { it.from }.forEach { (debtor,choices) ->
                        val target = checkNotNull(debtor)
                        val credit = MordabadiRules.creditFrom(h.balances,me,target)
                        val limit = MordabadiRules.trumpDemandsLeft(credit)
                        Text("وصول از "+names[target]+" · "+credit.toPersianDigits()+" طلب",
                            style=MaterialTheme.typography.titleMedium)
                        if (limit > 0) {
                            Text("تا "+limit.toPersianDigits()+" بار می‌تونی از همین نفر حکم بخوای.")
                            if (g.scene.cards.none { it.suit==h.trump }) Text("برای گرفتن حکم، پایین‌ترین کارتت رو می‌دی.")
                        } else Text("برای حکم حداقل ۳ طلب از همین نفر لازمه.")
                        Wrap {
                            choices.forEach { choice ->
                                val label = if(choice.key.endsWith("/"+h.trump?.name)) "حکم "+choice.label+" · ۱ طلب" else choice.label
                                Small(label, true) { play(choice.key) }
                            }
                        }
                    }
                }
            },
            confirmButton={ TextButton(onClick={open=false}) { Text("دیدن دستم") } }
        ) else AlertDialog(
            onDismissRequest={open=true}, title={Text("کارت‌های تو")},
            text={Column(Modifier.verticalScroll(rememberScrollState())) { HandGrid(g.scene.cards.sortedForHand(h.trump)) }},
            confirmButton={TextButton(onClick={open=true}) { Text("انتخاب خال") }}
        )
    }
}

internal val Scene.hasReport get() = hokmReport != null || !shelem?.history.isNullOrEmpty()

@Composable
internal fun CardReport(g: GameView) {
    val names=g.players.map { it.frame + it.name }
    g.scene.hokmReport?.let { HokmScores(it,names,g.seat) }
    g.scene.shelem?.let { ShelemReport(it.history,g.seat,names,g.goal) }
}

internal fun unoLine(name: String, scene: Scene, index: Int): String {
    val gain=scene.unoGain.getOrNull(index)?.let { " · این دست +"+it.toPersianDigits() }.orEmpty()
    return name+gain+" · مجموع "+scene.unoScores[index].toPersianDigits()
}
