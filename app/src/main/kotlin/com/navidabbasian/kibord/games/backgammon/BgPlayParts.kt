package com.navidabbasian.kibord.games.backgammon

import com.navidabbasian.kibord.core.ui.theme.pipRelief
import com.navidabbasian.kibord.core.ui.theme.dieRelief
import com.navidabbasian.kibord.core.ui.theme.kiRound
import com.navidabbasian.kibord.core.ui.theme.kiShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.engine.BgGameEnd
import com.navidabbasian.kibord.games.backgammon.engine.BgMatchRules
import com.navidabbasian.kibord.games.backgammon.engine.BgPhase
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer
import com.navidabbasian.kibord.games.backgammon.engine.BgState
import com.navidabbasian.kibord.games.backgammon.engine.BgVariant
import com.navidabbasian.kibord.hub.gameGuides
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

// ================= تاس‌های روی تخته =================

/** موقعیت خال‌های هر وجه تاس در مختصات واحد ۰ تا ۱ */
internal fun pipPositions(value: Int): List<Offset> {
    val c = Offset(0.5f, 0.5f)
    val tl = Offset(0.27f, 0.27f)
    val tr = Offset(0.73f, 0.27f)
    val bl = Offset(0.27f, 0.73f)
    val br = Offset(0.73f, 0.73f)
    val ml = Offset(0.27f, 0.5f)
    val mr = Offset(0.73f, 0.5f)
    return when (value) {
        1 -> listOf(c)
        2 -> listOf(tl, br)
        3 -> listOf(tl, c, br)
        4 -> listOf(tl, tr, bl, br)
        5 -> listOf(tl, tr, c, bl, br)
        else -> listOf(tl, tr, ml, mr, bl, br)
    }
}

/**
 * تاس‌ها روی خودِ تخته می‌افتند: روی نیمه‌ی بازیکنی که انداخته
 * (سفید نیمه‌ی راست، سیاه نیمه‌ی چپ) با چرخش کج و انیمیشن غلت.
 * تک‌تاس‌های پرتاب شروع هم هرکدام روی نیمه‌ی صاحبش می‌نشیند.
 */
@Composable
internal fun BgBoardDice(rollKey: Any?, game: BgState, geo: BgBoardGeometry, animateRoll: Boolean) {
    data class Die(val value: Int, val used: Boolean, val x: Float, val y: Float, val rot: Float)

    val dieS = geo.w * 0.097f
    val dice: List<Die> = when {
        game.openingDieWhite != null && game.openingDieBlack != null -> listOf(
            Die(game.openingDieWhite!!, game.phase == BgPhase.MOVING && game.openingDieWhite !in game.remainingDice, geo.rightHalfCx(), geo.h * 0.57f, -8f),
            Die(game.openingDieBlack!!, game.phase == BgPhase.MOVING && game.openingDieBlack !in game.remainingDice, geo.leftHalfCx(), geo.h * 0.43f, 12f),
        )

        game.dice.isNotEmpty() && game.turn != null -> {
            val cx = if (game.turn == BgPlayer.WHITE) geo.rightHalfCx() else geo.leftHalfCx()
            val faces = game.dice.take(2)
            val remainingPool = game.remainingDice.toMutableList()
            val dx = geo.w * 0.058f
            val positions = listOf(Offset(cx - dx, geo.h * 0.482f), Offset(cx + dx, geo.h * 0.544f))
            faces.mapIndexed { i, v ->
                val used = game.phase == BgPhase.MOVING && !remainingPool.remove(v)
                val p = positions.getOrElse(i) { positions.last() }
                Die(v, used, p.x, p.y, if (i % 2 == 0) -8f else 12f)
            }
        }

        else -> emptyList()
    }
    if (dice.isEmpty()) return

    // انیمیشن غلت مشترک — با هر پرتاب تازه (rollNonce) از نو کوک می‌شود
    var flash by remember { mutableStateOf<List<Int>?>(null) }
    val progress = remember { Animatable(1f) }
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(rollKey) {
        if (!animateRoll) return@LaunchedEffect
        progress.snapTo(0f)
        bounce.snapTo(1f)
        val flashJob = launch {
            while (progress.value < 0.8f) {
                flash = List(6) { Random.nextInt(1, 7) }
                delay(70)
            }
        }
        progress.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
        flashJob.cancel()
        flash = null
        bounce.snapTo(1.15f)
        bounce.animateTo(1f, animationSpec = spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium))
    }
    val p = progress.value
    val tumbling = p < 1f

    dice.forEachIndexed { i, die ->
        val dir = if (i % 2 == 0) 1f else -1f
        val shown = if (tumbling) flash?.getOrNull(i % 6) ?: die.value else die.value
        BgCreamDie(
            value = shown,
            used = die.used && !tumbling,
            sizeDp = dieS.dp,
            baseRotation = die.rot,
            tumbleRotation = dir * (1f - p) * (1f - p) * 540f,
            scale = (0.72f + 0.28f * p) * bounce.value,
            hop = sin(p * Math.PI.toFloat()) * 20f + (if(game.openingDieWhite!=null) -dir * geo.h * .31f * (1f-p) else 0f),
            modifier = Modifier.offset(x = (die.x - dieS / 2f).dp, y = (die.y - dieS / 2f).dp)
                .semantics { contentDescription = "تاس ${die.value.toPersianDigits()}" + if (die.used) "، مصرف‌شده" else "" },
        )
    }
}

