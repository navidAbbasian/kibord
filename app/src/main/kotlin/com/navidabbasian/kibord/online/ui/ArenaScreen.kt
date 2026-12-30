package com.navidabbasian.kibord.online.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.draw.clip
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
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.formatMillisAsClock
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.online.*
import com.navidabbasian.kibord.hub.goalLabel
import com.navidabbasian.kibord.protocol.*

@Composable
internal fun ArenaScreen(user: UserDto,account: AccountViewModel,manage: () -> Unit,exit: () -> Unit) {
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
    ArenaContent(user,ui,vm::send,retry=vm::reconnect,exit={ vm.leave(); exit() },manage={ vm.leave(); manage() })
}

@Composable
internal fun ArenaPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().lobbyPanel(22).padding(16.dp),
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
    val colors = MaterialTheme.colorScheme
    Button(onClick=click,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=kiShape(18.dp),
        colors=ButtonDefaults.buttonColors(
            containerColor=if(primary) colors.primary else colors.secondaryContainer,
            contentColor=if(primary) colors.onPrimary else colors.onSecondaryContainer,
        )) { Text(label,fontWeight=FontWeight.Bold,fontSize=15.sp) }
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

@Composable
internal fun ArenaContent(user: UserDto, ui: ArenaUi, send: (Command) -> Unit, exit: () -> Unit, manage: () -> Unit = exit, minimize:(()->Unit)?=null, retry:(()->Unit)?=null) {
    var page by rememberSaveable { mutableStateOf(LobbyPage.HOME) }
    var selected by rememberSaveable { mutableStateOf(GameKind.DOOZ) }
    var resign by remember { mutableStateOf(false) }
    val data = ui.data
    val q = data.queue
    val match = data.match
    val ranking = data.standings
    val ready = ui.ready
    val title = when {
        match != null -> match.game.title + if (match.ranked) " · رتبه‌دار" else " · دوستانه"
        q != null -> if (q.room.isBlank()) "حریف‌یابی" else if(q.listed) "میز عمومی" else "اتاق خصوصی"
        ranking != null -> if (ranking.overall) "رتبه‌بندی کلی" else "برترین‌های "+ranking.game.title
        page == LobbyPage.GAME -> selected.title
        else -> page.title
    }
    val back: () -> Unit = {
        when {
            !ui.connected -> exit()
            match?.result!=null -> { page=LobbyPage.HOME; send(Command(Op.LEAVE,id=match.id)) }
            match!=null -> resign=true
            q!=null -> send(Command(Op.CANCEL))
            ranking!=null -> send(Command(Op.OPEN))
            page!=LobbyPage.HOME -> page=LobbyPage.HOME
            else -> exit()
        }
    }
    val navigation:()->Unit = {
        if(match!=null && match.result==null && match.game==GameKind.BACKGAMMON && minimize!=null && ready){
            send(Command(Op.CONTROL,id=match.id,value="minimize"))
            minimize()
        } else back()
    }
    BackHandler(onBack=navigation)
    val scroll = rememberScrollState()
    LaunchedEffect(title,match?.result!=null) {
        resign=false
        scroll.scrollTo(0)
    }
    if (match != null) {
        key(match.id) {
            ArenaTable(match,ready,send,back,if (ui.connected) data.note else "اتصال قطع شد. در حال برگشت به میز…",navigation)
        }
    } else LobbyTheme {
        val home = page==LobbyPage.HOME && ranking==null && q==null
        val tabs = ui.connected && q==null && page !in listOf(LobbyPage.GAME,LobbyPage.ROOM)
        val open: (LobbyPage) -> Unit = { target ->
            if (ready) {
                if (target==LobbyPage.RANK) send(Command(Op.RANK,overall=true))
                else {
                    if (ranking!=null) send(Command(Op.OPEN))
                    page=target
                }
            }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding(),
            horizontalAlignment=Alignment.CenterHorizontally) {
            if (!home || !ui.connected) {
                Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick=back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=MaterialTheme.colorScheme.onSurface)
                    }
                    Text(title,Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Black,color=MaterialTheme.colorScheme.onSurface)
                    if(ui.connected)ui.latencyMs?.let { Caption(it.toPersianDigits()+" م‌ث") }
                    if (ui.connected && !user.isGuest)
                        Caption("🪙 "+data.wallet.coins.toPersianDigits(),Modifier.padding(end=10.dp),true)
                }
            }
            Column(Modifier.weight(1f).widthIn(max=530.dp).fillMaxWidth()
                .then(if(tabs) Modifier else Modifier.navigationBarsPadding())
                .verticalScroll(scroll).padding(horizontal=16.dp,vertical=14.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (!ui.connected) {
                    if (ui.stopped==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Caption(if (ui.stopped=="deleted") "حساب حذف شد." else ui.stopped ?: "در حال اتصال به سرور…")
                    if (ui.stopped!=null && ui.stopped!="deleted" && retry!=null)
                        Action("اتصال دوباره و برگشت به میز",primary=true,click=retry)
                    if (ui.stopped!=null) Action("بازگشت به حساب",click=manage)
                }
                data.note?.let { Caption(it,true) }
                if (q==null && ready) data.invitations.firstOrNull()?.let { invite ->
                    ArenaPanel {
                        AvatarCaption(invite.avatar,"${invite.host} به ${invite.game.tableTitle(invite.variant,invite.size)} دعوتت کرده",true)
                        Wrap {
                            Small("قبول دعوت") { send(Command(Op.JOIN,value=invite.code)) }
                            Small("رد دعوت") { send(Command(Op.DECLINE,value=invite.code)) }
                        }
                    }
                }
                when {
                    !ui.connected -> Unit
                    q!=null -> ArenaWaiting(q,data.contacts,ready,send)
                    ranking!=null -> ArenaRank(ranking,ready,send)
                    page==LobbyPage.PROFILE -> {
                        Career(user,data,ready,send)
                        Action("مدیریت حساب",click=manage)
                    }
                    page==LobbyPage.SHOP -> Shop(data.wallet,ready,send)
                    page==LobbyPage.PEOPLE -> People(data,ready,send)
                    page==LobbyPage.ROOM -> RoomCode(ready,send)
                    page==LobbyPage.GAME -> Mode(selected,user.isGuest,data,ready,send)
                    else -> LobbyHome(user,data,ready,open) {
                        selected=it
                        page=LobbyPage.GAME
                    }
                }
            }
            if (tabs) LobbyTabs(user,if (ranking!=null) LobbyPage.RANK else page,data.contacts.requests.size,open)
        }
    }
    if (resign && match!=null && match.result==null) AlertDialog(
        onDismissRequest={resign=false},shape=kiShape(24.dp),title={Text("تسلیم می‌شی؟")},
        text={
            Column {
                Text(if (match.ranked) "با تسلیم شدن امتیاز از دست می‌دی." else "با تسلیم شدن این دست رو می‌بازی.")
                if(minimize!=null) {
                    TextButton(onClick={resign=false;minimize()}) { Text("رفتن به خانه با میز باز") }
                    Text("زمان بازی ادامه داره. از بالای صفحهٔ بازی‌ها برگرد.",fontSize=13.sp)
                }
            }
        },
        confirmButton={TextButton(enabled=ready,onClick={resign=false; send(Command(Op.RESIGN,id=match.id))}) {Text("تسلیم می‌شم")}},
        dismissButton={TextButton(onClick={resign=false}) {Text("ادامهٔ بازی")}},
    )
}

