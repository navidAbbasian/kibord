package com.navidabbasian.kibord.core.cards

import com.navidabbasian.kibord.core.ui.theme.illustratedSurface
import com.navidabbasian.kibord.online.ui.LocalSeatAvatars
import com.navidabbasian.kibord.online.ui.LocalSeatFrames
import com.navidabbasian.kibord.online.ui.PlayerAvatar

import androidx.compose.animation.core.*
import com.navidabbasian.kibord.games.khaj.KhajView
import com.navidabbasian.kibord.games.khaj.KhajRules
import kotlinx.coroutines.delay
import com.navidabbasian.kibord.games.shelem.engine.ShelemRules
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.navidabbasian.kibord.core.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlin.math.*

@Composable
internal fun DeskText(text:String,size:Int,modifier:Modifier=Modifier,lines:Int=1) =
    DeskText(text,size,FeltCream,modifier,lines=lines)

@Composable
internal fun DeskText(text:String,size:Int,color:Color,modifier:Modifier=Modifier,
                      bold:Boolean=true,lines:Int=1) {
    Text(text,modifier,fontWeight=if(bold) FontWeight.ExtraBold else FontWeight.Medium,
        fontSize=size.sp,lineHeight=(size+6).sp,color=color,textAlign=TextAlign.Center,maxLines=lines,
        overflow=TextOverflow.Ellipsis)
}

@Composable
internal fun DeskButton(label:String,modifier:Modifier=Modifier,enabled:Boolean=true,primary:Boolean=false,onTap:()->Unit) {
    Box(modifier.heightIn(min=44.dp).kiHardShadow(kiShape(14.dp),Color.Black.copy(.6f),kiSkin.shadowOffset).clip(kiShape(14.dp)).alpha(if(enabled) 1f else .5f)
        .background(if(primary) FeltGold else Color.White.copy(.1f)).clickable(enabled=enabled,onClick=onTap)
        .padding(horizontal=8.dp,vertical=5.dp),contentAlignment=Alignment.Center) {
        DeskText(label,14,if(primary) FeltInk else FeltCream,lines=2)
    }
}

@Composable
private fun BackFan(count:Int,w:Dp) {
    val n=count.coerceIn(0,5)
    Box(Modifier.size(w*2.7f,w*1.6f),contentAlignment=Alignment.Center) {
        repeat(n) { i ->
            val x=(i-(n-1)/2f)
            DeskBack(w,Modifier.offset(x=w*x*.37f,y=w*abs(x)*.082f).rotate(x*12f))
        }
    }
}

@Composable
private fun Seat(d:DeskState,seat:Int,m:DeskMotion,compact:Boolean,modifier:Modifier) {
    val side=d.side(seat)
    val top=side==2
    val current=seat==(d.penalty?.seat ?: d.turn)
    val count=d.counts.getOrNull(seat)
    val shade=androidx.compose.ui.graphics.lerp(if(d.isBlue) FeltBlue else FeltInk, FeltCream, .08f)
    val name=d.names.getOrNull(seat).orEmpty().ifBlank { "بازیکن "+(seat+1).toPersianDigits() }
    val suffix=if(d.team && top) " · یار" else ""
    var announced by remember(seat,d.uno) { mutableStateOf(false) }
    LaunchedEffect(seat,d.uno,count) {
        announced = d.uno && count == 1
        if (announced) {
            kotlinx.coroutines.delay(1400)
            announced = false
        }
    }
    val bubble=if (announced) "اونو!" else d.bubbles[seat]
    val w=when {compact -> 16.dp; top -> 23.dp; else -> 20.dp}
    Column(modifier.onGloballyPositioned { m.chairs[seat]=it.centerOnScreen() },horizontalAlignment=Alignment.CenterHorizontally) {
        val avatar:@Composable ()->Unit={
            PlayerAvatar(LocalSeatAvatars.current.getOrNull(seat).orEmpty(),fallback=(seat+2).mod(4),modifier=Modifier.size(if(compact) 32.dp else 42.dp)
                .border(2.5.dp,LocalMarks.current.getOrNull(seat) ?: (if(current) FeltGold else shade),CircleShape))
        }
        val badge:@Composable ()->Unit={
            Row(Modifier.illustratedSurface(RoundedCornerShape(16.dp)).background(if(current) FeltGold else shade,RoundedCornerShape(16.dp))
                .padding(horizontal=6.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically) {
                val ink=if(current) FeltInk else FeltCream
                if(d.dealer==seat) DeskText("♛",12,if(current) FeltInk else FeltGold)
                DeskText(name+suffix,if(compact) 11 else 12,if(suffix.isNotEmpty()&&!current) Color(0xffa7f6d5) else ink,
                    Modifier.widthIn(max=if(top) 112.dp else if(compact) 38.dp else 45.dp))
            }
        }
        if(top) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)) {
            avatar()
            badge()
        } else {
            avatar()
            badge()
        }
        if (bubble.isNullOrBlank() || !compact) {
            val skin = com.navidabbasian.kibord.online.ui.LocalSeatBacks.current.getOrNull(seat)
            androidx.compose.runtime.CompositionLocalProvider(LocalBackSkin provides skin.orEmpty()) { BackFan(count?:3,w) }
        }
        if (!bubble.isNullOrBlank()) DeskText(bubble.toPersianDigits(),11,FeltGold,
            Modifier.background(shade,RoundedCornerShape(10.dp)).padding(horizontal=7.dp,vertical=2.dp),lines=2)
    }
}

