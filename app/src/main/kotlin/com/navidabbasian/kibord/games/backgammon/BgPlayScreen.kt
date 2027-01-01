package com.navidabbasian.kibord.games.backgammon

import com.navidabbasian.kibord.core.ui.theme.kiRound
import com.navidabbasian.kibord.core.ui.theme.kiShape
import android.os.SystemClock
import com.navidabbasian.kibord.core.ui.theme.dieColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.navidabbasian.kibord.core.ui.theme.boardColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.util.formatMillisAsClock
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.engine.BgMove
import com.navidabbasian.kibord.games.backgammon.engine.BgPhase
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer
import com.navidabbasian.kibord.games.backgammon.engine.BgState
import kotlinx.coroutines.delay

// ---- پالت اتاق بازی متناسب با میز ----
internal val RoomBg get() = boardColor(0xFF0A2426,0xFF2A2320,0xFF25183E,0xFF37271F,0xFF071C38)
internal val TopButtonBg get() = boardColor(0xFF193E40,0xFF3A302A,0xFF473163,0xFF544035,0xFF113866)
internal val PanelDark get() = boardColor(0xFF081C20,0xFF1F1A17,0xFF1F1633,0xFF291F1B,0xFF061326)
internal val AccentGold get() = boardColor(0xFFFFDA8B,0xFFF2A93B,0xFFFFCD9E,0xFFFFBD62,0xFFFFCF17)
internal val DotGreen = Color(0xFF3BD16F)
internal val DotGrey = Color(0xFF6B6259)
internal val ClockBlue = Color(0xFF3C9BE8)
internal val LineBlue get() = boardColor(0xFF5BCEBB,0xFF2F9BF0,0xFFB8A0F2,0xFF60DFBD,0xFF49E3FF)
internal val LineDim get() = boardColor(0xFF2E5253,0xFF473C34,0xFF564469,0xFF866451,0xFF245486)
internal val TextDim get() = boardColor(0xFFC1DCD4,0xFFC9BEB4,0xFFDECFFC,0xFFFFE0B7,0xFFC6E8FF)
internal val DangerRed = Color(0xFFE85B5B)
internal val DieCream get() = dieColor(0xFFF3E7C8,0xFFFFDBA8,0xFFFFD12B)
internal val DiePip get() = dieColor(0xFF3A2A1F,0xFF542B1B,0xFF05152B)

/** جمله‌های آماده‌ی چت سریع */
internal val chatPhrases = listOf("سلام!", "خوب بازی کردی!", "عجله کن 😄", "چه تاسی!", "دست بعدی؟", "GG 👋")
internal val chatEmojis = listOf("😂", "😮", "😤", "👏", "🔥", "🎲")

/**
 * صفحه‌ی بازی تخته‌نرد به سبک اتاق تاریک: نوار بالایی با آواتار و امتیاز
 * مسابقه و ساعت‌ها، خط آبی نوبت، تخته‌ی تمام‌عرض با تاس روی خودش،
 * ناحیه‌ی فرمان زیر تخته و نوار چت سریع پایین (فقط بازی شبکه‌ای).
 */
