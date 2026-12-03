package com.navidabbasian.kibord

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import com.navidabbasian.kibord.core.analytics.Analytics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.navidabbasian.kibord.core.ui.components.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.navidabbasian.kibord.core.net.online.OnlineSessionStore
import com.navidabbasian.kibord.hub.gameCatalog
import com.navidabbasian.kibord.hub.moreGamesCatalog
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.audio.MusicTrack
import com.navidabbasian.kibord.core.ui.theme.DorAccent
import com.navidabbasian.kibord.core.ui.theme.EsmFamilAccent
import com.navidabbasian.kibord.core.ui.theme.GandeGooAccent
import com.navidabbasian.kibord.core.ui.theme.KalamzAccent
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.gameAccentFor
import com.navidabbasian.kibord.core.ui.theme.PantomimeClassicAccent
import com.navidabbasian.kibord.core.ui.theme.PantomimeRivalAccent
import com.navidabbasian.kibord.core.ui.theme.SedaAccent
import com.navidabbasian.kibord.core.ui.theme.ForeheadAccent
import com.navidabbasian.kibord.core.ui.theme.MafiaAccent
import com.navidabbasian.kibord.core.ui.theme.NofooziAccent
import com.navidabbasian.kibord.core.ui.theme.ProverbAccent
import com.navidabbasian.kibord.core.ui.theme.EsmRamzAccent
import com.navidabbasian.kibord.core.ui.theme.SpyAccent
import com.navidabbasian.kibord.core.ui.theme.WhoAmIAccent
import com.navidabbasian.kibord.core.ui.theme.TabooAccent
import com.navidabbasian.kibord.core.ui.theme.EsmFamilSoratiAccent
import com.navidabbasian.kibord.core.ui.theme.BackgammonAccent
import com.navidabbasian.kibord.core.ui.theme.LudoAccent
import com.navidabbasian.kibord.core.ui.theme.DoozAccent
import com.navidabbasian.kibord.core.ui.theme.HokmAccent
import com.navidabbasian.kibord.core.ui.theme.ShelemAccent
import com.navidabbasian.kibord.core.ui.theme.UnoAccent
import com.navidabbasian.kibord.games.ludo.LudoGame
import com.navidabbasian.kibord.games.dooz.DoozGame
import com.navidabbasian.kibord.games.hokm.HokmGame
import com.navidabbasian.kibord.games.shelem.ShelemGame
import com.navidabbasian.kibord.games.uno.UnoGame
import com.navidabbasian.kibord.games.backgammon.BackgammonGame
import com.navidabbasian.kibord.games.dor.DorGame
import com.navidabbasian.kibord.games.esmfamil.EsmFamilGame
import com.navidabbasian.kibord.games.esmfamilsorati.EfsGame
import com.navidabbasian.kibord.games.gandegoo.GandeGooGame
import com.navidabbasian.kibord.games.kalamz.KalamzGame
import com.navidabbasian.kibord.games.pantomime.classic.ClassicPantomimeGame
import com.navidabbasian.kibord.games.pantomime.rival.RivalPantomimeGame
import com.navidabbasian.kibord.games.sedasazi.SedaGame
import com.navidabbasian.kibord.games.forehead.ForeheadGame
import com.navidabbasian.kibord.games.mafia.MafiaGame
import com.navidabbasian.kibord.games.nofoozi.NofooziGame
import com.navidabbasian.kibord.games.proverb.ProverbGame
import com.navidabbasian.kibord.games.esmramz.EsmRamzGame
import com.navidabbasian.kibord.games.spy.SpyGame
import com.navidabbasian.kibord.games.whoami.WhoAmIGame
import com.navidabbasian.kibord.games.taboo.TabooGame
import com.navidabbasian.kibord.hub.AccountScreen
import com.navidabbasian.kibord.hub.LeaderboardScreen
import com.navidabbasian.kibord.hub.HubShell
import com.navidabbasian.kibord.hub.MoreGamesScreen
import com.navidabbasian.kibord.hub.TeamPickerScreen
import com.navidabbasian.kibord.hub.Routes
import com.navidabbasian.kibord.hub.OnboardingScreen
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.core.crash.CrashReporter
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.TicketCard

