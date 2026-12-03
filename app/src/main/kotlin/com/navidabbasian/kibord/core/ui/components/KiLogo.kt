package com.navidabbasian.kibord.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.ui.theme.SwissRed
import com.navidabbasian.kibord.core.ui.theme.SwissRedBright
import com.navidabbasian.kibord.core.ui.theme.kiExtras

/**
 * نشان «کی برد؟»ی سوئیسی: مربعِ مشکی با بُرشِ نیم‌دایره، و نیم‌دایره‌ی قرمزِ مجاور که
 * دایره را کامل می‌کند. چون بُرش واقعاً بریده می‌شود (نه با رنگ زمینه پر شود)، روی هر
 * زمینه‌ای — حتی رنگی — درست دیده می‌شود.
 *
 * نسبت‌ها از art/brand/logo_mark.svg: مربع ۲۴۸، دایره‌ی شعاع ۱۲۴ با مرکز روی لبه‌ی مربع.
 */
@Composable
fun KiLogoMark(
    width: Dp,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onBackground,
    red: Color = if (kiExtras.isDark) SwissRedBright else SwissRed,
) {
    Canvas(modifier = modifier.width(width).aspectRatio(372f / 248f)) {
        val u = size.width / 372f
        val circle = androidx.compose.ui.geometry.Rect(Offset(124f * u, 0f), Size(248f * u, 248f * u))
        // مربعِ بریده: از بالا-چپ تا بالا-راست، کمانِ رو به چپ (بُرش)، و پایین
        val body = Path().apply {
            moveTo(0f, 0f)
            lineTo(248f * u, 0f)
            arcTo(circle, startAngleDegrees = -90f, sweepAngleDegrees = -180f, forceMoveTo = false)
            lineTo(0f, 248f * u)
            close()
        }
        drawPath(body, ink)
        // نیمه‌ی راستِ دایره
        val right = Path().apply {
            moveTo(248f * u, 0f)
            arcTo(circle, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = false)
            close()
        }
        drawPath(right, red)
    }
}

/** «کی برد؟» با «؟»ی قرمز */
@Composable
fun KiWordmark(
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onBackground,
    accent: Color = if (kiExtras.isDark) SwissRedBright else SwissRed,
) {
    Text(
        text = buildAnnotatedString {
            append("کی برد")
            withStyle(SpanStyle(color = accent)) { append("؟") }
        },
        style = MaterialTheme.typography.displayMedium.copy(fontSize = fontSize, fontWeight = FontWeight.Black),
        color = color,
        modifier = modifier,
        maxLines = 1,
    )
}

/** نشان + نام در یک ردیف */
@Composable
fun KiLogoLockup(
    markWidth: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        KiLogoMark(width = markWidth)
        Spacer(modifier = Modifier.width(markWidth * 0.3f))
        KiWordmark(fontSize = fontSize)
    }
}