@Composable
internal fun BgPlayScreen(
    state: BgUiState,
    game: BgState,
    viewModel: BackgammonViewModel,
    onRequestExit: () -> Unit,
) {
    val sound = LocalSoundManager.current

    // نبض نمایش ساعت‌ها — فقط وقتی ساعتی واقعاً می‌دود
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.clocksTicking) {
        if (!state.clocksTicking) return@LaunchedEffect
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }

    var menuOpen by remember { mutableStateOf(false) }
    var resignConfirm by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoomBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ---- نوار بالایی: برگشت، دو بازیکن، منو ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BgRoundButton(symbol = "→", onClick = onRequestExit)
                BgPlayerHeader(
                    player = BgPlayer.WHITE,
                    state = state,
                    game = game,
                    now = now,
                    avatarAtEnd = true,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "vs",
                    color = TextDim,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                BgPlayerHeader(
                    player = BgPlayer.BLACK,
                    state = state,
                    game = game,
                    now = now,
                    avatarAtEnd = false,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    BgRoundButton(symbol = "⋮", onClick = { menuOpen = true })
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("🏳️ تسلیم") },
                            // پیش از مشخص‌شدن نفر اول، تسلیمِ محلی معنا ندارد
                            enabled = game.phase != BgPhase.FINISHED &&
                                (state.isNetPlay || game.turn != null),
                            onClick = { menuOpen = false; resignConfirm = true },
                        )
                        DropdownMenuItem(
                            text = { Text("📖 راهنما") },
                            onClick = { menuOpen = false; helpOpen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("🚪 خروج") },
                            onClick = { menuOpen = false; onRequestExit() },
                        )
                    }
                }
            }

            // حریفِ شبکه‌ای وسط بازی رفت — میزبان خبردار می‌شود
            if (state.netRole == BgNetRole.HOST && state.room.guestName.isNotBlank() && !state.room.guestConnected) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "📴 ارتباط حریف قطع شد — با همون اسم برگرده، بازی ادامه پیدا می‌کنه",
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    color = DangerRed,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ---- خط آبی نوبت/زمان درست بالای تخته ----
            BgTurnLine(state = state, game = game, now = now)

            // ---- تخته + تاس‌های روی آن ----
            BgBoardWithDice(game, state.rollNonce,
                reversed=(state.myPlayer ?: game.turn)==BgPlayer.BLACK,
                onRoll=when {
                    state.skipMessage!=null || state.match.doubleOfferedBy!=null -> null
                    game.phase==BgPhase.OPENING_ROLL && state.netRole!=BgNetRole.CLIENT -> viewModel::rollOpening
                    game.phase==BgPhase.ROLLING && state.isMyTurn -> viewModel::rollDice
                    else -> null
                }) {
                BackgammonBoard(
                    state = game, reverse=(state.myPlayer ?: game.turn)==BgPlayer.BLACK,
                    sourcesAbs = state.sourcesAbs,
                    selectedAbs = state.selectedSource?.let { sel ->
                        if (sel == BgMove.ENTRY) null
                        else game.turn?.let { com.navidabbasian.kibord.games.backgammon.engine.relToAbs(it, sel) }
                    },
                    destsAbs = state.destsAbs,
                    offIsDest = state.offIsDest,
                    cubeValue = state.match.cubeValue,
                    cubeOwner = state.match.cubeOwner,
                    crawford = state.match.crawford,
                    cubeGlow = state.canOfferDouble,
                    showCube = state.cubeAllowed,
                    onTapPoint = viewModel::tapPoint,
                    onTapEntry = viewModel::tapEntry,
                    onTapOff = viewModel::tapOff,
                    onTapCube = viewModel::offerDouble,
                )
            }

            // ---- ناحیه‌ی فرمان زیر تخته ----
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BgActionArea(state = state, game = game, viewModel = viewModel)
            }

            // ---- نوار چت سریع — فقط بازی شبکه‌ای ----
            if (state.isNetPlay) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelDark)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            sound?.playButtonClick()
                            viewModel.setChatOpen(true)
                        }
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "💬", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "یه چیزی بگو…",
                        color = TextDim,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(text = "➤", color = TextDim, fontSize = 16.sp)
                }
            } else {
                Spacer(modifier = Modifier.navigationBarsPadding().height(4.dp))
            }
        }

        // ---- حباب‌های چت بالای آواتارها ----
        state.chatBubbles.forEach { (player, bubble) ->
            Box(
                modifier = Modifier
                    .align(if (player == BgPlayer.WHITE) Alignment.TopStart else Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 106.dp, start = 14.dp, end = 14.dp),
            ) {
                Text(
                    text = bubble.text,
                    color = Color.White,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 170.dp)
                        .background(TopButtonBg, kiShape(14.dp))
                        .border(1.dp, AccentGold.copy(alpha = 0.6f), kiShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        // ---- پنل چت سریع ----
        if (state.chatOpen) {
            BgChatPanel(
                onPick = viewModel::sendChat,
                onDismiss = { viewModel.setChatOpen(false) },
            )
        }

        // ---- دست تمام شد ولی مسابقه ادامه دارد: پرده‌ی «دست بعدی» ----
        if (state.gameOverMatchContinues) {
            BgGameOverOverlay(state = state, game = game, onNext = viewModel::nextGame)
        }
    }

    // ---- پیشنهاد دوبل: پاسخ‌دهنده تصمیم می‌گیرد ----
    if (state.mustAnswerDouble && !state.gameOverMatchContinues) {
        BgDoubleDialog(state = state, onAnswer = viewModel::answerDouble)
    }

    // ---- تایید تسلیم ----
    if (resignConfirm) {
        BgDarkDialog(onDismiss = { resignConfirm = false }) {
            Text(text = "🏳️", fontSize = 40.sp)
            Spacer(modifier = Modifier.height(8.dp))
            val who = if (state.isNetPlay) "تسلیم می‌شی؟" else "${state.displayName(game.turn ?: BgPlayer.WHITE)} تسلیم می‌شه؟"
            Text(
                text = who,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (state.cubeAllowed) {
                    "حریف این دست رو با ارزش فعلی مکعب (${state.match.cubeValue.toPersianDigits()} برابرِ تکی) می‌بره."
                } else {
                    "حریف این دست رو تکی می‌بره."
                },
                color = TextDim,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BgPillButton(text = "آره، تسلیم", primary = false) {
                    resignConfirm = false
                    viewModel.resign()
                }
                BgPillButton(text = "نه، ادامه", primary = true) { resignConfirm = false }
            }
        }
    }

    // ---- راهنما ----
    if (helpOpen) {
        BgHelpDialog(onDismiss = { helpOpen = false })
    }
}

/** دکمه‌ی گرد تیره‌ی نوار بالا (برگشت و منو) */
@Composable
private fun BgRoundButton(symbol: String, onClick: () -> Unit) {
    val sound = LocalSoundManager.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(TopButtonBg, kiRound)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                sound?.playButtonClick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** سرصفحه‌ی یک بازیکن: «N مونده»، آواتار حلقه‌دار، اسم با چراغ اتصال و ساعت */
@Composable
private fun BgPlayerHeader(
    player: BgPlayer,
    state: BgUiState,
    game: BgState,
    now: Long,
    avatarAtEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    val isTurn = game.turn == player && game.phase != BgPhase.OPENING_ROLL && game.phase != BgPhase.FINISHED
    val name = state.displayName(player)
    val away = state.match.away(player)
    val awayText = "${away.coerceAtLeast(1).toPersianDigits()} مونده"

    val connected = when {
        !state.isNetPlay -> true
        state.myPlayer == player -> true
        state.netRole == BgNetRole.HOST -> state.room.guestConnected
        else -> !state.lostConnection
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (avatarAtEnd) {
                BgAwayText(awayText)
                Spacer(modifier = Modifier.width(8.dp))
                BgAvatar(player = player, name = name, isTurn = isTurn, isNet = state.isNetPlay)
            } else {
                BgAvatar(player = player, name = name, isTurn = isTurn, isNet = state.isNetPlay)
                Spacer(modifier = Modifier.width(8.dp))
                BgAwayText(awayText)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (connected) DotGreen else DotGrey, CircleShape),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = name + if (state.isNetPlay && state.myPlayer == player) " (تو)" else "",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        if (state.match.hasClocks) {
            val remaining = state.clockRemaining(player, now)
            Text(
                text = formatMillisAsClock(remaining),
                color = if (remaining < 30_000L) DangerRed else ClockBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** متن بزرگ «N مونده» */
@Composable
private fun BgAwayText(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 17.sp,
        fontWeight = FontWeight.Black,
        maxLines = 1,
    )
}

/** آواتار گرد با حلقه: طلایی برای بازیکنِ نوبت، وگرنه رنگ مهره‌اش */
@Composable
internal fun BgAvatar(player: BgPlayer, name: String, isTurn: Boolean, isNet: Boolean) {
    val ring = when {
        isTurn -> AccentGold
        player == BgPlayer.WHITE -> BgCheckerWhite
        else -> BgCheckerBlackRing
    }
    val label = if (isNet) name.trim().take(1).ifBlank { "🙂" } else "🙂"
    Box(
        modifier = Modifier
            .size(44.dp)
            .border(2.5.dp, ring, CircleShape)
            .padding(4.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF8A5A34), Color(0xFF5E3A1E))),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}

/**
 * خط آبی بالای تخته: با ساعت روشن، نوار پیشرفتِ زمانِ بازیکنِ در حال
 * بازی است و کوتاه می‌شود؛ بدون ساعت، در نوبت خودت پر و آبی است و در
 * نوبت حریف کم‌رنگ.
 */
@Composable
private fun BgTurnLine(state: BgUiState, game: BgState, now: Long) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(LineDim),
    ) {
        if (state.match.hasClocks) {
            val running = state.match.clockRunning
            if (running != null && game.phase != BgPhase.FINISHED) {
                val total = state.match.clockTotalMs.coerceAtLeast(1L)
                val frac = (state.clockRemaining(running, now).toFloat() / total).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(3.dp)
                        .background(LineBlue),
                )
            }
        } else if (state.isMyTurn && game.phase != BgPhase.FINISHED && game.phase != BgPhase.OPENING_ROLL) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(LineBlue),
            )
        }
    }
}

