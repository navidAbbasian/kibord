package com.navidabbasian.kibord.online.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.ui.components.*
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.formatMillisAsClock
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.online.*
import com.navidabbasian.kibord.protocol.*

@Composable
internal fun ArenaScreen(user: UserDto,account: AccountViewModel,exit: () -> Unit) {
    val vm = viewModel<ArenaViewModel>(key="arena-"+user.id) { account.createArena(user.id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(vm) {
        vm.start()
        onStopOrDispose { vm.stop() }
    }
    LaunchedEffect(ui.stopped) {
        if (ui.stopped=="deleted") {
            vm.leave()
            exit()
            account.logout()
        }
    }
    ArenaContent(user,ui,vm::send) {
        vm.leave()
        exit()
    }
}

@Composable
internal fun ArenaPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().kiPanel(kiShape(22.dp)).padding(16.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}

@Composable
internal fun Caption(text: String, strong: Boolean) = Caption(text, Modifier, strong)

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier, strong: Boolean = false) {
    Text(text,modifier,fontWeight=if (strong) FontWeight.Black else FontWeight.Normal,
        style=if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        textAlign=TextAlign.Center,color=if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Action(label: String,enabled: Boolean=true,primary: Boolean=false,click: () -> Unit) {
    KButton(label,click,style=if (primary) KButtonStyle.Primary else KButtonStyle.Glass,
        enabled=enabled,accent=brandAccent)
}

@Composable
internal fun Small(label: String,enabled: Boolean=true,action: () -> Unit) {
    OutlinedButton(onClick=action,enabled=enabled,shape=kiShape(16.dp),contentPadding=PaddingValues(12.dp,6.dp)) {
        Text(label,color=MaterialTheme.colorScheme.onSurface.copy(alpha=if (enabled) 1f else .45f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Wrap(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),
        verticalArrangement=Arrangement.spacedBy(3.dp),content=content)
}

private enum class Page(val title: String) {
    HOME("بازی‌های آنلاین"), GAME("انتخاب بازی"), SHOP("فروشگاه و مأموریت‌ها"), PEOPLE("دوستان"), PROFILE("کارنامهٔ من"),
}

@Composable
internal fun ArenaContent(user: UserDto, ui: ArenaUi, send: (Command) -> Unit, exit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    var selected by rememberSaveable { mutableStateOf(GameKind.DOOZ) }
    var resign by remember { mutableStateOf(false) }
    val data = ui.data
    val q = data.queue
    val match = data.match
    val ranking = data.standings
    val ready = ui.ready
    val title = when {
        match != null -> match.game.title + if (match.ranked) " · رتبه‌دار" else " · دوستانه"
        q != null -> if (q.room.isBlank()) "حریف‌یابی" else "اتاق خصوصی"
        ranking != null -> if (ranking.overall) "رتبه‌بندی کلی" else "برترین‌های "+ranking.game.title
        page == Page.GAME -> selected.title
        else -> page.title
    }
    val back: () -> Unit = {
        when {
            !ui.connected -> exit()
            match?.result!=null -> send(Command(Op.LEAVE,id=match.id))
            match!=null -> resign=true
            q!=null -> send(Command(Op.CANCEL))
            ranking!=null -> send(Command(Op.OPEN))
            page!=Page.HOME -> page=Page.HOME
            else -> exit()
        }
    }
    BackHandler(onBack=back)
    val scroll = rememberScrollState()
    LaunchedEffect(title,match?.result!=null) {
        resign=false
        scroll.scrollTo(0)
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
        .verticalScroll(scroll).padding(horizontal=16.dp,vertical=10.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max=500.dp).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=MaterialTheme.colorScheme.onSurface)
                }
                Text(title,Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Black,color=MaterialTheme.colorScheme.onSurface)
                if (ui.connected && match==null && !user.isGuest)
                    Caption("🪙 "+data.wallet.coins.toPersianDigits(),true)
            }
            if (!ui.connected) {
                if (ui.stopped==null) LinearProgressIndicator(Modifier.fillMaxWidth(),color=brandAccent)
                Caption(if (ui.stopped=="deleted") "حساب حذف شد." else ui.stopped ?:
                    if (match!=null) "اتصال قطع شد. در حال برگشت به میز…" else "در حال اتصال به سرور…")
                if (ui.stopped!=null) Action("بازگشت به حساب",click=exit)
            }
            data.note?.let { Caption(it,true) }
            if (match==null && q==null && ready) data.invitations.firstOrNull()?.let { invite ->
                ArenaPanel {
                    Caption("${invite.host} به ${invite.game.title} دعوتت کرده",true)
                    Wrap {
                        Small("قبول دعوت") { send(Command(Op.JOIN,value=invite.code)) }
                        Small("رد دعوت") { send(Command(Op.DECLINE,value=invite.code)) }
                    }
                }
            }
            when {
                match!=null -> ArenaTable(match,ready,send,back)
                !ui.connected -> Unit
                q!=null -> ArenaWaiting(q,data.contacts,ready,send)
                ranking!=null -> ArenaRank(ranking,ready,send)
                page==Page.PROFILE -> Career(user,data,ready,send)
                page==Page.SHOP -> Shop(data.wallet,ready,send)
                page==Page.PEOPLE -> People(data,ready,send)
                page==Page.GAME -> Mode(selected,user.isGuest,data,ready,send)
                else -> {
                    ArenaPanel {
                        Caption("${data.wallet.wearing} ${user.displayName}",true)
                        if (user.isGuest) Caption("مهمان · بازی دوستانه بدون رتبه و سکه")
                        Wrap {
                            Small("کارنامه") { page=Page.PROFILE }
                            if (!user.isGuest) {
                                Small("دوستان" + if (data.contacts.requests.isNotEmpty())
                                    " (${data.contacts.requests.size.toPersianDigits()})" else "") { page=Page.PEOPLE }
                                Small("فروشگاه") { page=Page.SHOP }
                            }
                            Small("رتبه‌بندی کلی",ready) { send(Command(Op.RANK,overall=true)) }
                        }
                    }
                    val entries = GameKind.entries
                    val symbols = listOf("❌","🎲","🟢","🎨","♠","🃏","✏️","🎭","🕵️","🔍")
                    for (row in entries.chunked(2)) {
                        if (row.first().party && row.first()==GameKind.NAMES) Caption("دورهمی دوستانه",true)
                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            for (kind in row) {
                                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,
                                    verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Action(symbols[kind.ordinal]+" "+kind.title,ready,primary=!kind.party) {
                                        selected=kind
                                        page=Page.GAME
                                    }
                                    val count=if (kind.seats.first==kind.seats.last) kind.seats.first.toString()
                                        else "${kind.seats.first} تا ${kind.seats.last}"
                                    val rating=data.ratings[kind]?.elo ?: 1200
                                    Caption(("$count نفر" + if (kind.party || user.isGuest) "" else " · $rating").toPersianDigits())
                                }
                            }
                        }
                    }
                    RoomCode(ready,send)
                }
            }
        }
    }
    if (resign && match!=null && match.result==null) AlertDialog(
        onDismissRequest={resign=false},shape=kiShape(24.dp),title={Text("تسلیم می‌شی؟")},
        text={Text(if (match.ranked) "شکست ثبت می‌شه و امتیاز از دست می‌دی." else "با ترک میز این دست رو می‌بازی.")},
        confirmButton={TextButton(enabled=ready,onClick={resign=false; send(Command(Op.RESIGN,id=match.id))}) {Text("تسلیم می‌شم")}},
        dismissButton={TextButton(onClick={resign=false}) {Text("ادامهٔ بازی")}},
    )
}

