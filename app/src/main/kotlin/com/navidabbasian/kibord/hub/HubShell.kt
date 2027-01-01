package com.navidabbasian.kibord.hub

import androidx.core.net.toUri
import com.navidabbasian.kibord.core.cards.DeskBack
import com.navidabbasian.kibord.core.cards.FeltBoard
import com.navidabbasian.kibord.core.cards.LocalBackSkin
import com.navidabbasian.kibord.core.cards.LocalFeltSkin
import com.navidabbasian.kibord.games.uno.ui.UnoCardGuide
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.online.ui.*
import com.navidabbasian.kibord.protocol.*
import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.online.*

private enum class Page(val title:String) {
    MAIN(""), PRIVATE("میز خصوصی"), MATCH("حریف‌یابی"), ROOM("ورود با کد"), ACTIVE("میز من"),
    RANK("رتبه‌بندی"), SHOP("فروشگاه"), PROFILE("کارنامه"), ACCOUNT("حساب من"),
    BANK("بانک محتوا"), SETTINGS("تنظیمات"), GUIDE("راهنما")
}
private enum class Sheet { MENU, JOIN, NEARBY, GROUP, GAME, RULES, TOGETHER }
private const val RECENT="recent_games"

@Composable
fun HubShell(invitation:String?,consume:()->Unit,onOpenGame:(String)->Unit) {
    val application=LocalContext.current.applicationContext as Application
    val account=viewModel<AccountViewModel> { AccountViewModel(application) }
    AvatarScope(account) { HubContent(account,onOpenGame,invitation,consume) }
}

