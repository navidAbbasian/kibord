package com.navidabbasian.kibord.hub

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
    val user=state.user
    val vm=if(user!=null) viewModel<ArenaViewModel>(key="arena-"+user.id) { account.createArena(user.id) } else null
    if(vm!=null) LifecycleStartEffect(vm) {
        vm.start()
        onStopOrDispose { vm.stop() }
    }
    val ui=vm?.state?.collectAsStateWithLifecycle()?.value?:ArenaUi()
    val data=ui.data
    val send:(Command)->Unit={ vm?.send(it) }
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    var tab by rememberSaveable { mutableStateOf(HubTab.HOME) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var selected by rememberSaveable { mutableStateOf("uno") }
    val game=playCatalog.find { it.id==selected } ?: playCatalog.first()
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
    fun launch(g:GameInfo,mode:PlayMode,n:Int=0) {
        selected=g.id;group=n;sheet=null
        when(mode) {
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
                onLogout={vm?.leave();account.logout();home()},account::restore,account::clearError,::home,::home)
        }
        return
    }
    if(user!=null && active!=null && page in listOf(Page.ACTIVE,Page.PRIVATE,Page.MATCH,Page.ROOM)) {
        LaunchedEffect(active.id) { page=Page.ACTIVE }
        LobbyTheme { ArenaContent(user,ui,send,exit=::home,minimize=::home) }
        return
    }
    LaunchedEffect(page,active,ui.ready) {
        if(page==Page.ACTIVE && active==null && ui.ready) home()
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
                        val invite=data.invitations.firstOrNull()
                        val tables=tab==HubTab.TABLES
                        val filtered=playCatalog.filter { it.tabModes(category,count,away).isNotEmpty() }
                        when {
                            active!=null && (tables || category!=Category.OFFLINE) -> {
                                val match=data.match
                                val opponents=match?.players?.filterIndexed { i,_->i!=match.seat }?.joinToString(" و ") { it.name }
                                val status=when {
                                    match?.result!=null -> "نتیجهٔ بازی"
                                    match==null -> "منتظر بازیکن‌ها"
                                    match.seat==match.turn -> "نوبت توئه"
                                    else -> "بازی در جریان"
                                }
                                HomeHero(active,status,active.title+(opponents?.let { " با $it" }?:""),
                                    if(match==null) "دیدن میز" else if(match.result!=null) "دیدن نتیجه" else "ادامهٔ بازی") { show(Page.ACTIVE) }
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
                            if(invite==null && active==null) Caption("فعلاً میز باز یا دعوتی نداری.")
                            GameModeRow("ورود به میز","با کد میز یا وای‌فای نزدیک",Icons.Default.Key,true) { sheet=Sheet.JOIN }
                            GameModeRow("ساخت میز خصوصی","بازی رو انتخاب کن و دوست‌هات رو دعوت کن",Icons.Default.GroupAdd,true) { sheet=Sheet.TOGETHER }
                            if(recent.isNotEmpty()) {
                                SectionTitle("بازی‌های اخیر")
                                GameGrid(recent) { pick(it) }
                            }
                        } else {
                            if(filtered.isEmpty()) {
                                Caption("بازی مناسب این فیلتر پیدا نشد.")
                                Small("همهٔ بازی‌ها") { category=Category.ALL;count=0;away=false }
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
                Sheet.MENU -> user?.displayName?:"حساب من"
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
                    Sheet.GAME -> ModePicker(game,group,away,if(tab==HubTab.TABLES) Category.ALL else category,{sheet=Sheet.RULES}) { launch(game,it,group) }
                    Sheet.RULES -> {
                        val guide=gameGuides.find { it.gameId==game.id }
                        Action("انتخاب روش بازی") { sheet=Sheet.GAME }
                        Caption(game.tagline)
                        if (game.id == "uno") UnoCardGuide()
                        guide?.steps?.forEach { (heading,explanation) ->
                            SectionTitle(heading)
                            Text(explanation,Modifier.fillMaxWidth(),color=c.onSurfaceVariant)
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
