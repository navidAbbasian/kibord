package com.navidabbasian.kibord.core.cards

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.uno.engine.UnoColor
import kotlin.math.*

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import com.navidabbasian.kibord.core.ui.components.GameHelpButton

internal data class HandLayout(val columns:Int,val rows:Int,val pageSize:Int,val width:Dp)
internal fun handLayout(available:Dp,size:Int,uno:Boolean,compact:Boolean=false):HandLayout {
    val minStep=if(compact && !uno) 40 else 48
    val capacity=((available.value+4)/minStep).toInt().coerceIn(2,if(uno) 7 else 8)
    val limit=if(uno && size>capacity*2) minOf(capacity,6) else capacity
    val maxRows=if(uno) 2 else maxOf(2,ceil(size.toDouble()/limit).toInt())
    val pageSize=limit*maxRows
    val count=size.coerceIn(1,pageSize)
    val rows=ceil(count.toFloat()/limit).toInt()
    val cols=ceil(count.toFloat()/rows).toInt()
    val width=((available-4.dp*(cols-1))/cols).coerceIn(32.dp,if(uno && rows==1) 66.dp else 58.dp)
    return HandLayout(cols,rows,pageSize,width)
}

@Composable
internal fun LocalDesk(d:DeskState,action:(String)->Unit) {
    val back=LocalOnBackPressedDispatcherOwner.current
    val base=if(d.isBlue) FeltBlue else FeltInk
    Box(Modifier.fillMaxSize().background(base)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically) {
                Spacer(Modifier.size(48.dp))
                DeskText(d.game.title,20,modifier=Modifier.padding(horizontal=7.dp))
                DeskText(d.subtitle,12,FeltMuted,Modifier.weight(1f),lines=2)
                IconButton(onClick={ back?.onBackPressedDispatcher?.onBackPressed() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=FeltCream)
                }
            }
            CardDesk(d,Modifier.weight(1f),action)
        }
        GameHelpButton(d.game.name.lowercase(),Modifier.align(Alignment.TopStart))
    }
}

@Composable
internal fun DeskSystemBars() {
    val view=androidx.compose.ui.platform.LocalView.current
    val window=androidx.activity.compose.LocalActivity.current?.window
    DisposableEffect(window,view) {
        val bars=window?.let { androidx.core.view.WindowCompat.getInsetsController(it,view) }
        val status=bars?.isAppearanceLightStatusBars
        val nav=bars?.isAppearanceLightNavigationBars
        bars?.isAppearanceLightStatusBars=false
        bars?.isAppearanceLightNavigationBars=false
        onDispose {
            if(status!=null) bars.isAppearanceLightStatusBars=status
            if(nav!=null) bars.isAppearanceLightNavigationBars=nav
        }
    }
}

