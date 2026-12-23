package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import com.navidabbasian.kibord.core.cards.PlayingCard
import com.navidabbasian.kibord.games.uno.ui.UnoCardFace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.BackgammonBoard
import com.navidabbasian.kibord.games.dooz.DoozBoardCanvas
import com.navidabbasian.kibord.games.dooz.engine.DoozBoard
import com.navidabbasian.kibord.games.ludo.ui.LudoBoard
import com.navidabbasian.kibord.protocol.*

@Composable
internal fun ArenaTable(g: GameView,ready: Boolean,send: (Command)->Unit,back: ()->Unit) {
    val scene=g.scene
    val playing=g.result==null
    val mine=g.turn==g.seat
    val mayPlay=ready && playing && mine && g.paused==null && g.seconds>0
    var menu by remember(g.id) { mutableStateOf(false) }
    var selected by remember(g.id) { mutableStateOf<Person?>(null) }
    val play: (String,String)->Unit = { value,extra ->
        if (mayPlay && scene.moves.any { it.key==value })
            send(Command(Op.PLAY,id=g.id,seq=g.seq+1,value=value,target=extra))
    }
    ArenaPanel {
        for (row in g.players.indices.chunked(2)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                for (i in row) {
                    val p = g.players[i]
                    val marker = when {
                        scene.dooz!=null -> if (i==0) "❌" else "⭕"
                        scene.bg!=null -> if (i==0) "⚪" else "⚫"
                        else -> (i+1).toPersianDigits()
                    }
                    val suffix = if (g.seat==i) " (تو)" else ""
                    Text("$marker ${p.frame}${p.name}$suffix",modifier=Modifier.weight(1f),maxLines=1,
                        overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurface,
                        style=if (g.turn==i && playing) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (playing) {
            val label=when {
                g.paused!=null -> "فرصت برگشت ${g.paused}"
                mine -> "نوبت توئه"
                else -> "نوبت ${g.players[g.turn].name}"
            }
            Caption("$label · ${g.seconds.toPersianDigits()} ثانیه",true)
            LinearProgressIndicator(progress={ g.seconds / when {
                g.paused!=null -> 60f
                g.game==GameKind.BACKGAMMON -> 45f
                g.game==GameKind.NAMES && g.seconds>30 -> 90f
                else -> 30f
            } },modifier=Modifier.fillMaxWidth(),color=if(g.seconds<=5) kiExtras.danger else brandAccent)
        }
        Caption(scene.text.toPersianDigits())
        scene.top?.let { UnoCardFace(it,54.dp) }
        if (scene.played.isNotEmpty()) Wrap {
            for (card in scene.played) PlayingCard(card,width=44.dp)
        }
        if (scene.table.isNotEmpty()) Caption(scene.table.joinToString("   ·   ").toPersianDigits())
    }
    key(g.id) {
        scene.dooz?.let { pattern ->
            val board = remember(pattern) { DoozBoard.of(pattern) }
            CompositionLocalProvider(LocalGameAccent provides if (kiExtras.isDark) DoozAccent else DoozAccentDark) {
                DoozBoardCanvas(board,1,board.winner?.line,mayPlay,{ play(it.toString(),"") },
                    Modifier.widthIn(max=if(playing) 360.dp else 190.dp).fillMaxWidth().aspectRatio(1f)
                        .semantics { contentDescription="صفحهٔ دوز" })
            }
        }
        scene.ludo?.let { state ->
            val tokens = scene.moves.mapNotNull { it.key.toIntOrNull() }.toSet()
            LudoBoard(state,null,if(mayPlay) tokens else emptySet(),null,{ play(it.toString(),"") },
                Modifier.widthIn(max=if(playing) 390.dp else 200.dp))
        }
        if (scene.bg!=null) OnlineBackgammon(g,mayPlay) { play(it,"") }
        if (playing && scene.hand.isNotEmpty()) {
            ArenaPanel {
                Caption("برگ‌های تو · "+scene.hand.size.toPersianDigits(),true)
                Wrap {
                    when {
                        scene.cards.isNotEmpty() -> scene.cards.forEach { card ->
                            val legal = scene.moves.any { it.key==card.id }
                            PlayingCard(card,Modifier.semantics { contentDescription=card.persianName },width=48.dp,
                                dimmed=mine && !legal,
                                onClick=if (legal && mayPlay) ({ play(card.id,"") }) else null)
                        }
                        scene.colors.isNotEmpty() -> scene.colors.forEachIndexed { index,card ->
                            val legal = scene.moves.any { it.key.substringBefore(':')==card.id.toString() }
                            val label = scene.hand[index]
                            UnoCardFace(card,48.dp,modifier=Modifier.semantics { contentDescription=label }
                                .clickable(enabled=mayPlay && legal && !card.isWild) { play(card.id.toString(),"") },
                                compact=true,dimmed=mine && !legal)
                        }
                        else -> scene.hand.forEach { label -> Caption(label.toPersianDigits()) }
                    }
                }
            }
        }
        if (playing && scene.moves.isNotEmpty()) {
            if (scene.inputs.isNotEmpty()) {
                val fields = remember(g.seq) { mutableStateListOf(*Array(scene.inputs.size){""}) }
                scene.inputs.forEachIndexed { index,name ->
                    OutlinedTextField(fields[index],{fields[index]=it.replace("|","").take(if (g.game==GameKind.NAMES) 24 else 30)},
                        label={Text(name)},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=kiShape(16.dp))
                }
                Action(scene.moves.single().label,mayPlay,true) { play(scene.moves.single().key,fields.joinToString("|")) }
            } else if (scene.dooz==null) {
                val choices=scene.moves.filterNot { it.label in scene.hand }
                if (choices.size==1) Action(choices.first().label.toPersianDigits(),mayPlay,true) { play(choices.first().key,"") }
                else Wrap {
                    choices.forEach { choice ->
                        Small(choice.label.toPersianDigits(),mayPlay) { play(choice.key,"") }
                    }
                }
            }
        }
    }
    scene.proof?.let { proof ->
        Caption("تاس تأییدشده · "+proof.dice.joinToString(" و ").toPersianDigits())
    }
    g.result?.let { r ->
        ArenaPanel {
            Caption(when {
                r.winners.isEmpty() -> "مساوی شد!"
                g.seat in r.winners -> "بردی!"
                else -> "باختی"
            },true)
            Caption(r.reason)
            val delta = r.delta
            val change = when {
                delta==null -> "بدون تغییر رتبه"
                delta>0 -> "${delta.toPersianDigits()} امتیاز گرفتی"
                delta<0 -> "${(-delta).toPersianDigits()} امتیاز از دست دادی"
                else -> "امتیاز ثابت موند"
            }
            Caption("$change  ·  ${r.coins.toPersianDigits()} سکه")
            if (r.replay) Action(when {
                g.seat in r.requested -> "منتظر بقیه…"
                r.requested.isNotEmpty() -> "قبول بازی دوستانه"
                else -> "بازی دوباره · دوستانه"
            },ready && g.seat !in r.requested,true) { send(Command(Op.AGAIN,id=g.id)) }
            Action("برگشت به لابی",click=back)
        }
    }
    if (g.chat.isNotEmpty()) Caption(g.chat.joinToString("\n"))
    Wrap {
        Small(if (menu) "بستن گفتگو" else "گفتگو و بازیکن‌ها") { menu=!menu }
        if (playing) Small("تسلیم",ready,back)
    }
    if (menu) ArenaPanel {
        Wrap {
            ArenaWire.phrases.forEach { phrase ->
                Small(phrase,ready) { send(Command(Op.QUICK,id=g.id,value=phrase)) }
            }
        }
        g.players.forEachIndexed { i,p ->
            if (i!=g.seat && p.username.isNotEmpty())
                Small("گزارش یا مسدود کردن · "+p.name) { selected=p }
        }
    }
    selected?.let { p -> SafetyMenu(p,g.id,send) { selected=null } }
}

@Composable
private fun OnlineBackgammon(g: GameView,enabled: Boolean,play:(String)->Unit) {
    val cube = requireNotNull(g.scene.cube)
    val board = requireNotNull(g.scene.bg)
    var selected by remember(g.id,g.seq) { mutableStateOf<Int?>(null) }
    val actions = if (enabled) g.scene.moves else emptyList()
    val from = actions.mapNotNull { it.from }.toSet()
    val targets = actions.filter { it.from!=null && it.from==selected }
    fun hit(n:Int) {
        val dest = targets.firstOrNull { it.to==n }
        if (dest!=null) play(dest.key)
        else selected = n.takeIf { it in from && selected!=n }
    }
    key(g.seq,selected,enabled) {
        BackgammonBoard(state=board,sourcesAbs=from,selectedAbs=selected,
            destsAbs=targets.mapNotNull { it.to }.toSet(),offIsDest=targets.any { it.to==0 },
            cubeValue=cube.cubeValue,cubeOwner=cube.cubeOwner,crawford=cube.crawford,
            cubeGlow=actions.any { it.key=="double" },onTapPoint=::hit,onTapEntry={ hit(25) },
            onTapOff={ hit(0) },onTapCube={ if (actions.any { it.key=="double" }) play("double") })
    }
}
