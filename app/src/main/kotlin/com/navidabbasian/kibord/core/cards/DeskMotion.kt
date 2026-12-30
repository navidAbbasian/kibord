package com.navidabbasian.kibord.core.cards

import androidx.compose.animation.core.*
import com.navidabbasian.kibord.games.uno.engine.UnoPenalty
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.navidabbasian.kibord.games.uno.UnoHandAnim
import com.navidabbasian.kibord.games.uno.engine.UnoColor
import com.navidabbasian.kibord.games.khaj.KhajView
import kotlinx.coroutines.delay
import kotlin.math.*

// Shared by the regular desk and the penalty board. Observe only the
// moving/idle boundary, never each animation frame in the parent.
internal val LocalDeskBusy = compositionLocalOf<MutableState<Boolean>?> { null }

@Composable
internal fun TrackDeskMotion(moving: Boolean) {
    val busy = LocalDeskBusy.current ?: return
    DisposableEffect(busy, moving) {
        busy.value = moving
        onDispose { busy.value = false }
    }
}

internal enum class CardGame(val title:String) { UNO("اونو"), HOKM("حکم"), SHELEM("شلم"), KHAJ("۷ خاج (۴ برگ)") }
internal enum class DeskPhase { PLAY, TRUMP, BID, BURY, WAIT }
internal data class Played(val seat:Int, val card:DeskCard)
internal data class DeskAction(val key:String, val title:String)
internal data class DeskState(
    val game:CardGame,
    val me:Int,
    val names:List<String>,
    val counts:List<Int?>,
    val turn:Int,
    val hand:List<DeskCard>,
    val legal:Set<String>,
    val enabled:Boolean,
    val phase:DeskPhase=DeskPhase.PLAY,
    val status:String="",
    val subtitle:String="",
    val caption:String="",
    val leftScore:String="",
    val rightScore:String="",
    val dealer:Int?=null,
    val bubbles:Map<Int,String> = emptyMap(),
    val trump:Suit?=null,
    val trick:List<Played> = emptyList(),
    val lastTrick:List<Played> = emptyList(),
    val draft:com.navidabbasian.kibord.protocol.DraftView?=null,
    val top:DeskCard?=null,
    val color:UnoColor?=null,
    val direction:Int=1,
    val handAnim:UnoHandAnim?=null,
    val penalty:UnoPenalty?=null,
    val draw:DeskAction?=null,
    val actions:List<DeskAction> = emptyList(),
    val bids:List<Int> = emptyList(),
    val highBid:Int?=null,
    val marked:Set<String> = emptySet(),
    val fresh:Set<String> = emptySet(),
    val buried:Int=0,
    val note:String?=null,
    val khaj: KhajView? = null,
    val piles: List<Int> = emptyList(),
    val pairedUno:Boolean=false,
    val twoSided:Boolean=false,
    val sevenSuit:Suit?=null,
    val sevenDebt:Int=0,
    val gift:SevenGift?=null,
) {
    val uno get() = game==CardGame.UNO
    val isBlue get() = game==CardGame.SHELEM
    val team get() = (!uno || pairedUno) && names.size==4
    // Seat order is bottom → right → top → left. The table always uses physical LTR coordinates.
    val clockwise get() = direction < 0

    fun side(seat:Int):Int {
        val n=names.size.coerceAtLeast(1)
        val delta=(seat-me).mod(n)
        return when {
            delta==0 -> 0
            n==2 -> 2
            n>4 -> when(delta) { 1 -> 1; n-1 -> 3; else -> 2 }
            n==3 && delta==2 -> 3
            else -> delta
        }
    }
}

internal class Flight(
    val card:DeskCard?, val from:Offset, val to:Offset, val startWidth:Dp, val endWidth:Dp,
    val flip:Boolean=false, val wait:Int=0, val duration:Int=335,
    val startAngle:Float=0f, val endAngle:Float=0f,
    val hideKey:String?=null,
)
internal class DeskMotion {
    var origin=Offset.Zero
    var deck=Offset.Zero
    var middle=Rect.Zero
    var discard=Offset.Zero
    val chairs=mutableMapOf<Int,Offset>()
    val slots=mutableMapOf<Int,Offset>()
    val locations=mutableMapOf<String,Offset>()
    var handWidth=52.dp
    var tableWidth=54.dp
    var drag by mutableStateOf<DeskCard?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var pointer by mutableStateOf(Offset.Zero)
    var release:Pair<String,Offset>?=null
    val floor = mutableMapOf<String,Offset>()
    val flights=mutableStateListOf<Flight>()
    private val hiddenKeys by derivedStateOf { flights.mapNotNullTo(hashSetOf()) { it.hideKey } }
    fun covered(key: String) = drag?.key == key || key in hiddenKeys
    fun inFlight(key: String) = key in hiddenKeys
    val drop get()=middle.inflate(middle.width*.1f).contains(pointer)
    fun anchor(seat:Int)=chairs[seat]?:middle.center
    fun deal(d:DeskState,delayMs:Int=0) {
        if(middle==Rect.Zero) return
        val source=if(d.uno) deck else middle.center
        val extra = d.penalty?.takeIf { it.seat == d.me }?.count ?: 0
        d.hand.dropLast(extra).forEachIndexed { index,c ->
            val to=locations[c.key]?:return@forEachIndexed
            flights+=Flight(c,source,to,tableWidth,handWidth,flip=true,wait=delayMs+index*44,duration=310,hideKey=c.key)
        }
        d.names.indices.filter { it!=d.me && (d.counts.getOrNull(it)?:0)>0 }.forEach { seat ->
            repeat(3) { i ->
                flights+=Flight(null,source,anchor(seat),tableWidth,22.dp,wait=delayMs+i*130+seat*31,duration=290)
            }
        }
    }
    fun dealPenalty(d: DeskState, hit: UnoPenalty) {
        val mine = hit.seat == d.me
        val received = if (mine) d.hand.takeLast(hit.count) else emptyList()
        repeat(hit.count) { i ->
            val card = received.getOrNull(i)
            val target = card?.let { locations[it.key] } ?: anchor(hit.seat)
            flights += Flight(card, deck, target, tableWidth, if (mine) handWidth else 26.dp,
                flip = mine, wait = hit.firstCardDelay + i * hit.staggerMillis, duration = 530,
                startAngle = -8f, endAngle = if (mine) 0f else 10f, hideKey = card?.key)
        }
    }

