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

@Composable
internal fun CollectedHands(hands: List<WonHand>, names:List<String>, khaj:Boolean, local:Boolean = false) {
    var show by remember { mutableStateOf(false) }
    if (hands.isEmpty()) return
    TextButton(onClick={show=true}) {
        Text("دست‌ها · "+hands.size.toPersianDigits(),color=if (local) FeltGold else MaterialTheme.colorScheme.primary)
    }
    if (show) AlertDialog(
        onDismissRequest={show=false},
        title={ Text("دست‌های جمع‌شده") },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                for (i in hands.indices.reversed()) {
                    val hand = hands[i]
                    Text("دست "+(i+1).toPersianDigits()+" · "+names[hand.winner],
                        fontWeight=FontWeight.Bold)
                    HandGrid(hand.cards.map { it.card })
                    if (!khaj) Row(Modifier.fillMaxWidth()) {
                        hand.cards.forEach { play ->
                            Text(names[play.seat],Modifier.weight(1f),fontSize=12.sp,
                                textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                    if (i>0) HorizontalDivider()
                }
            }
        },
        confirmButton={ TextButton(onClick={show=false}) { Text("برگشت به میز") } })
}