/** یک تاس کرمِ کج با خال‌های قهوه‌ای تیره و سایه — مثل عکس مرجع */
@Composable
internal fun BgCreamDie(
    value: Int,
    used: Boolean,
    sizeDp: androidx.compose.ui.unit.Dp,
    baseRotation: Float,
    tumbleRotation: Float = 0f,
    scale: Float = 1f,
    hop: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val bodyTone=com.navidabbasian.kibord.core.cards.LocalDieTone.current ?: DieCream
    Canvas(
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer {
                rotationZ = baseRotation + tumbleRotation
                scaleX = scale
                scaleY = scale
                translationY = -hop * density
                alpha = if (used) 0.4f else 1f
            },
    ) {
        val s = size.minDimension
        val body = Size(s * 0.92f, s * 0.92f)
        val corner = CornerRadius(s * 0.22f, s * 0.22f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.30f),
            topLeft = Offset(s * 0.07f, s * 0.11f),
            size = body,
            cornerRadius = corner,
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(bodyTone.lighten(0.15f), bodyTone, bodyTone.darken(0.10f)),
                start = Offset.Zero,
                end = Offset(s, s),
            ),
            size = body,
            cornerRadius = corner,
        )
        drawRoundRect(
            color = DieCream.darken(0.28f),
            size = body,
            cornerRadius = corner,
            style = Stroke(width = s * 0.03f),
        )
        dieRelief(body,corner)
        pipPositions(value).forEach { pos ->
            pipRelief(Offset(pos.x*body.width,pos.y*body.height),s*.085f)
            drawCircle(
                color = DiePip,
                radius = s * 0.085f,
                center = Offset(pos.x * body.width, pos.y * body.height),
            )
        }
    }
}

// ================= پرده‌ها و دیالوگ‌های تیره =================