/** ناوبری سطح بالا: هاب و مقصد هر بازی */
@Composable
fun KiBordApp() {
    val navController = rememberNavController()
    val sound = LocalSoundManager.current

    // خوش‌آمدگوییِ بارِ اول — تا وقتی رد/تمام نشده، جای همه‌چیز را می‌گیرد
    val context = LocalContext.current
    var showOnboarding by remember { mutableStateOf(!GamePrefs.getBool(context, "onboarding_done", false)) }
    if (showOnboarding) {
        OnboardingScreen(onDone = {
            GamePrefs.setBool(context, "onboarding_done", true)
            // بعد از خوش‌آمدگویی، هاب چند ثانیه تبِ آموزش را نشان کاربر می‌دهد
            GamePrefs.setBool(context, "show_howto_hint", true)
            showOnboarding = false
        })
        return
    }

    // اگر اجرای قبل با کرش تمام شده، یک بار مودبانه پیشنهاد ارسال گزارش می‌دهیم
    var crashReport by remember { mutableStateOf(CrashReporter.pendingReport(context)) }
    crashReport?.let { report ->
        Dialog(onDismissRequest = {
            CrashReporter.clear(context)
            crashReport = null
        }) {
            TicketCard(modifier = Modifier.fillMaxWidth(), tilt = -1.5f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BobbingEmoji(emoji = "🤕", fontSize = 44.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "دفعه‌ی قبل اپ غیرمنتظره بسته شد!",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اگه گزارش فنی‌ش رو بفرستی، سریع‌تر درستش می‌کنیم — هیچ اطلاعات شخصی‌ای توش نیست",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    KButton(text = "بفرست 📧", onClick = {
                        Analytics.track("crash_report", "result" to "sent")
                        CrashReporter.sendByEmail(context, report)
                        CrashReporter.clear(context)
                        crashReport = null
                    })
                    Spacer(modifier = Modifier.height(8.dp))
                    KButton(text = "بی‌خیال", style = KButtonStyle.Glass, onClick = {
                        Analytics.track("crash_report", "result" to "dismissed")
                        CrashReporter.clear(context)
                        crashReport = null
                    })
                }
            }
        }
    }

    // بازی اینترنتیِ نیمه‌کاره: اگر اپ بسته/کشته شده بود، یک بار در هاب پیشنهاد ادامه
    var pendingRoom by remember { mutableStateOf(OnlineSessionStore.current(context)) }
    val backStack by navController.currentBackStackEntryAsState()
    val room = pendingRoom
    if (room != null && backStack?.destination?.route == Routes.HUB) {
        val game = remember(room.gameId) { (gameCatalog + moreGamesCatalog).firstOrNull { it.id == room.gameId } }
        Dialog(onDismissRequest = { pendingRoom = null }) {
            TicketCard(modifier = Modifier.fillMaxWidth(), tilt = 1.5f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BobbingEmoji(emoji = game?.emoji ?: "🌐", fontSize = 44.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "یه بازی اینترنتی نیمه‌کاره داری!",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${game?.title ?: room.gameId} — اتاق ${room.code}" +
                            if (room.isHost) " (میزبان بودی)" else " (مهمان بودی)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    KButton(text = "برو ادامه بده 🔁", onClick = {
                        pendingRoom = null
                        game?.route?.let { navController.navigate(it) }
                    })
                    Spacer(modifier = Modifier.height(8.dp))
                    KButton(text = "بی‌خیالش", style = KButtonStyle.Glass, onClick = {
                        OnlineSessionStore.clear(context)
                        pendingRoom = null
                    })
                }
            }
        }
    }

    // گزارش ناشناس: ورود/خروج مسیرهای بازی → شروع، پایان یا رها شدن
    DisposableEffect(navController) {
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
            val route = destination.route.orEmpty()
            if (route.startsWith("game/")) {
                Analytics.gameEntered(route.removePrefix("game/"))
            } else {
                Analytics.gameLeft()
                // صفحه‌های غیر بازی: هاب، بازی‌های بیشتر، حساب، رتبه‌بندی، تیم‌کشی…
                Analytics.track("screen_view", "screen" to route)
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HUB
    ) {
        composable(Routes.HUB) {
            LaunchedEffect(Unit) { sound?.switchMusic(MusicTrack.HUB) }
            HubShell(onOpenGame = { route -> navController.navigate(route) })
        }
        composable(Routes.TEAM_PICKER) {
            LaunchedEffect(Unit) { sound?.switchMusic(MusicTrack.HUB) }
            TeamPickerScreen()
        }
        composable(Routes.ACCOUNT) {
            LaunchedEffect(Unit) { sound?.switchMusic(MusicTrack.HUB) }
            AccountScreen(
                onBack = { navController.popBackStack() },
                onOpenLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
            )
        }
        composable(Routes.LEADERBOARD) {
            LaunchedEffect(Unit) { sound?.switchMusic(MusicTrack.HUB) }
            LeaderboardScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.MORE_GAMES) {
            LaunchedEffect(Unit) { sound?.switchMusic(MusicTrack.HUB) }
            MoreGamesScreen(onOpenGame = { route -> navController.navigate(route) })
        }
        composable(Routes.KALAMZ) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(KalamzAccent)) {
                KalamzGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.DOR) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(DorAccent)) {
                DorGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.GANDEGOO) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(GandeGooAccent)) {
                GandeGooGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.PANTOMIME_CLASSIC) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(PantomimeClassicAccent)) {
                ClassicPantomimeGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.PANTOMIME_RIVAL) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(PantomimeRivalAccent)) {
                RivalPantomimeGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.SEDASAZI) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(SedaAccent)) {
                SedaGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.TABOO) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(TabooAccent)) {
                TabooGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.SPY) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(SpyAccent)) {
                SpyGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.FOREHEAD) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(ForeheadAccent)) {
                ForeheadGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.ESM_RAMZ) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(EsmRamzAccent)) {
                EsmRamzGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.PROVERB) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(ProverbAccent)) {
                ProverbGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.NOFOOZI) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(NofooziAccent)) {
                NofooziGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.MAFIA) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(MafiaAccent)) {
                MafiaGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.WHO_AM_I) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(WhoAmIAccent)) {
                WhoAmIGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.ESM_FAMIL) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(EsmFamilAccent)) {
                EsmFamilGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.ESM_FAMIL_SORATI) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(EsmFamilSoratiAccent)) {
                EfsGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.BACKGAMMON) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(BackgammonAccent)) {
                BackgammonGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.LUDO) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(LudoAccent)) {
                LudoGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.DOOZ) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(DoozAccent)) {
                DoozGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.HOKM) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(HokmAccent)) {
                HokmGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.SHELEM) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(ShelemAccent)) {
                ShelemGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
        composable(Routes.UNO) {
            CompositionLocalProvider(LocalGameAccent provides gameAccentFor(UnoAccent)) {
                UnoGame(onExitToHub = { navController.popBackStack(Routes.HUB, inclusive = false) })
            }
        }
    }
}
