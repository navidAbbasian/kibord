package com.navidabbasian.kibord.hub

import com.navidabbasian.kibord.core.ui.components.skinSurface
import com.navidabbasian.kibord.core.ui.components.rememberGameCardLook
import com.navidabbasian.kibord.core.ui.components.gameCardSurface
import com.navidabbasian.kibord.core.ui.theme.shadowColor
import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiHardShadow
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.theme.gameAccentFor
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.components.shineSweep
import com.navidabbasian.kibord.core.ui.theme.VioletPrimary
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits

/**
 * تب خانه‌ی هاب — همان کلاژ آشنا (قهرمان + شبکه‌ی پلکانی + بنر پهن)
 * اما با ارتفاع‌های کشسان تا هر شش بازی بدون اسکرول در یک صفحه جا شوند.
 */
@Composable
fun HubScreen(onOpenGame: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ---- هدر فشرده + تاس شانسی ----
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.Center)
            ) {
                BobbingEmoji(emoji = "✨", fontSize = 15.sp, phase = 2.1f)
                Spacer(modifier = Modifier.width(8.dp))
                BobbingEmoji(emoji = "🏆", fontSize = 32.sp)
                Spacer(modifier = Modifier.width(8.dp))
                StickerTitle(text = "کی برد؟", accent = brandAccent, rotation = -2.5f, fontSize = 23.1.sp)
                Spacer(modifier = Modifier.width(8.dp))
                BobbingEmoji(emoji = "✨", fontSize = 15.sp, phase = 4.4f)
            }
            TeamPickerButton(
                modifier = Modifier.align(Alignment.CenterStart),
                onClick = { onOpenGame(Routes.TEAM_PICKER) },
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "امشب کدومو بازی کنیم؟",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))

        // ---- کلاژ کشسان: قهرمان + شبکه‌ی ۲×۲ با کارت «بازی‌های بیشتر» ----
        // حالا که کارت‌ها کمترند، کلاژ حدود ۷٪ جمع‌وجورتر وسط قاب می‌نشیند
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(0.04f))

            // کارت قهرمان: کلمز تمام‌عرض
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .weight(0.28f)
            ) {
                AppearWrap(index = 0) {
                    GameTile(game = gameCatalog[0], index = 0, emojiSize = 34.sp, onOpenGame = onOpenGame)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // دو ستونِ هم‌عرض — عرض کارت‌ها مثل قبل، فقط ارتفاع‌ها پلکانی می‌شود
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .weight(0.72f)
            ) {
                // ستون راست: دُور + اسم‌فامیل (هم‌ارتفاع)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        AppearWrap(index = 1) {
                            GameTile(game = gameCatalog[1], index = 1, onOpenGame = onOpenGame)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        AppearWrap(index = 3) {
                            GameTile(game = gameCatalog[3], index = 3, onOpenGame = onOpenGame)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // ستون چپ: گنده‌گوی بلند + مربعِ گنجه که کفش با کفِ اسم‌فامیل یکی می‌شود
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        AppearWrap(index = 2) {
                            GameTile(game = gameCatalog[2], index = 2, onOpenGame = onOpenGame)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                        AppearWrap(index = 4) {
                            MoreGamesTile(index = 4, onOpenGame = onOpenGame)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.04f))
        }

        // ---- جای نوار ناوبری شناور پایین ----
        Spacer(
            modifier = Modifier
                .navigationBarsPadding()
                .height(92.dp)
        )
    }

}

