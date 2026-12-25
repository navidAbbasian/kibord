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

private const val DRAW_ZONE=100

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
    val hovering by remember(game.number,game.drawn,active) { derivedStateOf { drag?.let { point -> areas.entries.firstOrNull { it.key!=DRAW_ZONE && point in it.value }?.key } } }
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
                    val edge=minOf(68.dp,maxWidth*.19f)
                    val space=(maxHeight-8.dp)/maxOf(3,sides)
                    val small=minOf(43.dp,((space-25.dp)/1.42f).coerceAtLeast(18.dp))
                    val w=minOf((maxWidth-edge*2-12.dp)/4,
                        ((maxHeight-(small*1.42f+28.dp)*2)/slots.size-4.dp)/1.42f,57.dp).coerceAtLeast(16.dp)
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
                            .place(seat).padding(vertical=2.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            DeskText(names[seat],11,if(current) FeltInk else FeltCream)
                            val face=if(flying && motion?.to==seat) before.shown[seat] else game.shown[seat]
                            if(face==null) DeskBack(small) else DeskFace(DeskCard(face),small)
                        }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(Modifier.fillMaxWidth().height(86.dp).padding(horizontal=10.dp),
                        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp,77.dp).zone(DRAW_ZONE),contentAlignment=Alignment.Center) {
                            if(card!=null) {
                                DeskFace(DeskCard(card),54.dp,Modifier.alpha(if(flying || drag!=null) 0f else 1f)
                                    .pointerInput(selecting,card) {
                                        if(selecting) detectDragGestures(
                                            onDragStart={ drag=areas[DRAW_ZONE]?.topLeft?.plus(it) },
                                            onDragEnd={
                                                val target=hovering
                                                drag=null
                                                if(target!=null) latest(target.toString())
                                            },
                                            onDragCancel={drag=null}
                                        ) { change,delta -> change.consume(); drag=drag?.plus(delta) }
                                    })
                            } else if(!game.placed) DeskBack(54.dp,Modifier.clickable(enabled=active) { latest("draw") })
                            else DeskText("ثبت شد",12,FeltMuted)
                        }
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                            when {
                                !active -> DeskText(names[game.turn],13,FeltGold)
                                game.placed -> DeskButton("پایان نوبت",primary=true) { latest("done") }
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
                    val from=if(motion.to==null) motion.actor else DRAW_ZONE
                    val to=motion.to?:DRAW_ZONE
                    FlyingFineCard(move,areas[from]?.center,areas[to]?.center,origin,p,motion.to==null)
                }
                motion.payers.forEachIndexed { i,payer ->
                    val q=(p*1.8f-.8f*i/motion.payers.size).coerceIn(0f,1f)
                    if(q>0f && q<1f) FlyingFineCard(null,areas[payer]?.center,areas[motion.actor]?.center,origin,q,false)
                }
            }
            drag?.let { point -> FlyingFineCard(card,point,point,origin,1f,false) }
        }
    }
}

@Composable
private fun FlyingFineCard(card:Card?,from:Offset?,to:Offset?,origin:Offset,p:Float,flip:Boolean) {
    if(from==null || to==null) return
    val pos=from+(to-from)*p-origin
    val width=if(card==null) 30.dp else 60.dp
    val arc=sin(p*PI).toFloat()
    Box(Modifier.offset { IntOffset((pos.x-width.toPx()/2).roundToInt(),
        (pos.y-width.toPx()*.71f-38.dp.toPx()*arc).roundToInt()) }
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
                        DeskButton(label+" · "+names[n%names.size],Modifier.fillMaxWidth()) {
                            if(shared) target=n else send(me,"fine:$n")
                        }
                    } else {
                        DeskText("چه کسی درخواست می‌ده؟",15)
                        names.indices.filter { it!=id%names.size }.forEach { i ->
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
