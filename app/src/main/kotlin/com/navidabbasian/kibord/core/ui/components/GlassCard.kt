package com.navidabbasian.kibord.core.ui.components

import com.navidabbasian.kibord.core.ui.theme.illustratedSurface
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
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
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
    val skinned = isSkinnedStyle
    val skin = kiSkin
    val shape = if (skinned) kiShape(cornerRadius) else RoundedCornerShape(cornerRadius)
    val borderWidth = when {
        skinned -> if (strong) skin.borderWidth else (skin.borderWidth - 1.dp).coerceAtLeast(2.dp)
        else -> 1.dp
    }
    val fill = containerColor ?: if (strong) extras.glassStrong else extras.glass
    val border = borderColor ?: if (strong || skinned) extras.glassBorderStrong else extras.glassBorder
    // هر سبک کجی را با ضریب خودش می‌گیرد (پاتوق صفر، رترو کم، کلاسیک کامل)
    val modifier = (if (tilt != 0f) modifier.graphicsLayer { rotationZ = kiTilt(tilt) } else modifier)
        .let { if (skinned) it.kiHardShadow(shape, extras.shadowColor, skin.shadowOffset) else it.illustratedSurface(shape,2.dp) }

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