@Composable
internal fun RoomCode(ready: Boolean,send: (Command)->Unit,initialCode:String="") {
    var code by rememberSaveable(initialCode) { mutableStateOf(initialCode) }
    ArenaPanel {
        OutlinedTextField(code,{code=it.substringAfterLast("room=").substringBefore("&").uppercase().filter { letter -> letter in 'A'..'Z' }.take(6)},
            label={Text("کد شش‌حرفی اتاق")},singleLine=true,shape=kiShape(16.dp),modifier=Modifier.fillMaxWidth(),
            textStyle=MaterialTheme.typography.titleLarge.copy(textDirection=TextDirection.Ltr,letterSpacing=3.sp),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii))
        Action("پیوستن به اتاق",ready && code.length==6) { send(Command(Op.JOIN,value=code)) }
    }
}

@Composable
internal fun Mode(game: GameKind,guest: Boolean,data: ArenaState,ready: Boolean,send: (Command)->Unit,
                  privateOnly:Boolean?=null,initialSize:Int=0) {
    var size by rememberSaveable(game) { mutableIntStateOf(initialSize.takeIf { it in game.sizes }?:game.defaultSeats) }
    var goal by rememberSaveable(game,size) { mutableIntStateOf(game.defaultGoal(size)) }
    val score = data.ratings[game] ?: DoozScore()
    var variant by rememberSaveable(game) { mutableStateOf(GameVariant.DEFAULT) }
    GameArt(game,Modifier.fillMaxWidth().height(116.dp).clip(kiShape(20.dp)))
    if (game.variants.size > 1) {
        Caption("مدل بازی",true)
        Wrap {
            for (model in game.variants) {
                FilterChip(selected=variant==model, onClick={ variant=model; if(model==GameVariant.RELAY) size=4 },
                    label={ Text(game.variantTitle(model,size)) })
            }
        }
    }
    Caption(if(variant!=GameVariant.DEFAULT) variant.hint else when (game) {
        GameKind.DOOZ -> "سه مهره در یک خط · نوبت اول ۳۰ ثانیه"
        GameKind.BACKGAMMON -> "چیدمان استاندارد با کوبه و تاس قابل بررسی"
        GameKind.LUDO -> "سه شش پیاپی نوبت رو می‌سوزونه. مهره‌ها روی خونهٔ شروع هم زده می‌شن."
        GameKind.UNO -> "کارت هم‌رنگ یا هم‌شماره بازی کن و دستت رو خالی کن."
        GameKind.HAFT -> "هم‌خال یا هم‌عدد بنداز. با هفت جریمه رو برگردون."
        GameKind.JARIME -> "اول وسط، بعد روی دستهٔ بقیه و آخر روی دستهٔ خودت. جریمه فقط با رأی اکثریت."
        GameKind.KHAJ -> if (size==4) "دو به دو · یارت روبه‌روته و امتیازتون مشترکه · تا ۶۲ امتیاز"
            else "چهاربرگ دونفره · جمع ۱۱، سور و هفت خاج · تا ۶۲ امتیاز"
        GameKind.HOKM -> when(size) {
            2 -> "از هر دو کارت یکی رو بردار · با رد اولی، دومی مال توئه"
            3 -> "مردابادی · سهمیه‌های ۳، ۵ و ۹ · با دوئل نهایی"
            else -> "تیمی · یارت روبه‌روی تو می‌شینه"
        }
        GameKind.SHELEM -> "گرفتن هر ۱۶۵ امتیاز با پاداش شلم، ۳۳۰ امتیاز می‌ارزه."
        GameKind.NAMES -> "جواب‌ها رو با حرف مشخص بنویس. داوری با بقیه‌ست. یکتا ۱۰ و تکراری ۵ امتیاز."
        GameKind.MAFIA -> "شب نقش‌ها فعال می‌شن، روز با اشاره به مظنون‌ها رأی می‌دید."
        GameKind.SPY -> "جاسوس کلمه رو نمی‌دونه. با سرنخ‌ها و رأی‌گیری پیداش کن."
        GameKind.INFILTRATOR -> "یکی از شما واژهٔ متفاوت داره. سرنخ بده و رأی بده."
    })
    if (game.seats.first!=game.seats.last) Caption(if(game==GameKind.HOKM) "مدل حکم" else "تعداد بازیکن‌ها",true)
    if (game.seats.first!=game.seats.last) Wrap {
        game.sizes.filter { variant.fits(it) }.forEach { n ->
            FilterChip(selected=size==n,onClick={size=n},label={
                Text(when {
                    game==GameKind.HOKM && n==3 -> "۳ نفر · مردابادی"
                    game==GameKind.KHAJ && n==4 -> "۴ نفر · تیمی"
                    else -> n.toPersianDigits()+" نفر"
                })
            })
        }
    }
    if((!data.modernCards && (game.traditional || variant.advanced)) || (game==GameKind.JARIME && !data.fineVotes)) {
        Caption("این مدل به نسخهٔ تازهٔ سرور نیاز داره.")
        return
    }
    if (game==GameKind.KHAJ && size==4 && !data.teamKhaj) {
        Caption("این سرور هنوز ۷ خاج تیمی رو پشتیبانی نمی‌کنه.",true)
        return
    }
    if ((!data.variantsEnabled && variant!=GameVariant.DEFAULT) || (variant.needsNewUnoRules && !data.extraUno)) {
        Caption("این مدل هنوز روی سرور فعال نیست. "+game.variantTitle(GameVariant.DEFAULT,size)+" رو انتخاب کن.",true)
        return
    }
    if (!data.extendedCards && game.requiresExtendedCards(size)) {
        ArenaPanel {
            Caption(if (game==GameKind.KHAJ) "۷ خاج آنلاین هنوز روی این سرور فعال نیست. از صفحهٔ بازی «با ربات» رو انتخاب کن."
                else "این حالت حکم هنوز روی سرور فعال نیست. برای بازی آنلاین ۴ نفر رو انتخاب کن.",true)
        }
        return
    }
    if(data.variantsEnabled && game.goals(size).size>1) {
        Caption(when {
            game==GameKind.HOKM && size==3 -> "سقف بدهی"
            game==GameKind.JARIME -> "تعداد بسته‌های ورق"
            game==GameKind.DOOZ -> "تا چند برد؟"
            else -> "تا چند امتیاز؟"
        },true)
        Wrap {
            game.goals(size).forEach { n ->
                FilterChip(selected=goal==n,onClick={ goal=n },label={
                    Text(if(game==GameKind.JARIME) (if(n==0) "خودکار" else n.toPersianDigits()+" بسته") else if (n<=1) "تک‌دست" else n.toPersianDigits())
                })
            }
        }
    }
    if (privateOnly!=true && !game.party && !guest) {
        GameModeRow("پیدا کردن حریف رتبه‌دار","${score.elo.toPersianDigits()} امتیاز  ·  ${score.games.toPersianDigits()} بازی فصل",
            Icons.Default.EmojiEvents,ready) { send(Command(Op.QUEUE,game,size,ranked=true,variant=variant,goal=goal)) }
    }
    if(privateOnly!=true) GameModeRow("حریف تصادفی · دوستانه","بدون تغییر رتبه",Icons.Default.Public,ready) {
        send(Command(Op.QUEUE,game,size,variant=variant,goal=goal))
    }
    val teams = game.hasTeams(size,variant) && data.manualTeams
    val isBg=game==GameKind.BACKGAMMON
    var seconds by rememberSaveable(game){mutableStateOf(if(isBg)180 else 30)}
    if(privateOnly!=false && game!=GameKind.JARIME){
        Caption(if(isBg)"زمان کل هر بازیکن" else "زمان نوبت میز دوستانه")
        Wrap { (if(isBg)listOf(120,180) else listOf(15,30,45,60)).forEach { n ->
            Small((if(isBg)(n/60).toPersianDigits()+" دقیقه" else n.toPersianDigits()+" ثانیه")+if(n==seconds)" ✓" else "",ready){seconds=n}
        } }
    }
    if(privateOnly!=false) GameModeRow("ساخت اتاق و دعوت",
        if (teams) "دعوت دوستان و انتخاب هم‌تیمی قبل از شروع" else "ورود با کد یا دعوت مستقیم",
        Icons.Default.GroupAdd,ready) {
        send(Command(Op.HOST,game,size,turnSeconds=seconds,variant=variant,goal=goal,value=if (teams) "teams" else ""))
    }
    if(privateOnly!=false) GameModeRow("میز عمومی","نام و میزت برای بقیه دیده می‌شه و همه می‌تونن وارد بشن",Icons.Default.Public,ready) {
        send(Command(Op.HOST,game,size,turnSeconds=seconds,variant=variant,goal=goal,value=if (teams) "teams" else "",listed=true))
    }
    if (!game.party) Small("جدول رتبه‌بندی",ready) { send(Command(Op.RANK,game)) }
    if (privateOnly!=true && game.hasTeams(size,variant)) Caption("در حریف‌یابی بعد از یک دقیقه، اگر دو نفر حاضر باشن بقیهٔ صندلی‌ها با ربات پر می‌شن و بازی بی‌رتبه می‌شه.")

    if(privateOnly!=false) RoomCode(ready,send)
}

