package com.navidabbasian.kibord.hub

import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.components.gameCardSurface
import com.navidabbasian.kibord.core.ui.components.rememberGameCardLook
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.components.shineSweep
import com.navidabbasian.kibord.core.ui.theme.VioletPrimary

/** گنجه‌ی «بازی‌های بیشتر»: فهرست اسکرولی بقیه‌ی بازی‌ها با همان کاشی‌های آشنا */
@Composable
fun MoreGamesScreen(onOpenGame: (String) -> Unit) {
    KiBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 14.dp, bottom = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BobbingEmoji(emoji = "🎲", fontSize = 40.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        StickerTitle(text = "بازی‌های بیشتر", accent = brandAccent, rotation = -2f, fontSize = 26.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "این گنجه هی پرتر می‌شه! 🎁",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    // آیکون تیم‌چین در همان جایگاهِ هابِ اصلی
                    TeamPickerButton(
                        modifier = Modifier.align(Alignment.CenterStart),
                        onClick = { onOpenGame(Routes.TEAM_PICKER) },
                    )
                }
            }
            items(count = moreGamesCatalog.size, key = { moreGamesCatalog[it].id }) { i ->
                MoreGameCard(game = moreGamesCatalog[i], index = i, onOpenGame = onOpenGame)
            }
        }
    }
}

/** کارت پهن هر بازی در گنجه — هم‌خانواده‌ی کاشی‌های هاب (ظاهر از [rememberGameCardLook]) */
@Composable
private fun MoreGameCard(
    game: GameInfo,
    index: Int,
    onOpenGame: (String) -> Unit,
) {
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "more_card_press"
    )
    val look = rememberGameCardLook(game.accent, game.accentDark)
    val skin = kiSkin
    val tilt = kiTilt(if (index % 2 == 0) -1.2f else 1.2f)
    val shape = if (look.skinned) kiShape(26.dp) else RoundedCornerShape(26.dp)
    val sink = if (look.skinned && pressed) skin.shadowOffset else 0.dp
    val onCard = look.onCard

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = if (look.skinned) skin.shadowOffset else 0.dp, bottom = if (look.skinned) skin.shadowOffset else 0.dp)
            .height(120.dp)
            .breathing(intensity = 0.010f, periodMs = 3000 + index * 350, phase = index * 1.7f)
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
        if (!look.skinned) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = (-16).dp, y = 16.dp)
                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BobbingEmoji(emoji = game.emoji, fontSize = 34.sp, phase = index * 1.1f)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = onCard,
                    maxLines = 1,
                )
                Text(
                    text = game.tagline,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.sp,
                    color = onCard.copy(alpha = 0.92f),
                    lineHeight = 15.sp,
                    maxLines = 2,
                )
                Spacer(modifier = Modifier.height(5.dp))
                PlayersChip(players = game.players, onCard = onCard, skinned = look.skinned, fontSize = 10.sp)
            }
        }
    }
}
