package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.navidabbasian.kibord.protocol.GameKind

private val ivory = Color(0xFFFFF8E3)
private val ink = Color(0xFF1F2343)
private val coral = Color(0xFFFF4957)
private val honey = Color(0xFFFFCC4C)
private val blue = Color(0xFF36CEFF)

private fun GameKind.palette() = when(this) {
    GameKind.DOOZ -> 0xFF4FBAFF to 0xFF294BD3
    GameKind.BACKGAMMON -> 0xFFFFAF4B to 0xFFAC3918
    GameKind.LUDO -> 0xFF42DFC3 to 0xFF007670
    GameKind.UNO -> 0xFFFF686C to 0xFFC3134B
    GameKind.KHAJ -> 0xFF48BD93 to 0xFF095041
    GameKind.HOKM -> 0xFF7F7BFF to 0xFF4932A9
    GameKind.SHELEM -> 0xFF2EB6B5 to 0xFF17447E
    GameKind.NAMES -> 0xFF8FCA41 to 0xFF158052
    GameKind.MAFIA -> 0xFFDA566C to 0xFF491738
    GameKind.SPY -> 0xFF6793E8 to 0xFF17264C
    GameKind.INFILTRATOR -> 0xFFCA7AF9 to 0xFF6226A3
}

/** Vector miniatures use the same physical orientation in Persian and Latin layouts. */
@Composable
internal fun GameArt(game: GameKind, modifier: Modifier,transparent:Boolean=false) {
    Canvas(modifier.clipToBounds()) {
        if(!transparent) {
            val (a,b) = game.palette()
            drawRect(Brush.linearGradient(listOf(Color(a), Color(b)), Offset.Zero, Offset(size.width*.45f,size.height)))
            drawCircle(Color.White.copy(.08f), size.width*.56f, Offset(size.width*.12f,0f))
            drawCircle(ink.copy(.09f), size.width*.64f, Offset(size.width,size.height*1.1f))
        }
        val scale = minOf(size.width / 110f, size.height / 84f)
        translate(center.x,center.y) {
            scale(scale,scale,Offset.Zero) {
                for (p in listOf(Offset(-44f,14f),Offset(42f,-21f),Offset(-28f,-29f))) {
                    drawLine(ivory.copy(.65f),p-Offset(3f,0f),p+Offset(3f,0f),1.6f,StrokeCap.Round)
                    drawLine(ivory.copy(.65f),p-Offset(0f,3.8f),p+Offset(0f,3.8f),1.6f,StrokeCap.Round)
                }
                drawOval(ink.copy(.24f),Offset(-32f,23f),Size(66f,10f))
                when(game) {
                    GameKind.BACKGAMMON -> {
                        rotate(-10f,Offset.Zero) {
                            tile(Color(0xFF793719),-32,-25,64,55,5)
                            tile(Color(0xFFFFDA98),-29,-22,58,47,3)
                            repeat(8) { i ->
                                val x = -28+i*7
                                val color = if(i%2==0) Color(0xFF9F412B) else Color(0xFFDA8735)
                                poly(color,x,-22,x+7,-22,x+4,-3)
                                poly(color,x,25,x+7,25,x+4,6)
                            }
                            tile(Color(0xFF743521),-2,-23,4,50,1)
                            repeat(3) { i -> chip(-23,19-i*8,ivory); chip(23,-17+i*8,ink) }
                        }
                        rotate(14f,Offset(17f,9f)) { die(16,10) }
                    }
                    GameKind.LUDO -> {
                        rotate(12f,Offset.Zero) { pawn(18,6,honey) }
                        rotate(-9f,Offset.Zero) { pawn(-12,-1,coral) }
                        rotate(16f,Offset(2f,20f)) { die(3,19) }
                    }
                    GameKind.DOOZ -> rotate(-9f,Offset.Zero) {
                        for(x in listOf(-9f,9f)) {
                            drawLine(ivory, Offset(x,-27f),Offset(x,27f),3f,StrokeCap.Round)
                            drawLine(ivory, Offset(-27f,x),Offset(27f,x),3f,StrokeCap.Round)
                        }
                        for (x in listOf(-18f,0f,18f)) {
                            for (dir in listOf(-1,1)) {
                                drawLine(ink.copy(.35f),Offset(x-5,x+dir*5+2),Offset(x+5,x-dir*5+2),5f,StrokeCap.Round)
                                drawLine(honey,Offset(x-5,x+dir*5),Offset(x+5,x-dir*5),5f,StrokeCap.Round)
                            }
                        }
                        for (p in listOf(Offset(18f,-18f),Offset(-18f,0f),Offset(0f,18f)))
                            drawCircle(ivory,5.5f,p,style=Stroke(4f))
                    }
                    GameKind.UNO,GameKind.HOKM,GameKind.KHAJ,GameKind.SHELEM -> {
                        val colors = if(game==GameKind.UNO) listOf(blue,honey,coral) else listOf(ivory,ivory,ivory)
                        colors.forEachIndexed { i,c ->
                            rotate(i*23f-23,Offset(0f,25f)) {
                                tile(ink.copy(.4f),-17,-26,36,55,5)
                                tile(ivory,-18,-28,35,54,5)
                                if(game==GameKind.UNO) {
                                    tile(c,-16,-26,31,50,4)
                                    rotate(12f,Offset.Zero) { drawOval(ivory,Offset(-12f,-18f),Size(24f,35f)) }
                                    drawCircle(c,7f,Offset.Zero,style=Stroke(5f))
                                } else {
                                    val suit = if((i==2)==(game==GameKind.HOKM)) ink else coral
                                    drawCircle(suit,2.4f,Offset(-12f,-21f))
                                    if (suit==ink) {
                                        poly(suit,0,-15,-11,0,11,0)
                                        for(x in listOf(-5f,5f)) drawCircle(suit,6f,Offset(x,1f))
                                        poly(suit,0,1,-5,13,5,13)
                                    } else {
                                        poly(suit,0,13,-11,-1,11,-1)
                                        for(x in listOf(-5f,5f)) drawCircle(suit,6.4f,Offset(x,-5f))
                                    }
                                }
                            }
                        }
                        if(game==GameKind.KHAJ) {
                            drawCircle(ink,14f,Offset(5f,4f))
                            for (point in listOf(Offset(5f,-1f),Offset(0f,5f),Offset(10f,5f))) {
                                drawCircle(honey,4.6f,point)
                            }
                            poly(honey,5,4,1,13,9,13)
                        }
                        if(game==GameKind.SHELEM) poly(honey,-15,11,-6,16,0,6,7,16,15,11,12,25,-12,25)
                    }
                    GameKind.NAMES -> {
                        rotate(-10f,Offset.Zero) {
                            tile(ink,-23,-25,47,56,4)
                            tile(ivory,-23,-27,46,54,4)
                            repeat(5) { i -> tile(ink,-17+i*7,-31,3,9,1) }
                            repeat(4) { i -> tile(Color(0xFF77ABD6),-16,-14+i*9,31,2,1) }
                            tile(coral,10,-16,2,36,1)
                        }
                        rotate(32f,Offset(16f,5f)) {
                            tile(honey,12,-28,10,42,2)
                            tile(coral,12,-29,10,7,2)
                            poly(ink,12,13,22,13,17,25)
                        }
                    }
                    GameKind.SPY -> rotate(-11f,Offset.Zero) {
                        tile(ink,-30,-24,60,37,8)
                        tile(blue,-20,-20,40,9,3)
                        tile(ink,-10,-15,20,21,5)
                        for (x in listOf(-17f,17f)) {
                            val p = Offset(x,6f)
                            drawCircle(ink,19f,p)
                            drawCircle(ivory,15f,p)
                            drawCircle(Color(0xFF116CBB),12f,p)
                            drawCircle(blue,9f,p+Offset(1f,2f))
                            drawCircle(Color.White,4f,p+Offset(-4f,-4f))
                            drawCircle(Color.White.copy(.65f),2f,p+Offset(6f,3f))
                        }
                    }
                    GameKind.MAFIA -> {
                        val band = coral
                        poly(ink,-33,27,-26,12,-14,8,15,8,28,12,33,27)
                        poly(ivory,-14,10,0,26,14,10)
                        poly(band,-4,14,4,14,2,19,5,28,-5,28,-2,19)
                        drawCircle(ink,20f,Offset(0f,-3f))
                        for (x in listOf(-9f,9f)) {
                            rotate(if(x<0) 12f else -12f, Offset(x,1f)) {
                                drawOval(band,Offset(x-7,-3f),Size(14f,8f))
                                drawCircle(ivory,1.8f,Offset(x-2,0f))
                            }
                        }
                        rotate(-7f,Offset.Zero) {
                            poly(ink,-25,-7,-16,-31,0,-26,16,-31,24,-7)
                            tile(band,-21,-17,42,7,2)
                            tile(Color(0xFF10152B),-33,-10,66,6,3)
                        }
                    }
                    GameKind.INFILTRATOR -> {
                        drawLine(ink,Offset(6f,7f),Offset(27f,28f),11f,StrokeCap.Round)
                        drawLine(honey,Offset(10f,11f),Offset(27f,28f),7f,StrokeCap.Round)
                        drawCircle(ink,25f,Offset(-7f,-6f))
                        drawCircle(blue,21f,Offset(-7f,-6f))
                        drawOval(ivory,Offset(-25f,-16f),Size(36f,20f))
                        drawCircle(ink,9f,Offset(-6f,-6f))
                        drawCircle(ivory,3f,Offset(-9f,-9f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.tile(c:Color,x:Int,y:Int,w:Int,h:Int,r:Int) =
    drawRoundRect(c,Offset(x.toFloat(),y.toFloat()),Size(w.toFloat(),h.toFloat()),CornerRadius(r.toFloat()))
private fun DrawScope.poly(c:Color,vararg points:Int) {
    drawPath(Path().apply {
        moveTo(points[0].toFloat(),points[1].toFloat())
        for(i in 2 until points.size step 2) lineTo(points[i].toFloat(),points[i+1].toFloat())
        close()
    },c)
}
private fun DrawScope.die(x:Int,y:Int) {
    tile(ink.copy(.45f),x-11,y-8,23,22,5)
    tile(ivory,x-11,y-11,22,22,5)
    for (a in -1..1) for (b in -1..1) if (a*b!=0 || a==b)
        drawCircle(ink,2f,Offset(x+a*5.5f,y+b*5.5f))
}
private fun DrawScope.chip(x:Int,y:Int,c:Color) {
    drawCircle(ink.copy(.6f),4.5f,Offset(x.toFloat(),y+1f))
    drawCircle(c,4.1f,Offset(x.toFloat(),y.toFloat()))
}
private fun DrawScope.pawn(x:Int,y:Int,c:Color) {
    translate(x.toFloat(),y.toFloat()) {
        val shade = lerp(c,ink,.38f)
        poly(c,-5,-11,-14,15,14,15,5,-11)
        tile(shade,-17,14,34,10,5)
        tile(c,-17,10,34,10,5)
        drawCircle(shade,13f,Offset(0f,-9f))
        drawCircle(c,13f,Offset(0f,-12f))
        drawCircle(ivory.copy(.8f),3.7f,Offset(-5f,-17f))
    }
}
