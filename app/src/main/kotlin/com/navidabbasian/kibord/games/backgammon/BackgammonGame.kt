package com.navidabbasian.kibord.games.backgammon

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.navidabbasian.kibord.core.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ExitConfirmDialog
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.theme.kiExtras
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
                    BgNetEntryScreen(
                        state = state,
                        onNameChanged = viewModel::setMyName,
                        onToggleOnline = viewModel::setOnlineMode,
                        onHost = {
                            if (state.onlineMode) viewModel.startHostingOnline()
                            else viewModel.startHosting()
                        },
                        onJoin = viewModel::openJoinScreen,
                        onResume = viewModel::resumeOnline,
                        onDiscardResume = viewModel::discardResume,
                    )
                }

                BgStage.NetJoin -> {
                    BackHandler { viewModel.backFromJoin() }
                    BgNetJoinScreen(
                        state = state,
                        onJoin = { g -> viewModel.joinGame(g.address, g.port) },
                        onManualJoin = { address -> viewModel.joinGame(address) },
                        onJoinOnline = viewModel::joinOnlineRoom,
                    )
                }

                BgStage.NetLobby -> {
                    BackHandler { viewModel.cancelHosting() }
                    BgNetLobbyScreen(state = state)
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

        // ---- میزبان لحظه‌ای غایب شده (سمت مهمان اینترنتی): بنر کوچک، بازی نمی‌ایستد ----
        if (state.hostAway && !state.lostConnection && state.stage == BgStage.Playing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                BgHostAwayBanner()
            }
        }

        // ---- ارتباط با میزبان قطع شد (سمت مهمان) ----
        if (state.lostConnection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { },
                contentAlignment = Alignment.Center,
            ) {
                TicketCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    tilt = -1.5f,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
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
                            text = if (state.onlineMode) {
                                "اینترنت رو چک کن؛ اتاق هنوز هست — می‌تونی با همون اسم دوباره وصل شی"
                            } else {
                                "وای‌فای رو چک کنید؛ اگر میزبان برگشت، دوباره با همون اسم بپیوندید"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        state.connectError?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelLarge,
                                color = kiExtras.danger,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        if (state.onlineMode && state.roomCode.isNotBlank()) {
                            KButton(
                                text = if (state.reconnecting) "یه لحظه…" else "دوباره وصل شو 🔁",
                                enabled = !state.reconnecting,
                                onClick = viewModel::reconnectOnline,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            KButton(text = "ترک بازی", style = KButtonStyle.Glass, onClick = leaveAndExit)
                        } else {
                            KButton(text = "باشه", onClick = leaveAndExit)
                        }
                    }
                }
            }
        }
    }
}