// ================= ناحیه‌ی فرمان زیر تخته =================

@Composable
private fun BgActionArea(state: BgUiState, game: BgState, viewModel: BackgammonViewModel) {
    val turnName = state.displayName(game.turn ?: BgPlayer.WHITE)
    when {
        state.skipMessage != null -> {
            Text(
                text = if (state.isNetPlay && !state.isMyTurn) {
                    "$turnName حرکتی نداره — نوبتش می‌سوزه"
                } else {
                    state.skipMessage
                },
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            if (state.isMyTurn) {
                Spacer(modifier = Modifier.height(8.dp))
                BgPillButton(text = "باشه، نوبت بعدی", primary = true, onClick = viewModel::confirmSkip)
            }
        }

        game.phase == BgPhase.OPENING_ROLL -> {
            Text(
                text = when {
                    game.openingTie -> "مساوی شد! دوباره تاس بریزید"
                    else -> "هر بازیکن یه تاس می‌ندازه — بالاتر شروع می‌کنه"
                },
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (state.netRole == BgNetRole.CLIENT) {
                Text(text = "میزبان تاس شروع رو می‌ندازه…", color = TextDim, fontSize = 13.sp)
            }
        }

        game.phase == BgPhase.ROLLING && state.match.doubleOfferedBy != null -> {
            // پیشنهاد دوبل معلق: پاسخ‌دهنده دیالوگ دارد، پیشنهاددهنده منتظر است
            if (!state.mustAnswerDouble) {
                Text(
                    text = "پیشنهاد دوبل رفت — منتظر جواب حریف…",
                    color = AccentGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }

        game.phase == BgPhase.ROLLING -> {
            if (state.isMyTurn) {
                Text(
                    text = if (state.isNetPlay) "نوبت توئه!" else "نوبت $turnName",
                    color = Color.White,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.canOfferDouble) {
                        BgPillButton(
                            text = "دوبل ✖️${(state.match.cubeValue * 2).toPersianDigits()}",
                            primary = false,
                            onClick = viewModel::offerDouble,
                        )
                    }

                }
            } else {
                Text(text = "منتظر تاسِ $turnName…", color = TextDim, fontSize = 14.sp)
            }
        }

        game.phase == BgPhase.MOVING -> {
            Text(
                text = when {
                    state.isNetPlay && !state.isMyTurn -> "$turnName داره حرکت می‌کنه…"
                    state.entryIsSource -> "باید مهره وارد کنی — یه خونه‌ی طلایی رو لمس کن"
                    else -> "یه مهره‌ت رو انتخاب کن، بعد خونه‌ی طلایی رو بزن"
                },
                color = TextDim,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            // راهنمای یک‌باره‌ی روش ایرانی: انتخاب مهره قفل می‌شود
            if (state.touchMoveActive && !state.touchMoveHintSeen && state.isMyTurn) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "دست به مهره! مهره‌ای که لمس کنی باید بازی بشه",
                    color = AccentGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** دکمه‌ی قرصی تیره/طلایی هماهنگ با اتاق تاریک */
@Composable
internal fun BgPillButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val sound = LocalSoundManager.current
    Text(
        text = text,
        color = if (primary) Color(0xFF2A2013) else Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(if (primary) AccentGold else TopButtonBg, kiShape(20.dp))
            .border(
                1.dp,
                if (primary) AccentGold.lighten(0.2f) else Color.White.copy(alpha = 0.15f),
                kiShape(20.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                sound?.playButtonClick()
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}




/** Canvas coordinates are physical. Both network and local tables render the same overlay in LTR. */
@Composable
internal fun BgBoardWithDice(
    game: BgState,
    rollKey: Any?,
    modifier: Modifier = Modifier,
    animateRoll: Boolean = true,
    reversed: Boolean = false,
    onRoll: (() -> Unit)? = null,
    board: @Composable () -> Unit,
) {
    val showLast = onRoll != null && (game.dice.isNotEmpty() || game.openingTie)
    var showingResult by remember(rollKey, showLast) { mutableStateOf(showLast && animateRoll) }
    LaunchedEffect(rollKey, showLast) {
        if (showingResult) { delay(1050); showingResult = false }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val geo = BgBoardGeometry(Size(maxWidth.value, maxWidth.value / BG_BOARD_ASPECT))
        Box(Modifier.rotate(if(reversed) 180f else 0f)) { board() }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.matchParentSize().rotate(if(reversed) 180f else 0f)) {
                    if (onRoll == null || showingResult) BgBoardDice(rollKey, game, geo, animateRoll)
                }
                if(onRoll!=null && !showingResult){
                    val pulse by rememberInfiniteTransition(label="dice").animateFloat(
                        .91f,1.08f,infiniteRepeatable(tween(600),RepeatMode.Reverse),label="roll")
                    Row(Modifier.align(Alignment.Center).semantics { contentDescription="پرتاب تاس تخته" }.clickable(onClickLabel="تاس بریز",onClick=onRoll)
                        .padding(5.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        repeat(2) { i ->
                            val last = (if(i==0) game.openingDieWhite else game.openingDieBlack) ?: game.dice.getOrNull(i)
                            BgCreamDie(last ?: (if(i==0) 5 else 3), false, geo.w.dp*.107f,
                                if(i==0) -8f else 9f, scale=pulse,
                                modifier=if(last==null) Modifier else Modifier.semantics {
                                    contentDescription="تاس ${last.toPersianDigits()}"
                                })
                        }
                    }
                }
            }
        }
    }
}
