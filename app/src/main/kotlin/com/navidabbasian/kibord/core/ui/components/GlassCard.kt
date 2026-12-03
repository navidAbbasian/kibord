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
import com.navidabbasian.kibord.core.ui.theme.isSwissStyle
import com.navidabbasian.kibord.core.ui.theme.kiExtras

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
    val shape = if (swiss) RectangleShape else RoundedCornerShape(cornerRadius)
    val borderWidth = if (swiss && strong) 1.5.dp else 1.dp
    val fill = containerColor ?: if (strong) extras.glassStrong else extras.glass
    val border = borderColor ?: if (strong) extras.glassBorderStrong else extras.glassBorder
    val modifier = if (!swiss && tilt != 0f) modifier.graphicsLayer { rotationZ = tilt } else modifier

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
