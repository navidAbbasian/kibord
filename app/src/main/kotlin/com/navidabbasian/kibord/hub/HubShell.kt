package com.navidabbasian.kibord.hub

import com.navidabbasian.kibord.core.ui.theme.brandAccentDeep
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.activity.compose.BackHandler
import com.navidabbasian.kibord.online.ui.OnlineScreen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.PhaseTransition
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.skinSurface
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.components.blobShape
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.components.rememberMorphingBlobShape
import kotlinx.coroutines.delay
import com.navidabbasian.kibord.core.ui.theme.VioletDeep
import com.navidabbasian.kibord.core.ui.theme.VioletPrimary
import com.navidabbasian.kibord.core.ui.theme.kiExtras

enum class HubTab { SETTINGS, HOME, ONLINE, HOW_TO_PLAY }

/** پوسته‌ی هاب: چهار تب + ناوبری پایین شیشه‌ای شناور */
@Composable
fun HubShell(onOpenGame: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(HubTab.HOME) }

    var arenaOpen by rememberSaveable { mutableStateOf(false) }

    // راهنمای یک‌باره بعد از خوش‌آمدگویی: چند ثانیه تب آموزش را نشانه می‌گیرد
    val context = LocalContext.current
    var showHowToHint by rememberSaveable {
        mutableStateOf(GamePrefs.getBool(context, "show_howto_hint", false))
    }
    val dismissHint: () -> Unit = {
        if (showHowToHint) {
            GamePrefs.setBool(context, "show_howto_hint", false)
            showHowToHint = false
        }
    }
    if (showHowToHint) {
        LaunchedEffect(Unit) {
            delay(8_000)
            dismissHint()
        }
    }

    BackHandler(enabled = tab == HubTab.ONLINE && !arenaOpen) { tab = HubTab.HOME }

    KiBackground {
        PhaseTransition(key = tab) {
            when (tab) {
                HubTab.HOME -> HubScreen(onOpenGame = onOpenGame)
                HubTab.ONLINE -> OnlineScreen(
                    onHome = { arenaOpen = false; tab = HubTab.HOME },
                    arenaOpen = arenaOpen,
                    onArena = { arenaOpen = it },
                )
                HubTab.HOW_TO_PLAY -> HowToPlayScreen()
                HubTab.SETTINGS -> SettingsScreen(onOpenRoute = onOpenGame)
            }
        }
        if (!arenaOpen) KiBordBottomNav(
            currentTab = tab,
            onTabSelected = {
                if (it != HubTab.HOME) dismissHint()
                tab = it
            },
            highlightHowToPlay = showHowToHint,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
        // حباب راهنما و انگشتی که به تب آموزش اشاره می‌کند
        if (showHowToHint && !arenaOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .breathing(intensity = 0.04f, periodMs = 1400)
                ) {
                    StickerTitle(
                        text = "آموزش همه‌ی بازی‌ها اینجاست!",
                        accent = brandAccent,
                        rotation = -3f,
                        fontSize = 16.sp,
                    )
                }
                // انگشت با همان چیدمانِ چهارستونیِ نوار ناوبری چیده می‌شود تا
                // در هر عرض صفحه دقیقاً وسط تب آموزش بایستد — نه وسط حباب
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    Spacer(modifier = Modifier.weight(1f)) // جای تب تنظیمات
                    Spacer(modifier = Modifier.weight(1f)) // جای تب خانه
                    Spacer(modifier = Modifier.weight(1f)) // جای تب آنلاین
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        BobbingEmoji(emoji = "👇", fontSize = 28.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun KiBordBottomNav(
    currentTab: HubTab,
    onTabSelected: (HubTab) -> Unit,
    modifier: Modifier = Modifier,
    /** تب آموزش با تپش برجسته شود — راهنمای بعد از خوش‌آمدگویی */
    highlightHowToPlay: Boolean = false,
) {
    if (isSkinnedStyle) {
        SkinnedBottomNav(
            currentTab = currentTab,
            onTabSelected = onTabSelected,
            modifier = modifier,
            highlightHowToPlay = highlightHowToPlay,
        )
        return
    }
    val extras = kiExtras
    val barShape = rememberMorphingBlobShape(phase = 0.7f, periodMs = 7200)

    Row(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .height(66.dp)
            .background(
                if (extras.isDark) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f)
                } else {
                    Color.White.copy(alpha = 0.95f)
                },
                barShape
            )
            .border(2.dp, extras.glassBorderStrong, barShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavPebbleItem(
            icon = Icons.Default.Settings,
            label = "تنظیمات",
            selected = currentTab == HubTab.SETTINGS,
            pebbleSize = 44.dp,
            iconSize = 21.dp,
            phase = 1.1f,
            onClick = { onTabSelected(HubTab.SETTINGS) }
        )
        // خانه از تب‌های دیگر بزرگ‌تر است
        NavPebbleItem(
            icon = Icons.Default.Home,
            label = "خانه",
            selected = currentTab == HubTab.HOME,
            pebbleSize = 51.dp,
            iconSize = 25.dp,
            phase = 2.4f,
            onClick = { onTabSelected(HubTab.HOME) }
        )
        NavPebbleItem(
            icon = Icons.Default.Public,
            label = "آنلاین",
            selected = currentTab == HubTab.ONLINE,
            pebbleSize = 44.dp,
            iconSize = 21.dp,
            phase = 3.1f,
            onClick = { onTabSelected(HubTab.ONLINE) }
        )
        NavPebbleItem(
            icon = Icons.Default.MenuBook,
            label = "آموزش",
            selected = currentTab == HubTab.HOW_TO_PLAY,
            pebbleSize = 44.dp,
            iconSize = 21.dp,
            phase = 3.7f,
            highlighted = highlightHowToPlay,
            onClick = { onTabSelected(HubTab.HOW_TO_PLAY) }
        )
    }
}

/** آیتم ناوبری: آیکن داخل سنگریزه‌ی مورف‌شونده — بنفش وقتی فعال، شیشه‌ای وقتی غیرفعال */
@Composable
private fun RowScope.NavPebbleItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    pebbleSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    phase: Float,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val sound = LocalSoundManager.current
    val extras = kiExtras
    val pebble = rememberMorphingBlobShape(phase = phase, periodMs = 4800)
    val bounce by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pebble_bounce"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { sound?.playButtonClick(); onClick() }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(pebbleSize)
                .then(
                    when {
                        highlighted -> Modifier.breathing(intensity = 0.10f, periodMs = 900, phase = phase)
                        selected -> Modifier.breathing(intensity = 0.025f, periodMs = 2000, phase = phase)
                        else -> Modifier
                    }
                )
                .graphicsLayer {
                    scaleX = bounce
                    scaleY = bounce
                    rotationZ = if (selected) -4f else 0f
                }
                .background(
                    if (selected) {
                        Brush.radialGradient(
                            colors = listOf(
                                androidx.compose.ui.graphics.lerp(brandAccent, Color.White, 0.2f),
                                brandAccent,
                                brandAccentDeep
                            ),
                            center = androidx.compose.ui.geometry.Offset(0.32f, 0.25f),
                            radius = 150f
                        )
                    } else {
                        Brush.radialGradient(listOf(extras.glassStrong, extras.glassStrong))
                    },
                    pebble
                )
                .border(
                    2.dp,
                    when {
                        highlighted -> brandAccent
                        selected -> Color.White.copy(alpha = 0.55f)
                        else -> extras.glassBorder
                    },
                    pebble
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * نوار ناوبری رترو/پیکسلی: نوارِ قاب‌دار با سایه‌ی سخت؛ هر تب یک کاشی است (آیکون + برچسب).
 * تب فعال اکسنت می‌گیرد و با سایه برجسته می‌شود؛ تبِ راهنما (بعد از خوش‌آمدگویی) قابِ اکسنت دارد.
 */
@Composable
private fun SkinnedBottomNav(
    currentTab: HubTab,
    onTabSelected: (HubTab) -> Unit,
    modifier: Modifier = Modifier,
    highlightHowToPlay: Boolean = false,
) {
    val extras = kiExtras
    val skin = kiSkin
    val barShape = kiShape(24.dp)
    Row(
        modifier = modifier
            .padding(start = 24.dp, end = 24.dp + skin.shadowOffset)
            .fillMaxWidth()
            .height(74.dp)
            .skinSurface(barShape, extras.glassStrong)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkinnedNavItem(Icons.Default.Settings, "تنظیمات", currentTab == HubTab.SETTINGS, false) { onTabSelected(HubTab.SETTINGS) }
        SkinnedNavItem(Icons.Default.Home, "خانه", currentTab == HubTab.HOME, false) { onTabSelected(HubTab.HOME) }
        SkinnedNavItem(Icons.Default.Public, "آنلاین", currentTab == HubTab.ONLINE, false) { onTabSelected(HubTab.ONLINE) }
        SkinnedNavItem(Icons.Default.MenuBook, "آموزش", currentTab == HubTab.HOW_TO_PLAY, highlightHowToPlay) { onTabSelected(HubTab.HOW_TO_PLAY) }
    }
}

@Composable
private fun RowScope.SkinnedNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val sound = LocalSoundManager.current
    val extras = kiExtras
    val skin = kiSkin
    val accent = brandAccent
    val shape = kiShape(16.dp)
    val fg = if (selected) bestContent(accent) else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(
                when {
                    selected -> Modifier.skinSurface(shape, accent, shadowOffset = 3.dp)
                    highlighted -> Modifier
                        .background(extras.glass, shape)
                        .border(skin.borderWidth, accent, shape)
                    else -> Modifier
                }
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { sound?.playButtonClick(); onClick() }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(24.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
