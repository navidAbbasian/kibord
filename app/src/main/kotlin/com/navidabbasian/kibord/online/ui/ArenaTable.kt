package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.khaj.ScoreRows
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
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.games.backgammon.*
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.dooz.DoozBoardCanvas
import com.navidabbasian.kibord.games.dooz.engine.DoozBoard
import com.navidabbasian.kibord.protocol.*

@Composable
internal fun ArenaTable(g: GameView,ready: Boolean,send: (Command)->Unit,back: ()->Unit, notice: String? = null, navigateBack: ()->Unit = back) {
    val audio=com.navidabbasian.kibord.core.audio.LocalSoundManager.current
    var lastSeq by remember(g.id){mutableIntStateOf(g.seq)}
    var previousRoll by remember(g.id){mutableStateOf(g.scene.proof?.commitment)}
    LaunchedEffect(g.id){audio?.playTableMusic()}
    LaunchedEffect(g.id,g.seq){
        if(g.seq!=lastSeq){
            when {
                g.result!=null -> audio?.playGameOver()
                g.scene.proof?.commitment!=previousRoll && g.scene.proof!=null -> audio?.playDice()
                g.scene.bg!=null || g.scene.ludo!=null || g.game==GameKind.DOOZ -> audio?.playStone()
                g.game.party -> audio?.playTurnStart()
            }
            previousRoll=g.scene.proof?.commitment
            lastSeq=g.seq
        }
    }
    val scene=g.scene
    val playing=g.result==null
    val mine=g.turn==g.seat
    val fine=scene.fineTable
    val manual=fine?.manual==true
    val canVote=manual && playing && ready && g.paused==null &&
        (g.breakMillis==0 || fine?.motion?.to!=null && g.breakMillis<=2000)
    val mayPlay=ready && playing && mine && g.paused==null && g.seconds>0 && g.breakMillis==0
    var menu by remember(g.id) { mutableStateOf(false) }
    var selected by remember(g.id) { mutableStateOf<Person?>(null) }
    val play: (String,String)->Unit = { value,extra ->
        if ((mayPlay && scene.moves.any { it.key==value }) || (canVote && value.contains(':')))
            send(Command(Op.PLAY,id=g.id,seq=g.seq+1,value=value,target=extra))
    }
    val wood = scene.bg != null
    val isBoard = wood || scene.ludo != null
    val felt=if(g.game==GameKind.SHELEM) FeltBlue else FeltInk
    if(g.game.cardTable) DeskSystemBars()
    val scheme = if (g.game.cardTable) darkColorScheme(surface=felt,background=felt,
        onSurface=FeltCream,onSurfaceVariant=FeltMuted,primary=FeltGold,onPrimary=FeltInk,error=Color(0xFFFF9885)) else if (wood) darkColorScheme(surface=RoomBg,onSurface=Color.White,
        onSurfaceVariant=TextDim,primary=AccentGold,outline=TextDim) else MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    LaunchedEffect(g.id,playing) {
        scroll.scrollTo(0)
        if (!playing) { menu=false; selected=null }
    }
    MaterialTheme(colorScheme=scheme) {
        Column(Modifier.fillMaxSize().then(if (wood) Modifier.background(RoomBg) else if(g.game.cardTable) Modifier.background(felt) else Modifier)
            .statusBarsPadding().navigationBarsPadding().imePadding(),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
                com.navidabbasian.kibord.core.audio.MusicButton()
                IconButton(onClick=navigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=scheme.onSurface)
                }
                Text(if (g.game==GameKind.HOKM) g.game.title else g.game.tableTitle(g.variant,g.players.size),Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=16.sp,fontWeight=FontWeight.Black,color=scheme.onSurface)
                val hokm = scene.hokm
                if (playing && hokm != null) {
                    val me = hokm.seats.indexOf(g.seat)
                    val summary = when {
                        me < 0 -> "تماشای دوئل"
                        hokm.seats.size == 3 -> "بدهی " + hokm.debts[me].toPersianDigits()+" از "+g.goal.toPersianDigits()
                        else -> "ما "+hokm.scores[me%2].toPersianDigits()+" · اونا "+hokm.scores[1-me%2].toPersianDigits()
                    }
                    DeskText(summary,12,FeltMuted,Modifier.padding(horizontal=8.dp))
                } else if(playing && g.game==GameKind.UNO && g.goal>0) {
                    DeskText((scene.unoScores.getOrNull(g.seat)?:0).toPersianDigits()+" از "+g.goal.toPersianDigits(),12,FeltMuted,Modifier.padding(horizontal=7.dp))
                } else if(playing && g.game.cardTable && !g.game.traditional && g.game!=GameKind.UNO && g.game!=GameKind.KHAJ) {
                    val scores=remember(g.seq,g.seat,scene.text) { PublicTable(g).scores }
                    val team=g.seat.mod(2)
                    if(scores.size==2) DeskText("ما "+scores[team].toPersianDigits()+" · اونا "+scores[1-team].toPersianDigits(),
                        12,FeltMuted,Modifier.padding(horizontal=10.dp))
                }
                Text(if(g.ranked) "رتبه‌دار" else "دوستانه",color=scheme.onSurfaceVariant,fontSize=13.sp)
                IconButton(onClick={menu=true}) {
                    Icon(Icons.AutoMirrored.Outlined.Chat,"گفتگو و بازیکن‌ها",tint=scheme.onSurface)
                }
            }
            if(playing && ("no" in g.controls || "return" in g.controls || g.holding)) {
                Wrap { g.controls.forEach { (key,title) ->
                    Small(title,ready) { send(Command(Op.CONTROL,id=g.id,value=key)) }
                } }
            }
            if (isBoard && playing) BoardPlayers(g)
            if (playing) {
                val label=when {
                    notice!=null -> notice
                    g.holding -> "مکث توافقی"
                    g.paused!=null -> "فرصت برگشت ${g.paused}"
                    g.breakMillis>0 && scene.seven?.gift!=null -> scene.seven!!.gift!!.let {
                        g.players[it.from].name+" به "+g.players[it.to].name+" هدیه داد"
                    }
                    manual && (g.breakMillis>0 || fine?.ballot!=null) -> scene.text.toPersianDigits()
                    g.breakMillis>0 && scene.hokm?.exchange!=null -> "وصول طلب"
                    g.breakMillis>0 && scene.transition.isNotBlank() -> {
                        val won = scene.trickWinner?.takeIf { scene.played.isNotEmpty() }
                        if (won != null) "دست برای "+g.players[won].name+" · "+scene.transition
                        else scene.transition
                    }
                    g.breakMillis>0 && g.game==GameKind.DOOZ -> "دست بعدی تا "+((g.breakMillis+999)/1000).toPersianDigits()+" ثانیهٔ دیگه"
                    g.breakMillis>0 && g.game==GameKind.UNO -> "پایان دست"
                    g.breakMillis>0 && scene.khaj?.points?.isNotEmpty()==true -> "امتیازهای دست قبل"
                    g.breakMillis>0 -> "پخش کارت‌های تازه"
                    g.missed == 2 -> (if (mine) "آخرین فرصت تو" else "آخرین فرصت "+g.players[g.turn].name)+" · غیبت بعدی یعنی پایان بازی"
                    g.missed == 1 -> (if (mine) "نوبت توئه" else "نوبت "+g.players[g.turn].name)+" · یک غیبت"
                    manual && fine?.previous==g.turn && fine.drawn==null -> "جایزه • "+g.players[g.turn].name+" دوباره کارت بکش"
                    mine -> "نوبت توئه"
                    else -> "نوبت ${g.players[g.turn].name}"
                }
                val time = when {
                    g.paused!=null -> 60f
                    g.missed > 0 -> minOf(20,g.turnSeconds).toFloat()
                    else -> g.turnSeconds.toFloat()
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
                    val cardNotice = if (g.game.cardTable) g.automatic?.let { actor ->
                        "کامپیوتر به‌جای "+g.players[actor].name+" بازی کرد"
                    } else null
                    Text(if (cardNotice==null) label else "$label\n$cardNotice",Modifier.weight(1f),
                        minLines=if(g.game.cardTable) 2 else 1,maxLines=2,overflow=TextOverflow.Ellipsis,color=scheme.onSurface,
                        fontSize=14.sp,fontWeight=FontWeight.Bold)
                    if(!manual || g.paused!=null || fine?.ballot!=null || g.breakMillis>0) Text(if(g.breakMillis>0 && g.paused==null) ((g.breakMillis+999)/1000).toPersianDigits()+" ثانیه مکث" else "${g.seconds.toPersianDigits()} ثانیه",color=if(g.seconds<=5) scheme.error else scheme.onSurfaceVariant,fontSize=13.sp)
                }
                if (!g.game.cardTable) g.automatic?.let { actor ->
                    Text("کامپیوتر به‌جای "+g.players[actor].name+" بازی کرد",color=scheme.primary,fontSize=13.sp)
                }
                if(!manual || g.paused!=null) LinearProgressIndicator(progress={ (g.seconds/time).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),
                    color=when { g.seconds<=5 -> scheme.error; wood -> LineBlue; g.game.cardTable -> FeltGold; else -> brandAccent },
                    trackColor=scheme.onSurface.copy(alpha=.12f))
            }
            if(g.game.cardTable && playing) key(g.id) { ArenaCardDesk(g,mayPlay,Modifier.weight(1f),canVote,play) }
            else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
                val boardWidth=when {
                    !playing -> 158.dp
                    wood -> ((maxHeight-96.dp)*BG_BOARD_ASPECT).coerceIn(254.dp,500.dp)
                    else -> (maxHeight-110.dp).coerceIn(238.dp,440.dp)
                }
                Column(Modifier.widthIn(max=530.dp).fillMaxWidth().verticalScroll(scroll)
                    .padding(horizontal=if(wood) 0.dp else 12.dp,vertical=8.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    g.result?.let { r ->
                        ArenaPanel {
                            ResultBanner(g.game.tableTitle(g.variant,g.players.size),g.players,g.seat,r.winners,r.inactive)
                            if (scene.hasReport) CardReport(g)
                            scene.khaj?.let { hand ->
                                val team = g.seat % 2
                                val four = g.players.size == 4
                                if (hand.points.size==2 && hand.counts.all { it==0 }) ScoreRows(hand,team,if(four) "حریف" else g.players[1-team].name)
                                else Caption(((if (four) "ما " else "تو ")+hand.scores[team]+" · حریف "+hand.scores[1-team]).toPersianDigits())
                            }
                            if(g.game==GameKind.UNO && scene.unoGain.isNotEmpty())
                                scene.unoScores.forEachIndexed { i,_ -> Caption(unoLine(g.players[i].name,scene,i)) }
                            scene.fineTable?.penalties?.forEachIndexed { seat,total ->
                                Caption(g.players[seat].name+" • "+total.toPersianDigits()+" جریمه")
                            }
                            Caption(r.reason)
                            val delta = r.delta
                            val change = when {
                                delta==null -> "بدون تغییر رتبه"
                                delta>0 -> "${delta.toPersianDigits()} امتیاز گرفتی"
                                delta<0 -> "${(-delta).toPersianDigits()} امتیاز از دست دادی"
                                else -> "امتیاز ثابت موند"
                            }
                            if (r.inactive!=null) Caption(if (g.ranked) "فقط بازیکن غایب ۲۰ امتیاز از دست داد" else "جریمهٔ غیبت فقط برای همین بازی ثبت شد")
                            else Caption("$change  ·  ${r.coins.toPersianDigits()} سکه")
                            if(r.receipt.isNotBlank())Caption(r.receipt.toPersianDigits())
                            if(r.rematches.isNotEmpty()) {
                                var choosing by remember(g.id){mutableStateOf(false)}
                                if(r.proposal.isNotEmpty()){
                                    Caption("پیشنهاد • "+r.rematches[r.proposal].orEmpty())
                                    if(g.seat !in r.requested) Action("قبول پیشنهاد",ready){
                                        send(Command(Op.REMATCH,id=g.id,value=r.proposal))
                                    }
                                    Small("لغو پیشنهاد",ready){send(Command(Op.REMATCH,id=g.id,value="cancel"))}
                                }else {
                                    Small("تغییر بازی، هدف یا تیم",ready){choosing=!choosing}
                                    if(choosing)Wrap {
                                        r.rematches.forEach { (key,title) ->
                                            Small(title.toPersianDigits(),ready){send(Command(Op.REMATCH,id=g.id,value=key))}
                                        }
                                    }
                                }
                            }
                            if (r.replay && r.proposal.isEmpty()) Action(when {
                                g.seat in r.requested -> "منتظر بقیه…"
                                r.requested.isNotEmpty() -> "قبول بازی دوستانه"
                                else -> "بازی دوباره · دوستانه"
                            },ready && g.seat !in r.requested,true) { send(Command(Op.AGAIN,id=g.id)) }
                            Action("برگشت به بازی‌ها",click=back)
                        }
                    }
                    CompositionLocalProvider(LocalDieTone provides trimTone(g.players.getOrNull(g.appearanceSeat ?: g.turn)?.trim,true),
                        LocalMarks provides g.players.map { trimTone(it.trim) }) {
                    when {
                        g.game.cardTable -> Unit
                        wood -> ArenaBackgammon(g,mayPlay,boardWidth) { play(it,"") }
                        scene.ludo!=null -> ArenaLudo(g,mayPlay,boardWidth) { play(it,"") }
                        else -> ArenaCardsAndGrid(g,mayPlay,play)
                    }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(if (wood) PanelDark else scheme.surface.copy(alpha=.9f))
                .padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(g.chat.lastOrNull() ?: "یه چیزی بگو…",
                    Modifier.weight(1f).clickable { menu=true }.padding(12.dp),
                    maxLines=1,overflow=TextOverflow.Ellipsis,color=scheme.onSurfaceVariant,fontSize=14.sp)
                if (playing) TextButton(onClick=back,enabled=ready) { Text("تسلیم",color=scheme.error) }
            }
        }
        if (menu) AlertDialog(
            onDismissRequest={menu=false},title={Text("گفتگو و بازیکن‌ها")},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Wrap { g.controls.forEach { (key,title) ->
                        Small(title,ready) { send(Command(Op.CONTROL,id=g.id,value=key));menu=false }
                    } }
                    g.chat.forEach { Caption(it) }
                    Wrap {
                        (ArenaWire.phrases+g.reactions).forEach { phrase ->
                            Small(phrase,ready) { send(Command(Op.QUICK,id=g.id,value=phrase)); menu=false }
                        }
                    }
                    g.players.forEachIndexed { i,p ->
                        if (i!=g.seat && p.username.isNotEmpty())
                            Small("گزارش یا مسدود کردن · "+p.name) { menu=false; selected=p }
                    }
                }
            },
            confirmButton={ TextButton(onClick={menu=false}) { Text("بستن گفتگو") } },
        )
        selected?.let { p -> SafetyMenu(p,g.id,send) { selected=null } }
    }
}

