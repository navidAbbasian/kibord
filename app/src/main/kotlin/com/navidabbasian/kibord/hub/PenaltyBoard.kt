package com.navidabbasian.kibord.hub

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlin.math.*

private const val STOCK=100
private const val REVEAL=200

// Test the outer corner of the entire grid against the inner felt ellipse.
internal fun fineSlotWidth(board:Float,availableWidth:Float,availableHeight:Float,rows:Int):Float {
    val limit=minOf((availableWidth-12f)/4, (availableHeight-4f*(rows-1))/(1.42f*rows),
        if(rows==1) 57f else 46f).coerceAtLeast(1f)
    var low=0f
    var high=limit
    repeat(14) {
        val w=(low+high)/2
        val x=4*w+12
        val y=(rows*w*1.42f+4*(rows-1))*.86f
        if(x*x+y*y <= board*board*.82f*.82f) low=w else high=w
    }
    return low.coerceAtLeast(1f)
}

@Composable
internal fun PenaltyBoard(game:PenaltyFace,active:Boolean,names:List<String>,me:Int,
    socialEnabled:Boolean, shared:Boolean=false, social:(Int,String)->Unit, play:(String)->Unit) {
    val slots=remember(game.center.size) { penaltySlots(game.center.size) }
    val seats=game.shown.size
    val sides=(seats-1)/2
    val top=seats%2==0
    val areas=remember { mutableMapOf<Int,Rect>() }
    val motion=game.motion
    val latest by rememberUpdatedState(play)
    val progress=remember(motion?.id) { Animatable(if(motion==null) 1f else 0f) }
    var drag by remember(game.number,game.drawn,active) { mutableStateOf<Offset?>(null) }
    val hovering by remember(game.number,game.drawn,active) { derivedStateOf { drag?.let { point -> areas.entries.firstOrNull { it.key<STOCK && point in it.value }?.key } } }
    var release by remember(game.number) { mutableStateOf<Offset?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var previous by remember { mutableStateOf(game) }
    val before=remember(motion?.id) { previous }
    SideEffect { previous=game }
    LaunchedEffect(motion?.id) {
        if(motion!=null) {
            withFrameNanos { }
            progress.animateTo(1f,tween(if(motion.payers.isNotEmpty()) 1850 else 850))
        }
    }
    val flying=motion?.card!=null && progress.value<1f
    val selecting=active && game.drawn!=null && !flying
    val card=game.drawn
    fun Modifier.zone(i:Int)=onGloballyPositioned { areas[i]=it.boundsInRoot() }
    fun Modifier.place(i:Int)=zone(i).clickable(enabled=selecting) { latest(i.toString()) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize().background(FeltInk).onGloballyPositioned { origin=it.positionInRoot() }) {
            Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.weight(1f).widthIn(max=540.dp).fillMaxWidth(),contentAlignment=Alignment.Center) {
                    val board=minOf(maxWidth*.90f,maxHeight*.84f)
                    FeltBoard(false,Modifier.size(board,board/.86f))
                    val edge=minOf(98.dp,maxWidth*.235f)
                    val space=(maxHeight-8.dp)/maxOf(3,sides)
                    val small=minOf((edge-10.dp)/2,((space-28.dp)/1.42f).coerceAtLeast(14.dp))
                    val w=remember(board,maxWidth,maxHeight,slots.size,small) {
                        fineSlotWidth(board.value,(maxWidth-edge*2-8.dp).value,
                            (maxHeight-(small*1.42f+32.dp)*2).value,slots.size).dp
                    }
                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        slots.forEachIndexed { deck,row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                row.forEach { index ->
                                    val dest=-1-index
                                    val suit=Suit.entries[index%4]
                                    val source=if(flying && motion?.to==dest) before else game
                                    val level=source.center[index]
                                    val shown=source.tops.getOrNull(index) ?: if(level==0) null
                                        else Card(suit,if(level==1) Rank.ACE else Rank.entries[level-2])
                                    val shape=RoundedCornerShape(6.dp)
                                    val highlight=hovering==dest || motion?.to==dest && !flying
                                    Box(Modifier.size(w,w*1.42f).background(Color.Black.copy(.24f),shape)
                                        .border(if(highlight) 3.dp else 1.dp,if(highlight) FeltGold else FeltGold.copy(.65f),shape)
                                        .semantics { contentDescription="${suit.persian}، بسته ${deck+1}، "+(shown?.persianName?:"خالی") }
                                        .place(dest),contentAlignment=Alignment.Center) {
                                        if(shown==null) DeskText(suit.symbol,(w.value*.58f).toInt(),
                                            if(suit.isRed) Color(0xffff998b) else FeltCream)
                                        else DeskFace(DeskCard(shown),w,raised=highlight)
                                    }
                                }
                            }
                        }
                    }
                    for(offset in 0 until seats) {
                        val seat=(me+offset)%seats
                        val current=seat==game.turn
                        val right=offset<=sides
                        val pos=if(right) offset-1 else seats-1-offset
                        val align=when {
                            offset==0 -> Alignment.BottomCenter
                            top && offset==sides+1 -> Alignment.TopCenter
                            right -> Alignment.CenterEnd
                            else -> Alignment.CenterStart
                        }
                        val dy=if(offset==0 || top && offset==sides+1) 0.dp
                            else (maxHeight/maxOf(sides,3))*(pos-(sides-1)/2f)
                        val shape=RoundedCornerShape(12.dp)
                        val highlight=hovering==seat || motion?.to==seat && !flying
                        Column(Modifier.align(align).offset(y=dy).width(edge)
                            .background(if(current) FeltGold else FeltInk.copy(.91f),shape)
                            .border(if(highlight) 3.dp else 1.dp,if(highlight) Color.Cyan else if(current) FeltCream else FeltMuted.copy(.46f),shape)
                            .padding(vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            DeskText(names[seat],11,if(current) FeltInk else FeltCream)
                            val face=if(flying && motion?.to==seat) before.shown[seat] else game.shown[seat]
                            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                val stock=STOCK+seat
                                val reveal=REVEAL+seat
                                Box(Modifier.size(small,small*1.42f).zone(stock),contentAlignment=Alignment.Center) {
                                    DeskBack(small,Modifier.offset(y=2.dp))
                                    DeskBack(small,Modifier.clickable(enabled=current && active && card==null && !game.placed) {
                                        latest("draw")
                                    })
                                    val lift=when(align) {
                                        Alignment.BottomCenter -> Modifier.offset(y=(-6).dp)
                                        Alignment.TopCenter -> Modifier.offset(y=6.dp)
                                        Alignment.CenterStart -> Modifier.offset(x=4.dp)
                                        else -> Modifier.offset(x=(-4).dp)
                                    }
                                    Box(lift.size(small,small*1.42f).zone(reveal)) {
                                        if(current && card!=null && !flying) {
                                            DeskFace(DeskCard(card),small,Modifier.alpha(if(drag!=null) 0f else 1f)
                                                .pointerInput(selecting,card) {
                                                    if(selecting) detectDragGestures(
                                                        onDragStart={ drag=areas[reveal]?.topLeft?.plus(it) },
                                                        onDragEnd={
                                                            val target=hovering
                                                            if(target!=null) {
                                                                release=drag
                                                                latest(target.toString())
                                                            }
                                                            drag=null
                                                        },
                                                        onDragCancel={drag=null}
                                                    ) { change,delta -> change.consume(); drag=drag?.plus(delta) }
                                                },raised=true)
                                        }
                                    }
                                }
                                Box(Modifier.size(small,small*1.42f).place(seat)
                                    .border(1.dp,FeltCream.copy(.65f),RoundedCornerShape(5.dp)),contentAlignment=Alignment.Center) {
                                    if(face!=null) DeskFace(DeskCard(face),small)
                                    else DeskText("＋",16,FeltMuted)
                                }
                            }
                        }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal=10.dp),
                        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                            when {
                                !active -> DeskText(names[game.turn],13,FeltGold)
                                game.placed -> DeskText("در حال نمایش حرکت",13,FeltMuted)
                                selecting -> DeskText("کارت رو بکش یا مقصد رو لمس کن",13,FeltGold,lines=2)
                                card==null -> DeskButton("کارت بکش",primary=true) { latest("draw") }
                            }
                        }
                        if(game.manual) FineControls(game,names,me,shared,socialEnabled,social)
                    }
                }
            }
            if(motion!=null && progress.value<1f) {
                val p=progress.value
                val move=motion.card
                if(move!=null) {
                    val draw=motion.to==null
                    val from=areas[(if(draw) STOCK else REVEAL)+motion.actor]
                    val to=areas[motion.to ?: (REVEAL+motion.actor)]
                    val drop=if(draw) null else release
                    FlyingFineCard(move,drop ?: from?.center,to?.center,origin,p,draw,
                        if(drop==null) from?.width else null,to?.width,drop!=null)
                }
                motion.payers.forEachIndexed { i,payer ->
                    val q=(p*1.8f-.8f*i/motion.payers.size).coerceIn(0f,1f)
                    if(q>0f && q<1f) FlyingFineCard(null,areas[STOCK+payer]?.center,areas[STOCK+motion.actor]?.center,origin,q,false)
                }
            }
            drag?.let { point -> FlyingFineCard(card,point,point,origin,1f,false) }
        }
    }
}

