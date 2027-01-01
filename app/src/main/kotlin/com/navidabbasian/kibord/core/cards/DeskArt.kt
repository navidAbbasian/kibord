package com.navidabbasian.kibord.core.cards

import androidx.compose.foundation.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.navidabbasian.kibord.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.core.ui.theme.*
import kotlin.math.*
import kotlin.random.Random

internal val LocalFeltSkin = compositionLocalOf { "" }
internal val LocalBackSkin = compositionLocalOf { "" }
private data class TableColors(
    val ink: Color, val blue: Color, val gold: Color, val muted: Color,
    val felt: List<Color>, val rail: List<Color>
)
private val patoghTable = TableColors(
    Color(0xff0a2426), Color(0xff101f39), Color(0xffffda8b), Color(0xffc1dcd4),
    listOf(Color(0xff138673),Color(0xff0d6659),Color(0xff073937)),
    listOf(Color(0xffbb783e),Color(0xff703723),Color(0xffca8654),Color(0xff743823),Color(0xffb4743b))
)
private val retroTable = TableColors(
    Color(0xff342119), Color(0xff37251d), Color(0xffffbd44), Color(0xffffd6a5),
    listOf(Color(0xffbd5626),Color(0xff883719),Color(0xff602915)),
    listOf(Color(0xff381d12),Color(0xffbc823d),Color(0xff472917))
)
private val classicTable = TableColors(
    Color(0xff25183e), Color(0xff221c46), Color(0xffffcd9e), Color(0xffdecffc),
    listOf(Color(0xff8760b9),Color(0xff63439b),Color(0xff443374)),
    listOf(Color(0xffccafff),Color(0xff896bc2),Color(0xfff8b8da))
)
private val clayTable = TableColors(
    Color(0xff37271f),Color(0xff243531),Color(0xffffbd62),Color(0xffffe0b7),
    listOf(Color(0xff21735e),Color(0xff145648),Color(0xff093b34)),
    listOf(Color(0xff925125),Color(0xffffcb83),Color(0xffc67b3a),Color(0xfff1ac60),Color(0xff925125))
)
private val comicTable = TableColors(
    Color(0xff071c38),Color(0xff071c38),Color(0xffffcf17),Color(0xffc6e8ff),
    listOf(Color(0xff178a9e),Color(0xff087182),Color(0xff064961)),
    listOf(Color(0xff030d1a),Color(0xffffbd07),Color(0xffffdf54),Color(0xff071025))
)
private val tableColors get() = when(KiStyleHolder.current) {
    KiStyle.COMIC -> comicTable
    KiStyle.CLAY -> clayTable
    KiStyle.RETRO -> retroTable
    KiStyle.CLASSIC -> classicTable
    KiStyle.PATOGH -> patoghTable
}
internal val FeltInk get() = tableColors.ink
internal val FeltBlue get() = tableColors.blue
internal val FeltCream = Color(0xfffff9ec)
internal val FeltGold get() = tableColors.gold
internal val FeltMuted get() = tableColors.muted
internal val Cherry = Color(0xffcf243d)
internal val PipInk = Color(0xff15283a)
internal val UnoColor.faName get() = when (this) {
    UnoColor.RED -> "قرمز"
    UnoColor.BLUE -> "آبی"
    UnoColor.GREEN -> "سبز"
    UnoColor.YELLOW -> "زرد"
}
internal val UnoColor.paint get() = when (this) {
    UnoColor.RED -> Color(0xffdf3a43)
    UnoColor.BLUE -> Color(0xff226ede)
    UnoColor.GREEN -> Color(0xff078860)
    UnoColor.YELLOW -> Color(0xfff5b52d)
}
internal val UnoCard.mark get() = when(kind) {
    UnoKind.SHIFT -> "◐"
    UnoKind.BATTERY -> "ϟ"
    UnoKind.ASSIST -> "⇉"
    UnoKind.NUMBER -> number.toPersianDigits()
    UnoKind.SKIP -> "⊘"
    UnoKind.REVERSE -> "⇄"
    UnoKind.DRAW_TWO -> "+۲"
    UnoKind.WILD_DRAW_FOUR -> "+۴"
    UnoKind.WILD -> ""
}

