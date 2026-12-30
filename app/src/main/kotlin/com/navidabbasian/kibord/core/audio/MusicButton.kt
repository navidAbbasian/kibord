package com.navidabbasian.kibord.core.audio

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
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
    val limit = (LocalConfiguration.current.screenHeightDp / 2 - 64).coerceAtLeast(0)
    val pixels = with(LocalDensity.current){limit.dp.toPx()}
    var dy by remember(pixels){mutableFloatStateOf(0f)}
    Surface(onClick={ scope.launch { repo.setMusicEnabled(!enabled) } },
        shape=CircleShape,color=Color(0xDB133337),
        modifier=modifier.offset { IntOffset(0,dy.toInt()) }.size(36.dp).pointerInput(pixels) {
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
