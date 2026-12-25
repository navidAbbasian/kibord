package com.navidabbasian.kibord.core.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.shelem.engine.HandResult
import com.navidabbasian.kibord.games.shelem.engine.ShelemTally
import com.navidabbasian.kibord.protocol.HokmReport
import kotlin.math.abs

private fun Int.signed() = "\u200E" + (if (this > 0) "+" else "") + toPersianDigits()

@Composable
private fun Sheet(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().background(FeltInk,shape).border(1.dp,FeltGold.copy(.5f),shape)
        .padding(12.dp), horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(7.dp)) {
        DeskText(title,19,FeltGold)
        content()
    }
}

@Composable
private fun ScoreLine(label: String, us: String, them: String, highlight: Boolean=false) {
    Row(Modifier.fillMaxWidth().background(FeltBlue.copy(if (highlight) .9f else .24f),
        RoundedCornerShape(8.dp)).padding(vertical=3.dp),verticalAlignment=Alignment.CenterVertically) {
        DeskText(label,13,FeltMuted,Modifier.weight(1.2f),lines=2)
        DeskText(us,15,if (highlight) FeltGold else FeltCream,Modifier.weight(1f),lines=2)
        DeskText(them,15,if (highlight) FeltGold else FeltCream,Modifier.weight(1f),lines=2)
    }
}

@Composable
internal fun ShelemReport(history: List<HandResult>, me: Int, names: List<String>, target: Int) {
    val last=history.lastOrNull() ?: return
    val us=me%2
    val them=1-us
    val totals=remember(history) {
        history.runningFold(listOf(0,0)) { sum, hand -> List(2) { sum[it]+hand.teamGain[it] } }
    }
    fun team(i:Int)=names.filterIndexed { seat,_ -> seat%2==i }.joinToString(" و ")
    fun status(r:HandResult):String {
        val outcome=when {
            !r.made -> "نگرفت"
            r.doubled -> "گرفت ×۲"
            else -> "گرفت"
        }
        return names[r.declarer]+" · تعهد "+r.bid.toPersianDigits()+" · "+outcome
    }
    Sheet("پایان دست "+last.handNumber.toPersianDigits()+"  ·  هدف "+target.toPersianDigits()) {
        DeskText(status(last),15,FeltGold,lines=2)
        ScoreLine("تیم","ما · "+team(us),"حریف · "+team(them))
        if (last.breakdown.size==2) {
            fun row(i:Int, value:(ShelemTally)->Int) = value(last.breakdown[i]).toPersianDigits()
            @Composable fun detail(title:String, value:(ShelemTally)->Int) =
                ScoreLine(title,row(us,value),row(them,value))
            detail("دسته‌ها ×۵") { it.stackPoints }
            detail("آس ×۱۰") { it.acePoints }
            detail("ده ×۱۰") { it.tenPoints }
            detail("پنج ×۵") { it.fivePoints }
            detail("جمع خام") { it.total }
            DeskText("ویدو با کارت‌هاش "+last.kittyPoints.toPersianDigits()+
                " امتیازه و توی ردیف‌های بالا حساب شده",12,FeltMuted,lines=2)
        }
        ScoreLine("این دست",last.teamGain[us].signed(),last.teamGain[them].signed())
        val sum=totals.last()
        ScoreLine("مجموع",sum[us].signed(),sum[them].signed(),true)
        DeskText("اختلاف "+abs(sum[us]-sum[them]).toPersianDigits(),14,FeltGold)
        if (history.size>1) {
            DeskText("کارنامهٔ دست‌ها · امتیاز دست و مجموع",15,FeltGold,lines=2)
            ScoreLine("دست","ما","حریف")
            for (i in history.indices.reversed()) {
                val r=history[i]
                DeskText(status(r),13,FeltMuted,lines=2)
                fun cell(t:Int)=r.teamGain[t].signed()+" ← "+totals[i+1][t].signed()
                ScoreLine(r.handNumber.toPersianDigits(),cell(us),cell(them),i==history.lastIndex)
            }
        }
    }
}

@Composable
internal fun HokmScores(report: HokmReport, names: List<String>, me: Int) {
    val result=report.result
    val debt=result.deltas.isNotEmpty()
    val teams=report.seats.size==4
    Sheet("پایان دست "+report.number.toPersianDigits()) {
        if (result.hakemKot || result.kot) DeskText(if (result.hakemKot) "حاکم‌کُت" else "کُت",16,FeltGold)
        ScoreLine("بازیکن","دست‌ها",if (debt) "تراز / بدهی" else "امتیاز / کل")
        result.teamTricks.forEachIndexed { i,count ->
            val mine=if (teams) i==me%2 else report.seats[i]==me
            val label=if (teams) (if (mine) "ما" else "حریف") else names[report.seats[i]]
            val gain=if (debt) result.deltas[i] else if (result.winnerTeam==i) result.points else 0
            ScoreLine(label,count.toPersianDigits(),gain.signed()+" / "+report.totals[i].toPersianDigits(),mine)
        }
        result.eliminatedSeat?.let { DeskText(names[report.seats[it]]+" حذف شد · شروع دوئل",14,FeltGold) }
    }
}