@Composable
private fun UnoPiles(d:DeskState,m:DeskMotion,w:Dp,action:(String)->Unit) {
    var previous by remember { mutableStateOf<DeskCard?>(null) }
    var last by remember { mutableStateOf(d.top) }
    LaunchedEffect(d.top) { if(last!=d.top){ previous=last;last=d.top } }
    val draw=d.draw
    Column(horizontalAlignment=Alignment.CenterHorizontally) {
        Icon(
            imageVector = Icons.Default.Replay,
            contentDescription = if (d.clockwise) "گردش ساعت‌گرد" else "گردش پادساعت‌گرد",
            tint = FeltGold,
            modifier = Modifier.size(if (w<43.dp) 23.dp else 30.dp)
                .graphicsLayer { scaleX = if (d.clockwise) -1f else 1f }
        )
        Row(horizontalArrangement=Arrangement.spacedBy(w*.44f),verticalAlignment=Alignment.CenterVertically) {
            Column(horizontalAlignment=Alignment.CenterHorizontally,
                modifier=Modifier.clickable(enabled=d.enabled&&draw!=null) { draw?.let { action(it.key) } }) {
                Box(Modifier.onGloballyPositioned { m.deck=it.centerOnScreen() }) {
                    DeskBack(w,Modifier.offset(y=5.dp))
                    DeskBack(w,Modifier.offset(y=2.5.dp))
                    DeskBack(w)
                }
                DeskText(if (d.penalty!=null || d.sevenDebt>0) "جریمه" else draw?.title?:"کارت بکش",11,if(draw!=null&&d.enabled || d.penalty!=null) FeltGold else FeltMuted,
                    Modifier.widthIn(max=w+18.dp).padding(top=10.dp))
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.width(w).height(w*1.42f).onGloballyPositioned { m.discard=it.centerOnScreen() }) {
                    d.top?.let { c ->
                        DeskFace(previous?:c,w,Modifier.rotate(-12f).offset(x=(-2).dp,y=1.dp))
                        DeskFace(previous?:c,w,Modifier.rotate(10f))
                        if(!m.inFlight(c.key)) DeskFace(c,w,Modifier.rotate(-4f))
                    }
                }
                Row(Modifier.padding(top=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    if (d.sevenSuit != null) {
                        DeskText(d.sevenSuit.symbol+" "+d.sevenSuit.persian,12,FeltGold)
                    } else {
                        ColorShape(d.color,Modifier.size(11.dp))
                        DeskText(d.color?.faName?:"رنگ",11)
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterPlay(d:DeskState,m:DeskMotion,w:Dp,action:(String)->Unit) {
    when {
        d.draft != null -> {
            val draft = d.draft
            val first = draft.first
            val flip = remember(draft.left) { Animatable(0f) }
            LaunchedEffect(first) { flip.animateTo(if (first != null) 1f else 0f, tween(360)) }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Box {
                        repeat(3) { i ->
                            PlayingCard(null,Modifier.offset(x=(-2*i).dp,y=(-2*i).dp),width=w,faceUp=false)
                        }
                    }
                    DeskText(draft.left.toPersianDigits()+" برگ",12,FeltMuted)
                }
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    val face = if (draft.picked != null) draft.received else first.takeIf { flip.value >= .5f }
                    PlayingCard(face,Modifier.graphicsLayer {
                        if (draft.picked == null) rotationY = if (flip.value < .5f) flip.value*180f else (flip.value-1f)*180f
                    },width=w*1.12f,faceUp=face!=null,
                        onClick = if (!d.enabled || draft.picked != null) null else ({
                            action(if(first == null) "peek" else "keep")
                        }))
                    DeskText(if (draft.second) "کارت دوم" else "کارت اول",12,FeltGold)
                }
            }
        }
        d.uno -> UnoPiles(d,m,w,action)
        d.phase==DeskPhase.TRUMP && d.turn==d.me -> Column(horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            if(w>=44.dp) DeskText("حکم چیه؟",15)
            for(pair in listOf(listOf(Suit.SPADES,Suit.HEARTS),listOf(Suit.CLUBS,Suit.DIAMONDS))) {
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    for(s in pair) Column(Modifier.width(w*1.38f).heightIn(min=48.dp).clip(RoundedCornerShape(12.dp))
                        .background(FeltCream).clickable(enabled=d.enabled) { action(s.name) },
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        DeskText(s.symbol,23,if(s.isRed) Cherry else PipInk)
                        DeskText(s.persian,12,PipInk)
                    }
                }
            }
        }
        d.phase==DeskPhase.BID || d.phase==DeskPhase.BURY -> {
            val bid=d.phase==DeskPhase.BID
            val n=if(bid) 4 else (d.marked.size+d.buried).coerceIn(0,4)
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                DeskText(if(bid) "چهار کارت زمین" else if(d.me==d.turn) n.toPersianDigits()+" از ۴ کارت" else "خواباندن کارت‌ها",14)
                Box(Modifier.size(w*2.6f,w*1.6f),contentAlignment=Alignment.Center) {
                    if(n==0) Box(Modifier.size(w,w*1.42f).border(1.dp,FeltMuted.copy(.45f),RoundedCornerShape(7.dp)))
                    repeat(n) { i ->
                        val off=i-(n-1)*.5f
                        DeskBack(w,Modifier.offset(x=w*.39f*off,y=w*.046f*abs(off)).rotate(off*9f))
                    }
                }
                if(bid) DeskText(d.highBid?.let { "بالاترین پیشنهاد "+it.toPersianDigits() }?:"شروع از ۱۰۰",12)
                else if(d.me==d.turn && d.buried==0) {
                    val points=ShelemRules.points(d.marked.mapNotNull(Card::parse)) + if (d.marked.size == 4) ShelemRules.STACK_POINTS else 0
                    DeskText(points.toPersianDigits()+" امتیاز برای تیم تو",12)
                }
            }
        }
        d.phase==DeskPhase.PLAY -> Box(Modifier.fillMaxSize()) {
            d.names.indices.forEach { seat ->
                val side=d.side(seat)
                val cell=when(side) {
                    1 -> Alignment.CenterEnd
                    2 -> Alignment.TopCenter
                    3 -> Alignment.CenterStart
                    else -> Alignment.BottomCenter
                }
                val c=d.trick.find { it.seat==seat }?.card
                val shape=RoundedCornerShape(w*.13f)
                Box(Modifier.align(cell).size(w,w*1.42f).onGloballyPositioned { m.slots[seat]=it.centerOnScreen() }
                    .rotate(slotAngle(side))) {
                    if(c==null) {
                        val active=d.turn==seat
                        Canvas(Modifier.fillMaxSize().background(Color.White.copy(if(active) .085f else .03f),shape)) {
                            val dash=androidx.compose.ui.graphics.drawscope.Stroke(if(active) 1.7.dp.toPx() else 1.dp.toPx(),
                                pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),3.dp.toPx())))
                            drawRoundRect(if(active) FeltGold else FeltCream.copy(.36f),cornerRadius=CornerRadius(7.dp.toPx()),style=dash)
                        }
                    } else if(!m.inFlight(c.key)) {
                        DeskFace(c,w)
                        if (d.isBlue) {
                            val value = remember(c.key) { Card.parse(c.key)?.let(ShelemRules::cardPoints) ?: 0 }
                            if (value > 0) DeskText("\u200E+" + value.toPersianDigits(),13,FeltCream,
                                Modifier.align(Alignment.BottomCenter).offset(y=8.dp)
                                    .background(FeltInk,RoundedCornerShape(9.dp)).padding(horizontal=4.dp))
                        }
                    }
                }
            }
            if (d.isBlue && d.trick.size == 4) {
                val pulse = remember(d.trick) { Animatable(0f) }
                LaunchedEffect(pulse) {
                    delay(460)
                    pulse.animateTo(1f, spring(dampingRatio=.62f,stiffness=260f))
                }
                DeskText("\u200E+" + ShelemRules.STACK_POINTS.toPersianDigits(),18,FeltInk,
                    Modifier.align(Alignment.Center).graphicsLayer {
                        alpha=pulse.value.coerceIn(0f,1f)
                        scaleX=pulse.value
                        scaleY=pulse.value
                    }.background(FeltGold,CircleShape).padding(horizontal=7.dp,vertical=2.dp))
            }
        }
        else -> DeskText(d.status,14,FeltCream,Modifier.padding(horizontal=4.dp),lines=3)
    }
}