/** سنگریزه‌ی تیم‌چین کنار سربرگ — قرعه‌ی تیم قبل از هر بازی */
@Composable
internal fun TeamPickerButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    if (isSkinnedStyle) {
        // رترو/پیکسلی: دکمه‌ی قاب‌دار با سایه‌ی سخت که با لمس روی سایه می‌نشیند
        val skin = kiSkin
        val sink = if (pressed) skin.shadowOffset else 0.dp
        Box(
            modifier = modifier
                .padding(end = skin.shadowOffset, bottom = skin.shadowOffset)
                .size(44.dp)
                .graphicsLayer { translationX = sink.toPx(); translationY = sink.toPx() }
                .skinSurface(kiShape(14.dp), brandAccent, pressed = pressed)
                .clickable(interactionSource = interaction, indication = null) {
                    sound?.playButtonClick()
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(text = "🎰", fontSize = 21.sp)
        }
        return
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .breathing(intensity = 0.05f, periodMs = 2400)
            .background(
                Brush.radialGradient(listOf(lerp(brandAccent, Color.White, 0.28f), brandAccent)),
                CircleShape
            )
            .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                sound?.playButtonClick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(text = "🎰", fontSize = 21.sp)
    }
}

/** ورود فنری پلکانی برای هر کاشی */
@Composable
private fun AppearWrap(index: Int, content: @Composable () -> Unit) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(70L * index)
        appeared = true
    }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "appear"
    )
    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = if (appeared) 1f else 0f
        }
    ) {
        content()
    }
}

/**
 * کاشی بازی: ظاهرش از [rememberGameCardLook] می‌آید (کلاسیک: گرادیان + درخشش؛ رترو/پیکسلی:
 * کارتِ تخت با قابِ ضخیم و سایه‌ی سخت). ارتفاعش را از والد می‌گیرد تا شش کاشی همیشه در
 * یک صفحه جا شوند.
 */
@Composable
private fun GameTile(
    game: GameInfo,
    index: Int,
    onOpenGame: (String) -> Unit,
    emojiSize: androidx.compose.ui.unit.TextUnit = 26.sp,
    taglineMaxLines: Int = 3,
) {
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press"
    )
    val look = rememberGameCardLook(game.accent, game.accentDark)
    val skin = kiSkin
    val tilt = kiTilt(if (index % 2 == 0) -1.4f else 1.4f)
    val shape = if (look.skinned) kiShape(26.dp) else RoundedCornerShape(26.dp)
    // پوسته‌دارها با لمس روی سایه می‌نشینند (به‌جای کوچک‌شدن فنری)
    val sink = if (look.skinned && pressed) skin.shadowOffset else 0.dp
    val onTile = look.onCard

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = if (look.skinned) skin.shadowOffset else 0.dp, bottom = if (look.skinned) skin.shadowOffset else 0.dp)
            .breathing(intensity = 0.012f, periodMs = 3000 + index * 350, phase = index * 1.7f)
            .graphicsLayer {
                rotationZ = tilt
                if (look.skinned) {
                    translationX = sink.toPx(); translationY = sink.toPx()
                } else {
                    scaleX = pressScale; scaleY = pressScale
                }
            }
            .gameCardSurface(look, shape, pressed = pressed)
            .shineSweep(periodMs = 3600 + index * 500, phase = index * 0.45f)
            .clickable(interactionSource = interaction, indication = null) {
                sound?.playButtonClick()
                game.route?.let(onOpenGame)
            }
    ) {
        // حباب‌های تزئینی گوشه‌ها (فقط کلاسیک؛ پوسته‌دارها تخت‌اند)
        if (!look.skinned) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .offset(x = (-18).dp, y = 120.dp)
                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 12.dp, y = (-12).dp)
                    .background(Color.White.copy(alpha = 0.12f), CircleShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BobbingEmoji(emoji = game.emoji, fontSize = emojiSize, phase = index * 1.1f)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleLarge,
                fontSize = 25.2.sp,
                fontWeight = FontWeight.Black,
                color = onTile,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = game.tagline,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 14.7.sp,
                color = onTile.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                lineHeight = 18.9.sp,
                maxLines = taglineMaxLines
            )
            Spacer(modifier = Modifier.height(5.dp))
            PlayersChip(players = game.players, onCard = onTile, skinned = look.skinned, tilt = tilt)
        }
    }
}