@Composable
internal fun CardDesk(d:DeskState,modifier:Modifier=Modifier,action:(String)->Unit) {
    val m=remember(d.game,d.me) { DeskMotion() }
    TrackDeskMotion(m.flights.isNotEmpty())
    var selected by remember(d.game,d.me,d.turn,d.phase,d.hand,d.top,d.trick) { mutableStateOf<String?>(null) }
    var page by remember(d.me,d.game) { mutableIntStateOf(0) }
    var filter by remember(d.me,d.game) { mutableIntStateOf(-1) }
    var old by remember(d.game,d.me) { mutableStateOf(d) }
    var manualOrder by remember(d.game,d.me){mutableStateOf(emptyList<String>())}
    var arranging by remember(d.game,d.me,d.turn,d.phase){mutableStateOf(false)}
    val active=d.hand.find { it.key==selected }
    val normal=when {
        arranging -> "دو کارت رو بزن تا جاشون عوض بشه"
        d.status.isNotBlank() -> d.status
        d.turn==d.me -> "نوبت توئه"
        else -> "نوبت "+d.names.getOrNull(d.turn).orEmpty()
    }
    val status=when {
        m.drag!=null -> "وسط میز رها کن"
        active!=null && d.phase==DeskPhase.PLAY -> active.label+" · انتخاب شد"
        else -> normal
    }
    val bg=if(d.isBlue) FeltBlue else FeltInk
    val latestAction by rememberUpdatedState(action)
    val play:(String)->Unit={ key ->
        if (d.enabled && key in d.legal) {
            if(d.phase==DeskPhase.BURY) latestAction(key)
            else if(selected==key) { selected=null; m.release=null; latestAction(key) }
            else selected=key
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxWidth().background(bg),contentAlignment=Alignment.TopCenter) {
            val width=minOf(maxWidth,520.dp)
            val usable=width-24.dp
            val base=handLayout(usable,d.hand.size,d.uno)
            val large=d.uno && d.hand.size>base.pageSize
            val chosenFilter=filter.takeIf { f->large && d.hand.any { (it.suit?.ordinal?:it.hue?.ordinal?:4)==f } }?:-1
            val ctx=androidx.compose.ui.platform.LocalContext.current
            val byRank=remember { ctx.getSharedPreferences("cardDisplay",0).getBoolean("rank",false) }
            val sorted=remember(d.hand,byRank) {
                if(byRank && d.hand.all { it.tile>=0 }) d.hand.sortedWith(compareBy<DeskCard> { it.tile%13 }.thenBy { it.tile })
                else d.hand
            }
            val ordered=remember(sorted,manualOrder){
                if(manualOrder.isEmpty())sorted else sorted.sortedBy { card ->
                    manualOrder.indexOf(card.key).takeIf { it>=0 } ?: Int.MAX_VALUE
                }
            }
            val compactHand=remember {ctx.getSharedPreferences("cardDisplay",0).getBoolean("compactHand",false)}
            val fastLift=remember {ctx.getSharedPreferences("cardDisplay",0).getBoolean("fastLift",false)}
            val list=if(chosenFilter<0) ordered else ordered.filter { (it.suit?.ordinal?:it.hue?.ordinal?:4)==chosenFilter }
            val compact=maxHeight<580.dp
            val grid=handLayout(usable,list.size,d.uno,compact)
            val hasPanel=d.turn==d.me && (d.phase==DeskPhase.BID || d.phase==DeskPhase.BURY || d.actions.isNotEmpty())
            val hud=when { d.uno -> 0.dp; compact -> 31.dp; else -> 36.dp }
            val control=if(hasPanel) 51.dp else 0.dp
            val footer=if(large) 53.dp else 0.dp
            val labelHeight=when {
                !d.uno && hasPanel && maxHeight<510.dp -> 0.dp
                compact && !large -> 32.dp
                else -> 40.dp
            }
            val rowGap=if(compact) 15.dp else 19.dp
            // Reserve space for the largest hand up front. Hand rows, filters and
            // turn-specific controls can change without moving the felt or seats.
            val reserve=when(d.game) {
                CardGame.KHAJ -> 1
                CardGame.UNO -> 2
                CardGame.SHELEM -> handLayout(usable,16,false,compact).rows
                CardGame.HOKM -> handLayout(usable,if(d.names.size==3) 17 else 13,false,compact).rows
            }
            val extra=when(d.game) {
                CardGame.UNO -> 53.dp
                CardGame.SHELEM -> 51.dp
                else -> 0.dp
            }
            val reservedHand=(51.dp+rowGap)*reserve+extra+10.dp+(if(compact && !d.uno) 32.dp else 40.dp)
            val stage=(maxHeight-hud-reservedHand).coerceIn(260.dp,(width*1.30f).coerceIn(260.dp,570.dp))
            val stageWidth=minOf(width,(stage*.86f+52.dp).coerceAtLeast(308.dp))
            val cardSpace=maxHeight-control-hud-footer-labelHeight-rowGap*grid.rows-10.dp-stage
            val heightLimit=(cardSpace/(1.42f*grid.rows)).coerceAtLeast(36.dp)
            val spec=grid.copy(width=minOf(grid.width,heightLimit)*(if(compactHand).87f else 1f))
            val last=(list.lastIndex.coerceAtLeast(0))/spec.pageSize
            val current=page.coerceIn(0,last)
            val rows=remember(list,current,spec.pageSize,spec.columns) {
                val start=current*spec.pageSize
                list.subList(start,minOf(start+spec.pageSize,list.size)).chunked(spec.columns)
            }
            val height=spec.width*1.42f*spec.rows+rowGap*spec.rows+10.dp
            val free=maxHeight-height-control-hud-footer-labelHeight
            val showHint=free>=stage+38.dp && d.phase==DeskPhase.PLAY && d.hand.isNotEmpty()
            SideEffect { m.handWidth=spec.width }
            LaunchedEffect(m) {
                if(d.penalty != null) {
                    withFrameNanos { }
                    if (d.penalty.opening) m.deal(d)
                    m.dealPenalty(d,d.penalty)
                } else if(d.khaj!=null || d.trick.isEmpty() && d.hand.size in listOf(5,7,9,12,13) &&
                    (d.uno || d.phase==DeskPhase.TRUMP || d.phase==DeskPhase.BID)) {
                    withFrameNanos { }
                    m.deal(d)
                }
            }
            LaunchedEffect(d.hand,d.top,d.counts,d.trick,d.lastTrick,d.phase,d.khaj,d.handAnim?.id,d.penalty,d.gift?.id) {
                val lastState=old
                val lastAdded = if (d.uno && d.hand != lastState.hand) {
                    val previous = lastState.hand.mapTo(hashSetOf()) { it.key }
                    d.hand.indexOfLast { it.key !in previous }
                } else -1
                if (lastAdded >= 0) {
                    filter=-1
                    page=lastAdded/base.pageSize
                    withFrameNanos { }
                } else if(!large) { page=0;filter=-1 }
                else page=current
                old=d
                if (d.khaj != null) withFrameNanos { }
                m.update(lastState,d)
                val keys=(d.hand+lastState.hand).mapTo(mutableSetOf()) { it.key }
                m.locations.keys.retainAll(keys)
            }
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
                Column(Modifier.width(width).verticalScroll(rememberScrollState()),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    if(!d.uno) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(Modifier.fillMaxWidth().height(hud).padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically) {
                            DeskText(d.rightScore,14,Color(0xff99edcb))
                            val middle=if(d.trump==null) "" else d.trump.symbol+" "+d.trump.persian
                            DeskText(listOf(middle,d.caption).filter(String::isNotBlank).joinToString(" · "),13,FeltGold,
                                Modifier.weight(1f).padding(horizontal=6.dp),lines=2)
                            DeskText(d.leftScore,14,Color(0xffffb19a))
                        }
                    }
                    DeskStage(d,m,status,Modifier.width(stageWidth).height(stage)
                        .pointerInput(selected) { detectTapGestures { selected=null } },action)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        if(labelHeight>0.dp) Row(Modifier.fillMaxWidth().height(labelHeight).padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically) {
                            DeskText(if(arranging)"پایان چیدمان" else "دست تو",13,modifier=Modifier.clickable{
                                arranging=!arranging;selected=null
                            })
                            if(d.hand.size>1)IconButton(onClick={arranging=!arranging;selected=null},modifier=Modifier.size(32.dp)){
                                Icon(if(arranging)Icons.Default.Check else Icons.Default.Shuffle,"چیدمان دستی",tint=FeltGold)
                            }
                            if(arranging && manualOrder.isNotEmpty())IconButton(onClick={manualOrder=emptyList();selected=null},modifier=Modifier.size(32.dp)){
                                Icon(Icons.Default.Refresh,"ترتیب پیش‌فرض",tint=FeltGold)
                            }
                            Spacer(Modifier.weight(1f))
                            if(last>0) {
                                IconButton(onClick={selected=null;page=current-1},enabled=current>0,modifier=Modifier.size(40.dp)) {
                                    Icon(Icons.Default.ChevronRight,"صفحهٔ قبل",tint=if(current>0) FeltGold else FeltMuted.copy(.42f))
                                }
                                DeskText((current+1).toPersianDigits()+" از "+(last+1).toPersianDigits(),12)
                                IconButton(onClick={selected=null;page=current+1},enabled=current<last,modifier=Modifier.size(40.dp)) {
                                    Icon(Icons.Default.ChevronLeft,"صفحهٔ بعد",tint=if(current<last) FeltGold else FeltMuted.copy(.42f))
                                }
                            } else {
                                val note=when {
                                    d.uno -> d.caption
                                    d.khaj != null ->  "سور "+d.khaj.surs[d.me%2].toPersianDigits()
                                    d.phase==DeskPhase.BURY && d.fresh.isNotEmpty() -> "نقطهٔ طلایی · کارت تازه"
                                    d.phase==DeskPhase.TRUMP && d.turn==d.me -> "حاکم تویی"
                                    d.trick.isNotEmpty() -> "خال زمین  "+d.trick.first().card.suit?.let { it.symbol+" "+it.persian }.orEmpty()
                                    else -> ""
                                }
                                DeskText(note,12,FeltMuted,Modifier.widthIn(max=width*.6f))
                            }
                        }
                        if(hasPanel) DeskControls(d,action)
                    }
                    Column(Modifier.width(usable).padding(bottom=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        rows.forEach { row ->
                            Row(Modifier.padding(top=rowGap),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                row.forEachIndexed { index,c ->
                                    key(c.key) {
                                        val offset=if(spec.rows==1) index-(row.size-1)*.5f else 0f
                                        TouchCard(c,d,m,spec.width,offset,c.key==selected,arranging,fastLift,{ tapped ->
                                            if(!arranging)play(tapped)
                                            else if(selected==null)selected=tapped
                                            else {
                                                val first=selected
                                                manualOrder=ordered.map { when(it.key){
                                                    first->tapped
                                                    tapped->first ?: tapped
                                                    else->it.key
                                                } }
                                                selected=null
                                            }
                                        }) { key ->
                                            selected=null
                                            latestAction(key)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if(showHint) DeskText(
                        if(active!=null) "برای بازی همین کارت دوباره لمسش کن" else "برای انتخاب لمس کن یا کارت رو وسط میز بکش",
                        12,FeltMuted,Modifier.padding(top=6.dp,bottom=11.dp),bold=false)
                    if(large) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(Modifier.fillMaxWidth().height(footer).padding(horizontal=8.dp),
                            horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
                            for (i in (if(d.sevenSuit!=null) listOf(-1,0,1,2,3) else listOf(-1,0,3,2,1,4))) {
                                val suit=Suit.entries.getOrNull(i)?.takeIf { d.sevenSuit!=null }
                                val hue=UnoColor.entries.getOrNull(i)
                                val n=d.hand.count { (it.suit?.ordinal?:it.hue?.ordinal?:4)==i }
                                val label=if(i==-1) "همه" else (suit?.persian?:hue?.faName?:"تغییر رنگ")+"، "+n.toPersianDigits()+" کارت"
                                val selectedColor=chosenFilter==i
                                Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(13.dp))
                                    .background(Color.White.copy(if(selectedColor) .16f else .06f))
                                    .border(1.dp,if(selectedColor) FeltGold else Color.White.copy(.14f),RoundedCornerShape(13.dp))
                                    .semantics { contentDescription=label; this.selected=selectedColor }
                                    .clickable(enabled=n>0||i==-1) { filter=i;page=0;selected=null },
                                    horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                                    if(suit!=null) DeskText(suit.symbol,16,FeltGold) else if(i!=-1) ColorShape(hue,Modifier.size(14.dp))
                                    DeskText(if(i==-1) "همه" else n.toPersianDigits(),12,modifier=Modifier.padding(horizontal=2.dp))
                                }
                            }
                        }
                    }
                }
                if (d.penalty==null) {
                    Box(Modifier.matchParentSize().onGloballyPositioned { m.origin=it.positionInRoot() }) {
                        DeskFlights(m,spec.width)
                    }
                }
                if (!d.note.isNullOrBlank()) DeskText(d.note,12,FeltCream,
                    Modifier.align(Alignment.TopStart).padding(6.dp).widthIn(max=width*.67f)
                        .background(FeltInk.copy(.96f),RoundedCornerShape(14.dp)).padding(8.dp),lines=3)
            }
        }
    }
}

@Composable
private fun DeskControls(d:DeskState,action:(String)->Unit) {
    Row(Modifier.fillMaxWidth().height(51.dp).padding(horizontal=12.dp),
        horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
        if(d.phase==DeskPhase.BID && d.bids.isNotEmpty()) {
            var index by remember(d.bids) { mutableIntStateOf(0) }
            Row(Modifier.background(Color.White.copy(.09f),RoundedCornerShape(12.dp)),verticalAlignment=Alignment.CenterVertically) {
                DeskButton("+",Modifier.width(42.dp),enabled=index<d.bids.lastIndex) { index++ }
                DeskText(d.bids[index].toPersianDigits(),16,modifier=Modifier.width(36.dp))
                DeskButton("−",Modifier.width(42.dp),enabled=index>0) { index-- }
            }
            DeskButton("می‌بندم",Modifier.weight(1f),d.enabled,true) { action(d.bids[index].toString()) }
        }
        d.actions.forEachIndexed { i,a ->
            val enabled=d.enabled && when(a.key) {
                "bury" -> d.marked.size+d.buried==4
                "clear" -> d.marked.isNotEmpty()
                else -> true
            }
            val mod=if(d.phase==DeskPhase.BID || a.key=="clear") Modifier.widthIn(min=58.dp) else Modifier.weight(1f)
            DeskButton(a.title,mod,enabled,i==0 && d.phase!=DeskPhase.BID) { action(a.key) }
        }
    }
}

@Composable
private fun TouchCard(c:DeskCard,d:DeskState,m:DeskMotion,w:Dp,offset:Float,chosen:Boolean,arranging:Boolean,fastLift:Boolean,
                      onTap:(String)->Unit,onDrop:(String)->Unit) {
    val marked=c.key in d.marked
    val lifted=chosen || marked
    val tilt by animateFloatAsState(if(lifted) 0f else offset*1.6f,tween(if(fastLift)95 else 160),label="tilt")
    val lift by animateDpAsState(if(lifted) (-13).dp else (offset*offset*.68f).dp,
        spring(dampingRatio=.68f,stiffness=if(fastLift)1200f else 650f),label="lift")
    val allowed=c.key in d.legal
    val interactive=arranging || d.enabled&&allowed
    val dragEnabled=!arranging && interactive&&d.phase==DeskPhase.PLAY
    val drop by rememberUpdatedState(onDrop)
    val covered by remember(m,c.key) { derivedStateOf { m.covered(c.key) } }
    val gesture=if(!dragEnabled) Modifier else Modifier.pointerInput(c.key,d.turn,w) {
        try {
            detectDragGestures(
                onDragStart={ at ->
                    val from=m.locations[c.key]?:Offset.Zero
                    m.finger=from
                    m.pointer=from+at-Offset(size.width/2f,size.height/2f)
                    m.drag=c
                },
                onDragCancel={ m.drag=null },
                onDragEnd={
                    if(m.drop) { m.release=c.key to m.finger;drop(c.key) }
                    else m.locations[c.key]?.let { m.flights+=Flight(c,m.finger,it,w,w,duration=210,hideKey=c.key) }
                    m.drag=null
                },
            ) { change,delta ->
                change.consume()
                m.finger+=delta
                m.pointer+=delta
            }
        } finally { if(m.drag?.key==c.key) m.drag=null }
    }
    Box(Modifier.width(w).height(w*1.42f).onGloballyPositioned { m.locations[c.key]=it.centerOnScreen() }
        .semantics(mergeDescendants=true) { contentDescription=c.label;selected=lifted }
        .then(gesture).then(if(interactive) Modifier.clickable { onTap(c.key) } else Modifier)) {
        Box(Modifier.offset { IntOffset(0,lift.roundToPx()) }.graphicsLayer { rotationZ=tilt }.alpha(when {
            covered -> 0f
            !allowed && d.enabled && d.phase==DeskPhase.PLAY -> .76f
            else -> 1f
        })) {
            if(d.twoSided) {
                var visible by remember(c.key) { mutableStateOf(c) }
                val angle=remember(c.key) { Animatable(0f) }
                LaunchedEffect(c) {
                    if(visible!=c) {
                        angle.animateTo(90f,tween(140))
                        visible=c
                        angle.snapTo(-90f)
                    }
                    angle.animateTo(0f,tween(160))
                }
                DeskFace(visible,w,Modifier.graphicsLayer { rotationY=angle.value; cameraDistance=12*density },
                    raised=lifted,marked=marked)
            } else DeskFace(c,w,raised=lifted,marked=marked)
            if(!marked&&c.key in d.fresh) Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(10.dp)
                .background(FeltGold,CircleShape).border(.7.dp,PipInk,CircleShape))
            if(allowed&&dragEnabled&&d.uno) Box(Modifier.align(Alignment.BottomCenter).offset(y=7.dp).size(5.dp)
                .background(FeltGold,CircleShape))
        }
    }
}
