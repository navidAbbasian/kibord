package com.navidabbasian.kibord.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.theme.isSwissStyle
import com.navidabbasian.kibord.core.ui.theme.kiHardShadow
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.shadowColor
import kotlin.math.cos
import kotlin.math.sin

/**
 * تنفس آرام: مقیاس عنصر به‌نرمی کم و زیاد می‌شود.
 * با phase متفاوت، عناصر هم‌زمان نفس نمی‌کشند و صفحه زنده‌تر است.
 */
fun Modifier.breathing(
    intensity: Float = 0.02f,
    periodMs: Int = 2600,
    phase: Float = 0f,
): Modifier = composed {
    // سوئیسی: بدون تنفس — عناصر ساکن و محکم‌اند
    if (isSwissStyle) return@composed Modifier
    val transition = rememberInfiniteTransition(label = "breath")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing)),
        label = "breath_t"
    )
    graphicsLayer {
        val s = 1f + intensity * sin(t + phase)
        scaleX = s
        scaleY = s
    }
}

/** درخشش لغزان: نوار نور مورب که هر چند ثانیه روی سطح می‌گذرد */
fun Modifier.shineSweep(periodMs: Int = 3400, phase: Float = 0f): Modifier = composed {
    if (isSwissStyle) return@composed Modifier
    val transition = rememberInfiniteTransition(label = "shine")
    val t by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing)),
        label = "shine_t"
    )
    drawWithContent {
        drawContent()
        val tt = (t + phase) % 2.2f - 0.6f
        val x = size.width * tt
        val band = size.width * 0.28f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                start = androidx.compose.ui.geometry.Offset(x - band, 0f),
                end = androidx.compose.ui.geometry.Offset(x + band, size.height)
            )
        )
    }
}

/**
 * جابه‌جایی صحنه‌ای بین فازهای بازی: صفحه‌ی جدید با پرش فنری و محو
 * وارد می‌شود و قبلی کوچک و محو می‌شود. key را کلاسِ فاز بدهید.
 */
@Composable
@Suppress("UnusedContentLambdaTargetStateParameter")
fun PhaseTransition(
    key: Any?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val swiss = isSwissStyle
    AnimatedContent(
        targetState = key,
        modifier = modifier,
        transitionSpec = {
            // سوئیسی: فقط یک محوشدنِ کوتاه و صاف — بدون پرش و مقیاس
            if (swiss) return@AnimatedContent fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
            (fadeIn(animationSpec = tween(260)) +
                scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                )) togetherWith (fadeOut(animationSpec = tween(160)) +
                scaleOut(targetScale = 1.06f, animationSpec = tween(180)))
        },
        label = "phase"
    ) { _ ->
        content()
    }
}

/** ایموجی معلق: بالا و پایین می‌رود و نرم تاب می‌خورد */
@Composable
fun BobbingEmoji(
    emoji: String,
    fontSize: TextUnit = 56.sp,
    modifier: Modifier = Modifier,
    phase: Float = 0f,
) {
    // سوئیسی: ایموجی ساکن و تک‌رنگ — شبیه پیکتوگرام
    if (isSwissStyle) {
        Text(text = emoji, fontSize = fontSize, modifier = modifier)
        return
    }
    val transition = rememberInfiniteTransition(label = "bob")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "bob_t"
    )
    Text(
        text = emoji,
        fontSize = fontSize,
        modifier = modifier.graphicsLayer {
            translationY = 10f * sin(t + phase)
            // کسینوس هم‌تناوب با سینوس است ولی هم‌فاز نیست — لوپ بی‌پرش می‌ماند
            rotationZ = 5f * cos(t + phase)
        }
    )
}

/** تیتر برچسبی: متن درشت روی استیکر رنگیِ کج */
@Composable
fun StickerTitle(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalGameAccent.current,
    rotation: Float = -2.5f,
    fontSize: TextUnit = 30.sp,
) {
    if (isSwissStyle) {
        // سوئیسی: تیتر ساده‌ی درشت + یک خط کوتاهِ اکسنت؛ بدون استیکر و کجی
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text.stripEmoji(),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = fontSize, fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            if (fontSize.value >= 22f) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .width(36.dp)
                        .height(3.dp)
                        .background(accent, RectangleShape)
                )
            }
        }
        return
    }
    if (isSkinnedStyle) {
        // پوسته‌دار: برچسب تخت با قابِ ضخیم و سایه‌ی سخت (کجیِ خودِ سبک)
        val skin = kiSkin
        val ink = kiExtras.glassBorderStrong
        val shape = kiShape(14.dp)
        Box(
            modifier = modifier
                .graphicsLayer { rotationZ = kiTilt(rotation) }
                .kiHardShadow(shape, kiExtras.shadowColor, skin.shadowOffset)
                .background(accent, shape)
                .border(skin.borderWidth, ink, shape)
                .padding(horizontal = 22.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = fontSize),
                color = bestContent(accent),
                textAlign = TextAlign.Center
            )
        }
        return
    }
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .background(accent, RoundedCornerShape(18.dp))
            .padding(horizontal = 22.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.displayMedium.copy(fontSize = fontSize),
            color = Color.White,
            textAlign = TextAlign.Center
        )
    }
}

private data class ConfettiPiece(
    val x: Float,       // موقعیت افقی نسبی
    val delay: Float,   // فاز شروع
    val size: Float,
    val colorIndex: Int,
    val sway: Float,    // دامنه‌ی تاب افقی
)

private val CONFETTI = List(36) { i ->
    // شبه‌تصادفی ثابت از روی اندیس — بدون Random تا بین فریم‌ها پایدار بماند
    val fx = ((i * 37) % 100) / 100f
    ConfettiPiece(
        x = fx,
        delay = ((i * 53) % 100) / 100f,
        size = 6f + ((i * 29) % 8),
        colorIndex = i % 8,
        sway = 14f + ((i * 17) % 22),
    )
}

/** بارش کاغذرنگی برای صفحات برنده — روی کل صفحه بکشید */
@Composable
fun ConfettiOverlay(
    modifier: Modifier = Modifier,
    colors: List<Color> = com.navidabbasian.kibord.core.ui.theme.teamColorsOnDark,
) {
    val swiss = isSwissStyle
    // سوئیسی: مربع‌های تخت و ساکن (بدون چرخش) با رنگ‌های پوستریِ تم
    val palette = if (swiss) kiExtras.teamColors else colors
    val transition = rememberInfiniteTransition(label = "confetti")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing)),
        label = "confetti_t"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        CONFETTI.forEach { p ->
            val progress = (t + p.delay) % 1f
            val y = progress * (h + 80f) - 40f
            val x = p.x * w + p.sway * density * sin(progress * 12f + p.delay * 6f)
            val alpha = when {
                progress < 0.08f -> progress / 0.08f
                progress > 0.85f -> (1f - progress) / 0.15f
                else -> 1f
            }
            val color = palette[p.colorIndex % palette.size]
            if (swiss) {
                val side = p.size * density * 0.8f
                drawRect(
                    color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = androidx.compose.ui.geometry.Offset(x - side / 2f, y - side / 2f),
                    size = androidx.compose.ui.geometry.Size(side, side),
                )
                return@forEach
            }
            rotate(degrees = progress * 720f + p.delay * 360f, pivot = androidx.compose.ui.geometry.Offset(x, y)) {
                drawRoundRect(
                    color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = androidx.compose.ui.geometry.Offset(x - p.size * density / 2f, y - p.size * density / 4f),
                    size = androidx.compose.ui.geometry.Size(p.size * density, p.size * density / 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * density)
                )
            }
        }
    }
}
