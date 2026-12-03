package com.navidabbasian.kibord.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.RectangleShape
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.theme.isSwissStyle
import com.navidabbasian.kibord.core.ui.theme.kiHardShadow
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.shadowColor

/** کارت شیشه‌ای تم‌آگاه — سنگ‌بنای زبان بصری اپ */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    strong: Boolean = false,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    tilt: Float = 0f,
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = kiExtras
    val swiss = isSwissStyle
    // سوئیسی: کارت تخت، لبه‌ی تیز، خط مویی؛ کج‌شدن و گردی حذف می‌شود
    val skinned = isSkinnedStyle
    val skin = kiSkin
    val shape = when {
        swiss -> RectangleShape
        skinned -> kiShape(cornerRadius)
        else -> RoundedCornerShape(cornerRadius)
    }
    val borderWidth = when {
        skinned -> if (strong) skin.borderWidth else (skin.borderWidth - 1.dp).coerceAtLeast(2.dp)
        swiss && strong -> 1.5.dp
        else -> 1.dp
    }
    val fill = containerColor ?: if (strong) extras.glassStrong else extras.glass
    val border = borderColor ?: if (strong || skinned) extras.glassBorderStrong else extras.glassBorder
    // سوئیسی کج نمی‌شود؛ سبک‌های پوسته‌دار کجی را با ضریب خودشان می‌گیرند (گرافیتی بیشتر، رترو کمتر)
    val modifier = (if (!swiss && tilt != 0f) modifier.graphicsLayer { rotationZ = kiTilt(tilt) } else modifier)
        .let { if (skinned) it.kiHardShadow(shape, extras.shadowColor, skin.shadowOffset) else it }

    if (onClick != null) {
        Card(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = fill,
                disabledContainerColor = fill.copy(alpha = fill.alpha * 0.55f)
            ),
            border = BorderStroke(borderWidth, border),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = fill),
            border = BorderStroke(borderWidth, border),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    }
}
