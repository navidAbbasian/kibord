package com.navidabbasian.kibord.games.mafia

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.audio.MusicTrack
import com.navidabbasian.kibord.core.net.lan.LanServer
import com.navidabbasian.kibord.core.ui.components.ExitConfirmDialog
import com.navidabbasian.kibord.core.ui.components.GameHelpButton
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.ui.net.LobbySeat
import com.navidabbasian.kibord.core.ui.net.LobbySeatKind
import com.navidabbasian.kibord.core.ui.net.NetConnectionOverlays
import com.navidabbasian.kibord.core.ui.net.NetEntryScreen
import com.navidabbasian.kibord.core.ui.net.NetJoinScreen
import com.navidabbasian.kibord.core.ui.net.NetLobbyScreen
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.mafia.model.MF_MAX_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MF_MIN_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MfPhase
import com.navidabbasian.kibord.games.mafia.model.mafiaCountFor
import com.navidabbasian.kibord.games.mafia.ui.MfDayAnnounceScreen
import com.navidabbasian.kibord.games.mafia.ui.MfDayResultScreen
import com.navidabbasian.kibord.games.mafia.ui.MfDayVoteScreen
import com.navidabbasian.kibord.games.mafia.ui.MfGameOverScreen
import com.navidabbasian.kibord.games.mafia.ui.MfNightScreen
import com.navidabbasian.kibord.games.mafia.ui.MfRoleRevealScreen
import com.navidabbasian.kibord.games.mafia.viewmodel.MafiaViewModel
import com.navidabbasian.kibord.games.mafia.viewmodel.MfLocalScreen
/** ریشه‌ی شب مافیا — بازی چندگوشی (وای‌فای/هات‌اسپات یا اینترنت)، بدون گرداننده */
@Composable
fun MafiaGame(
    onExitToHub: () -> Unit,
    viewModel: MafiaViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val net by viewModel.net.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current
    val snapshot = state.snapshot

    LaunchedEffect(state.localScreen, snapshot.phase) {
        when {
            state.localScreen != MfLocalScreen.IN_GAME -> sound?.switchMusic(MusicTrack.HUB)
            snapshot.phase == MfPhase.LOBBY -> sound?.switchMusic(MusicTrack.HUB)
            else -> sound?.stopBackgroundMusic()
        }
    }

    val leaveAndExit = {
        viewModel.leaveGame()
        onExitToHub()
    }

    KiBackground {
        ExitConfirmDialog(
            visible = pendingExit != null,
            onConfirm = { pendingExit?.invoke(); pendingExit = null },
            onDismiss = { pendingExit = null },
        )
        if (state.localScreen != MfLocalScreen.IN_GAME || state.snapshot.phase == MfPhase.LOBBY) {
            GameHelpButton(gameId = "mafia", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.localScreen to snapshot.phase) {
            when (state.localScreen) {
                MfLocalScreen.ENTRY -> {
                    BackHandler { onExitToHub() }
                    NetEntryScreen(
                        net = net,
                        emoji = "🌙",
                        title = "شب مافیا",
                        onNameChanged = viewModel::setMyName,
                        onToggleOnline = viewModel::setOnline,
                        onHost = viewModel::hostGame,
                        onJoin = viewModel::openJoinScreen,
                        onResume = viewModel::resumeOnline,
                        onDiscardResume = viewModel::discardResume,
                        subtitle = "هر کس با گوشی خودش — میزبان میز رو می‌چینه و ۴ تا ۷ دوستش می‌پیوندن؛ بدون گرداننده!",
                    )
                }

                MfLocalScreen.JOIN -> {
                    BackHandler { viewModel.backToEntryFromJoin() }
                    NetJoinScreen(
                        net = net,
                        emoji = "🌙",
                        onJoin = { game -> viewModel.joinLan(game.address, game.port) },
                        onManualJoin = { address -> viewModel.joinLan(address, LanServer.BASE_PORT) },
                        onJoinOnline = viewModel::joinOnline,
                        hostLabel = { "مافیای $it" },
                    )
                }

                MfLocalScreen.IN_GAME -> {
                    BackHandler {
                        if (snapshot.phase == MfPhase.LOBBY && net.isHost) viewModel.cancelHosting()
                        else pendingExit = { leaveAndExit() }
                    }
                    when (snapshot.phase) {
                        MfPhase.LOBBY -> {
                            val connected = snapshot.players.count { it.connected }
                            NetLobbyScreen(
                                net = net,
                                emoji = "🌙",
                                title = "مافیا",
                                seats = snapshot.players.map { p ->
                                    LobbySeat(
                                        name = p.name,
                                        kind = if (sameName(p.name, snapshot.hostName)) LobbySeatKind.HOST else LobbySeatKind.GUEST,
                                        connected = p.connected,
                                    )
                                },
                                isHost = net.isHost,
                                canStart = connected >= MF_MIN_PLAYERS,
                                onStart = viewModel::startGame,
                                hint = "حداقل ${MF_MIN_PLAYERS.toPersianDigits()} و حداکثر ${MF_MAX_PLAYERS.toPersianDigits()} بازیکن — " +
                                    "${mafiaCountFor(connected.coerceAtLeast(MF_MIN_PLAYERS)).toPersianDigits()} مافیا 😈، ۱ دکتر 🩺، ۱ کارآگاه 🕵️ و بقیه شهروند",
                            )
                        }

                        MfPhase.ROLE_REVEAL -> MfRoleRevealScreen(
                            state = state,
                            onSeen = viewModel::markSeen,
                        )

                        MfPhase.NIGHT -> MfNightScreen(
                            state = state,
                            onAction = viewModel::nightAction,
                        )

                        MfPhase.DAY_ANNOUNCE -> MfDayAnnounceScreen(
                            state = state,
                            onStartVote = viewModel::startDayVote,
                        )

                        MfPhase.DAY_VOTE -> MfDayVoteScreen(
                            state = state,
                            onVote = viewModel::dayVote,
                        )

                        MfPhase.DAY_RESULT -> MfDayResultScreen(
                            state = state,
                            onProceed = viewModel::proceedFromDayResult,
                        )

                        MfPhase.GAME_OVER -> {
                            LaunchedEffect(Unit) { sound?.playGameOver() }
                            MfGameOverScreen(
                                state = state,
                                onPlayAgain = viewModel::playAgain,
                                onExit = leaveAndExit,
                            )
                        }
                    }
                }
            }
        }

        NetConnectionOverlays(
            net = net,
            showAwayBanner = state.localScreen == MfLocalScreen.IN_GAME,
            onReconnect = viewModel::reconnectOnline,
            onLeave = leaveAndExit,
        )
    }
}