/** تراشه‌ی «👥 تا ۴ نفر» روی کارت بازی — کلاسیک شیشه‌ای، پوسته‌دار با قابِ نازک */
@Composable
internal fun PlayersChip(players: String, onCard: Color, skinned: Boolean, tilt: Float = 0f, fontSize: androidx.compose.ui.unit.TextUnit = 12.6.sp) {
    Text(
        text = "👥 $players",
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        color = onCard,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer { rotationZ = -tilt * 1.5f }
            .then(
                if (skinned) Modifier
                    .background(onCard.copy(alpha = 0.14f), kiShapePercent(50))
                    .border(2.dp, onCard.copy(alpha = 0.55f), kiShapePercent(50))
                else Modifier.background(onCard.copy(alpha = 0.22f), RoundedCornerShape(50))
            )
            .padding(horizontal = 10.dp, vertical = 2.dp)
    )
}

/** کاشی «بازی‌های بیشتر»: درِ گنجه‌ی بقیه‌ی بازی‌ها — به رنگ برند */
@Composable
private fun MoreGamesTile(
    index: Int,
    onOpenGame: (String) -> Unit,
) {
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "more_press"
    )
    val brand = brandAccent
    val look = rememberGameCardLook(brand, lerp(brand, Color.Black, 0.22f)).let {
        // کاشی گنجه به رنگ برند است، نه اکسنت یک بازی: در پوسته‌دارها نگاشت لازم نیست
        if (it.skinned) it.copy(accent = brand, fillBrush = Brush.linearGradient(listOf(brand, brand)), onCard = bestContent(brand))
        else it.copy(
            fillBrush = Brush.linearGradient(listOf(lerp(brand, Color.White, 0.24f), brand, lerp(brand, Color.Black, 0.22f)))
        )
    }
    val skin = kiSkin
    val tilt = kiTilt(if (index % 2 == 0) -1.4f else 1.4f)
    val shape = if (look.skinned) kiShape(26.dp) else RoundedCornerShape(26.dp)
    val sink = if (look.skinned && pressed) skin.shadowOffset else 0.dp
    val onTile = look.onCard

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = if (look.skinned) skin.shadowOffset else 0.dp, bottom = if (look.skinned) skin.shadowOffset else 0.dp)
            .breathing(intensity = 0.012f, periodMs = 3000 + index * 350, phase = index * 1.7f)
            .graphicsLayer {
                rotationZ = tilt
                if (look.skinned) {
                    translationX = sink.toPx(); translationY = sink.toPx()
                } else {
                    scaleX = pressScale; scaleY = pressScale
                }
            }
            .gameCardSurface(look, shape, pressed = pressed)
            .shineSweep(periodMs = 3400, phase = 0.7f)
            .clickable(interactionSource = interaction, indication = null) {
                sound?.playButtonClick()
                onOpenGame(Routes.MORE_GAMES)
            }
    ) {
        // حباب‌های تزئینی — همان امضای بصریِ کاشی‌های بازی (پوسته‌دارها بدون حباب)
        if (!look.skinned) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = (-22).dp, y = 24.dp)
                    .background(Color.White.copy(alpha = 0.12f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 14.dp, y = (-14).dp)
                    .background(Color.White.copy(alpha = 0.14f), CircleShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BobbingEmoji(emoji = "🎲", fontSize = 40.sp, phase = index * 1.1f)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "بازی‌های بیشتر",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 19.95.sp,
                fontWeight = FontWeight.Black,
                color = onTile,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "🎁 ${moreGamesCatalog.size.toPersianDigits()} بازی",
                fontSize = 12.6.sp,
                fontWeight = FontWeight.Bold,
                color = onTile,
                maxLines = 1,
                modifier = Modifier
                    .graphicsLayer { rotationZ = -tilt * 1.5f }
                    .then(
                        if (look.skinned) Modifier
                            .background(onTile.copy(alpha = 0.14f), kiShapePercent(50))
                            .border(2.dp, onTile.copy(alpha = 0.55f), kiShapePercent(50))
                        else Modifier.background(onTile.copy(alpha = 0.24f), RoundedCornerShape(50))
                    )
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            )
        }
    }
}