@Composable
private fun ArenaCardsAndGrid(g: GameView, mayPlay: Boolean, play: (String,String) -> Unit) {
    val scene = g.scene
    val playing = g.result == null
    val mine = g.seat == g.turn
    ArenaPanel {
        for (row in g.players.indices.chunked(2)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                for (i in row) {
                    val p = g.players[i]
                    val marker = when {
                        scene.dooz!=null -> if (i==0) "×" else "○"
                        else -> (i+1).toPersianDigits()
                    }
                    val suffix = if (g.seat==i) " (تو)" else ""
                    if(p.avatar.isNotBlank()) PlayerAvatar(p.avatar,Modifier.size(26.dp))
                    Text("$marker ${p.frame}${p.name}$suffix",modifier=Modifier.weight(1f),maxLines=1,
                        overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurface,
                        style=if (g.turn==i && playing) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Caption(scene.text.toPersianDigits())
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
        if (playing && scene.hand.isNotEmpty()) ArenaPanel {
            Wrap { scene.hand.forEach { label -> Caption(label.toPersianDigits()) } }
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
                val choices=scene.moves
                if (choices.size==1) Action(choices.first().label.toPersianDigits(),mayPlay,true) { play(choices.first().key,"") }
                else Wrap {
                    choices.forEach { choice ->
                        Small(choice.label.toPersianDigits(),mayPlay) { play(choice.key,"") }
                    }
                }
            }
        }
    }
}
