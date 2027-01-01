package com.navidabbasian.kibord.games.nofoozi

import androidx.activity.compose.BackHandler
import com.navidabbasian.kibord.core.ui.components.KButton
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
import com.navidabbasian.kibord.core.util.sameName
import com.navidabbasian.kibord.games.nofoozi.model.NF_MAX_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NF_MIN_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NfPhase
import com.navidabbasian.kibord.games.nofoozi.ui.NfDiscussionScreen
import com.navidabbasian.kibord.games.nofoozi.ui.NfRevealScreen
import com.navidabbasian.kibord.games.nofoozi.ui.NfRoundResultScreen
import com.navidabbasian.kibord.games.nofoozi.ui.NfRoundsOptions
import com.navidabbasian.kibord.games.nofoozi.ui.NfVoteScreen
import com.navidabbasian.kibord.games.nofoozi.ui.NfWinnerScreen
import com.navidabbasian.kibord.games.nofoozi.viewmodel.NfLocalScreen
import com.navidabbasian.kibord.games.nofoozi.viewmodel.NofooziViewModel

/** ریشه‌ی کلمه‌ی نفوذی — بازی چندگوشی (وای‌فای/هات‌اسپات) */
@Composable
fun NofooziGame(
    onExitToHub: () -> Unit,
    viewModel: NofooziViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val net by viewModel.net.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current
    val snapshot = state.snapshot
    var sharedTable by remember { mutableStateOf(false) }
    if (sharedTable) {
        SharedNfTable(net.myName, state.pendingRounds) { sharedTable = false }
        return
    }

    LaunchedEffect(state.localScreen, snapshot.phase) {
        when {
            state.localScreen != NfLocalScreen.IN_GAME -> sound?.switchMusic(MusicTrack.HUB)
            snapshot.phase == NfPhase.LOBBY -> sound?.switchMusic(MusicTrack.HUB)
            else -> sound?.playTableMusic()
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
        if (state.localScreen != NfLocalScreen.IN_GAME || state.snapshot.phase == NfPhase.LOBBY) {
            GameHelpButton(gameId = "nofoozi", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.localScreen to snapshot.phase) {
            when (state.localScreen) {
                NfLocalScreen.ENTRY -> {
                    BackHandler { onExitToHub() }
                    NetEntryScreen(
                        net = net,
                        emoji = "🥸",
                        title = "کلمه‌ی نفوذی",
                        onNameChanged = viewModel::setMyName,
                        onHost = viewModel::hostGame,
                        onJoin = viewModel::openJoinScreen,
                        subtitle = "هر کس با گوشی خودش — همه یه کلمه می‌گیرن و یکی‌شون کلمه‌ی شبیهِ دیگه‌ای؛ نفوذی رو پیدا کنید!",
                        hostOptions = {
                            KButton("میز مشترک با وب و آیفون", onClick = { sharedTable = true })
                            androidx.compose.material3.Text("یا فقط بین اندرویدی‌ها با گزینه‌های زیر بازی کنید")
                            NfRoundsOptions(rounds = state.pendingRounds, onRounds = viewModel::setTotalRounds)
                        },
                    )
                }

                NfLocalScreen.JOIN -> {
                    BackHandler { viewModel.backToEntryFromJoin() }
                    NetJoinScreen(
                        net = net,
                        emoji = "🥸",
                        onJoin = { game -> viewModel.joinLan(game.address, game.port) },
                        onManualJoin = { address -> viewModel.joinLan(address, LanServer.BASE_PORT) },
                        hostLabel = { "نفوذیِ $it" },
                    )
                }

                NfLocalScreen.IN_GAME -> {
                    BackHandler {
                        if (snapshot.phase == NfPhase.LOBBY && net.isHost) viewModel.cancelHosting()
                        else pendingExit = { leaveAndExit() }
                    }
                    when (snapshot.phase) {
                        NfPhase.LOBBY -> NetLobbyScreen(
                            net = net,
                            emoji = "🥸",
                            title = "نفوذی",
                            seats = snapshot.players.map { p ->
                                LobbySeat(
                                    name = p.name,
                                    kind = if (sameName(p.name, snapshot.hostName)) LobbySeatKind.HOST else LobbySeatKind.GUEST,
                                    connected = p.connected,
                                )
                            },
                            isHost = net.isHost,
                            canStart = snapshot.players.count { it.connected } >= NF_MIN_PLAYERS,
                            onStart = viewModel::startGame,
                            summary = "${snapshot.totalRounds.toPersianDigits()} راند",
                            hint = "حداقل ${NF_MIN_PLAYERS.toPersianDigits()} و حداکثر ${NF_MAX_PLAYERS.toPersianDigits()} بازیکن",
                        )

                        NfPhase.REVEAL -> NfRevealScreen(
                            state = state,
                            onSeen = viewModel::markSeen,
                        )

                        NfPhase.DISCUSSION -> NfDiscussionScreen(
                            state = state,
                            onStartVoting = viewModel::startVoting,
                        )

                        NfPhase.VOTE -> NfVoteScreen(
                            state = state,
                            onVote = viewModel::vote,
                        )

                        NfPhase.ROUND_RESULT -> NfRoundResultScreen(
                            state = state,
                            onProceed = viewModel::proceedFromResult,
                        )

                        NfPhase.GAME_OVER -> {
                            LaunchedEffect(Unit) { sound?.playGameOver() }
                            NfWinnerScreen(
                                state = state,
                                winners = viewModel.winners(),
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
            onLeave = leaveAndExit,
        )
    }
}
