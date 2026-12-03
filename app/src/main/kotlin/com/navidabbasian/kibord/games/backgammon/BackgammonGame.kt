package com.navidabbasian.kibord.games.backgammon

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.net.lan.LanServer
import com.navidabbasian.kibord.core.ui.net.LobbySeat
import com.navidabbasian.kibord.core.ui.net.LobbySeatKind
import com.navidabbasian.kibord.core.ui.net.NetConnectionOverlays
import com.navidabbasian.kibord.core.ui.net.NetEntryScreen
import com.navidabbasian.kibord.core.ui.net.NetJoinScreen
import com.navidabbasian.kibord.core.ui.net.NetLobbyScreen
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.ExitConfirmDialog
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.engine.BgGameEnd
import com.navidabbasian.kibord.games.backgammon.engine.BgMatch
import com.navidabbasian.kibord.games.backgammon.engine.BgState
import com.navidabbasian.kibord.games.backgammon.engine.BgVariant

/** اسم فارسی هر روش برای تیترها و لابی */
internal fun variantName(v: BgVariant?): String = when (v) {
    BgVariant.DUTCH -> "تخته‌نرد هلندی"
    BgVariant.HYPER -> "هایپرگامون"
    BgVariant.IRANI -> "تخته‌نرد ایرانی"
    else -> "تخته‌نرد کلاسیک"
}

/** اسم فارسی نتیجه: تکی، مارس، مارس کامل — در ایرانی امتیاز ۳ سگ‌مارس است */
internal fun resultName(score: Int, variant: BgVariant?): String = when (score) {
    3 -> if (variant == BgVariant.IRANI) "سگ‌مارس" else "مارس کامل"
    2 -> "مارس"
    else -> "تکی"
}

/** شرح پایان یک دست: چطور تمام شد و چند امتیاز داشت */
internal fun bgGameEndLabel(match: BgMatch, game: BgState): String {
    val points = if (match.lastGamePoints > 0) match.lastGamePoints else game.resultScore
    val how = when (match.lastGameEnd) {
        BgGameEnd.DROP -> "حریف دوبل رو رد کرد"
        BgGameEnd.RESIGN -> "حریف تسلیم شد"
        BgGameEnd.TIMEOUT -> "وقت حریف تموم شد"
        BgGameEnd.BEAR_OFF -> resultName(game.resultScore, game.rules.variant)
    }
    return "$how (${points.toPersianDigits()} امتیاز)"
}