internal data class DeskCard(
    val key: String, val label: String, val face: String,
    val suit: Suit? = null, val hue: UnoColor? = null, val tile: Int = -1,
) {
    constructor(card: Card) : this(card.id, card.persianName, card.rank.label.toPersianDigits(), suit = card.suit, tile = card.tile)
    constructor(card: UnoCard, label: String? = null) : this(
        card.id.toString(), label ?: listOfNotNull(card.color?.faName, when(card.kind) {
            UnoKind.WILD -> "تغییر رنگ"
            UnoKind.REVERSE -> "برعکس"
            UnoKind.SKIP -> "رد نوبت"
            else -> card.mark
        }).joinToString(" "), card.mark, hue = card.color, tile = when(card.kind) {
            UnoKind.WILD -> 116
            UnoKind.WILD_DRAW_FOUR -> 117
            else -> 52 + (card.color?.ordinal ?: 0) * 16 + when(card.kind) {
                UnoKind.NUMBER -> card.number.coerceIn(0,9)
                UnoKind.SKIP -> 10
                UnoKind.REVERSE -> 11
                UnoKind.DRAW_TWO -> 12
                UnoKind.SHIFT -> 13
                UnoKind.BATTERY -> 14
                else -> 15
            }
        }
    )
}

@Composable
internal fun DeskAvatar(index: Int, modifier: Modifier = Modifier) {
    val i = index.mod(5)
    Canvas(modifier.clip(CircleShape)) {
        fun dot(c:Color,x:Float,y:Float,r:Float) = drawCircle(c,r,Offset(x,y))
        val bg = listOf(0xffffa75e,0xff96c6ef,0xffe9accc,0xff79d9b8,0xfff4bf53)
        val skin = listOf(0xffffcea4,0xffb8754e,0xfffcbd95,0xffd89562,0xfff6b77e)
        val hair = Color(listOf(0xff3c2343,0xff39211d,0xff693438,0xff193a44,0xff352629)[i])
        val dark = Color(0xff281f28)
        scale(size.width/60f,size.height/60f,Offset.Zero) {
            drawRect(Color(bg[i]),size=Size(60f,60f))
            dot(hair,30f,26f,21f)
            if (i%2==0) drawRoundRect(hair,Offset(9f,22f),Size(42f,21f),CornerRadius(7f))
            dot(Color(listOf(0xfff75848,0xff286484,0xff7867ca,0xffffca44,0xff295858)[i]),30f,65f,21f)
            drawRoundRect(Color(skin[i]),Offset(14f,12f),Size(32f,37f),CornerRadius(15f))
            if(i%2==0) {
                rotate(-30f,Offset(23f,15f)) { drawOval(hair,Offset(10f,8f),Size(26f,14f)) }
                rotate(37f,Offset(39f,15f)) { drawOval(hair,Offset(28f,9f),Size(22f,12f)) }
            } else {
                for (j in 0..3) dot(hair,16f+j*9,if(j==0 || j==3) 14f else 11f,8f)
            }
            for(x in listOf(23f,37f)) {
                dot(dark,x,30f,1.9f)
                if(i==1 || i==4) drawCircle(dark,6f,Offset(x,30f),style=Stroke(1.7f))
            }
            if(i==1 || i==4) drawLine(dark,Offset(29f,30f),Offset(31f,30f),1.7f)
            drawArc(dark,28f,124f,false,Offset(25f,33f),Size(10f,7f),style=Stroke(2.4f,cap=StrokeCap.Round))
        }
    }
}