@Composable
internal fun DeskStage(d:DeskState,m:DeskMotion,caption:String,modifier:Modifier,action:(String)->Unit) {
    BoxWithConstraints(modifier) {
        val compact=maxHeight<320.dp || maxWidth<352.dp
        val w=minOf((maxWidth-148.dp)/3.35f,maxHeight/(if(d.uno) 5.85f else 6.65f),
            if(d.uno) 62.dp else 56.dp).coerceAtLeast(36.dp)
        SideEffect { m.tableWidth=w }
        val feltWidth=minOf(maxWidth*.874f,(maxHeight-34.dp)*.86f)
        FeltBoard(d.isBlue,Modifier.align(Alignment.Center).size(feltWidth,feltWidth/.86f)
            .testTag("card-table-felt"))
        if (d.names.size > 4) {
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth(.94f).padding(top=4.dp)) {
                for (offset in d.names.size-2 downTo 2) {
                    val seat=(d.me+offset)%d.names.size
                    Seat(d,seat,m,true,Modifier.weight(1f))
                }
            }
        }
        for (seat in d.names.indices) if (seat!=d.me && !(d.names.size>4 && d.side(seat)==2)) {
            val alignment=when(d.side(seat)){
                1 -> Alignment.CenterEnd
                2 -> Alignment.TopCenter
                else -> Alignment.CenterStart
            }
            Seat(d,seat,m,compact,Modifier.align(alignment).padding(top=6.dp,start=3.dp,end=3.dp))
        }
        val overTarget by remember(m) { derivedStateOf { m.drop } }
        val active=m.drag?.let { it.key in d.legal }==true
        val shade=androidx.compose.ui.graphics.lerp(if(d.isBlue) FeltBlue else FeltInk, FeltCream, .08f)
        val center = if (d.khaj!=null) Modifier.fillMaxWidth(if (d.team) .55f else .85f).height((maxHeight-if (d.team) 163.dp else 124.dp).coerceAtLeast(82.dp))
            else Modifier.size(w*3.35f,if(d.uno) maxOf(w*2.65f,105.dp) else w*3.18f)
        Box(Modifier.align(Alignment.Center).offset(y=5.dp).then(center)
            .testTag("card-table-center")
            .onGloballyPositioned { m.middle=Rect(it.positionInRoot(),Size(it.size.width.toFloat(),it.size.height.toFloat())) }
            .then(if(active) Modifier.background(FeltGold.copy(.12f),RoundedCornerShape(20.dp))
                .border(2.dp,if(overTarget) FeltGold else FeltCream.copy(.56f),RoundedCornerShape(20.dp)) else Modifier),
            contentAlignment=Alignment.Center) {
            if (d.khaj!=null) KhajFloor(d.khaj,m) else CenterPlay(d,m,w,action)
        }
        TrickPiles(d, maxWidth)
        d.khaj?.let { view ->
            if (view.counts.all { it == 4 }) {
                KhajDealNotice(view,Modifier.align(Alignment.Center))
            }
        }
        val hit = d.penalty
        // The moving cards pass behind the notice so it stays legible throughout the deal.
        if (hit != null) {
            Box(Modifier.matchParentSize().onGloballyPositioned { m.origin=it.positionInRoot() }) {
                DeskFlights(m,m.handWidth)
            }
        }
        val myTurn=(hit?.seat ?: d.turn)==d.me
        val pileSpace = if (d.piles.any { it > 0 }) maxWidth*.30f else 0.dp
        Row(Modifier.align(Alignment.BottomCenter).padding(start=pileSpace)
            .padding(horizontal=10.dp,vertical=2.dp)
            .onGloballyPositioned { m.chairs[d.me]=it.centerOnScreen() }
            .illustratedSurface(CircleShape,2.dp).background(shade,CircleShape).border(1.4.dp,if(myTurn) FeltGold else FeltMuted.copy(.28f),CircleShape)
            .padding(horizontal=7.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
            PlayerAvatar(LocalSeatAvatars.current.getOrNull(d.me).orEmpty(),Modifier.size(if(compact) 30.dp else 36.dp).border(2.dp,LocalMarks.current.getOrNull(d.me) ?: (if(myTurn) FeltGold else shade),CircleShape))
            if (hit == null) {
                DeskText(LocalSeatFrames.current.getOrNull(d.me).orEmpty()+caption,13,if(myTurn) FeltGold else FeltCream,Modifier.padding(horizontal=9.dp).widthIn(max=224.dp),lines=2)
            } else {
                val count = hit.count.toPersianDigits()
                val message = if (myTurn) "$count کارت جریمه گرفتی" else d.names[hit.seat]+" $count کارت جریمه گرفت"
                val pulse = remember(hit) { Animatable(.85f) }
                LaunchedEffect(hit) {
                    pulse.animateTo(1f, spring(dampingRatio = .42f))
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    DeskText(message,14,FeltInk,Modifier.padding(horizontal=6.dp).widthIn(max=222.dp)
                        .graphicsLayer { scaleX=pulse.value; scaleY=pulse.value }
                        .background(FeltGold,CircleShape).padding(horizontal=10.dp,vertical=5.dp)
                        .testTag("uno-penalty"),lines=2)
                }
            }
        }
    }
}