@Composable
private fun PrivateTeams(q: QueueView, ready: Boolean, send: (Command)->Unit) {
    val others = q.players.indices.filter { it != 0 && it != q.partner }
    val teams = listOf(listOf(0,q.partner),List(2) { others.getOrNull(it) ?: -1 })
    Caption(if (q.host) "تیم‌کشی · یارت رو انتخاب کن" else "تیم‌کشی با میزبان · منتظر شروع بازی",true)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        teams.forEachIndexed { index, members ->
            val colors = MaterialTheme.colorScheme
            val bg = if (index==0) colors.primaryContainer else colors.tertiaryContainer
            Surface(Modifier.weight(1f),shape=kiShape(16.dp),color=bg) {
                Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(if (index==0) "تیم میزبان" else "تیم دوم",fontWeight=FontWeight.Bold)
                    members.forEach { seat ->
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            if (seat>=0) PlayerAvatar(q.avatars.getOrNull(seat).orEmpty(),Modifier.size(26.dp))
                            Text(q.players.getOrNull(seat) ?: "جای خالی · ربات",fontSize=13.sp)
                        }
                    }
                }
            }
        }
    }
    if (q.host && q.players.size>1) Wrap {
        val choices = q.players.indices.drop(1) + if (q.ready<4) listOf(-1) else emptyList()
        choices.forEach { seat ->
            FilterChip(selected=q.partner==seat,enabled=ready,
                onClick={ send(Command(Op.PARTNER,id=q.teamToken,seq=seat)) },
                leadingIcon=if (seat<0) null else ({ PlayerAvatar(q.avatars.getOrNull(seat).orEmpty(),Modifier.size(22.dp)) }),
                label={ Text(q.players.getOrNull(seat) ?: "ربات") })
        }
    }
}

