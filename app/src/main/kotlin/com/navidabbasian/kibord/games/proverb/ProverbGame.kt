package com.navidabbasian.kibord.games.proverb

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.audio.MusicTrack
import com.navidabbasian.kibord.core.ui.components.BetweenTurnsExit
import com.navidabbasian.kibord.core.ui.components.TurnControls
import com.navidabbasian.kibord.core.ui.components.ExitConfirmDialog
import com.navidabbasian.kibord.core.ui.components.GameHelpButton
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition


// ================= ریشه =================

/** ریشه‌ی ضرب‌المثل نصفه — ماشین فاز، موسیقی و رویدادهای صوتی */
@Composable
fun ProverbGame(
    onExitToHub: () -> Unit,
    viewModel: ProverbViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current

    // مقاوم‌سازی در برابر مرگ پروسه: هنگام رفتن به پس‌زمینه وضعیت ذخیره می‌شود
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.persistSession() }

    LaunchedEffect(Unit) {
        viewModel.soundEvents.collect { event ->
            when (event) {
                PvSoundEvent.TICK -> sound?.playTimerTick()
                PvSoundEvent.TICK_WARNING -> sound?.playTimerWarning()
                PvSoundEvent.TIME_UP -> {
                    sound?.playTimerEnd()
                    sound?.vibrate(200)
                }
                PvSoundEvent.CORRECT -> sound?.playCorrectWord()
                PvSoundEvent.MISS -> sound?.playWordSkip()
                PvSoundEvent.GAME_OVER -> sound?.playGameOver()
            }
        }
    }

    LaunchedEffect(state.phase) {
        when (state.phase) {
            PvPhase.TeamNames, PvPhase.Settings -> sound?.switchMusic(MusicTrack.HUB)
            else -> sound?.stopBackgroundMusic()
        }
    }

    KiBackground {
        ExitConfirmDialog(
            visible = pendingExit != null,
            onConfirm = { pendingExit?.invoke(); pendingExit = null },
            onDismiss = { pendingExit = null },
        )
        if (state.phase == PvPhase.TeamNames || state.phase == PvPhase.Settings) {
            GameHelpButton(gameId = "proverb", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.phase::class) {
            when (val phase = state.phase) {
                PvPhase.TeamNames -> {
                    BackHandler { onExitToHub() }
                    PvTeamNamesScreen(
                        state = state,
                        onNameChanged = viewModel::updateTeamName,
                        onConfirm = viewModel::confirmTeamNames,
                    )
                }

                PvPhase.Settings -> {
                    BackHandler { viewModel.navigateBack() }
                    PvSettingsScreen(
                        state = state,
                        onSeconds = viewModel::setTurnSeconds,
                        onRounds = viewModel::setTotalRounds,
                        onStart = viewModel::startGame,
                    )
                }

                is PvPhase.TurnReady -> {
                    BackHandler { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
                    PvTurnReadyScreen(state = state, team = phase.team, onStart = viewModel::startTurn)
                }

                PvPhase.Turn -> {
                    PvTurnScreen(
                        state = state,
                        onCorrect = viewModel::markCorrect,
                        onMissed = viewModel::markMissed,
                    )
                }

                is PvPhase.TurnEnd -> {
                    BackHandler { viewModel.proceedAfterTurn() }
                    PvTurnEndScreen(
                        state = state,
                        team = phase.team,
                        correct = phase.correct,
                        missed = phase.missed,
                        onProceed = viewModel::proceedAfterTurn,
                    )
                }

                PvPhase.Winner -> {
                    BackHandler { pendingExit = { viewModel.playAgain(); onExitToHub() } }
                    PvWinnerScreen(
                        state = state,
                        winners = viewModel.winners(),
                        onPlayAgain = viewModel::playAgain,
                        onExitToHub = {
                            viewModel.playAgain()
                            onExitToHub()
                        },
                    )
                }
            }
        }
        if (state.phase == PvPhase.Turn) {
            TurnControls(
                paused = state.paused,
                onPauseChange = viewModel::setPaused,
                onExit = { viewModel.leaveGame(); onExitToHub() },
            )
        } else if (state.phase is PvPhase.TurnReady || state.phase is PvPhase.TurnEnd) {
            BetweenTurnsExit { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
        }
    }
}


