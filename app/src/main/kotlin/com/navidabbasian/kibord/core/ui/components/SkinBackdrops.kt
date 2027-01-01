package com.navidabbasian.kibord.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.KiBackdrop
import com.navidabbasian.kibord.core.ui.theme.KiPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * زمینه‌ی تمام‌صفحه‌ی سبک‌های پوسته‌دار. همه ساکن و ارزان‌اند (بدون انیمیشن)
 * و چیدمانشان ثابت است، پس بین فریم‌ها و اجراها پایدار می‌ماند.
 * نقش‌ها عمداً کم‌رنگ‌اند تا متن روی آن‌ها خوانا بماند.
 */
@Composable
internal fun SkinnedBackdrop(
    kind: KiBackdrop,
    palette: KiPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(palette.background)
            when (kind) {
                KiBackdrop.SUNBURST -> drawSunburst(palette)
                KiBackdrop.WARM -> drawRect(androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(Color(0x33ffc089),Color.Transparent), Offset(size.width*.12f,0f),size.width))
                KiBackdrop.HALFTONE -> {
                    val step = 9.dp.toPx()
                    val r = 1.15.dp.toPx()
                    val color = Color(0x30198fc3)
                    for (y in 0..(size.height/step).toInt()) {
                        for (x in 0..(size.width/step).toInt()) {
                            drawCircle(color,r,Offset((x+(y and 1)*.5f)*step,y*step))
                        }
                    }
                }
                else -> Unit
            }
        }
        content()
    }
}

/** رترو: پرتوهای خورشیدی از پایین صفحه + نوار سه‌رنگ دهه‌ی ۷۰ بالا */
private fun DrawScope.drawSunburst(p: KiPalette) {
    val w = size.width
    val h = size.height
    val ray = p.accents[1].copy(alpha = if (p.dark) 0.10f else 0.13f)
    val center = Offset(w / 2f, h * 1.02f)
    val reach = h * 1.4f
    val rays = 14
    for (i in 0 until rays step 2) {
        val a0 = PI + PI * i / rays
        val a1 = PI + PI * (i + 1) / rays
        val path = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + (cos(a0) * reach).toFloat(), center.y + (sin(a0) * reach).toFloat())
            lineTo(center.x + (cos(a1) * reach).toFloat(), center.y + (sin(a1) * reach).toFloat())
            close()
        }
        drawPath(path, ray)
    }
    // خورشیدِ هم‌مرکز پایین
    drawCircle(p.accents[2].copy(alpha = if (p.dark) 0.14f else 0.20f), radius = w * 0.34f, center = center)
    drawCircle(p.accents[0].copy(alpha = if (p.dark) 0.14f else 0.18f), radius = w * 0.22f, center = center)
    // نوار سه‌رنگ بالای صفحه
    val band = 5.dp.toPx()
    val colors = listOf(p.accents[0], p.accents[2], p.accents[4])
    colors.forEachIndexed { i, c ->
        drawRect(c, topLeft = Offset(0f, band * i), size = Size(w, band))
    }
}
