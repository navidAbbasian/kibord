package com.navidabbasian.kibord.games.forehead

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

// ================= ریشه و صفحه‌ها =================

/** ریشه‌ی حدس روی پیشونی */
@Composable
fun ForeheadGame(
    onExitToHub: () -> Unit,
    viewModel: ForeheadViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current
    val context = LocalContext.current

    // مقاوم‌سازی در برابر مرگ پروسه: هنگام رفتن به پس‌زمینه وضعیت ذخیره می‌شود
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.persistSession() }

    // هنگام بازی گوشی افقی می‌شود تا صاف روی پیشونی بنشیند
    LaunchedEffect(state.phase) {
        (context as? Activity)?.requestedOrientation =
            if (state.phase == FhPhase.Play) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    DisposableEffect(Unit) {
        onDispose {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    LaunchedEffect(Unit) {
        viewModel.soundEvents.collect { event ->
            when (event) {
                FhSoundEvent.TICK -> sound?.playTimerTick()
                FhSoundEvent.TICK_WARNING -> sound?.playTimerWarning()
                FhSoundEvent.TIME_UP -> {
                    sound?.playTimerEnd()
                    sound?.vibrate(200)
                }
                FhSoundEvent.CORRECT -> {
                    sound?.playCorrectWord()
                    sound?.vibrate(60)
                }
                FhSoundEvent.PASS -> sound?.playWordSkip()
            }
        }
    }

    LaunchedEffect(state.phase) {
        when (state.phase) {
            FhPhase.Play -> sound?.stopBackgroundMusic()
            else -> sound?.switchMusic(MusicTrack.HUB)
        }
    }

    KiBackground {
        ExitConfirmDialog(
            visible = pendingExit != null,
            onConfirm = { pendingExit?.invoke(); pendingExit = null },
            onDismiss = { pendingExit = null },
        )
        if (state.phase == FhPhase.TeamCount || state.phase == FhPhase.TeamNames || state.phase == FhPhase.Category || state.phase == FhPhase.Ready) {
            GameHelpButton(gameId = "forehead", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.phase::class) {
            when (state.phase) {
                FhPhase.TeamCount -> {
                    BackHandler { onExitToHub() }
                    FhTeamCountScreen(onSelected = viewModel::setTeamCount)
                }

                FhPhase.TeamNames -> {
                    BackHandler { viewModel.navigateBack() }
                    FhTeamNamesScreen(
                        state = state,
                        onRounds = viewModel::setTotalRounds,
                        onNameChanged = viewModel::updateTeamName,
                        onConfirm = viewModel::confirmTeams,
                    )
                }

                FhPhase.Category -> {
                    BackHandler { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
                    FhCategoryScreen(state = state, onSelect = viewModel::selectCategory)
                }

                FhPhase.Ready -> {
                    BackHandler { viewModel.navigateBack() }
                    FhReadyScreen(
                        state = state,
                        onSeconds = viewModel::setTurnSeconds,
                        onStart = viewModel::startTurn,
                    )
                }

                FhPhase.Play -> {
                    FhPlayScreen(
                        state = state,
                        onCorrect = viewModel::markCorrect,
                        onPass = viewModel::markPass,
                    )
                }

                FhPhase.Result -> {
                    BackHandler { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
                    FhResultScreen(
                        state = state,
                        onAdjust = viewModel::adjustTurnScore,
                        onNextPlayer = { viewModel.confirmTurn(changeCategory = false) },
                        onCategories = { viewModel.confirmTurn(changeCategory = true) },
                    )
                }

                FhPhase.Winner -> {
                    BackHandler { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
                    FhWinnerScreen(
                        state = state,
                        winners = viewModel.winners(),
                        onPlayAgain = { viewModel.playAgain() },
                        onExitToHub = {
                            viewModel.leaveGame()
                            onExitToHub()
                        },
                    )
                }
            }
        }
        if (state.phase == FhPhase.Play) {
            TurnControls(
                paused = state.paused,
                onPauseChange = viewModel::setPaused,
                onExit = { viewModel.leaveGame(); onExitToHub() },
            )
        } else if (state.phase == FhPhase.Ready || state.phase == FhPhase.Result) {
            BetweenTurnsExit { pendingExit = { viewModel.leaveGame(); onExitToHub() } }
        }
    }
}


