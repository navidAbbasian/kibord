package com.navidabbasian.kibord.games.esmfamil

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
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.ui.net.NetConnectionOverlays
import com.navidabbasian.kibord.core.ui.net.NetEntryScreen
import com.navidabbasian.kibord.core.ui.net.NetJoinScreen
import com.navidabbasian.kibord.games.esmfamil.model.EfPhase
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfCountdownScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfJudgeScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfLetterScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfLobbyScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfPlayScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfReviewScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfRoundResultScreen
import com.navidabbasian.kibord.games.esmfamil.ui.screens.EfWinnerScreen
import com.navidabbasian.kibord.games.esmfamil.viewmodel.EfLocalScreen
import com.navidabbasian.kibord.games.esmfamil.viewmodel.EsmFamilViewModel
/** ریشه‌ی اسم فامیل — بازی چندگوشی روی شبکه‌ی محلی */
@Composable
fun EsmFamilGame(
    onExitToHub: () -> Unit,
    viewModel: EsmFamilViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val net by viewModel.net.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current
    val snapshot = state.snapshot

    LaunchedEffect(state.localScreen, snapshot.phase) {
        when {
            state.localScreen != EfLocalScreen.IN_GAME -> sound?.switchMusic(MusicTrack.HUB)
            snapshot.phase == EfPhase.LOBBY -> sound?.switchMusic(MusicTrack.HUB)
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
        if (state.localScreen != EfLocalScreen.IN_GAME || state.snapshot.phase == EfPhase.LOBBY) {
            GameHelpButton(gameId = "esm_famil", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.localScreen to snapshot.phase::class) {
            when (state.localScreen) {
                EfLocalScreen.ENTRY -> {
                    BackHandler { onExitToHub() }
                    NetEntryScreen(
                        net = net,
                        emoji = "✍️",
                        title = "اسم فامیل",
                        onNameChanged = viewModel::setMyName,
                        onToggleOnline = viewModel::setOnlineMode,
                        onHost = viewModel::hostGame,
                        onJoin = viewModel::openJoinScreen,
                        onResume = viewModel::resumeOnline,
                        onDiscardResume = viewModel::discardResume,
                        subtitle = "هر کس با گوشی خودش — میزبان حرف و موضوع‌ها رو می‌چینه؛ یا تک‌نفره با ربات تمرین کن",
                        hostOptions = {
                            KButton(
                                text = "🤖 تک‌نفره با ربات",
                                style = KButtonStyle.Glass,
                                enabled = net.myName.isNotBlank(),
                                onClick = viewModel::startBotGame,
                            )
                        },
                    )
                }

                EfLocalScreen.JOIN -> {
                    BackHandler { viewModel.backToEntryFromJoin() }
                    NetJoinScreen(
                        net = net,
                        emoji = "✍️",
                        onJoin = { game -> viewModel.joinLan(game.address, game.port) },
                        onManualJoin = { address -> viewModel.joinLan(address, LanServer.BASE_PORT) },
                        onJoinOnline = viewModel::joinOnline,
                        hostLabel = { "اسم‌فامیلِ $it" },
                    )
                }

                EfLocalScreen.IN_GAME -> {
                    BackHandler { pendingExit = { leaveAndExit() } }
                    when (snapshot.phase) {
                        EfPhase.LOBBY -> EfLobbyScreen(
                            state = state,
                            onToggleTopic = viewModel::toggleTopic,
                            onAddTopic = viewModel::addCustomTopic,
                            onRoundSeconds = viewModel::setRoundSeconds,
                            onTotalRounds = viewModel::setTotalRounds,
                            onStopEnabled = viewModel::setStopEnabled,
                            onBotLevel = viewModel::setBotLevel,
                            onStart = viewModel::startGame,
                        )

                        EfPhase.LETTER_PICK -> EfLetterScreen(
                            state = state,
                            onPickLetter = viewModel::pickLetter,
                        )

                        EfPhase.COUNTDOWN -> EfCountdownScreen(state = state)

                        EfPhase.PLAYING -> EfPlayScreen(
                            state = state,
                            onAnswerChanged = viewModel::updateAnswer,
                            onStop = {
                                sound?.playRoundEnd()
                                viewModel.pressStop()
                            },
                        )

                        EfPhase.REVIEW -> EfReviewScreen(
                            state = state,
                            onVote = viewModel::voteReject,
                            onDone = viewModel::markReviewDone,
                        )

                        EfPhase.JUDGE -> EfJudgeScreen(
                            state = state,
                            onSetScore = viewModel::judgeSetScore,
                            onProceed = viewModel::proceedFromJudge,
                        )

                        EfPhase.ROUND_RESULT -> EfRoundResultScreen(
                            state = state,
                            onProceed = viewModel::proceedFromResult,
                        )

                        EfPhase.GAME_OVER -> {
                            LaunchedEffect(Unit) { sound?.playGameOver() }
                            EfWinnerScreen(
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
            showAwayBanner = state.localScreen == EfLocalScreen.IN_GAME,
            onReconnect = viewModel::reconnectOnline,
            onLeave = leaveAndExit,
        )
    }
}