@Composable
private fun ArenaWaiting(q: QueueView,contacts: Contacts,ready: Boolean,send: (Command)->Unit) {
    GameArt(q.game,Modifier.fillMaxWidth().height(110.dp).clip(kiShape(22.dp)))
    ArenaPanel {
        Caption("${q.game.tableTitle(q.variant,q.size)} · "+if (q.ranked) "رتبه‌دار" else "دوستانه",true)
        if (q.game.goals(q.size).size>1) Caption(q.game.goalLabel(q.goal,q.size))
        if (q.room.isNotEmpty()) {
            SelectionContainer { Text(q.room,style=MaterialTheme.typography.headlineLarge,letterSpacing=5.sp,
                color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Black) }
            if(q.game==GameKind.BACKGAMMON)Caption("زمان هر نفر "+(q.turnSeconds/60).toPersianDigits()+" دقیقه") else if(q.game!=GameKind.JARIME)Caption("نوبت "+q.turnSeconds.toPersianDigits()+" ثانیه")
            if(q.qr.isNotEmpty()){
                var expanded by remember(q.room){ mutableStateOf(false) }
                Small(if(expanded)"بستن کد تصویری" else "نمایش کد تصویری"){expanded=!expanded}
                if(expanded)androidx.compose.foundation.Canvas(Modifier.size(176.dp)){
                    drawRect(androidx.compose.ui.graphics.Color.White)
                    val d=(size.width/37).toInt().coerceAtLeast(1)
                    val pos=((size.width-29*d)/2).toInt()
                    q.qr.forEachIndexed { y,row -> row.forEachIndexed { x,v ->
                        if(v=='1')drawRect(androidx.compose.ui.graphics.Color.Black,
                            androidx.compose.ui.geometry.Offset((pos+x*d).toFloat(),(pos+y*d).toFloat()),
                            androidx.compose.ui.geometry.Size(d.toFloat(),d.toFloat()))
                    } }
                }
            }
            run {
                val context=androidx.compose.ui.platform.LocalContext.current
                Small("اشتراک لینک با آیفون یا اندروید") {
                    val share=android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type="text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT,"${com.navidabbasian.kibord.online.Endpoints.api}/play/?room="+q.room)
                    }
                    context.startActivity(android.content.Intent.createChooser(share,"دعوت به میز بازی"))
                }
            }
            if (q.teamToken.isNotEmpty()) PrivateTeams(q,ready,send)
            else if (q.avatars.any { it.isNotBlank() }) {
                Wrap {
                    q.players.forEachIndexed { index,name ->
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            PlayerAvatar(q.avatars.getOrNull(index).orEmpty(),Modifier.size(31.dp))
                            Caption(name)
                        }
                    }
                }
            } else Caption(q.players.joinToString(" · "))
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=8.dp))
            if (q.ranked) Caption("اختلاف امتیاز تا "+q.window.toPersianDigits())
        }
        Caption("${q.ready.toPersianDigits()} نفر حاضر · ظرفیت ${q.size.toPersianDigits()} نفر")
        q.typicalWait?.let { Caption("انتظار معمول میزهای اخیر · "+it.toPersianDigits()+" ثانیه") }
        Caption(formatMillisAsClock(q.elapsed*1000L),true)
        if (q.fill) Action(when {
            q.teamToken.isEmpty() -> "تکمیل با ربات · بدون رتبه"
            q.ready==4 -> "شروع بازی با همین تیم‌ها"
            else -> "شروع با " + (4-q.ready).toPersianDigits() + " ربات"
        },ready,true) { send(Command(Op.FILL,id=q.teamToken)) }
        Action(if (q.host) "بستن اتاق" else "لغو انتظار",ready) { send(Command(Op.CANCEL)) }
    }
    if (q.host && q.ready < q.size && contacts.friends.isNotEmpty()) ArenaPanel {
        Caption("دعوت دوست",true)
        val group=contacts.friends.filter { it.grouped && it.status=="آنلاین" }.take(q.size-q.ready)
        if(group.isNotEmpty()) Small("دعوت جمع ثابت · "+group.size.toPersianDigits()+" نفر",ready) {
            group.forEach { send(Command(Op.INVITE,target=it.username)) }
        }
        contacts.friends.forEach { person ->
            Small("${person.name} · ${person.status}",ready && person.status=="آنلاین") {
                send(Command(Op.INVITE,target=person.username))
            }
        }
    }
}