@Composable
private fun RoomCode(ready: Boolean,send: (Command)->Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    ArenaPanel {
        OutlinedTextField(code,{code=it.uppercase().filter { letter -> letter in 'A'..'Z' }.take(6)},
            label={Text("کد شش‌حرفی اتاق")},singleLine=true,shape=kiShape(16.dp),modifier=Modifier.fillMaxWidth(),
            textStyle=MaterialTheme.typography.titleLarge.copy(textDirection=TextDirection.Ltr,letterSpacing=3.sp),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii))
        Action("پیوستن به اتاق",ready && code.length==6) { send(Command(Op.JOIN,value=code)) }
    }
}

@Composable
private fun Mode(game: GameKind,guest: Boolean,data: ArenaState,ready: Boolean,send: (Command)->Unit) {
    var size by rememberSaveable(game) { mutableIntStateOf(game.seats.first) }
    val score = data.ratings[game] ?: DoozScore()
    ArenaPanel {
        Caption(when (game) {
            GameKind.DOOZ -> "سه مهره در یک خط · هر نوبت ۳۰ ثانیه"
            GameKind.BACKGAMMON -> "استاندارد تا ۳ امتیاز · کوبه و تاس قابل بررسی"
            GameKind.LUDO -> "هر چهار مهره رو زودتر به مقصد برسون."
            GameKind.UNO -> "یک دست کلاسیک · آخرین برگت رو بازی کن تا ببری."
            GameKind.HOKM -> "تیم‌های روبه‌رو · تا ۳ امتیاز"
            GameKind.SHELEM -> "خواندن، خواباندن و انتخاب حکم · تا ۵۰۰ امتیاز"
            GameKind.NAMES -> "جواب‌ها رو با حرف مشخص بنویس. داوری با بقیه‌ست. یکتا ۱۰ و تکراری ۵ امتیاز."
            GameKind.MAFIA -> "شب نقش‌ها فعال می‌شن، روز با اشاره به مظنون‌ها رأی می‌دید."
            GameKind.SPY -> "جاسوس کلمه رو نمی‌دونه. با سرنخ‌ها و رأی‌گیری پیداش کن."
            GameKind.INFILTRATOR -> "یکی از شما واژهٔ متفاوت داره. سرنخ بده و رأی بده."
        })
        if (game.seats.first!=game.seats.last) Wrap {
            game.seats.forEach { n ->
                FilterChip(selected=size==n,onClick={size=n},label={Text(n.toPersianDigits()+" نفر")})
            }
        }
        if (!game.party && !guest) {
            Caption("${score.elo.toPersianDigits()} امتیاز  ·  ${score.games.toPersianDigits()} بازی فصل",true)
            Action("پیدا کردن حریف رتبه‌دار",ready,true) { send(Command(Op.QUEUE,game,size,ranked=true)) }
        }
        Action("حریف تصادفی · دوستانه",ready,guest || game.party) { send(Command(Op.QUEUE,game,size)) }
        Action("ساخت اتاق و دعوت",ready) { send(Command(Op.HOST,game,size)) }
        if (!game.party) Small("جدول رتبه‌بندی",ready) { send(Command(Op.RANK,game)) }
        if (game.teams) Caption("بعد از یک دقیقه، اگر دو نفر حاضر باشن بقیهٔ صندلی‌ها با ربات پر می‌شن و بازی بی‌رتبه می‌شه.")
    }
    RoomCode(ready,send)
}