/** ریشه‌ی بازی تخته‌نرد — سه روش؛ روی یک گوشی، شبکه‌ی محلی یا اینترنتی */
@Composable
fun BackgammonGame(
    onExitToHub: () -> Unit,
    viewModel: BackgammonViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val net by viewModel.net.collectAsState()
    val sound = LocalSoundManager.current

    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        viewModel.soundEvents.collect { event ->
            when (event) {
                BgSoundEvent.DICE -> {
                    sound?.playDorNextTurn()
                    sound?.vibrate(40)
                }
                BgSoundEvent.MOVE -> sound?.playButtonClick()
                BgSoundEvent.HIT -> {
                    sound?.playWordSkip()
                    sound?.vibrate(80)
                }
                BgSoundEvent.BEAR_OFF -> sound?.playCorrectWord()
                BgSoundEvent.SKIP -> sound?.playTimerEnd()
                BgSoundEvent.WIN -> {
                    sound?.playGameOver()
                    sound?.vibrate(200)
                }
                BgSoundEvent.DOUBLE -> {
                    sound?.playTurnStart()
                    sound?.vibrate(60)
                }
                BgSoundEvent.CHAT -> sound?.playButtonClick()
                BgSoundEvent.TIMEOUT -> {
                    sound?.playTimerEnd()
                    sound?.vibrate(150)
                }
            }
        }
    }

    LaunchedEffect(Unit) { sound?.stopBackgroundMusic() }

    val leaveAndExit = {
        viewModel.backToVariants()
        onExitToHub()
    }

    KiBackground {
        ExitConfirmDialog(
            visible = pendingExit != null,
            onConfirm = { pendingExit?.invoke(); pendingExit = null },
            onDismiss = { pendingExit = null },
        )
        val game = state.game
        PhaseTransition(key = state.stage to state.matchOver) {
            when (state.stage) {
                BgStage.VariantSelect -> {
                    BackHandler { onExitToHub() }
                    BgVariantSelectScreen(
                        state = state,
                        onPick = viewModel::chooseVariant,
                        onResume = viewModel::resumeOnline,
                        onDiscardResume = viewModel::discardResume,
                    )
                }

                BgStage.ModeSelect -> {
                    BackHandler { viewModel.backFromModeSelect() }
                    BgModeSelectScreen(
                        state = state,
                        onMatchLength = viewModel::setMatchLength,
                        onClockMinutes = viewModel::setClockMinutes,
                        onLocal = viewModel::chooseLocalMode,
                        onNetwork = viewModel::chooseNetworkMode,
                    )
                }

                BgStage.NetEntry -> {
                    BackHandler { viewModel.backFromNetEntry() }
                    NetEntryScreen(
                        net = net,
                        emoji = "🎲",
                        title = variantName(state.variant),
                        onNameChanged = viewModel::setMyName,
                        onToggleOnline = viewModel::setOnlineMode,
                        onHost = viewModel::hostGame,
                        onJoin = viewModel::openJoinScreen,
                        onResume = viewModel::resumeOnline,
                        onDiscardResume = viewModel::discardResume,
                        subtitle = "هر کدوم با گوشی خودتون — یکی میزبان می‌شه و اون یکی بهش می‌پیونده",
                    )
                }

                BgStage.NetJoin -> {
                    BackHandler { viewModel.backFromJoin() }
                    NetJoinScreen(
                        net = net,
                        emoji = "🎲",
                        onJoin = { g -> viewModel.joinLan(g.address, g.port) },
                        onManualJoin = { address -> viewModel.joinLan(address, LanServer.BASE_PORT) },
                        onJoinOnline = viewModel::joinOnline,
                        hostLabel = { "تخته‌نردِ $it" },
                    )
                }

                BgStage.NetLobby -> {
                    BackHandler { viewModel.cancelHosting() }
                    NetLobbyScreen(
                        net = net,
                        emoji = "🎲",
                        title = variantName(state.variant),
                        seats = listOf(
                            LobbySeat(name = state.room.hostName.ifBlank { net.myName }, kind = LobbySeatKind.HOST, tag = "⚪"),
                            if (state.room.guestName.isBlank()) LobbySeat(name = "", kind = LobbySeatKind.EMPTY, tag = "⚫")
                            else LobbySeat(name = state.room.guestName, kind = LobbySeatKind.GUEST, connected = state.room.guestConnected, tag = "⚫"),
                        ),
                        isHost = net.isHost,
                        canStart = false,
                        onStart = {},
                        autoStart = true,
                    )
                }

                BgStage.Playing -> when {
                    game == null -> Unit

                    // مسابقه واقعاً تمام شد — صفحه‌ی برنده‌ی نهایی با امتیاز مسابقه
                    state.matchOver -> {
                        BackHandler { leaveAndExit() }
                        BgWinnerScreen(
                            state = state,
                            game = game,
                            onPlayAgain = viewModel::playAgain,
                            onExitToHub = leaveAndExit,
                        )
                    }

                    // وسط بازی، یا دست تمام شده و پرده‌ی «دست بعدی» روی همین صفحه است
                    else -> {
                        BackHandler { pendingExit = { leaveAndExit() } }
                        BgPlayScreen(
                            state = state,
                            game = game,
                            viewModel = viewModel,
                            onRequestExit = { pendingExit = { leaveAndExit() } },
                        )
                    }
                }
            }
        }

        NetConnectionOverlays(
            net = net,
            showAwayBanner = state.stage == BgStage.Playing,
            onReconnect = viewModel::reconnectOnline,
            onLeave = leaveAndExit,
        )
    }
}
