package com.navidabbasian.kibord.games.khaj

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.navidabbasian.kibord.protocol.WonHand
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlin.math.roundToInt

/** A score sheet replaces the table, so the new hand is dealt only after the tally. */
@Composable
internal fun KhajScore(view: KhajView, me: Int, opponent: String, modifier: Modifier,
                       breakMillis: Int? = null, next: (() -> Unit)? = null,
                       history: List<WonHand> = emptyList()) {
    val progress = remember(view.round) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(1450, easing=LinearEasing)) }
    val first = view.round - 1
    val fan = FastOutSlowInEasing.transform((progress.value * 2.8f).coerceAtMost(1f))
    Box(modifier.fillMaxWidth().background(Brush.radialGradient(listOf(FeltBlue,FeltInk))),
        contentAlignment=Alignment.Center) {
        Column(Modifier.widthIn(max=428.dp).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().height(96.dp),contentAlignment=Alignment.Center) {
                for (i in listOf(-1,1,0)) {
                    val motion=Modifier.graphicsLayer {
                        translationX=i*42.dp.toPx()*fan
                        translationY=(1f-fan)*(-42).dp.toPx() + if (i==0) 0f else 9.dp.toPx()
                        rotationZ=i*23f*fan
                        alpha=fan
                    }
                    if(i==0) DeskFace(DeskCard(Card(Suit.CLUBS,Rank.SEVEN)),58.dp,motion)
                    else DeskBack(54.dp,motion)
                }
            }
            DeskText("پایان دست "+first.toPersianDigits(),24,FeltGold)
            ScoreRows(view, me, opponent, ((progress.value-.38f)/.62f).coerceIn(0f,1f), history)
            DeskText("هدف بازی ۶۲ امتیازه",13,FeltMuted)
            val title="شروع دست "+view.round.toPersianDigits()
            if(next!=null) {
                DeskButton(title,Modifier.fillMaxWidth(),primary=true,onTap=next)
            } else if (breakMillis!=null) {
                val remaining by animateFloatAsState(breakMillis.toFloat()/KhajRules.SCORE_MILLIS,
                    animationSpec=tween(300,easing=LinearEasing),label="timeLeft")
                DeskText(title+" تا "+((breakMillis+999)/1000).toPersianDigits()+" ثانیهٔ دیگه",15,FeltGold)
                LinearProgressIndicator(progress={ remaining.coerceIn(0f,1f) },color=FeltGold,
                    trackColor=FeltMuted.copy(alpha=.15f),modifier=Modifier.fillMaxWidth().height(6.dp))
            }
        }
    }
}

@Composable
internal fun ScoreRows(view: KhajView, me: Int, opponent: String, progress: Float = 1f,
                       history: List<WonHand> = emptyList()) {
    val other=1-me
    val shape=kiShape(21.dp)
    Column(Modifier.fillMaxWidth().background(FeltInk,shape).border(1.dp,FeltGold.copy(.46f),shape)
        .padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        @Composable fun Line(name:String, a:String, b:String, color:Color=FeltMuted, size:Int=14) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                DeskText(name,size,color,Modifier.weight(1.42f),lines=2)
                DeskText(a,size,color,Modifier.weight(1f))
                DeskText(b,size,color,Modifier.weight(1f))
            }
        }
        Line("امتیازها",if (view.counts.size == 4) "ما" else "تو",opponent,FeltCream)
        if (view.summary.size==2) {
            val a=view.summary[me]
            val b=view.summary[other]
            Line("امتیاز کارت‌ها",a.cards.toPersianDigits(),b.cards.toPersianDigits())
            Line("تعداد خاج",view.clubs[me].toPersianDigits(),view.clubs[other].toPersianDigits())
            Line("امتیاز خاج",a.clubs.toPersianDigits(),b.clubs.toPersianDigits())
            // A new deal can already have reset the live counters.
            Line("تعداد سور",(a.surs / 5).toPersianDigits(),(b.surs / 5).toPersianDigits())
            Line("امتیاز سور",a.surs.toPersianDigits(),b.surs.toPersianDigits())
        }
        Line("این دست","+"+view.points[me].toPersianDigits(),"+"+view.points[other].toPersianDigits(),FeltCream,16)
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(FeltMuted.copy(.28f)))
        fun total(i:Int)=(view.scores[i]-view.points[i]+(progress*view.points[i]).roundToInt()).toPersianDigits()
        Line("مجموع",total(me),total(other),FeltGold,20)
        if (history.isNotEmpty()) {
            val mine = if (view.counts.size == 4) "تیم ما" else "تو"
            var chosen by remember(view.round) { mutableStateOf<Int?>(null) }
            DeskText("شمارش دستی کارت‌ها",14,FeltGold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                DeskButton(mine,Modifier.weight(1f)) { chosen=me }
                DeskButton(opponent,Modifier.weight(1f)) { chosen=other }
            }
            chosen?.let { side ->
                val cards = remember(history,side) {
                    history.filter { it.winner % 2 == side }.flatMap { trick -> trick.cards.map { it.card } }
                        .sortedForHand()
                }
                AlertDialog(
                    onDismissRequest={chosen=null},
                    title={ Text("کارت‌های "+if(side==me) mine else opponent) },
                    text={
                        Column(Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(cards.size.toPersianDigits()+" کارت · "+
                                cards.count { it.suit==Suit.CLUBS }.toPersianDigits()+" خاج")
                            if (cards.isNotEmpty()) HandGrid(cards)
                        }
                    },
                    confirmButton={ TextButton(onClick={chosen=null}) { Text("برگشت به امتیازها") } }
                )
            }
        }
    }
}