@Composable
private fun ArenaWaiting(q: QueueView,contacts: Contacts,ready: Boolean,send: (Command)->Unit) {
    ArenaPanel {
        Caption("${q.game.title} · "+if (q.ranked) "رتبه‌دار" else "دوستانه",true)
        if (q.room.isNotEmpty()) {
            SelectionContainer { Text(q.room,style=MaterialTheme.typography.headlineLarge,letterSpacing=5.sp,
                color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Black) }
            Caption(q.players.joinToString(" · "))
        } else {
            CircularProgressIndicator(Modifier.size(46.dp),color=brandAccent)
            if (q.ranked) Caption("اختلاف امتیاز تا "+q.window.toPersianDigits())
        }
        Caption("${q.ready.toPersianDigits()} نفر حاضر · ظرفیت ${q.size.toPersianDigits()} نفر")
        Caption(formatMillisAsClock(q.elapsed*1000L),true)
        if (q.fill) Action("تکمیل با ربات · بدون رتبه",ready,true) { send(Command(Op.FILL)) }
        Action(if (q.host) "بستن اتاق" else "لغو انتظار",ready) { send(Command(Op.CANCEL)) }
    }
    if (q.host && contacts.friends.isNotEmpty()) ArenaPanel {
        Caption("دعوت دوست",true)
        contacts.friends.forEach { person ->
            Small("${person.name} · ${person.status}",ready && person.status=="آنلاین") {
                send(Command(Op.INVITE,target=person.username))
            }
        }
    }
}