@Composable
private fun HubContent(account:AccountViewModel,onOpenGame:(String)->Unit,invitation:String?,consume:()->Unit) {
    val application=LocalContext.current.applicationContext as Application
    val state by account.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.SideEffect {
        com.navidabbasian.kibord.core.content.CustomContentStore.activeOwner=state.user?.takeUnless { it.isGuest }?.id
    }
    val user=state.user
    val vm=if(user!=null) viewModel<ArenaViewModel>(key="arena-"+user.id) { account.createArena(user.id) } else null
    if(vm!=null) LifecycleStartEffect(vm) {
        vm.start()
        onStopOrDispose { if(vm.state.value.data.openGames.isEmpty()) vm.stop() }
    }
    val ui=vm?.state?.collectAsStateWithLifecycle()?.value?:ArenaUi()
    val data=ui.data
    val send:(Command)->Unit={ vm?.send(it) }
    var cupOpen by rememberSaveable { mutableStateOf(false) }
    if(cupOpen) FriendCup { cupOpen=false }
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    var tab by rememberSaveable { mutableStateOf(HubTab.HOME) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var selected by rememberSaveable { mutableStateOf("uno") }
    val game=playCatalog.find { it.id==selected } ?: playCatalog.first()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.ALL) }
    var count by rememberSaveable { mutableIntStateOf(0) }
    var away by rememberSaveable { mutableStateOf(false) }
    var group by rememberSaveable { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(GamePrefs.getNames(application,RECENT)) }
    val recent=history.mapNotNull { id-> playCatalog.find { it.id==id } }
    val activeKind=data.match?.game?:data.queue?.game
    val active=playCatalog.find { it.kind!=null && it.kind==activeKind }
    var roomCode by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(invitation) {
        if(invitation!=null) {
            roomCode=invitation
            sheet=null
            page=Page.ROOM
            consume()
        }
    }
    val needsLogin=page!=Page.MAIN || tab==HubTab.PEOPLE
    val ranking=data.standings
    val rankVisible=ranking!=null && page in listOf(Page.RANK,Page.MATCH,Page.PRIVATE,Page.PROFILE)
    fun rememberGame(id:String) {
        history=(listOf(id)+history).distinct().take(6)
        GamePrefs.setNames(application,RECENT,history)
    }
    fun home() { tab=HubTab.HOME;page=Page.MAIN;sheet=null }
    fun show(next:Page) { sheet=null;page=next }
    fun pick(g:GameInfo,n:Int=0) { selected=g.id;group=n;sheet=Sheet.GAME }
    var nearbyGame by remember { mutableStateOf<GameInfo?>(null) }
    fun launch(g:GameInfo,mode:PlayMode,n:Int=0) {
        selected=g.id;group=n;sheet=null
        when(mode) {
            PlayMode.LAN -> { rememberGame(g.id); nearbyGame=g }
            PlayMode.PRIVATE -> show(Page.PRIVATE)
            PlayMode.MATCH -> show(Page.MATCH)
            else -> {
                rememberGame(g.id)
                onOpenGame(g.localRoute(mode,n))
            }
        }
    }
    fun back() {
        when {
            rankVisible && page!=Page.RANK && ui.connected -> send(Command(Op.OPEN))
            page!=Page.MAIN -> {
                if(rankVisible) send(Command(Op.OPEN))
                if(page==Page.MATCH || page==Page.PRIVATE) sheet=Sheet.GAME
                page=Page.MAIN
            }
            tab!=HubTab.HOME -> home()
        }
    }
    nearbyGame?.let { g ->
        val legacy = g.kind?.traditional!=true && g.id !in listOf("spy","khaj")
        com.navidabbasian.kibord.games.nofoozi.SharedNfTable(
            user?.displayName.orEmpty(), 3, g.kind?.name ?: "who_am_i",
            legacy = if (!legacy) null else ({
                nearbyGame=null
                onOpenGame(g.localRoute(PlayMode.LAN,group))
            })
        ) { nearbyGame=null }
        return
    }
    BackHandler(enabled=needsLogin && sheet==null) { back() }
    LaunchedEffect(ui.stopped) {
        if(ui.stopped=="deleted") { vm?.leave();home();account.logout() }
    }
    LaunchedEffect(active?.id) { if(active!=null) rememberGame(active.id) }
    LaunchedEffect(page,ui.connected) {
        if(page==Page.RANK && ui.ready && ranking==null) send(Command(Op.RANK,overall=true))
    }
    if(page==Page.SETTINGS || page==Page.GUIDE || page==Page.BANK) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            BackHeader(page.title,::back)
            when (page) {
                Page.SETTINGS -> SettingsScreen(onOpenRoute=onOpenGame)
                Page.BANK -> ContentStudioSection(account,user!=null)
                else -> HowToPlayScreen()
            }
        }
        return
    }
    if(page==Page.ACCOUNT || (user==null && needsLogin)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            BackHeader("حساب من",::back)
            AccountContent(state,account::login,account::register,account::checkUsername,account::guest,
                onLogout={vm?.leave();account.logout();home()},account::restore,account::clearError,::home,::home,account)
        }
        return
    }
    if(user!=null && active!=null && page in listOf(Page.ACTIVE,Page.PRIVATE,Page.MATCH,Page.ROOM)) {
        LaunchedEffect(active.id) { page=Page.ACTIVE }
        LobbyTheme { ArenaContent(user,ui,send,exit=::home,minimize=::home) }
        return
    }
    LaunchedEffect(page,active,ui.ready) {
        if(page==Page.ACTIVE && active==null && ui.ready && data.openGames.isEmpty()) home()
    }
    val scroll=rememberScrollState()
    val otherScroll=rememberScrollState()
    LaunchedEffect(page,tab,rankVisible) { otherScroll.scrollTo(0) }
    LobbyTheme {
        val c=MaterialTheme.colorScheme
        val main=page==Page.MAIN
        val heading=when {
            rankVisible -> "رتبه‌بندی"
            page==Page.PRIVATE || page==Page.MATCH -> game.title+" · "+page.title
            else -> page.title
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding(),
            horizontalAlignment=Alignment.CenterHorizontally) {
            if(main) HomeHeader({sheet=Sheet.JOIN},{sheet=Sheet.MENU},user?.avatar.orEmpty())
            else BackHeader(heading,::back)
            if (main && tab==HubTab.HOME) {
                Box(Modifier.widthIn(max=530.dp).padding(horizontal=11.dp,vertical=5.dp)) {
                    BrowserFilters(category,{
                        category=it
                        if (it==Category.ONLINE) away=count>0
                        if (it==Category.OFFLINE) away=false
                    },
                        if(count>0) count.toPersianDigits()+" نفر" else "") { sheet=Sheet.GROUP }
                }
            }
            LaunchedEffect(category,count,away) { scroll.scrollTo(0) }
            Column(Modifier.weight(1f).widthIn(max=530.dp).fillMaxWidth()
                .then(if(main) Modifier else Modifier.navigationBarsPadding())
                .verticalScroll(if(main && tab==HubTab.HOME) scroll else otherScroll)
                .padding(horizontal=if(main) 11.dp else 16.dp).padding(top=6.dp,bottom=20.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)) {
                if(needsLogin || tab==HubTab.TABLES || ui.stopped!=null) {
                    if(!ui.connected && user!=null) {
                        if(ui.stopped==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Caption(ui.stopped?:"در حال اتصال به سرور…")
                        if(ui.stopped!=null && ui.stopped!="deleted") {
                            Action("اتصال دوباره و برگشت به میز",primary=true) {
                                show(Page.ACTIVE)
                                vm?.reconnect()
                            }
                            Action("بازگشت به حساب") { show(Page.ACCOUNT) }
                        }
                    }
                    data.note?.let { Caption(it,true) }
                }
                when {
                    needsLogin && !ui.connected -> Unit
                    rankVisible -> ArenaRank(ranking,ui.ready,send)
                    page==Page.PRIVATE || page==Page.MATCH -> game.kind?.let {
                        Mode(it,user?.isGuest!=false,data,ui.ready,send,privateOnly=page==Page.PRIVATE,initialSize=group)
                        if(page==Page.MATCH && !it.party && user?.isGuest==true &&
                            (data.extendedCards || !it.requiresExtendedCards(it.defaultSeats))) {
                            Action("ورود یا ثبت‌نام برای بازی رتبه‌دار") { show(Page.ACCOUNT) }
                        }
                    }
                    page==Page.PROFILE && user!=null -> {
                        Career(user,data,ui.ready,send)
                        Action("مدیریت حساب") { show(Page.ACCOUNT) }
                    }
                    page==Page.SHOP -> Shop(data.wallet,ui.ready,send)
                    page==Page.ROOM -> RoomCode(ui.ready,send,roomCode)
                    page==Page.RANK -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        if(ui.ready) Small("دریافت جدول") { send(Command(Op.RANK,overall=true)) }
                    }
                    tab==HubTab.PEOPLE -> {
                        if(user?.isGuest==true) {
                            Caption("برای افزودن دوستان و دعوت مستقیم، حساب بساز.",true)
                            Action("مدیریت حساب") { show(Page.ACCOUNT) }
                        } else {
                            GameModeRow("با دوست‌ها بازی کن","بازی رو انتخاب کن و از میز دعوت بفرست",Icons.Default.GroupAdd,true) { sheet=Sheet.TOGETHER }
                            People(data,ui.ready,send)
                        }
                    }
                    else -> {
                        if(active==null && data.latestBuild>com.navidabbasian.kibord.BuildConfig.VERSION_CODE){
                            GameModeRow("نسخهٔ جدید آماده است",data.releaseNotes.ifBlank { "مشاهدهٔ تغییرات و دریافت به‌روزرسانی" },Icons.Default.Refresh,true){
                                val link="https://github.com/navidAbbasian/kibord/releases/latest".toUri()
                                runCatching { application.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,link)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    .onFailure { android.widget.Toast.makeText(application,"مرورگر در دسترس نیست",android.widget.Toast.LENGTH_SHORT).show() }
                            }
                        }
                        val invite=data.invitations.firstOrNull()
                        val tables=tab==HubTab.TABLES
                        val filtered=playCatalog.filter { it.tabModes(category,count,away).isNotEmpty() &&
                            (tables || bankKey(it.title).replace("‌","").contains(bankKey(query).replace("‌",""))) }
                        when {
                            active!=null -> {
                                val match=data.match
                                val opponents=match?.players?.filterIndexed { i,_->i!=match.seat }?.joinToString(" و ") { it.name }
                                val status=when {
                                    match?.result!=null -> "نتیجهٔ بازی"
                                    !ui.connected -> "در حال اتصال دوباره به میز…"
                                    match?.paused!=null -> "میز در مکث • "+match.paused.orEmpty()
                                    match==null -> "منتظر بازیکن‌ها"
                                    match.seat==match.turn -> "نوبت توئه"
                                    else -> "بازی در جریان"
                                }
                                HomeHero(active,status,active.title+(opponents?.let { " با $it" }?:""),
                                    if(match==null) "دیدن میز" else if(match.result!=null) "دیدن نتیجه" else "بازگشت به میز فعال") { show(Page.ACTIVE) }
                            }
                            invite!=null && !tables && category!=Category.OFFLINE -> HomeHero(playCatalog.first { it.kind==invite.game },
                                "دعوت از طرف "+invite.host,"یه دست "+invite.game.tableTitle(invite.variant,invite.size)+"؟","دیدن میز") { tab=HubTab.TABLES }
                            !tables && category==Category.ALL && recent.isNotEmpty() && count==0 -> HomeHero(recent.first(),"آخرین بازی تو",
                                "یه دست "+recent.first().title+"؟","دوباره بازی کن") { pick(recent.first()) }
                            !tables && category==Category.ALL && filtered.isNotEmpty() -> HomeHero(null,
                                if(count==0) "پیشنهاد کی بُرد؟" else "مناسب جمع شما","یه دست بازی کنیم؟","انتخاب تصادفی") { pick(filtered.random(),count) }
                        }
                        if(tables) {
                            SectionTitle("میزهای من")
                            val localBoard=playCatalog.first { it.id=="backgammon" }
                            if(remember { com.navidabbasian.kibord.core.session.SessionStore.load(application,"session_backgammon")!=null }){
                                Caption("تخته‌نرد روی همین گوشی")
                                SavedRounds(localBoard.id){ launch(localBoard,PlayMode.PHONE) }
                            }
                            for((id,label) in data.openGames) ArenaPanel {
                                Caption(label)
                                Small("برگشت به بازی",ui.ready && data.queue==null) {
                                    send(Command(Op.CONTROL,id=id,value="reopen"))
                                    show(Page.ACTIVE)
                                }
                            }
                            for(inv in data.invitations) ArenaPanel {
                                AvatarCaption(inv.avatar,inv.host+" به "+inv.game.tableTitle(inv.variant,inv.size)+" دعوتت کرده",true)
                                Wrap {
                                    Small("قبول دعوت",ui.ready && active==null) {
                                        show(Page.ROOM)
                                        send(Command(Op.JOIN,value=inv.code))
                                    }
                                    Small("رد دعوت",ui.ready) { send(Command(Op.DECLINE,value=inv.code)) }
                                }
                            }
                            if(active==null) {
                                Small("به‌روزرسانی میزهای عمومی",ui.ready){send(Command(Op.OPEN))}
                                for(room in data.publicTables) ArenaPanel {
                                    AvatarCaption(room.avatar,room.host+" · "+room.game.tableTitle(room.variant,room.size),true)
                                    Small("ورود به میز عمومی",ui.ready){show(Page.ROOM);send(Command(Op.JOIN,value=room.code))}
                                }
                                if(invite==null && data.publicTables.isEmpty()) Caption("فعلاً میز باز یا دعوتی نداری.")
                            }
                            GameModeRow("ورود به میز","با کد میز یا وای‌فای نزدیک",Icons.Default.Key,true) { sheet=Sheet.JOIN }
                            GameModeRow("ساخت میز خصوصی","بازی رو انتخاب کن و دوست‌هات رو دعوت کن",Icons.Default.GroupAdd,true) { sheet=Sheet.TOGETHER }
                            if(recent.isNotEmpty()) {
                                SectionTitle("بازی‌های اخیر")
                                GameGrid(recent) { pick(it) }
                            }
                        } else {
                            OutlinedTextField(query,{query=it.take(40)},singleLine=true,modifier=Modifier.fillMaxWidth(),
                                label={Text("جست‌وجوی بازی")},trailingIcon={
                                    if(query.isNotBlank()) TextButton(onClick={query=""}) { Text("پاک کن") }
                                })
                            if(filtered.isEmpty()) {
                                Caption("بازی مناسب این فیلتر پیدا نشد.")
                                Small("همهٔ بازی‌ها") { category=Category.ALL;count=0;away=false;query="" }
                            } else GameGrid(filtered,away || category==Category.ONLINE) { pick(it,count) }
                            if (category!=Category.ONLINE) GameModeRow("تیم‌کشی","هم‌تیمی‌ها رو تصادفی انتخاب کن",Icons.Default.Shuffle,true) { onOpenGame(Routes.TEAM_PICKER) }
                        }
                    }
                }
            }
            if(main) KiBordBottomNav(tab,{tab=it},invitations=data.invitations.size,requests=data.contacts.requests.size)
        }

        sheet?.let { panel ->
            val dismiss={sheet=null}
            val title=when(panel) {
                Sheet.MENU -> user?.let { data.wallet.wearing + it.displayName } ?: "حساب من"
                Sheet.GAME -> game.title
                Sheet.RULES -> "راهنمای "+game.title
                Sheet.GROUP -> "چند نفرید؟"
                Sheet.JOIN -> "ورود به میز"
                Sheet.NEARBY -> "میز نزدیک · انتخاب بازی"
                Sheet.TOGETHER -> "میز خصوصی · انتخاب بازی"
            }
            val subtitle=when(panel) {
                Sheet.GAME -> if(group==0) "چطوری بازی کنیم؟" else group.toPersianDigits()+" نفر · "+if(away)"از راه دور" else "کنار هم"
                Sheet.JOIN -> "میز دوست‌هات رو پیدا کن"
                Sheet.MENU -> if(user!=null && !user.isGuest) data.wallet.coins.toPersianDigits()+" سکه" else ""
                else -> ""
            }
            PlaySheet(title,subtitle,game.takeIf { panel==Sheet.GAME || panel==Sheet.RULES },dismiss) {
                when(panel) {
                    Sheet.MENU -> {
                        if (user!=null) Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                            ProfilePortrait(user.avatar)
                        }
                        GameModeRow(if(user==null)"ورود یا ثبت‌نام" else "حساب من","پروفایل و مدیریت حساب",Icons.Default.AccountCircle,true) { show(Page.ACCOUNT) }
                        if(user!=null) GameModeRow("کارنامه","نتیجهٔ بازی‌ها و رتبهٔ من",Icons.Default.Insights,true) { show(Page.PROFILE) }
                        GameModeRow("رتبه‌بندی","برترین بازیکن‌ها و دوستان",Icons.Default.EmojiEvents,true) { show(Page.RANK) }
                        if(user?.isGuest==false) GameModeRow("فروشگاه","جایزهٔ روزانه، مأموریت‌ها و نشان‌ها",Icons.Default.Storefront,true) { show(Page.SHOP) }
                        GameModeRow("جام دوستان","قرعه‌کشی و ثبت برنده‌ها روی این دستگاه",Icons.Default.Shuffle,true) { dismiss();cupOpen=true }
                        GameModeRow("تیم‌کشی","تقسیم بازیکن‌ها به تیم‌ها",Icons.Default.Shuffle,true) { dismiss();onOpenGame(Routes.TEAM_PICKER) }
                        GameModeRow("بانک محتوا","کلمه‌ها، سؤال‌ها و دسته‌های من",Icons.Default.LibraryBooks,true) { show(Page.BANK) }
                        GameModeRow("راهنمای بازی‌ها","قوانین و نکته‌ها",Icons.AutoMirrored.Filled.MenuBook,true) { show(Page.GUIDE) }
                        GameModeRow("تنظیمات","ظاهر، صدا و تنظیمات بازی",Icons.Default.Settings,true) { show(Page.SETTINGS) }
                    }
                    Sheet.JOIN -> {
                        GameModeRow("ورود با کد","کد شش‌حرفی میز آنلاین",Icons.Default.Key,true) { show(Page.ROOM) }
                        GameModeRow("پیدا کردن میز نزدیک","روی وای‌فای مشترک یا هات‌اسپات",Icons.Default.Wifi,true) { sheet=Sheet.NEARBY }
                    }
                    Sheet.NEARBY -> GameGrid(playCatalog.filter { PlayMode.LAN in it.modes() }) { launch(it,PlayMode.LAN) }
                    Sheet.TOGETHER -> GameGrid(playCatalog.filter { it.kind!=null },true) { launch(it,PlayMode.PRIVATE) }
                    Sheet.GROUP -> GroupPicker(count,away) { n,remote ->
                        count=n;away=remote;category=Category.ALL;dismiss()
                    }
                    Sheet.GAME -> {
                        ModePicker(game,group,away,if(tab==HubTab.TABLES) Category.ALL else category,{sheet=Sheet.RULES}) { launch(game,it,group) }
                        if(game.id=="who_am_i")Action("چند گوشی با آیفون • اتاق مرورگر"){
                            val link="${com.navidabbasian.kibord.online.Endpoints.api}/play/?who=NEW".toUri()
                            runCatching { application.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,link)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                .onFailure { android.widget.Toast.makeText(application,"مرورگر در دسترس نیست",android.widget.Toast.LENGTH_SHORT).show() }
                        }
                        if(PlayMode.PHONE in game.modes() || game.id in com.navidabbasian.kibord.core.session.LocalTable.games)
                            SavedRounds(game.id) { launch(game,if(PlayMode.PHONE in game.modes())PlayMode.PHONE else PlayMode.BOT) }
                    }
                    Sheet.RULES -> {
                        val guide=gameGuides.find { it.gameId==game.id }
                        Action("انتخاب روش بازی") { sheet=Sheet.GAME }
                        Caption(game.tagline)
                        if (game.category == Category.CARDS) {
                            var preview by rememberSaveable(game.id) { mutableStateOf(false) }
                            TextButton(onClick = { preview = !preview }) {
                                Text(if (preview) "بستن پیش‌نمایش" else "پیش‌نمایش میز و پشت کارت")
                            }
                            if (preview) CompositionLocalProvider(
                                LocalFeltSkin provides data.wallet.felt,
                                LocalBackSkin provides data.wallet.back
                            ) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    FeltBoard(game.id == "shelem", Modifier.size(148.dp,172.dp))
                                    DeskBack(44.dp)
                                }
                            }
                        }
                        if (game.id == "uno") UnoCardGuide()
                        val steps=guide?.steps.orEmpty()
                        var step by rememberSaveable(game.id){ mutableIntStateOf(0) }
                        var all by rememberSaveable(game.id){ mutableStateOf(false) }
                        if (steps.isNotEmpty()) {
                            if(!all) {
                                Caption("مرحلهٔ ${(step+1).toPersianDigits()} از ${steps.size.toPersianDigits()}")
                                LinearProgressIndicator(progress={ (step+1f)/steps.size },modifier=Modifier.fillMaxWidth())
                            }
                            steps.forEachIndexed { index,(heading,explanation) ->
                                if (all || index==step) {
                                    SectionTitle(heading)
                                    Text(explanation,Modifier.fillMaxWidth(),color=c.onSurfaceVariant)
                                }
                            }
                            if(!all) Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                TextButton(enabled=step>0,onClick={step--}) { Text("قبلی") }
                                Button(onClick={if(step<steps.lastIndex) step++ else sheet=Sheet.GAME}) {
                                    Text(if(step<steps.lastIndex)"بعدی" else "شروع بازی")
                                }
                            }
                            TextButton(onClick={all=!all}){ Text(if(all)"آموزش مرحله‌ای" else "همهٔ قوانین") }
                        }
                        guide?.tips?.forEach { Text("• $it",Modifier.fillMaxWidth(),color=c.onSurface) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackHeader(title:String,back:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=MaterialTheme.colorScheme.onSurface) }
        SectionTitle(title)
    }
}

@Composable
private fun SectionTitle(title:String) {
    Text(title,Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Black,fontSize=19.sp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaySheet(title:String,subtitle:String,game:GameInfo?,close:()->Unit,content:@Composable ColumnScope.()->Unit) {
    val c=MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=c.background,contentColor=c.onSurface) {
        key(title) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start=16.dp,end=16.dp,bottom=22.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(game!=null) Poster(game,Modifier.size(88.dp,52.dp).clip(RoundedCornerShape(13.dp)))
                    Column(Modifier.weight(1f)) {
                        SectionTitle(title)
                        if(subtitle.isNotBlank()) Text(subtitle,color=c.onSurfaceVariant,fontSize=13.sp)
                    }
                    IconButton(onClick=close) { Icon(Icons.Default.Close,"بستن") }
                }
                content()
            }
        }
    }
}
