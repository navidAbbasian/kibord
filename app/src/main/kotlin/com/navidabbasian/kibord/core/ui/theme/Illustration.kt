package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val ink = Color(0xff05152b)
private val umber = Color(0xff512310)

// Cache the contour and lighting per shape, including pills and custom outlines.
internal fun Modifier.illustratedSurface(shape: Shape, lift: Dp = 0.dp): Modifier {
    val style = KiStyleHolder.current
    if (!style.illustrated) return this
    return drawWithCache {
        val path = Path().apply {
            when (val outline = shape.createOutline(size,layoutDirection,this@drawWithCache)) {
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Generic -> addPath(outline.path)
            }
        }
        val comic = style == KiStyle.COMIC
        val retro = style == KiStyle.RETRO
        val classic = style == KiStyle.CLASSIC
        val glass = Brush.verticalGradient(0f to Color(0x5cffffff),.42f to Color(0x05fafaff),
            .44f to Color.Transparent,1f to Color(0x206037bb))
        val opal = Brush.linearGradient(listOf(Color.White.copy(.91f),Color(0x777eebff),Color(0xcfffaff1)))
        val h = lift.toPx()
        val edge = minOf(5.dp.toPx(), size.minDimension * .14f)
        val rim = Brush.linearGradient(listOf(Color.White.copy(.65f), Color.White.copy(.08f),
            umber.copy(.12f), umber.copy(.55f)), Offset.Zero, Offset(size.width*.14f,size.height))
        val light = Brush.verticalGradient(0f to Color.White.copy(.22f), .3f to Color.Transparent,
            .68f to Color.Transparent, 1f to umber.copy(.22f))
        val dots = Path()
        if (comic) {
            val step = 5.dp.toPx()
            for (j in 1..minOf(5,(size.height/step).toInt())) {
                for (i in 1..(8-j)) {
                    val pos = Offset(size.width-(i+j%2*.5f)*step,size.height-j*step)
                    dots.addOval(Rect(pos,step*.19f))
                }
            }
        }
        onDrawWithContent {
            if (h>0f) {
                if (retro) translate(h,h) { drawPath(path,Color(0xff462514)) }
                else if (classic) translate(0f,h) { drawPath(path,Color(0x42351c81)) }
                else if (comic) translate(h,h) { drawPath(path,ink) }
                else {
                    translate(0f,h*1.9f) { drawPath(path,umber.copy(.16f)) }
                    translate(0f,h) { drawPath(path,umber.copy(.52f)) }
                }
            }
            drawContent()
            clipPath(path) {
                if (retro) {
                    val depth = minOf(3.dp.toPx(),size.height*.06f)
                    for ((j,col) in listOf(Color(0xff177669),Color(0xffe99422),Color(0xffc24620)).withIndex()) {
                        drawRect(col, Offset(0f,size.height-depth*(j+1)), Size(size.width,depth))
                    }
                    drawPath(path,Color(0xff412218),style=Stroke(3.dp.toPx()))
                } else if (classic) {
                    drawPath(path,glass)
                    drawPath(path,opal,style=Stroke(2.8.dp.toPx()))
                    val r=minOf(7.dp.toPx(),size.minDimension*.12f)
                    val orb=Offset(size.width-2.8f*r,2.1f*r)
                    drawCircle(Color.White.copy(.33f),r,orb,style=Stroke(.9.dp.toPx()))
                    drawCircle(Color.White.copy(.72f),r*.21f,orb-Offset(.29f*r,.37f*r))
                } else if (comic) {
                    drawPath(dots,ink.copy(.23f))
                    drawPath(path,ink,style=Stroke(3.6.dp.toPx()))
                } else {
                    drawPath(path,light)
                    drawPath(path,rim,style=Stroke(edge*1.8f))
                    drawPath(path,umber.copy(.32f),style=Stroke(1.6.dp.toPx()))
                }
            }
        }
    }
}

internal fun DrawScope.dieRelief(body:Size,corner:CornerRadius) {
    val side = body.width
    when (KiStyleHolder.current) {
        KiStyle.RETRO -> {
            drawRoundRect(Color(0xff4c281a),size=body,cornerRadius=corner,style=Stroke(side*.05f))
            for((i,tone) in listOf(0xffcc4521,0xffffac2b,0xff167466).withIndex()){
                drawLine(Color(tone),Offset(side*(.24f+i*.17f),side*.915f),
                    Offset(side*(.41f+i*.17f),side*.915f),side*.05f)
            }
        }
        KiStyle.CLASSIC -> {
            drawRoundRect(Brush.linearGradient(listOf(Color.White,Color(0xffb49aff),Color(0xfff496ef))),
                size=body,cornerRadius=corner,style=Stroke(side*.055f))
            drawRoundRect(Color.White.copy(.42f),Offset(side*.12f,side*.075f),
                Size(side*.70f,side*.15f),CornerRadius(side*.07f))
        }
        KiStyle.CLAY -> {
            drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(.8f),.26f to Color.Transparent,
                .74f to Color.Transparent,1f to umber.copy(.48f),endY=side),size=body,cornerRadius=corner)
            drawArc(Color.White.copy(.85f),188f,70f,false,Offset(side*.07f,side*.07f),
                Size(side*.32f,side*.32f),style=Stroke(side*.05f,cap=StrokeCap.Round))
        }
        KiStyle.COMIC -> {
            drawRoundRect(ink,size=body,cornerRadius=corner,style=Stroke(side*.058f))
            for(i in 0..5) drawLine(ink.copy(.56f),Offset(side*(.33f+i*.09f),side*.94f),
                Offset(side*(.39f+i*.09f),side*.88f),side*.023f)
        }
        else -> Unit
    }
}

internal fun DrawScope.pipRelief(pos:Offset,r:Float) {
    if (KiStyleHolder.current != KiStyle.CLAY) return
    drawCircle(Color.White.copy(.86f),r*1.22f,pos+Offset(0f,r*.25f))
    drawCircle(umber.copy(.46f),r*1.17f,pos-Offset(0f,r*.12f))
}

internal fun DrawScope.pieceRelief(pos:Offset,r:Float,alpha:Float=1f) {
    when (KiStyleHolder.current) {
        KiStyle.RETRO -> {
            drawCircle(Color(0xff3f2019).copy(alpha),r,pos,style=Stroke(r*.14f))
            drawCircle(Color(0xffffb13b).copy(alpha*.9f),r*.77f,pos,style=Stroke(r*.075f))
        }
        KiStyle.CLASSIC -> {
            drawCircle(Color(0xffd0baff).copy(alpha),r,pos,style=Stroke(r*.13f))
            drawOval(Color.White.copy(.43f*alpha),pos-Offset(r*.58f,r*.69f),Size(r*1.12f,r*.44f))
        }
        KiStyle.CLAY -> {
            drawCircle(Brush.radialGradient(.5f to Color.Transparent, .85f to umber.copy(.10f*alpha),
                1f to umber.copy(.48f*alpha),center=pos,radius=r),r,pos)
            drawArc(Color.White.copy(.68f*alpha),207f,48f,false,pos-Offset(r*.79f,r*.79f),
                Size(r*1.58f,r*1.58f),style=Stroke(r*.115f,cap=StrokeCap.Round))
        }
        KiStyle.COMIC -> {
            drawCircle(ink.copy(alpha),r,pos,style=Stroke(r*.14f))
            drawArc(ink.copy(alpha),18f,65f,false,pos-Offset(r*.8f,r*.8f),
                Size(r*1.6f,r*1.6f),style=Stroke(r*.19f))
        }
        else -> Unit
    }
}
