package com.navidabbasian.kibord.core.cards

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.protocol.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.hokm.engine.TrickCard
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

internal fun draftActions(draft: DraftView?) = when {
    draft == null || draft.picked != null -> emptyList()
    else -> listOf(if (draft.first == null) DeskAction("peek","دیدن اولی") else DeskAction("keep","برداشتن اولی"),
        DeskAction("skip","رد اولی و گرفتن دومی"))
}

@Composable
internal fun HandGrid(cards: List<Card>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (cards.size <= 4) cards.size.coerceAtLeast(1) else 5
        val w = minOf(64.dp,(maxWidth - 5.dp*(columns-1))/columns)
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            cards.chunked(columns).forEach { group ->
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    group.forEach { c ->
                        PlayingCard(c,Modifier.semantics { contentDescription = c.persianName },width=w)
                    }
                }
            }
        }
    }
}

/** The two parties see the faces. Everyone else only sees the movement between the two seats. */
@Composable
internal fun SwapFlight(id: Long, collector: Int, debtor: Int, me: Int, names: List<String>,
                        gave: Card?, took: Card?, modifier: Modifier = Modifier) {
    val progress = remember(id) { Animatable(0f) }
    LaunchedEffect(id) {
        progress.animateTo(1f, tween(2550, easing=LinearEasing))
    }
    val member = me == collector || me == debtor
    Column(modifier.widthIn(max=330.dp).background(FeltInk.copy(.97f),RoundedCornerShape(24.dp))
        .border(1.dp,FeltGold.copy(.56f),RoundedCornerShape(24.dp)).padding(16.dp),
        horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(10.dp)) {
        DeskText("وصول طلب",17,FeltGold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            for ((i, sender) in listOf(collector,debtor).withIndex()) {
                val receiver = if (sender == collector) debtor else collector
                val face = (if (i == 0) gave else took).takeIf { member }
                val t = ((progress.value-i*.09f)*3.2f).coerceIn(0f,1f)
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    DeskText(if (sender == me) "دادی" else "از "+names[sender],13,FeltMuted)
                    PlayingCard(face,Modifier.graphicsLayer {
                        alpha = t
                        translationY = (t-1)*size.height*.24f
                        translationX = (t-1)*size.width*(if (i==0) 1f else -1f)
                        rotationZ = (1-t)*(if (i==0) 17f else -17f)
                    },width=68.dp,faceUp=face!=null)
                    DeskText(if (receiver == me) "گرفتی" else "به "+names[receiver],14,FeltGold)
                }
            }
        }
    }
}

internal fun publicTricks(played: List<Card>, size: Int, first: Int, trump: Suit?): List<WonHand> {
    var leader = first
    return played.chunked(size).filter { it.size == size }.map { group ->
        val cards = group.mapIndexed { i,c -> TrickCard((leader+i)%size,c) }
        leader = cards[trickWinnerIndex(group,trump)].seat
        WonHand(leader,cards)
    }
}

/** The pile index follows play order. Opposite seats share their tricks only in pairs. */
@Composable
internal fun BoxScope.TrickPiles(d: DeskState, width: androidx.compose.ui.unit.Dp) {
    if (d.collected.isEmpty() || d.game !in listOf(CardGame.HOKM, CardGame.SHELEM)) return
    var selected by remember(d.names, d.collected.first()) { mutableStateOf<Int?>(null) }
    val groups = remember(d.collected, d.team, d.me) {
        d.collected.indices.groupBy { index ->
            val winner = d.collected[index].winner
            if (d.team) (winner - d.me).mod(2) else d.side(winner)
        }
    }
    groups.forEach { (side, indices) ->
        key(side) {
            val position = when {
                side == 0 -> Alignment.BottomStart
                side == 3 -> Alignment.TopStart
                else -> Alignment.TopEnd
            }
            val label = when {
                d.team -> if (side == 0) "ما" else "حریف"
                side == 0 -> "تو"
                else -> d.names[d.collected[indices.first()].winner]
            }
            val scroll = rememberScrollState()
            LaunchedEffect(indices.size) { scroll.scrollTo(0) }
            Column(Modifier.align(position).widthIn(max = width * .30f)
                .padding(horizontal = 3.dp, vertical = 2.dp)
                .background(FeltInk.copy(alpha = .82f), RoundedCornerShape(12.dp)),
                horizontalAlignment = Alignment.CenterHorizontally) {
                DeskText(label, 11, FeltGold, Modifier.padding(horizontal = 5.dp))
                Row(Modifier.horizontalScroll(scroll)) {
                    indices.asReversed().forEach { index ->
                        val number = (index + 1).toPersianDigits()
                        Box(Modifier.size(39.dp, 42.dp)
                            .semantics { contentDescription = "دست $number · $label" }
                            .clickable { selected = index }, contentAlignment = Alignment.Center) {
                            DeskBack(23.dp, Modifier.offset(x = 3.dp, y = 2.dp))
                            DeskBack(23.dp, Modifier.offset(x = 1.dp, y = 1.dp))
                            DeskBack(23.dp, Modifier.offset(x = (-1).dp))
                            DeskText(number, 12, FeltGold, Modifier.background(FeltInk, RoundedCornerShape(5.dp))
                                .padding(horizontal = 3.dp))
                        }
                    }
                }
            }
        }
    }
    val index = selected ?: return
    val hand = d.collected.getOrNull(index) ?: return
    AlertDialog(
        onDismissRequest = { selected = null },
        title = { Text("دست " + (index + 1).toPersianDigits() + " · برنده " + d.names[hand.winner]) },
        text = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                hand.cards.forEach { play ->
                    BoxWithConstraints(Modifier.weight(1f)) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment = Alignment.CenterHorizontally) {
                            PlayingCard(play.card, Modifier.semantics { contentDescription = play.card.persianName },
                                width = minOf(64.dp, this@BoxWithConstraints.maxWidth))
                            Text(d.names[play.seat], fontSize = 12.sp,
                                fontWeight = if (play.seat == hand.winner) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { selected = null }) { Text("برگشت به میز") } },
    )
}
