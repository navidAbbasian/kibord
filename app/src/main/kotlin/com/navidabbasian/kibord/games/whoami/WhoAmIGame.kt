package com.navidabbasian.kibord.games.whoami

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.navidabbasian.kibord.core.ui.components.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.audio.MusicTrack
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ExitConfirmDialog
import com.navidabbasian.kibord.core.ui.components.GameHelpButton
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.games.whoami.model.WaPhase

// ================= ریشه =================

/** ریشه‌ی من کی‌ام؟ — بازی چندگوشی روی شبکه‌ی محلی */
@Composable
fun WhoAmIGame(
    onExitToHub: () -> Unit,
    viewModel: WhoAmIViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    // خروج با دکمه‌ی برگشت سیستم فقط با تاییدِ کاربر
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    val sound = LocalSoundManager.current
    val context = LocalContext.current
    val snapshot = state.snapshot

    LaunchedEffect(state.localScreen, snapshot.phase) {
        when {
            state.localScreen != WaLocalScreen.IN_GAME -> sound?.switchMusic(MusicTrack.HUB)
            snapshot.phase == WaPhase.LOBBY -> sound?.switchMusic(MusicTrack.HUB)
            else -> sound?.stopBackgroundMusic()
        }
    }

    // شمارش معکوس و بازی روی پیشانی: گوشی افقی می‌شود تا صاف روی پیشانی بنشیند
    val landscape = state.localScreen == WaLocalScreen.IN_GAME && (
        snapshot.phase == WaPhase.COUNTDOWN ||
            (snapshot.phase == WaPhase.PLAY && state.iAmStillPlaying)
        )
    LaunchedEffect(landscape) {
        (context as? Activity)?.requestedOrientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    DisposableEffect(Unit) {
        onDispose {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // رویدادهای صوتی موتور — بازیکن صفحه را نمی‌بیند، صدا و لرزش خبرش می‌کنند
    LaunchedEffect(Unit) {
        viewModel.soundEvents.collect { event ->
            when (event) {
                WaSoundEvent.NOD -> {
                    sound?.playWordSkip()
                    sound?.vibrate(60)
                }

                WaSoundEvent.BEEP -> sound?.playCountdownBeep()
                WaSoundEvent.ROUND_START -> sound?.playRoundStart()
                WaSoundEvent.ROUND_END -> sound?.playRoundEnd()
                WaSoundEvent.OUT -> {
                    sound?.playTimerEnd()
                    sound?.vibrate(400)
                }
            }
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
        if (state.localScreen != WaLocalScreen.IN_GAME || state.snapshot.phase == WaPhase.LOBBY) {
            GameHelpButton(gameId = "who_am_i", modifier = Modifier.align(Alignment.TopStart))
        }
        PhaseTransition(key = state.localScreen to snapshot.phase) {
            when (state.localScreen) {
                WaLocalScreen.ENTRY -> {
                    BackHandler { onExitToHub() }
                    WaEntryScreen(
                        state = state,
                        onNameChanged = viewModel::setMyName,
                        onHost = viewModel::startHosting,
                        onJoin = viewModel::openJoinScreen,
                    )
                }

                WaLocalScreen.JOIN -> {
                    BackHandler { viewModel.backToEntryFromJoin() }
                    WaJoinScreen(
                        state = state,
                        onJoin = { game -> viewModel.joinGame(game.address, game.port) },
                        onManualJoin = { address -> viewModel.joinGame(address) },
                    )
                }

                WaLocalScreen.IN_GAME -> {
                    BackHandler { pendingExit = { leaveAndExit() } }
                    when (snapshot.phase) {
                        WaPhase.LOBBY -> WaLobbyScreen(
                            state = state,
                            onStart = viewModel::startGame,
                            onQuestions = viewModel::setQuestionsTotal,
                            onRounds = viewModel::setTotalRounds,
                        )

                        WaPhase.WRITE -> WaWriteScreen(
                            state = state,
                            onDraftChanged = viewModel::updateDraft,
                            onSubmit = viewModel::submitName,
                        )

                        WaPhase.COUNTDOWN -> WaCountdownScreen(state = state)

                        WaPhase.PLAY -> WaPlayScreen(
                            state = state,
                            onGuessed = {
                                sound?.playCorrectWord()
                                viewModel.markGuessed()
                            },
                        )

                        WaPhase.ROUND_RESULT -> WaRoundResultScreen(
                            state = state,
                            onNextRound = viewModel::nextRound,
                        )

                        WaPhase.GAME_OVER -> {
                            LaunchedEffect(Unit) { sound?.playGameOver() }
                            WaGameOverScreen(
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

        // ---- ارتباط با میزبان قطع شد ----
        if (state.lostConnection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { },
                contentAlignment = Alignment.Center
            ) {
                TicketCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    tilt = -1.5f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BobbingEmoji(emoji = "📴", fontSize = 44.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "ارتباط با میزبان قطع شد!",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "وای‌فای رو چک کنید؛ اگر میزبان برگشت، دوباره با همون اسم بپیوندید",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        KButton(text = "باشه", onClick = leaveAndExit)
                    }
                }
            }
        }
    }
}

