package com.navidabbasian.kibord.games.hokm

import com.navidabbasian.kibord.core.ui.theme.kiShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.PlayingCard
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.core.cards.color
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.hokm.engine.HokmState
import com.navidabbasian.kibord.games.hokm.engine.HokmVariant
import com.navidabbasian.kibord.games.hokm.engine.MordabadiRules

// ---------------------------------------------------------------- انتخاب حکم

@Composable
internal fun TrumpChoiceSheet(game: HokmState, cards: List<Card>, onChoose: (Suit) -> Unit) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val cardWidth = if (cards.size > 6) 34.dp else 54.dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        TicketCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            accent = accent,
            tilt = -1f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StickerTitle(text = "تو حاکمی! حکم چیه؟", fontSize = 22.sp, rotation = -1.5f)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (game.isMordabadi) "از روی این نُه کارت تصمیم بگیر" else "از روی این پنج کارت تصمیم بگیر",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(14.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        cards.forEachIndexed { i, card ->
                            PlayingCard(card = card, width = cardWidth, rotation = (i - cards.size / 2) * 2f)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Suit.entries.forEach { suit ->
                        val count = cards.count { it.suit == suit }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .breathing(intensity = 0.03f, periodMs = 2200, phase = suit.ordinal * 0.9f)
                                    .background(Color(0xFFFFFDF7), CircleShape)
                                    .border(2.dp, accent.copy(alpha = 0.7f), CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        sound?.playButtonClick()
                                        onChoose(suit)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = suit.symbol, fontSize = 32.sp, color = suit.color, fontWeight = FontWeight.Black)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = suit.persian + if (count > 0) " (${count.toPersianDigits()})" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (game.isMordabadi) {
                        "بعدش بقیه‌ی کارت‌ها پخش می‌شه و طلبکارها وصول می‌کنن"
                    } else {
                        "بعدش بقیه‌ی کارت‌ها پخش می‌شه و تو شروع می‌کنی"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.warning,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- وصول طلب (مردابادی)

/** شیت وصول برای طلبکار انسانی: انتخاب بدهکار + خال (یا حکم‌خواهی با حداقل ۳ طلب) */
@Composable
internal fun CollectionSheet(state: HokmUiState, game: HokmState, me: Int, onExchange: (Int, Suit) -> Unit) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    var review by remember(game) { mutableStateOf(false) }
    if (review) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest={review=false},title={Text("کارت‌های تو")},
            text={ com.navidabbasian.kibord.core.cards.HandGrid(game.hands[me]) },
            confirmButton={ androidx.compose.material3.TextButton(onClick={review=false}) { Text("انتخاب خال") } })
        return
    }
    val debtors = MordabadiRules.debtors(game)
    val suits = MordabadiRules.availableSuits(game, me)
    var debtor by remember(game) { mutableIntStateOf(debtors.minByOrNull { game.balances[it] } ?: -1) }
    if (debtor !in debtors && debtors.isNotEmpty()) debtor = debtors.first()
    val trump = game.trump
    val credit = MordabadiRules.creditFrom(game.balances,me,debtor)
    val canTrump = debtor >= 0 && MordabadiRules.canDemandTrump(game, me, debtor)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        TicketCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            accent = accent,
            tilt = 1f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.material3.TextButton(onClick={review=true}) { Text("دیدن دستم") }
                StickerTitle(text = "طلبت رو وصول کن!", fontSize = 22.sp, rotation = -1.5f)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "طلب تو: ${game.balances[me].toPersianDigits()} — " +
                        "یه خال انتخاب کن: پایین‌ترینش رو می‌دی و بالاترینش رو می‌گیری",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // انتخاب بدهکار (وقتی دو بدهکار هست) — بدون عدد؛ بدهی بقیه محرمانه است
                if (debtors.size > 1) {
                    Text(
                        text = "از کی بگیری؟",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        debtors.forEach { d ->
                            val selected = d == debtor
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (selected) accent else extras.glassStrong,
                                        kiShape(14.dp),
                                    )
                                    .border(1.dp, extras.glassBorderStrong, kiShape(14.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { debtor = d }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${state.nameOf(d)} (بدهکار)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (debtor >= 0) Text("وصول از "+state.nameOf(debtor)+" · "+credit.toPersianDigits()+" طلب",
                    color=accent,fontWeight=FontWeight.Bold)
                if (canTrump && game.hands[me].none { it.suit == trump }) {
                    Text("حکم نداری؛ برای گرفتن حکم، پایین‌ترین کارتت رو می‌دی.")
                }
                Spacer(Modifier.height(8.dp))
                // خال‌های غیرحکم
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Suit.entries.filter { it != trump }.forEach { suit ->
                        val enabled = suit in suits && debtor >= 0
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .alpha(if (enabled) 1f else 0.35f)
                                    .background(Color(0xFFFFFDF7), CircleShape)
                                    .border(2.dp, accent.copy(alpha = 0.7f), CircleShape)
                                    .then(
                                        if (enabled) {
                                            Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) {
                                                sound?.playButtonClick()
                                                onExchange(debtor, suit)
                                            }
                                        } else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = suit.symbol, fontSize = 30.sp, color = suit.color, fontWeight = FontWeight.Black)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = suit.persian,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // حکم‌خواهی
                if (trump != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .alpha(if (canTrump) 1f else 0.4f)
                            .background(if (canTrump) accent else extras.glassStrong, kiShape(16.dp))
                            .border(1.dp, extras.glassBorderStrong, kiShape(16.dp))
                            .then(
                                if (canTrump) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        sound?.playButtonClick()
                                        onExchange(debtor, trump)
                                    }
                                } else Modifier,
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = when {
                                !canTrump -> "حکم ${trump.symbol} · حداقل ۳ طلب از همین نفر لازمه"
                                else -> "حکم ${trump.symbol} · ۱ طلب · تا " +
                                    MordabadiRules.trumpDemandsLeft(credit).toPersianDigits() + " بار"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (canTrump) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "اگه بدهکار اون خال رو نداشته باشه، هر کارتی که بخواد می‌ده",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.warning,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- پایان دست

@Composable
internal fun HandOverOverlay(state: HokmUiState, game: HokmState, onNext: () -> Unit) {
    val result = game.lastResult ?: return
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val variant = game.variant
    val plural = variant == HokmVariant.FOUR
    val myTeam = state.humanTeam
    val won = result.winnerTeam == myTeam
    val tie = result.winnerTeam == null

    val title = when {
        tie -> "مساوی شد!"
        won -> if (plural) "دست رو بردید!" else "دست رو بردی!"
        else -> if (plural) "دست رو باختید" else "دست رو باختی"
    }
    val emoji = when {
        tie -> "🤝"
        won && result.kot -> "🔥"
        won -> "🎉"
        result.hakemKot -> "💥"
        else -> "😬"
    }
    val winnerName = result.winnerTeam?.let { state.teamName(it) }
    val subtitle = when {
        tie -> "کسی به هفت نرسید و دست‌ها برابر شد — امتیازی رد و بدل نشد"
        result.hakemKot -> "حاکم‌کُت! $winnerName هفت‌هیچ حاکم رو کُت کرد — ${result.points.toPersianDigits()} امتیاز"
        result.kot -> "کُت! هفت‌هیچ — ${result.points.toPersianDigits()} امتیاز برای $winnerName"
        else -> "${result.points.toPersianDigits()} امتیاز برای $winnerName"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        TicketCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            accent = accent,
            golden = won && result.kot,
            tilt = 1.2f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = emoji, fontSize = 44.sp)
                Spacer(modifier = Modifier.height(8.dp))
                StickerTitle(text = title, fontSize = 24.sp, rotation = -2f)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(14.dp))
                ResultLine(
                    label = "دست‌ها",
                    value = (0 until variant.teamCount).joinToString(" – ") {
                        "${state.teamName(it)} ${result.teamTricks[it].toPersianDigits()}"
                    },
                )
                ResultLine(
                    label = "امتیاز",
                    value = (0 until variant.teamCount).joinToString(" – ") {
                        "${state.teamName(it)} ${game.scores[it].toPersianDigits()}"
                    },
                )
                ResultLine(
                    label = "حاکم بعدی",
                    value = "👑 " + state.nameOf(result.hakemAfter) +
                        if (result.hakemAfter == result.hakemBefore) " (می‌مونه)" else "",
                )
                Spacer(modifier = Modifier.height(16.dp))
                KButton(text = "دست بعدی 🃏", onClick = onNext)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تا ${game.target.toPersianDigits()} امتیاز",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.warning,
                )
            }
        }
    }
}

/** پایان دستِ مردابادی: تسویه‌ی سهمیه‌ها؛ تراز و جمع‌بدهی فقط برای خودِ بازیکن نمایش داده می‌شود */
@Composable
internal fun MordabadiHandOverOverlay(state: HokmUiState, game: HokmState, onNext: () -> Unit) {
    val result = game.lastResult ?: return
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val eliminated = result.eliminatedSeat
    val me = state.mySeat
    val myDelta = result.deltas.getOrElse(me) { 0 }

    val title = when {
        eliminated == me -> "حذف شدی! 🚫"
        eliminated != null -> "${state.mordabadiNameOf(eliminated)} حذف شد!"
        myDelta > 0 -> "طلبکار شدی!"
        myDelta < 0 -> "بدهکار شدی…"
        else -> "سر به سر!"
    }
    val emoji = when {
        eliminated != null -> "⚔️"
        myDelta > 0 -> "🤑"
        myDelta < 0 -> "😬"
        else -> "😌"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        TicketCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            accent = accent,
            golden = eliminated != null && eliminated != me,
            tilt = 1.2f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = emoji, fontSize = 44.sp)
                Spacer(modifier = Modifier.height(8.dp))
                StickerTitle(text = title, fontSize = 24.sp, rotation = -2f)
                Spacer(modifier = Modifier.height(12.dp))
                for (seat in 0..2) {
                    val delta = result.deltas.getOrElse(seat) { 0 }
                    val deltaText = when {
                        delta > 0 -> "+${delta.toPersianDigits()} طلب"
                        delta < 0 -> "${(-delta).toPersianDigits()}− بدهی"
                        else -> "سر به سر"
                    }
                    // تراز و جمع بدهی فقط برای خودِ بازیکن — حساب بقیه محرمانه است
                    val privateTail = if (seat == me) {
                        " • تراز ${game.balances.getOrElse(seat) { 0 }.toPersianDigits()}" +
                            " • جمع بدهی ${game.totalDebts.getOrElse(seat) { 0 }.toPersianDigits()}"
                    } else ""
                    ResultLine(
                        label = state.mordabadiNameOf(seat) + if (eliminated == seat) " 🚫" else "",
                        value = "${result.teamTricks[seat].toPersianDigits()} دست → $deltaText" + privateTail,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (eliminated == null) {
                    ResultLine(
                        label = "حاکم بعدی",
                        value = "👑 ${state.mordabadiNameOf(result.hakemAfter)} (۹دستی شد)",
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                KButton(
                    text = if (eliminated != null) "دوئل نهایی ⚔️" else "دست بعدی 🃏",
                    onClick = onNext,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (eliminated != null) {
                        "دو بازمانده یه دست حکم دو نفره می‌زنن — برنده‌ش قهرمانه!"
                    } else {
                        "سقف بدهی: ${game.debtLimit.toPersianDigits()} — سهمیه‌ها می‌چرخن (۳→۵→۹→۳)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.warning,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun ResultLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
    }
}