@Composable
private fun FlyingFineCard(card:Card?,from:Offset?,to:Offset?,origin:Offset,p:Float,flip:Boolean,
                           start:Float?=null,end:Float?=null,dropped:Boolean=false) {
    if(from==null || to==null) return
    val pos=from+(to-from)*p-origin
    val arc=sin(p*PI).toFloat()
    val width=with(androidx.compose.ui.platform.LocalDensity.current) {
        if(card==null) 30.dp else ((start?.toDp() ?: 60.dp)*(1-p)+(end?.toDp() ?: 60.dp)*p+arc.dp*12)
    }
    Box(Modifier.offset { IntOffset((pos.x-width.toPx()/2).roundToInt(),
        (pos.y-width.toPx()*.71f-(if(dropped) 0.dp else if(flip) 14.dp else 32.dp).toPx()*arc).roundToInt()) }
        .graphicsLayer {
            rotationZ=arc*9f
            scaleX=if(flip) abs(1-2*p) else 1f
        }) {
        if(card==null || flip && p<.5f) DeskBack(width) else DeskFace(DeskCard(card),width,raised=true)
    }
}

@Composable
private fun FineControls(game:PenaltyFace,names:List<String>,me:Int,shared:Boolean,enabled:Boolean,
                         send:(Int,String)->Unit) {
    val ballot=game.ballot
    var choose by remember(game.number,ballot,enabled) { mutableStateOf(false) }
    var target by remember(game.number,ballot,enabled) { mutableStateOf<Int?>(null) }
    val targets=game.targets(if(shared) -1 else me)
    DeskButton("جریمه",enabled=enabled && targets.isNotEmpty()) { choose=true }
    if(!choose && ballot==null) return
    AlertDialog(onDismissRequest={choose=false},containerColor=FeltInk,titleContentColor=FeltCream,
        title={ Text(if(ballot==null) "درخواست جریمه" else "جریمهٔ "+names[ballot.target]+"؟") },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(ballot==null) {
                    val id=target
                    if(id==null) targets.forEach { n ->
                        val label=if(n==game.number) "نوبت فعلی" else "نوبت قبل"
                        DeskButton(label+" · "+names[game.actor(n)],Modifier.fillMaxWidth()) {
                            if(shared) target=n else send(me,"fine:$n")
                        }
                    } else {
                        DeskText("چه کسی درخواست می‌ده؟",15)
                        names.indices.filter { it!=game.actor(id) }.forEach { i ->
                            DeskButton(names[i],Modifier.fillMaxWidth()) { send(i,"fine:$id") }
                        }
                    }
                } else {
                    DeskText("درخواست از "+names[ballot.requester],14)
                    DeskText("موافق ${ballot.yes.size}  ·  مخالف ${ballot.no.size}  ·  لازم ${ballot.required}".toPersianDigits(),14,FeltGold)
                    val voter=if(shared) ballot.voters.firstOrNull { it !in ballot.yes && it !in ballot.no } else me
                    if(voter!=null && voter in ballot.voters && voter !in ballot.yes && voter !in ballot.no) {
                        DeskText("رأی "+names[voter],15)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            key(voter) { DeskButton("موافق",Modifier.weight(1f),enabled,true) { send(voter,"yes:${ballot.id}") }
                            DeskButton("مخالف",Modifier.weight(1f),enabled) { send(voter,"no:${ballot.id}") } }
                        }
                    } else DeskText("منتظر رأی بقیه",14)
                }
            }
        },confirmButton={ if(ballot==null) TextButton(onClick={choose=false}) { Text("انصراف",color=FeltGold) } })
}