/** قاب دیالوگ تیره‌ی هماهنگ با اتاق بازی */
@Composable
internal fun BgDarkDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(RoomBg, kiShape(24.dp))
                .border(1.5.dp, AccentGold.copy(alpha = 0.5f), kiShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

/** دیالوگ پیشنهاد دوبل: قبول یا رد؛ در حالت محلی به صندلی پاسخ‌دهنده خطاب می‌شود */
@Composable
internal fun BgDoubleDialog(state: BgUiState, onAnswer: (Boolean) -> Unit) {
    val offerer = state.match.doubleOfferedBy ?: return
    val newValue = (state.match.cubeValue * 2).coerceAtMost(BgMatchRules.MAX_CUBE)
    val offererName = state.displayName(offerer)
    val responderName = state.displayName(offerer.opponent)
    BgDarkDialog(onDismiss = {}) {
        Text(text = "🎲✖️${newValue.toPersianDigits()}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = AccentGold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$offererName دوبل کرد!",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (state.isNetPlay) {
                "قبول کنی، ارزش این دست ${newValue.toPersianDigits()} برابر می‌شه و مکعب مال تو می‌شه.\nرد کنی، همین حالا دست رو با ${state.match.cubeValue.toPersianDigits()} امتیازِ مکعب واگذار می‌کنی."
            } else {
                "$responderName، تصمیم با توئه:\nقبول یعنی دست ${newValue.toPersianDigits()} برابر و مکعب مال تو؛ رد یعنی واگذاری همین حالا."
            },
            color = TextDim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BgPillButton(text = "رد می‌کنم", primary = false) { onAnswer(false) }
            BgPillButton(text = "قبول! ✖️${newValue.toPersianDigits()}", primary = true) { onAnswer(true) }
        }
    }
}

/** پرده‌ی پایان دست وقتی مسابقه ادامه دارد: نتیجه، امتیازها و «دست بعدی» */
@Composable
internal fun BgGameOverOverlay(state: BgUiState, game: BgState, onNext: () -> Unit) {
    val match = state.match
    val winner = match.lastGameWinner ?: game.winner ?: return
    val winnerName = state.displayName(winner)
    val points = if (match.lastGamePoints > 0) match.lastGamePoints else game.resultScore
    val how = when (match.lastGameEnd) {
        BgGameEnd.DROP -> "حریف دوبل رو رد کرد"
        BgGameEnd.RESIGN -> "حریف تسلیم شد"
        BgGameEnd.TIMEOUT -> "وقت حریف تموم شد"
        BgGameEnd.BEAR_OFF -> when (game.resultScore) {
            3 -> if (game.rules.variant == BgVariant.IRANI) "سگ‌مارس!" else "مارس کامل!"
            2 -> "مارس!"
            else -> "بردِ تکی"
        }
    }
    val nextCrawford = BgMatchRules.beginGame(match).crawford && state.cubeAllowed
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .background(RoomBg, kiShape(24.dp))
                .border(1.5.dp, AccentGold.copy(alpha = 0.6f), kiShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = "🏁", fontSize = 40.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$winnerName دست رو برد: ${points.toPersianDigits()} امتیاز",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = how, color = TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "مسابقه تا ${match.length.toPersianDigits()}: " +
                    "${state.displayName(BgPlayer.WHITE)} ${match.scoreWhite.toPersianDigits()} — " +
                    "${state.displayName(BgPlayer.BLACK)} ${match.scoreBlack.toPersianDigits()}",
                color = AccentGold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            if (nextCrawford) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "دست بعد «کرافورد»ه — دوبل نداره",
                    color = TextDim,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            BgPillButton(
                text = if (state.netRole == BgNetRole.CLIENT) "دست بعدی 🎲" else "دست بعدی 🎲",
                primary = true,
                onClick = onNext,
            )
        }
    }
}

/** پنل چت سریع: جمله‌های آماده و ایموجی — انتخاب یعنی فرستادن */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BgChatPanel(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDark, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = "چت سریع 💬", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                chatPhrases.forEach { phrase ->
                    Text(
                        text = phrase,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .background(TopButtonBg, kiShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(phrase) }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                chatEmojis.forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 22.sp,
                        modifier = Modifier
                            .background(TopButtonBg, kiRound)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(emoji) }
                            .padding(8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/** راهنمای بازی از بانک راهنمای اپ — نسخه‌ی تیره برای اتاق بازی */
@Composable
internal fun BgHelpDialog(onDismiss: () -> Unit) {
    val guide = remember { gameGuides.find { it.gameId == "backgammon" } } ?: return
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .background(RoomBg, kiShape(24.dp))
                .border(1.5.dp, AccentGold.copy(alpha = 0.5f), kiShape(24.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "📖", fontSize = 22.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "چطور بازی کنیم؟",
                    color = AccentGold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            guide.steps.forEachIndexed { i, (title, body) ->
                Row(modifier = Modifier.padding(vertical = 5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(AccentGold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = (i + 1).toPersianDigits(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF2A2013),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(text = body, color = TextDim, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BgPillButton(text = "فهمیدم! 👍", primary = true, onClick = onDismiss)
            }
        }
    }
}
