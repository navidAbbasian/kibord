package com.navidabbasian.kibord.core.ui

import com.navidabbasian.kibord.core.ui.components.tileTextColor
import com.navidabbasian.kibord.core.ui.components.kiTile
import com.navidabbasian.kibord.core.ui.components.kiPanel
import com.navidabbasian.kibord.core.ui.components.kiBadge
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.components.TeamMedallions
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.PointCoin
import com.navidabbasian.kibord.core.ui.components.KiPill
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.ChoiceBubble
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import android.graphics.Bitmap
import androidx.compose.ui.Alignment
import com.navidabbasian.kibord.hub.HubTab
import com.navidabbasian.kibord.hub.KiBordBottomNav
import com.navidabbasian.kibord.online.AccountState
import com.navidabbasian.kibord.online.ui.AccountContent
import com.navidabbasian.kibord.protocol.*
import com.navidabbasian.kibord.online.ArenaUi
import com.navidabbasian.kibord.online.ui.ArenaContent
import com.navidabbasian.kibord.online.DoozUi
import com.navidabbasian.kibord.online.ui.DoozContent
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.games.backgammon.BackgammonGame
import com.navidabbasian.kibord.games.dooz.DoozGame
import com.navidabbasian.kibord.games.dor.DorGame
import com.navidabbasian.kibord.games.esmfamil.EsmFamilGame
import com.navidabbasian.kibord.games.esmfamilsorati.EfsGame
import com.navidabbasian.kibord.games.esmramz.EsmRamzGame
import com.navidabbasian.kibord.games.forehead.ForeheadGame
import com.navidabbasian.kibord.games.gandegoo.GandeGooGame
import com.navidabbasian.kibord.games.hokm.HokmGame
import com.navidabbasian.kibord.games.kalamz.KalamzGame
import com.navidabbasian.kibord.games.ludo.LudoGame
import androidx.compose.ui.draw.clipToBounds
import com.navidabbasian.kibord.games.backgammon.engine.*
import com.navidabbasian.kibord.games.ludo.engine.*
import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.games.mafia.MafiaGame
import com.navidabbasian.kibord.games.nofoozi.NofooziGame
import com.navidabbasian.kibord.games.sedasazi.SedaGame
import com.navidabbasian.kibord.games.shelem.ShelemGame
import com.navidabbasian.kibord.games.spy.SpyGame
import com.navidabbasian.kibord.games.taboo.TabooGame
import com.navidabbasian.kibord.games.uno.UnoGame
import com.navidabbasian.kibord.games.whoami.WhoAmIGame
import com.navidabbasian.kibord.hub.HowToPlayScreen
import com.navidabbasian.kibord.hub.HubScreen
import com.navidabbasian.kibord.hub.MoreGamesScreen
import com.navidabbasian.kibord.hub.OnboardingScreen
import com.navidabbasian.kibord.hub.SettingsScreen
import com.navidabbasian.kibord.hub.TeamPickerScreen
import com.navidabbasian.kibord.core.ui.components.KiBackground
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * «برگه‌ی تماس»: صفحه‌ی اولِ چند بازی/صفحه کنار هم در یک تصویر، برای بازبینی چشمیِ تم‌ها.
 * فقط با THEME_SHOTS=1 در /tmp/theme-shots.cfg اجرا می‌شود؛ خروجی: app/build/theme-shots/sheet-<نام>-<سبک>-<روشن|تیره>.png
 * فیلتر (همان فایل): THEME_SHEET=hub,games1 و THEME_STYLE=retro,patogh و THEME_DARK=0,1
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1480dp-h2400dp-mdpi")
class ThemeSheetTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** پیکربندی از فایل /tmp/theme-shots.cfg (خط‌های key=value)؛ محیطِ دیمونِ گریدل قابل‌اعتماد نیست */
    private fun cfg(key: String): String? =
        System.getProperty(key) ?: File("/tmp/theme-shots.cfg").takeIf { it.exists() }?.readLines()
            ?.firstOrNull { it.startsWith("$key=") }?.substringAfter('=')?.trim()?.takeIf { it.isNotEmpty() }

    @Before fun onlyWhenAsked() = assumeTrue(cfg("THEME_SHOTS") == "1")

    private val noop: () -> Unit = {}

    @Composable
    private fun Gallery(part: Int) {
        val accent = com.navidabbasian.kibord.core.ui.theme.brandAccent
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
        ) {
            if (part == 0) {
                StickerTitle(text = "عنوان استیکری")
                KButton(text = "دکمه‌ی اصلی", onClick = {})
                KButton(text = "دکمه‌ی شیشه‌ای", onClick = {}, style = KButtonStyle.Glass)
                KButton(text = "خط‌دار", onClick = {}, style = KButtonStyle.Outline)
                KButton(text = "خطر", onClick = {}, style = KButtonStyle.Danger)
                GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                    androidx.compose.material3.Text("کارت پررنگ", modifier = Modifier.padding(14.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Text("کارت معمولی", modifier = Modifier.padding(14.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                }
                val nameState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                BlobTextField(value = nameState.value, onValueChange = { nameState.value = it }, placeholder = "اسمت چیه؟", badge = "👤")
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    KiPill("آسان", true, {}); KiPill("معمولی", false, {}); KiPill("سخت", false, {})
                }
            } else {
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
                    ChoiceBubble(main = "۴", sub = "نفر", onClick = {}, size = 100.dp)
                    ChoiceBubble(main = "۳", sub = "نفر", onClick = {}, size = 100.dp, accent = com.navidabbasian.kibord.core.ui.theme.accentBlue)
                }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    PointCoin(value = "۲۰", onClick = {}); PointCoin(value = "۴۰", onClick = {}, golden = true); PointCoin(value = "۶۰", onClick = null, used = true)
                }
                TeamMedallions(count = 3, nameOf = { "تیم ${it + 1}" }, scoreOf = { (it + 1) * 7 }, highlight = 1)
                TicketCard(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Text("کارت بلیتی", modifier = Modifier.padding(16.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    androidx.compose.foundation.layout.Box(Modifier.size(56.dp).kiTile(accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        androidx.compose.material3.Text("ع", color = tileTextColor(accent), fontWeight = androidx.compose.ui.text.font.FontWeight.Black)
                    }
                    androidx.compose.foundation.layout.Box(Modifier.size(56.dp).kiPanel(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)))
                    androidx.compose.foundation.layout.Box(Modifier.size(56.dp).kiBadge(accent, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)))
                }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    BobbingEmoji(emoji = "🎲", fontSize = 36.sp); BobbingEmoji(emoji = "🏆", fontSize = 36.sp)
                }
            }
        }
    }

    @Composable
    private fun Accounts(user: UserDto?) {
        Box {
            AccountContent(AccountState(user), { _, _ -> }, { _, _, _ -> }, {}, noop, noop, noop, noop, noop)
            KiBordBottomNav(HubTab.HOME, {}, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        }
    }

    private val player = UserDto("1", "sara", "سارا", false)
    private val score = DoozScore(1278, 7)
    private val play = DoozMatch("1", true, "نیما", false, "X", "X", "XX.OO....", 4, 4, 18)
    @Composable private fun Dooz(state: DoozState) {
        DoozContent(player, DoozUi(state, connected = true), {}, noop)
    }

    @Composable private fun BoardPreview(bg:Boolean,rolled:Boolean) {
        val kind=if(bg) GameKind.BACKGAMMON else GameKind.LUDO
        val people=listOf(Person("sara","سارا"),Person("nima","نیما"))
        val roll=Choice("roll","تاس بریز")
        val scene=if (bg) {
            val board=BgEngine(BgRules.STANDARD).createGame()
            Scene("", if (rolled) listOf(Choice("0","۲۴ به ۱۸ · تاس ۶",24,18)) else listOf(roll),
                bg=if(rolled) board.copy(phase=BgPhase.MOVING,turn=BgPlayer.WHITE,dice=listOf(6,4),remainingDice=listOf(6,4)) else board,
                cube=BgMatchRules.newMatch(3))
        } else {
            val game=LudoEngine.newGame(LudoColor.entries.map { c ->
                LudoSeat(c,if(c in listOf(LudoColor.RED,LudoColor.YELLOW)) LudoSeatKind.HUMAN else LudoSeatKind.EMPTY,c.name)
            })
            Scene("",if(rolled) listOf(Choice("0","مهرهٔ ۱")) else listOf(roll),
                ludo=if(rolled) LudoEngine.roll(game,6) else game)
        }
        val state=GameView("2",kind,true,people,0,0,1,25,scene)
        ArenaContent(player,ArenaUi(ArenaState(match=state),true),{},noop)
    }

    private val sheets: Map<String, List<@Composable () -> Unit>> = mapOf(
        "dice" to listOf(
            { BoardPreview(true,true) },{ BoardPreview(true,false) },
            { BoardPreview(false,true) },{ BoardPreview(false,false) }
        ),
        "arena" to listOf(
            { ArenaContent(player,ArenaUi(ArenaState(wallet=Wallet(coins=70)),true),{},noop) },
            { ArenaContent(player,ArenaUi(ArenaState(queue=QueueView(GameKind.HOKM,4,true,33,2,400)),true),{},noop) },
            { ArenaContent(player,ArenaUi(ArenaState(match=GameView("1",GameKind.HOKM,true,
                listOf("سارا","نیما","ربات ۱","ربات ۲").map { Person("",it) },0,0,1,25,
                Scene("حکم دل · دست‌ها ۲ و ۱",listOf(Choice("HA","♥ A")),listOf("♥ A","♠ J","♣ 9","♦ 7"),
                    listOf("۲ · ♥ ۸","۳ · ♥ ۹"),cards=listOf("HA","SJ","C9","D7").mapNotNull(Card::parse),
                    played=listOf("H8","H9").mapNotNull(Card::parse)))),true),{},noop) },
            { ArenaContent(player,ArenaUi(ArenaState(standings=Standings(GameKind.LUDO,false,false,false,
                DoozTable(false,listOf(DoozRank("سارا",score,1,true)),DoozRank("سارا",score,1,true),1))),true),{},noop) }
        ),
        "dooz" to listOf(
            { Dooz(DoozState(score)) },
            { Dooz(DoozState(score, waiting = DoozWaiting(true, 35, 400))) },
            { Dooz(DoozState(score, match = play)) },
            { Dooz(DoozState(score, match = play.copy(board = "XXXOO....", seq = 5, lastCell = 2,
                result = DoozResult(DoozEnd.LINE, "X", 18, canReplay = true)))) },
        ),
        "online" to listOf(
            { Accounts(null) },
            { Accounts(UserDto("1", "guest_1", "مهمان ۲۴۶۸", true)) },
            { Accounts(UserDto("2", "sara", "سارا", false)) },
        ),
        "hub" to listOf(
            { HubScreen(onOpenGame = {}) },
            { HowToPlayScreen() },
            { MoreGamesScreen(onOpenGame = {}) },
            { SettingsScreen() },
        ),
        "hub2" to listOf(
            { OnboardingScreen(onDone = {}) },
            { TeamPickerScreen() },
        ),
        "games1" to listOf(
            { DoozGame(onExitToHub = noop) },
            { UnoGame(onExitToHub = noop) },
            { LudoGame(onExitToHub = noop) },
            { HokmGame(onExitToHub = noop) },
        ),
        "games2" to listOf(
            { ShelemGame(onExitToHub = noop) },
            { BackgammonGame(onExitToHub = noop) },
            { KalamzGame(onExitToHub = noop) },
            { DorGame(onExitToHub = noop) },
        ),
        "games3" to listOf(
            { GandeGooGame(onExitToHub = noop) },
            { EsmFamilGame(onExitToHub = noop) },
            { EfsGame(onExitToHub = noop) },
        ),
        "games4" to listOf(
            { SedaGame(onExitToHub = noop) },
            { TabooGame(onExitToHub = noop) },
            { SpyGame(onExitToHub = noop) },
        ),
        "games5" to listOf(
            { ForeheadGame(onExitToHub = noop) },
            { EsmRamzGame(onExitToHub = noop) },
            { NofooziGame(onExitToHub = noop) },
        ),
        "settingstall" to listOf(
            { SettingsScreen() },
            { HowToPlayScreen() },
        ),
        "gallery" to listOf(
            { Gallery(0) },
            { Gallery(1) },
        ),
        "games6" to listOf(
            { MafiaGame(onExitToHub = noop) },
            { WhoAmIGame(onExitToHub = noop) },
        ),
    )

    /** یک ترکیب (برگه، سبک، حالت) در هر تست؛ فیلترها با THEME_SHEET / THEME_STYLE / THEME_DARK */
    private fun shoot(sheet: String, style: KiStyle, dark: Boolean) {
        cfg("THEME_SHEET")?.split(",")?.let { assumeTrue(sheet in it) }
        cfg("THEME_STYLE")?.split(",")?.let { assumeTrue(style.key in it) }
        cfg("THEME_DARK")?.split(",")?.let { assumeTrue((if (dark) "1" else "0") in it) }
        val name = "sheet-$sheet-${style.key}-${if (dark) "dark" else "light"}"
        try {
            render(name, style, dark, sheets.getValue(sheet), heightDp = if (sheet == "settingstall") 2300 else 780)
        } catch (t: Throwable) {
            File("build/theme-shots").apply { mkdirs() }.resolve("$name.error.txt").writeText(t.stackTraceToString().take(6000))
            throw t
        }
    }

    private fun render(name: String, style: KiStyle, dark: Boolean, items: List<@Composable () -> Unit>, heightDp: Int = 780) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme(darkTheme = dark, style = style) {
                    Row {
                        items.forEach { screen ->
                            Box(modifier = Modifier.width(360.dp).height(heightDp.dp).clipToBounds()) { KiBackground { screen() } }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/theme-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun gallery_clay_light() = shoot("gallery", KiStyle.CLAY, false)
    @Test fun hub_clay_light() = shoot("hub", KiStyle.CLAY, false)
    @Test fun games1_clay_light() = shoot("games1", KiStyle.CLAY, false)
    @Test fun games2_clay_light() = shoot("games2", KiStyle.CLAY, false)
    @Test fun games3_clay_light() = shoot("games3", KiStyle.CLAY, false)
    @Test fun games4_clay_light() = shoot("games4", KiStyle.CLAY, false)
    @Test fun games5_clay_light() = shoot("games5", KiStyle.CLAY, false)
    @Test fun games6_clay_light() = shoot("games6", KiStyle.CLAY, false)
    @Test fun dice_clay_light() = shoot("dice", KiStyle.CLAY, false)
    @Test fun arena_clay_light() = shoot("arena", KiStyle.CLAY, false)
    @Test fun dooz_clay_light() = shoot("dooz", KiStyle.CLAY, false)
    @Test fun online_clay_light() = shoot("online", KiStyle.CLAY, false)
    @Test fun gallery_comic_dark() = shoot("gallery", KiStyle.COMIC, true)
    @Test fun hub_comic_dark() = shoot("hub", KiStyle.COMIC, true)
    @Test fun games1_comic_dark() = shoot("games1", KiStyle.COMIC, true)
    @Test fun games2_comic_dark() = shoot("games2", KiStyle.COMIC, true)
    @Test fun games3_comic_dark() = shoot("games3", KiStyle.COMIC, true)
    @Test fun games4_comic_dark() = shoot("games4", KiStyle.COMIC, true)
    @Test fun games5_comic_dark() = shoot("games5", KiStyle.COMIC, true)
    @Test fun games6_comic_dark() = shoot("games6", KiStyle.COMIC, true)
    @Test fun dice_comic_dark() = shoot("dice", KiStyle.COMIC, true)
    @Test fun arena_comic_dark() = shoot("arena", KiStyle.COMIC, true)
    @Test fun dooz_comic_dark() = shoot("dooz", KiStyle.COMIC, true)
    @Test fun online_comic_dark() = shoot("online", KiStyle.COMIC, true)
    @Test fun dice_classic_dark() = shoot("dice", KiStyle.CLASSIC, true)
    @Test fun arena_classic_dark() = shoot("arena", KiStyle.CLASSIC, true)
    @Test fun dooz_classic_dark() = shoot("dooz", KiStyle.CLASSIC, true)
    @Test fun online_classic_dark() = shoot("online", KiStyle.CLASSIC, true)
    @Test fun dice_retro_light() = shoot("dice", KiStyle.RETRO, false)
    @Test fun dice_patogh_dark() = shoot("dice", KiStyle.PATOGH, true)
    @Test fun arena_retro_light() = shoot("arena", KiStyle.RETRO, false)
    @Test fun arena_patogh_dark() = shoot("arena", KiStyle.PATOGH, true)
    @Test fun arena_classic_light() = shoot("arena", KiStyle.CLASSIC, false)
    @Test fun dooz_retro_light() = shoot("dooz", KiStyle.RETRO, false)
    @Test fun dooz_patogh_dark() = shoot("dooz", KiStyle.PATOGH, true)
    @Test fun dooz_classic_light() = shoot("dooz", KiStyle.CLASSIC, false)
    @Test fun online_retro_light() = shoot("online", KiStyle.RETRO, false)
    @Test fun online_patogh_dark() = shoot("online", KiStyle.PATOGH, true)
    @Test fun online_classic_light() = shoot("online", KiStyle.CLASSIC, false)
    @Test fun hub_retro_light() = shoot("hub", KiStyle.RETRO, false)
    @Test fun hub_retro_dark() = shoot("hub", KiStyle.RETRO, true)
    @Test fun hub_patogh_light() = shoot("hub", KiStyle.PATOGH, false)
    @Test fun hub_patogh_dark() = shoot("hub", KiStyle.PATOGH, true)
    @Test fun hub_classic_light() = shoot("hub", KiStyle.CLASSIC, false)
    @Test fun hub_classic_dark() = shoot("hub", KiStyle.CLASSIC, true)
    @Test fun hub2_retro_light() = shoot("hub2", KiStyle.RETRO, false)
    @Test fun hub2_retro_dark() = shoot("hub2", KiStyle.RETRO, true)
    @Test fun hub2_patogh_light() = shoot("hub2", KiStyle.PATOGH, false)
    @Test fun hub2_patogh_dark() = shoot("hub2", KiStyle.PATOGH, true)
    @Test fun hub2_classic_light() = shoot("hub2", KiStyle.CLASSIC, false)
    @Test fun hub2_classic_dark() = shoot("hub2", KiStyle.CLASSIC, true)
    @Test fun games1_retro_light() = shoot("games1", KiStyle.RETRO, false)
    @Test fun games1_retro_dark() = shoot("games1", KiStyle.RETRO, true)
    @Test fun games1_patogh_light() = shoot("games1", KiStyle.PATOGH, false)
    @Test fun games1_patogh_dark() = shoot("games1", KiStyle.PATOGH, true)
    @Test fun games1_classic_light() = shoot("games1", KiStyle.CLASSIC, false)
    @Test fun games1_classic_dark() = shoot("games1", KiStyle.CLASSIC, true)
    @Test fun games2_retro_light() = shoot("games2", KiStyle.RETRO, false)
    @Test fun games2_retro_dark() = shoot("games2", KiStyle.RETRO, true)
    @Test fun games2_patogh_light() = shoot("games2", KiStyle.PATOGH, false)
    @Test fun games2_patogh_dark() = shoot("games2", KiStyle.PATOGH, true)
    @Test fun games2_classic_light() = shoot("games2", KiStyle.CLASSIC, false)
    @Test fun games2_classic_dark() = shoot("games2", KiStyle.CLASSIC, true)
    @Test fun games3_retro_light() = shoot("games3", KiStyle.RETRO, false)
    @Test fun games3_retro_dark() = shoot("games3", KiStyle.RETRO, true)
    @Test fun games3_patogh_light() = shoot("games3", KiStyle.PATOGH, false)
    @Test fun games3_patogh_dark() = shoot("games3", KiStyle.PATOGH, true)
    @Test fun games3_classic_light() = shoot("games3", KiStyle.CLASSIC, false)
    @Test fun games3_classic_dark() = shoot("games3", KiStyle.CLASSIC, true)
    @Test fun games4_retro_light() = shoot("games4", KiStyle.RETRO, false)
    @Test fun games4_retro_dark() = shoot("games4", KiStyle.RETRO, true)
    @Test fun games4_patogh_light() = shoot("games4", KiStyle.PATOGH, false)
    @Test fun games4_patogh_dark() = shoot("games4", KiStyle.PATOGH, true)
    @Test fun games4_classic_light() = shoot("games4", KiStyle.CLASSIC, false)
    @Test fun games4_classic_dark() = shoot("games4", KiStyle.CLASSIC, true)
    @Test fun games5_retro_light() = shoot("games5", KiStyle.RETRO, false)
    @Test fun games5_retro_dark() = shoot("games5", KiStyle.RETRO, true)
    @Test fun games5_patogh_light() = shoot("games5", KiStyle.PATOGH, false)
    @Test fun games5_patogh_dark() = shoot("games5", KiStyle.PATOGH, true)
    @Test fun games5_classic_light() = shoot("games5", KiStyle.CLASSIC, false)
    @Test fun games5_classic_dark() = shoot("games5", KiStyle.CLASSIC, true)
    @Test fun games6_retro_light() = shoot("games6", KiStyle.RETRO, false)
    @Test fun games6_retro_dark() = shoot("games6", KiStyle.RETRO, true)
    @Test fun games6_patogh_light() = shoot("games6", KiStyle.PATOGH, false)
    @Test fun games6_patogh_dark() = shoot("games6", KiStyle.PATOGH, true)
    @Test fun games6_classic_light() = shoot("games6", KiStyle.CLASSIC, false)
    @Test fun games6_classic_dark() = shoot("games6", KiStyle.CLASSIC, true)
    @Test fun gallery_retro_light() = shoot("gallery", KiStyle.RETRO, false)
    @Test fun gallery_retro_dark() = shoot("gallery", KiStyle.RETRO, true)
    @Test fun gallery_patogh_light() = shoot("gallery", KiStyle.PATOGH, false)
    @Test fun gallery_patogh_dark() = shoot("gallery", KiStyle.PATOGH, true)
    @Test fun gallery_classic_light() = shoot("gallery", KiStyle.CLASSIC, false)
    @Test fun gallery_classic_dark() = shoot("gallery", KiStyle.CLASSIC, true)
    @Test fun settingstall_retro_light() = shoot("settingstall", KiStyle.RETRO, false)
    @Test fun settingstall_retro_dark() = shoot("settingstall", KiStyle.RETRO, true)
    @Test fun settingstall_patogh_light() = shoot("settingstall", KiStyle.PATOGH, false)
    @Test fun settingstall_patogh_dark() = shoot("settingstall", KiStyle.PATOGH, true)
}
