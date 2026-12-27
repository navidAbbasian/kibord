package com.navidabbasian.kibord.online.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.protocol.*

internal fun victoryNames(players: List<Person>, me: Int, winners: List<Int>, inactive: Int?): List<String> {
    if (inactive != null || me !in winners || winners.any { it !in players.indices }) return emptyList()
    return winners.distinct().map { players[it].name }
}

@Composable
internal fun ResultBanner(gameTitle: String, players: List<Person>, me: Int, winners: List<Int>, inactive: Int? = null) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(420)) }
    val title = when {
        inactive != null -> "بازی بدون برنده تموم شد"
        winners.isEmpty() -> "مساوی شد!"
        me in winners -> "بردی!"
        else -> "باختی"
    }
    val gold = Color(0xFFFFCE68)
    val green = Color(0xFF80E4BB)
    val red = Color(0xFFFFAB97)
    Column(Modifier.fillMaxWidth().graphicsLayer {
        alpha = progress.value
        translationY = -28.dp.toPx()*(1-progress.value)
    }.background(Color(0xFF102E35), RoundedCornerShape(20.dp)).padding(14.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
        if (winners.any { players.getOrNull(it)?.winx=="winxGold" })
            Text("✨ 🏆 ✨",fontSize=24.sp,modifier=Modifier.graphicsLayer {
                scaleX=.3f+progress.value*.7f
                scaleY=scaleX
            })
        Text(title, color=gold, fontSize=21.sp, fontWeight=FontWeight.Black)
        players.indices.sortedBy { when (it) { inactive -> -1; in winners -> 0; else -> 1 } }.forEach { i ->
            val (role,ink) = when {
                i == inactive -> "غایب · ۲۰−" to red
                inactive != null -> "بدون تغییر" to Color.White
                winners.isEmpty() -> "مساوی" to Color.White
                i in winners -> "برنده" to green
                else -> "بازنده" to red
            }
            Row(Modifier.fillMaxWidth().background(ink.copy(.09f),RoundedCornerShape(14.dp)).padding(8.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                PlayerAvatar(players[i].avatar,Modifier.size(34.dp),i%5)
                Text(players[i].frame + players[i].name + if (me == i) " (تو)" else "",Modifier.weight(1f),color=Color.White,fontWeight=FontWeight.Bold)
                Text(role,color=ink,fontWeight=FontWeight.Black)
            }
        }
        val names = victoryNames(players, me, winners, inactive)
        if (names.isNotEmpty()) {
            com.navidabbasian.kibord.core.ui.components.ShareVictoryButton(
                gameTitle = "$gameTitle آنلاین",
                gameEmoji = "🏆",
                winnerText = names.singleOrNull() ?: "تیم ما",
                scoreLines = if (names.size == 1) emptyList() else names.map { it to "برنده" },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