@Composable
internal fun FeltBoard(blue:Boolean,modifier:Modifier) {
    val table = tableColors
    val skin = LocalFeltSkin.current
    val ctx=LocalContext.current
    val flecks = remember {
        val light=ctx.getSharedPreferences("cardDisplay",0).getBoolean("light",false)
        val rng = Random(31)
        List(if(light) 0 else 1700) { Offset(rng.nextFloat(),rng.nextFloat()) }
    }
    // Keep the static rail and felt in their own display list while the cards move.
    Canvas(modifier.graphicsLayer { }) {
        val d = minOf(size.width/320f,size.height/270f)
        fun oval(inset:Float,tone:Brush,shift:Float=0f) {
            val p=inset*d
            drawOval(tone,Offset(p,p+shift*d),Size(size.width-2*p,size.height-2*p))
        }
        oval(0f,SolidColor(if(table==comicTable) Color(0xff020913) else Color(0xff532e22)),6f)
        oval(0f,Brush.linearGradient(table.rail))
        oval(8f,SolidColor(table.gold))
        oval(10f,SolidColor(Color(0xff573420)))
        val tones = if (skin=="feltRuby") listOf(Color(0xffa63659),Color(0xff751836),Color(0xff370e26))
            else if (skin=="feltSpring") listOf(Color(0xff32ad92),Color(0xff197355),Color(0xff103934))
            else if (skin=="feltYalda") listOf(Color(0xffcd6549),Color(0xff882037),Color(0xff35112c))
            else if (skin=="feltIris") listOf(Color(0xff7959ce),Color(0xff523792),Color(0xff201940))
            else if (blue && table == patoghTable) listOf(Color(0xff336daa),Color(0xff204f7f),Color(0xff152e53))
            else table.felt
        oval(11f, Brush.radialGradient(tones,center,max(size.width,size.height)*.53f))
        if (table == retroTable || table == classicTable) {
            val retro = table == retroTable
            fun pinstripe(inset:Float,width:Float,tone:Color) {
                val r = inset*d
                drawOval(tone,Offset(r,r),Size(size.width-2*r,size.height-2*r),style=Stroke(width*d))
            }
            if (retro) {
                pinstripe(3f,4f,Color(0xff3c2116))
                pinstripe(6f,3f,Color(0xfffbc154))
                pinstripe(9f,3f,Color(0xff138579))
                pinstripe(12f,2f,Color(0xffffebc1))
                if (flecks.isNotEmpty()) for(i in 0 until 24) {
                    val a = Math.PI*i/12
                    val dir=Offset(center.x*kotlin.math.cos(a).toFloat(),center.y*kotlin.math.sin(a).toFloat())
                    drawLine(Color(0x13ffca6c),center+dir*.28f,center+dir*.84f,9f*d)
                }
            } else {
                pinstripe(2f,2f,Color(0xfff6dcff))
                pinstripe(8f,4f,Color(0x99402e84))
                pinstripe(11f,1.5f,Color(0x99a9efff))
                if (flecks.isNotEmpty()) for(i in 0 until 12) {
                    val a = Math.PI*(i+.3f)/6
                    val pos=center+Offset(center.x*kotlin.math.cos(a).toFloat(),center.y*kotlin.math.sin(a).toFloat())*.73f
                    val r=d*(4f+(i%3)*3f)
                    drawCircle(Color(0x16e9d8ff),r,pos)
                    drawCircle(Color(0x44e9dcff),r,pos,style=Stroke(d))
                    drawCircle(Color(0x77ffffff),r*.16f,pos-Offset(r*.32f,r*.42f))
                }
            }
        } else if (table == clayTable) {
            // Rounded, hand-pressed rim with a recessed inner lip.
            fun band(p:Float,width:Float,brush:Brush) {
                val inset=p*d
                drawOval(brush,Offset(inset,inset),Size(size.width-2*inset,size.height-2*inset),
                    style=Stroke(width*d))
            }
            band(7f,14f,Brush.linearGradient(listOf(Color(0xffffdd9f),Color(0xfff0a350),Color(0xff9f4823))))
            band(4f,3.8f,Brush.linearGradient(listOf(Color(0xfffff5cd),Color(0x66ffcf91),Color(0x55562712))))
            band(14f,6f,Brush.linearGradient(listOf(Color(0x990c170f),Color(0x55231004),Color(0x66ffe2a1))))
        } else if (table == comicTable) {
            for ((p,w) in listOf(2f to 4f,10f to 4f)) {
                drawOval(Color(0xff04132b),Offset(p*d,p*d),Size(size.width-2*p*d,size.height-2*p*d),style=Stroke(w*d))
            }
            if (flecks.isNotEmpty()) for (i in 0 until 36) {
                val a = i * Math.PI / 18
                val dir = Offset(center.x*kotlin.math.cos(a).toFloat(),center.y*kotlin.math.sin(a).toFloat())
                drawLine(Color(0x30031b38),center+dir*.84f,center+dir*(if(i%3==0).59f else .72f),d*2.5f)
            }
        }
        val inset=20f*d
        drawOval(FeltCream.copy(alpha=.36f),Offset(inset,inset),Size(size.width-2*inset,size.height-2*inset),
            style=Stroke(d,pathEffect=PathEffect.dashPathEffect(floatArrayOf(d*4,d*4))))
        if(table == comicTable && flecks.isNotEmpty()) {
            for(y in -18..18) for(x in -16..16) {
                val u=(x + (y and 1)*.5f)/17f
                val v=y/19f
                if(u*u+v*v < .75f) drawCircle(Color(0x37021B36),d*1.35f,
                    Offset((1+u)*center.x,(1+v)*center.y))
            }
        } else flecks.forEach {
            val u=(it.x-.5f)*2
            val v=(it.y-.5f)*2
            if (u*u+v*v<.80f) drawCircle(Color.White.copy(.066f),d*.68f,Offset(it.x*size.width,it.y*size.height))
        }
    }
}

