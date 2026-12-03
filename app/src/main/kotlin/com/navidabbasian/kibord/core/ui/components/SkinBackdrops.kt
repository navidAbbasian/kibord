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
                KiBackdrop.PIXEL_GRID -> drawPixelGrid(palette)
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

/** پیکسلی: صفحه‌ی شطرنجیِ کم‌رنگ از «پیکسل»های درشت + چند ستاره‌ی پیکسلی */
private fun DrawScope.drawPixelGrid(p: KiPalette) {
    val cell = 14.dp.toPx()
    val tint = (if (p.dark) Color.White else p.ink).copy(alpha = if (p.dark) 0.035f else 0.05f)
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if ((r + c) % 2 == 0) drawRect(tint, Offset(c * cell, r * cell), Size(cell, cell))
        }
    }
    // ستاره‌های پیکسلی: مختصات ثابت (نسبی)، اندازه‌ی ۱ تا ۲ پیکسلِ درشت
    val unit = 4.dp.toPx()
    val stars = listOf(
        0.12f to 0.08f, 0.86f to 0.05f, 0.55f to 0.16f, 0.30f to 0.28f, 0.92f to 0.34f,
        0.08f to 0.47f, 0.70f to 0.58f, 0.40f to 0.70f, 0.95f to 0.76f, 0.18f to 0.88f, 0.62f to 0.93f,
    )
    stars.forEachIndexed { i, (fx, fy) ->
        val x = (fx * size.width / unit).toInt() * unit
        val y = (fy * size.height / unit).toInt() * unit
        val color = p.accents[(i * 3) % p.accents.size].copy(alpha = if (p.dark) 0.55f else 0.35f)
        drawRect(color, Offset(x, y), Size(unit, unit))
        if (i % 3 == 0) { // ستاره‌ی «به‌علاوه»
            drawRect(color, Offset(x - unit, y), Size(unit, unit))
            drawRect(color, Offset(x + unit, y), Size(unit, unit))
            drawRect(color, Offset(x, y - unit), Size(unit, unit))
            drawRect(color, Offset(x, y + unit), Size(unit, unit))
        }
    }
    // «زمین» پله‌ای در پایین
    val ground = 10.dp.toPx()
    drawRect(p.accents[3].copy(alpha = if (p.dark) 0.30f else 0.30f), Offset(0f, size.height - ground), Size(size.width, ground))
    drawRect(p.accents[3].copy(alpha = if (p.dark) 0.16f else 0.16f), Offset(0f, size.height - ground * 2), Size(size.width, ground))
}