@Composable
private fun KhajFloor(view: com.navidabbasian.kibord.games.khaj.KhajView, m: DeskMotion) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) {
        val n = view.table.size
        val columns = (1..minOf(n,7)).maxByOrNull { cols ->
            val rows = (n+cols-1)/cols
            minOf(maxWidth.value/cols, maxHeight.value/(rows*1.42f))
        } ?: 1
        val rows = maxOf(1,(n+columns-1)/columns)
        val width = minOf((maxWidth-4.dp*(columns-1))/columns,
            (maxHeight-4.dp*(rows-1))/(1.42f*rows), 61.dp).coerceAtLeast(14.dp)
        SideEffect { m.tableWidth=width }
        if (n==0) DeskText(if(view.sur) "سور!  ۵+" else "زمین خالیه",18,FeltCream)
        else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
            view.table.chunked(columns).forEach { row ->
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    row.forEach { card ->
                        key(card.id) {
                            DeskFace(DeskCard(card),width,Modifier
                                .onGloballyPositioned { m.floor[card.id]=it.centerOnScreen() }
                                .semantics { contentDescription=card.persianName }
                                .alpha(if(m.inFlight(card.id)) 0f else 1f))
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun KhajDealNotice(view: KhajView, modifier: Modifier) {
    val last = view.stock == 0
    val phase = remember(view.round,view.stock) { Animatable(0f) }
    var finished by remember(view.round,view.stock) { mutableStateOf(false) }
    LaunchedEffect(phase) {
        val enter = if (last) 480 else 210
        phase.animateTo(1f,tween(enter,easing=FastOutSlowInEasing))
        if (last) {
            phase.animateTo(1.09f,tween(220))
            phase.animateTo(1f,tween(220))
        }
        delay((KhajRules.dealMillis(view.stock)-enter-240-(if(last) 440 else 0)).toLong())
        phase.animateTo(0f,tween(240))
        finished=true
    }
    if (finished) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val shape=RoundedCornerShape(18.dp)
        Column(modifier.graphicsLayer {
            val t=phase.value
            alpha=t.coerceIn(0f,1f)
            translationY=(1-t)*(-size.height*.8f)
            scaleX=.8f+.2f*t
            scaleY=scaleX
        }.illustratedSurface(shape,2.dp).background(FeltInk.copy(alpha=.96f),shape)
            .border(if(last) 2.dp else 1.dp,FeltGold,shape).padding(horizontal=22.dp,vertical=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally) {
            DeskText("دست "+view.dealNumber.toPersianDigits()+" از "+view.totalDeals.toPersianDigits(),17,FeltGold)
            if(last) DeskText("دست آخره، سور نداره",19,FeltCream)
        }
    }
}