@Composable
internal fun DeskBack(width:Dp,modifier:Modifier=Modifier) {
    if (LocalKiStyle.current.illustrated && LocalBackSkin.current.isBlank()) {
        val shape = RoundedCornerShape(width*.13f)
        Box(modifier.width(width).height(width*1.42f).shadow(3.dp,shape).clip(shape)) {
            CardArtwork(118,width)
        }
        return
    }
    val ink = when(LocalBackSkin.current) {
        "backRuby" -> Color(0xff951b45)
        "backSpring" -> Color(0xff146d58)
        "backYalda" -> Color(0xffbd3f2a)
        "backIris" -> Color(0xff6041bd)
        else -> Color(0xff23466b)
    }
    val corner=RoundedCornerShape(width*.13f)
    Canvas(modifier.width(width).height(width*1.42f).shadow(3.dp,corner).background(FeltCream,corner)) {
        val w=size.width
        val h=size.height
        val b=w*.055f
        val gold=Color(0xffffce77)
        drawRoundRect(ink,Offset(b,b),Size(w-2*b,h-2*b),CornerRadius(b))
        val edge=Rect(b,b,w-b,h-b)
        clipRect(edge.left,edge.top,edge.right,edge.bottom) {
            for(i in -12..12) {
                val x=w*i/7f
                drawLine(Color.White.copy(.14f),Offset(x,0f),Offset(x+h,h),w*.012f)
                drawLine(Color.White.copy(.14f),Offset(x,0f),Offset(x-h,h),w*.012f)
            }
        }
        drawRoundRect(gold.copy(.7f),Offset(b*2,b*2),Size(w-4*b,h-4*b),CornerRadius(b),style=Stroke(w*.015f))
        fun polygon(vararg points:Float) = Path().apply {
            moveTo(points[0]*w,points[1]*h)
            for(i in 2 until points.size step 2) lineTo(points[i]*w,points[i+1]*h)
            close()
        }
        val diamond=polygon(.5f,.2f,.81f,.5f,.5f,.8f,.19f,.5f)
        drawPath(diamond,Color(0xff153453))
        drawPath(diamond,gold,style=Stroke(w*.019f))
        drawPath(polygon(.31f,.43f,.43f,.49f,.5f,.38f,.57f,.49f,.69f,.43f,.64f,.58f,.36f,.58f),gold)
        drawLine(gold,Offset(.37f*w,h*.61f),Offset(.63f*w,h*.61f),w*.024f)
    }
}

@Composable
internal fun ColorShape(hue:UnoColor?,modifier:Modifier,ink:Color?=null) {
    Canvas(modifier) {
        val c=ink?:hue?.paint?:FeltCream
        val w=size.minDimension
        when(hue) {
            UnoColor.RED -> drawCircle(c)
            UnoColor.GREEN -> drawRect(c)
            UnoColor.BLUE -> rotate(45f) { drawRect(c,Offset(w*.154f,w*.154f),Size(w*.69f,w*.69f)) }
            UnoColor.YELLOW -> drawPath(Path().apply { moveTo(w/2,0f);lineTo(w,w);lineTo(0f,w);close() },c)
            null -> for((i,color) in UnoColor.entries.withIndex()) rotate(i*90f) {
                drawRoundRect(color.paint,Offset(w*.035f,w*.035f),Size(w*.445f,w*.445f),CornerRadius(w*.15f))
            }
        }
    }
}

// card_faces.png is shared with the web client. See art/card-faces.cjs.
internal val Card.tile get() = suit.ordinal * 13 + (rank.order - 1) % 13
// One decode for the table, hand, history and moving cards together.
private val sheets = android.util.LruCache<Int,ImageBitmap>(1)