    fun arrive(p:Played,d:DeskState,wait:Int=0) {
        val self=p.seat==d.me
        val released=release?.takeIf { self && it.first==p.card.key }?.second
        val from=released ?: if(self) locations[p.card.key]?:anchor(p.seat) else anchor(p.seat)
        val to=when {
            d.uno -> discard
            d.khaj!=null -> floor[p.card.key] ?: middle.center
            else -> slots[p.seat]?:middle.center
        }
        if(self) { release=null; flights.removeAll { it.hideKey==p.card.key } }
        flights+=Flight(p.card,from,to,if(self) handWidth else 26.dp,tableWidth,flip=!self,wait=wait,
            duration=if(released!=null) 175 else 310,endAngle=if(d.uno) -4f else slotAngle(d.side(p.seat)),hideKey=p.card.key)
    }
    fun update(old:DeskState,d:DeskState) {
        if(old.me!=d.me || old.names.size!=d.names.size || middle==Rect.Zero) return
        if (d.khaj != null) {
            if (old.khaj==d.khaj) return
            val view = d.khaj
            view.last?.let { card ->
                arrive(Played(old.turn,DeskCard(card)),d)
                if (view.taken.isNotEmpty()) {
                    (view.taken + card).forEachIndexed { index,c ->
                        flights+=Flight(DeskCard(c),floor[c.id]?:middle.center,anchor(old.turn),
                            tableWidth,22.dp,wait=345+index*25,duration=310)
                    }
                }
            }
            floor.keys.retainAll(view.table.map { it.id }.toSet())
            if (view.counts.all { it==4 }) deal(d, if (view.taken.isEmpty()) 450 else 790)
            return
        } else if (d.uno) {
            if(d.top!=null && d.top!=old.top && old.top!=null) {
                val seat=if (old.hand.any { it.key==d.top.key }) d.me else old.turn
                arrive(Played(seat,d.top),d)
            }
            if (d.penalty != null) {
                if (old.penalty != d.penalty || d.top != old.top) dealPenalty(d,d.penalty)
                return
            }
            if(old.sevenDebt>0 && d.sevenDebt==0 && old.turn!=d.me) {
                repeat(old.sevenDebt) { index ->
                    flights+=Flight(null,deck,anchor(old.turn),tableWidth,28.dp,
                        wait=index*115,duration=510,endAngle=8f)
                }
                return
            }
            val gift=d.gift
            if(gift!=null && gift.id!=old.gift?.id) {
                val face=gift.card?.takeIf { d.me==gift.from || d.me==gift.to }?.let { DeskCard(it) }
                val destination=if(d.me==gift.to) locations[face?.key] ?: anchor(gift.to) else anchor(gift.to)
                flights+=Flight(face,anchor(gift.from),destination,46.dp,
                    if(d.me==gift.to) handWidth else 46.dp,wait=360,duration=990,
                    hideKey=face?.key)
                return
            }
            val transfer = d.handAnim
            if (transfer != null && transfer.id != old.handAnim?.id) {
                // A passing hand comes from another chair, never from the draw pile.
                for ((from,to) in transfer.moves) {
                    flights += Flight(null,anchor(from),anchor(to),36.dp,36.dp,
                        wait=if (old.top!=d.top) 230 else 0,duration=570)
                }
                return
            }
            d.counts.forEachIndexed { seat,count ->
                if(seat!=d.me && count!=null) repeat((count-(old.counts.getOrNull(seat)?:count)).coerceIn(0,4)) {
                    flights+=Flight(null,deck,anchor(seat),tableWidth,24.dp,wait=it*55)
                }
            }
        } else {
            // A server snapshot can already contain the next lead when the fourth card arrives.
            val complete=when {
                old.trick.size==d.names.size && d.trick!=old.trick -> old.trick
                d.lastTrick.size==d.names.size && d.lastTrick!=old.lastTrick && old.trick.isNotEmpty() -> d.lastTrick
                else -> emptyList()
            }
            val late=complete.filterNot { it in old.trick }
            late.forEach { arrive(it,d) }
            if(complete.isNotEmpty()) {
                val winning=trickWinnerIndex(complete.mapNotNull { Card.parse(it.card.key) },old.trump)
                val to=anchor(complete[winning].seat)
                complete.forEachIndexed { index,p ->
                    val delay=if(late.isEmpty()) 0 else 495
                    flights+=Flight(p.card,slots[p.seat]?:middle.center,to,tableWidth,27.dp,wait=delay,duration=330,
                        startAngle=slotAngle(d.side(p.seat)),endAngle=index*6f-9f)
                }
            }
            d.trick.filterNot { it in old.trick }.forEach { arrive(it,d,if(complete.isNotEmpty()) 400 else 0) }
        }
        val added=if (old.hand == d.hand) emptyList() else {
            val previous=old.hand.mapTo(hashSetOf()) { it.key }
            d.hand.filterNot { it.key in previous }
        }
        if (old.draft != null && old.draft.picked == null && d.counts != old.counts) {
            val picker = old.turn
            val mine = picker == d.me
            val card = if (mine) added.singleOrNull() else null
            val start = middle.center
            flights += Flight(null,start,start + Offset(middle.width*.68f,0f),tableWidth,20.dp,endAngle=28f,duration=360)
            flights += Flight(card,start,card?.let { locations[it.key] } ?: anchor(picker),
                tableWidth,if (mine) handWidth else 26.dp,flip=mine,wait=170,duration=570,hideKey=card?.key)
        } else if (added.isNotEmpty() && (d.uno || old.phase==DeskPhase.TRUMP || d.phase==DeskPhase.BURY)) {
            added.takeLast(12).forEachIndexed { i,c ->
                flights+=Flight(c,if(d.uno) deck else middle.center,locations[c.key]?:anchor(d.me),
                    tableWidth,handWidth,flip=true,wait=55*i,duration=410,hideKey=c.key)
            }
        }
        if(old.phase==DeskPhase.BURY) old.hand.filterNot { it in d.hand }.take(4).forEachIndexed { i,c ->
            flights+=Flight(null,locations[c.key]?:anchor(d.me),middle.center,handWidth,44.dp,wait=i*45,endAngle=i*8f-10)
        }
    }
}
internal fun slotAngle(side:Int)=listOf(-5f,9f,4f,-9f).getOrElse(side){0f}
internal fun LayoutCoordinates.centerOnScreen()=positionInRoot()+Offset(size.width/2f,size.height/2f)

