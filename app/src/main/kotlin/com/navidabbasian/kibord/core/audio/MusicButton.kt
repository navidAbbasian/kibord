package com.navidabbasian.kibord.core.audio

import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.LocalKiStyle
import com.navidabbasian.kibord.core.ui.theme.illustratedSurface
import com.navidabbasian.kibord.core.ui.theme.kiShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.settings.LocalSettingsRepository
import kotlinx.coroutines.launch

@Composable
fun MusicButton(modifier: Modifier = Modifier) {
    val repo=LocalSettingsRepository.current ?: return
    val enabled by repo.musicEnabled.collectAsState(true)
    val scope=rememberCoroutineScope()
    val height = LocalWindowInfo.current.containerSize.height
    val pixels = (height / 2f - with(LocalDensity.current) { 64.dp.toPx() }).coerceAtLeast(0f)
    var dy by remember(pixels){mutableFloatStateOf(0f)}
    val style = LocalKiStyle.current
    val shape = if (style == KiStyle.COMIC || style == KiStyle.RETRO) kiShape(9.dp) else CircleShape
    val fill = when (style) {
        KiStyle.CLAY -> Color(0xff176957)
        KiStyle.COMIC -> Color(0xff075093)
        KiStyle.CLASSIC -> Color(0xff472b75)
        KiStyle.RETRO -> Color(0xff773518)
        KiStyle.PATOGH -> Color(0xDB133337)
    }
    Surface(onClick={ scope.launch { repo.setMusicEnabled(!enabled) } },
        shape=shape,color=fill,
        modifier=modifier.offset { IntOffset(0,dy.toInt()) }.size(36.dp).illustratedSurface(shape).pointerInput(pixels) {
            detectVerticalDragGestures { change, amount ->
                change.consume()
                dy=(dy+amount).coerceIn(-pixels,pixels)
            }
        }.semantics {
            contentDescription="موسیقی بازی"
            stateDescription=if(enabled)"روشن" else "خاموش"
        }){
        Box(contentAlignment=Alignment.Center){
            Text(if(enabled)"♫" else "♫×",fontSize=16.sp,color=if(enabled)Color.White else Color.LightGray)
        }
    }
}