@Composable
internal fun CardArtwork(tile: Int, width: Dp) {
    val resources = LocalContext.current.resources
    val style = LocalKiStyle.current
    val resource = when(style) {
        KiStyle.CLAY -> R.drawable.theme_clay
        KiStyle.COMIC -> R.drawable.theme_comic
        KiStyle.RETRO -> R.drawable.theme_retro
        KiStyle.CLASSIC -> R.drawable.theme_classic
        KiStyle.PATOGH -> R.drawable.card_faces
    }
    val sheet = remember(resource) {
        sheets.get(resource) ?: ImageBitmap.imageResource(resources,resource).also { sheets.put(resource,it) }
    }
    Canvas(Modifier.fillMaxSize()) {
        drawImage(sheet, srcOffset = IntOffset(tile % 13 * 120, tile / 13 * 168),
            srcSize = IntSize(120,168), dstSize = IntSize(size.width.roundToInt(),size.height.roundToInt()))
        if (!style.illustrated && width < 56.dp) drawRect(Color(0xfffffcf6), Offset(size.width * .5f, size.height * .76f),
            Size(size.width * .5f, size.height * .24f))
    }
}

@Composable
internal fun DeskFace(card:DeskCard,width:Dp,modifier:Modifier=Modifier,raised:Boolean=false,marked:Boolean=false) {
    val shape=RoundedCornerShape(width*.135f)
    val ratio = androidx.compose.ui.platform.LocalDensity.current.fontScale
    fun font(n:Float)=(width.value*n/ratio).sp
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val style = LocalKiStyle.current
        if (card.suit != null || (style.illustrated && card.tile >= 0)) {
            Box(modifier.width(width).height(width*1.4f).shadow(if(raised) 9.dp else 3.dp,shape)
                .border(if(raised) 2.5.dp else 1.dp, if(raised) FeltGold else if(style == KiStyle.COMIC) Color(0xff05152b) else Color(0xffdacfb9),shape)
                .clip(shape).semantics { contentDescription = card.label }) {
                CardArtwork(card.tile,width)
                if(marked) Text("✓",Modifier.align(Alignment.BottomEnd).background(FeltGold,CircleShape).size(width*.37f),
                    textAlign=TextAlign.Center,fontWeight=FontWeight.Black,fontSize=font(.26f),lineHeight=font(.35f),color=FeltInk)
            }
            return@CompositionLocalProvider
        }
        Box(modifier.width(width).height(width*1.42f).shadow(if(raised) 9.dp else 3.dp,shape)
            .background(FeltCream,shape).then(if(raised) Modifier.border(2.5.dp,FeltGold,shape) else Modifier)
            .padding(width*.055f),contentAlignment=Alignment.Center) {
            val fill=card.hue?.paint?:Color(0xff2a3151)
            val ink=if(card.hue==UnoColor.YELLOW) Color(0xff452d10) else FeltCream
            val inner=RoundedCornerShape(width*.088f)
            Box(Modifier.fillMaxSize().background(fill,inner).clip(inner).padding(width*.04f)
                .border(.65.dp,Color.White.copy(.31f),inner),contentAlignment=Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val h=size.height
                    drawLine(Color.White.copy(.085f),Offset(0f,h*.73f),Offset(size.width,h*.29f),h*.24f)
                }
                ColorShape(card.hue,Modifier.align(Alignment.TopStart).padding(width*.064f).size(width*.15f),ink)
                ColorShape(card.hue,Modifier.align(Alignment.BottomEnd).padding(width*.064f).size(width*.15f).rotate(180f),ink)
                if(card.hue==null) ColorShape(null,Modifier.size(width*.56f).rotate(45f))
                if(card.face.isNotBlank()) Text(card.face,Modifier.then(if(card.hue==null) Modifier.background(PipInk.copy(.85f),CircleShape) else Modifier),
                    fontSize=font(if(card.face.length>1) .48f else .72f),lineHeight=font(.85f),fontWeight=FontWeight.Black,
                    textAlign=TextAlign.Center,maxLines=1,color=ink)
            }
            if(marked) Text("✓",Modifier.align(Alignment.BottomEnd).background(FeltGold,CircleShape).size(width*.37f),
                textAlign=TextAlign.Center,fontWeight=FontWeight.Black,fontSize=font(.26f),lineHeight=font(.35f),color=FeltInk)
        }
    }
}