@Composable
internal fun DeskFlights(m:DeskMotion,handWidth:Dp) {
    val audio=com.navidabbasian.kibord.core.audio.LocalSoundManager.current
    val context=androidx.compose.ui.platform.LocalContext.current
    val reduced=remember { context.getSharedPreferences("cardDisplay",0).getBoolean("reduceMotion",false) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val density=LocalDensity.current
        for(f in m.flights) key(f) {
            val t=remember { Animatable(0f) }
            LaunchedEffect(f) {
                delay(f.wait.toLong())
                audio?.playCard(f.flip || f.card==null,m.flights.size>=5)
                t.animateTo(1f,tween(f.duration,easing=FastOutSlowInEasing))
                m.flights.remove(f)
            }
            if (t.value>0f || f.wait==0 || (f.hideKey==null && f.card!=null && !m.inFlight(f.card.key))) {
                val v=t.value
                val wave=if(reduced)0f else sin(v*PI.toFloat())
                val pos=f.from+(f.to-f.from)*v-Offset(0f,with(density){ 22.dp.toPx() }*wave)
                val w=f.startWidth+(f.endWidth-f.startWidth)*v
                val mod=Modifier.flyAt(m,w) { pos }.graphicsLayer {
                    rotationZ=f.startAngle+(f.endAngle-f.startAngle)*v+8f*wave
                    scaleX=(1+.09f*wave)*if(f.flip) abs(1-2*v) else 1f
                    scaleY=1+.09f*wave
                }
                if(f.card==null || (f.flip && v<.5f)) DeskBack(w,mod)
                else DeskFace(f.card,w,mod)
            }
        }
        m.drag?.let {
            DeskFace(it,handWidth,Modifier.flyAt(m,handWidth) { m.finger }.rotate(5f).scale(1.09f),true)
        }
    }
}

// Read finger motion during placement, without rebuilding the card on each pointer event.
private fun Modifier.flyAt(m:DeskMotion,w:Dp,position:()->Offset)=offset {
    val point=position()
    val origin=m.origin
    IntOffset((point.x-origin.x-w.toPx()/2f).roundToInt(),(point.y-origin.y-w.toPx()*.71f).roundToInt())
}.clearAndSetSemantics {}
