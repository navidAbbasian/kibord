package com.navidabbasian.kibord.core.cards

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LocalDieTone=compositionLocalOf<Color?> { null }
internal val LocalMarks=compositionLocalOf<List<Color?>> { emptyList() }
internal fun trimTone(id:String?,pale:Boolean=false):Color?=when(id) {
    "trimAmber" -> if(pale)Color(0xffffd681) else Color(0xffed9229)
    "trimIce" -> if(pale)Color(0xff91eafa) else Color(0xff279bdc)
    else -> null
}
