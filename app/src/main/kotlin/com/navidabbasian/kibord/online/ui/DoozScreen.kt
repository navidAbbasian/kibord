package com.navidabbasian.kibord.online.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.ui.components.*
import com.navidabbasian.kibord.core.ui.theme.DoozAccent
import com.navidabbasian.kibord.core.ui.theme.DoozAccentDark
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.formatMillisAsClock
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.dooz.DoozBoardCanvas
import com.navidabbasian.kibord.games.dooz.engine.DoozBoard
import com.navidabbasian.kibord.games.dooz.engine.DoozMark
import com.navidabbasian.kibord.games.dooz.markColor
import com.navidabbasian.kibord.online.AccountViewModel
import com.navidabbasian.kibord.online.DoozUi
import com.navidabbasian.kibord.online.DoozViewModel
import com.navidabbasian.kibord.protocol.*
import kotlin.math.ceil

@Composable
internal fun DoozScreen(user: UserDto, account: AccountViewModel, exit: () -> Unit) {
    val game = viewModel<DoozViewModel>(key = "dooz-" + user.id) { account.createDooz(user.id) }
    val ui by game.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(game) {
        game.start()
        onStopOrDispose { game.stop() }
    }
    DoozContent(user, ui, game::send) {
        game.leave()
        exit()
    }
}

@Composable
internal fun DoozContent(user: UserDto, ui: DoozUi, send: (DoozRequest) -> Unit, exit: () -> Unit) {
    val data = ui.data
    val game = data.match
    val result = game?.result
    val queue = data.waiting
    val table = data.table
    var privateRoom by rememberSaveable { mutableStateOf(false) }
    var confirm by remember(game?.id, result != null) { mutableStateOf(false) }
    LaunchedEffect(game?.id, queue != null) {
        if (game != null || queue != null) privateRoom = false
    }
    val back: () -> Unit = {
        when {
            !ui.connected -> exit()
            game != null && result == null -> confirm = true
            game != null -> send(DoozRequest.Leave(game.id))
            queue != null -> send(DoozRequest.Cancel)
            table != null -> send(DoozRequest.Open)
            privateRoom -> privateRoom = false
            else -> exit()
        }
    }
    BackHandler(onBack = back)
    val title = when {
        table != null -> "برترین‌های دوز"
        result != null -> "نتیجهٔ بازی"
        game?.ranked == true -> "دوز رتبه‌دار"
        game != null -> "دوز دوستانه"
        queue?.room != null || privateRoom -> "اتاق خصوصی"
        queue != null -> "حریف‌یابی"
        else -> "دوز آنلاین"
    }
    val scroll = rememberScrollState()
    LaunchedEffect(title) { scroll.scrollTo(0) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface)
                if (game == null && !user.isGuest && ui.connected) {
                    Text("${data.score.elo.toPersianDigits()} امتیاز", fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (!ui.connected) {
                if (ui.stopped == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = brandAccent)
                Detail(ui.stopped ?: if (game == null) "در حال اتصال به سرور…" else "اتصال قطع شد. در حال برگشت به بازی…")
                if (ui.stopped != null && game == null) KButton("برگشت به حساب", back, accent = brandAccent)
            }
            data.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            when {
                game != null -> CompositionLocalProvider(
                    LocalGameAccent provides if (kiExtras.isDark) DoozAccent else DoozAccentDark
                ) { MatchPanel(user, game, ui, send, back) }
                !ui.connected -> Unit
                queue != null -> Waiting(queue, ui.ready, send)
                table != null -> Ranking(table, ui.ready, send)
                privateRoom -> PrivateRoom(ui.ready, send)
                else -> Lobby(user, data.score, ui.ready, send) { privateRoom = true }
            }
        }
    }
    if (confirm && game != null && result == null) {
        AlertDialog(
            onDismissRequest = { confirm = false }, shape = kiShape(24.dp),
            title = { Text("تسلیم می‌شی؟") },
            text = { Text(if (game.ranked) "این بازی با شکست تموم می‌شه و امتیاز از دست می‌دی."
                else "برد این دست به حریفت می‌رسه.") },
            confirmButton = {
                TextButton(enabled = ui.ready, onClick = {
                    confirm = false
                    send(DoozRequest.Resign(game.id))
                }) { Text("تسلیم می‌شم") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("ادامهٔ بازی") } },
        )
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().kiPanel(kiShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun Heading(icon: ImageVector, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).kiTile(brandAccent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tileTextColor(brandAccent))
        }
        Text(label, fontWeight = FontWeight.Black, fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center)
}

@Composable
private fun Lobby(user: UserDto, score: DoozScore, ready: Boolean, send: (DoozRequest) -> Unit, room: () -> Unit) {
    if (!user.isGuest) Panel {
        Heading(Icons.Default.EmojiEvents, "فصل جاری")
        val n = score.games
        Detail(if (n < 10) "${(10 - n).toPersianDigits()} بازی رتبه‌دار تا ورود به جدول"
            else "${n.toPersianDigits()} بازی رتبه‌دار این فصل")
        if (n < 10) LinearProgressIndicator(progress = { n / 10f }, modifier = Modifier.fillMaxWidth(), color = brandAccent)
        KButton("پیدا کردن حریف رتبه‌دار", { send(DoozRequest.Queue(true)) }, enabled = ready, accent = brandAccent)
    }
    Panel {
        Heading(Icons.Default.Groups, "بازی دوستانه")
        Detail(if (user.isGuest) "با مهمان تمرینی بازی کن. برای گرفتن رتبه حساب بساز."
            else "با حریف تصادفی یا دوستت بازی کن. امتیازت تغییر نمی‌کنه.")
        KButton("حریف تصادفی", { send(DoozRequest.Queue(false)) }, enabled = ready, accent = brandAccent)
        KButton("اتاق خصوصی", room, style = KButtonStyle.Glass, enabled = ready, accent = brandAccent)
    }
    KButton("جدول رتبه‌بندی", { send(DoozRequest.Ranks(false)) }, style = KButtonStyle.Glass,
        enabled = ready, accent = brandAccent)
    Detail("مهلت نوبت ۳۰ ثانیه‌ست. بعد از هر غیبت ۲۰ ثانیه وقت داری. با سه غیبت پیاپی بازی لغو می‌شه.")
}

@Composable
private fun PrivateRoom(ready: Boolean, send: (DoozRequest) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Panel {
        Heading(Icons.Default.Groups, "با دوستت بازی کن")
        Detail("اتاق بساز و کد شش‌حرفی رو به دوستت بده.")
        KButton("ساخت اتاق", { send(DoozRequest.Host) }, enabled = ready, accent = brandAccent)
    }
    Panel {
        OutlinedTextField(
            code, { raw -> code = raw.uppercase().filter { it in 'A'..'Z' }.take(6) },
            label = { Text("کد اتاق دوستت") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
            textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr, letterSpacing = 4.sp),
            modifier = Modifier.fillMaxWidth(), shape = kiShape(16.dp),
        )
        KButton("پیوستن به اتاق", { send(DoozRequest.Join(code)) }, enabled = ready && code.length == 6, accent = brandAccent)
    }
}

@Composable
private fun Waiting(waiting: DoozWaiting, ready: Boolean, send: (DoozRequest) -> Unit) {
    val code = waiting.room
    Panel {
        Heading(Icons.Default.Timer, when {
            code != null -> "منتظر دوستت هستیم"
            waiting.ranked -> "جست‌وجوی حریف هم‌سطح"
            else -> "در جست‌وجوی حریف"
        })
        if (code != null) {
            SelectionContainer {
                Text(code, fontWeight = FontWeight.Black, letterSpacing = 5.sp, fontSize = 32.sp,
                    color = MaterialTheme.colorScheme.onSurface)
            }
            Detail("کد رو به دوستت بده. برای کپی، انگشتت رو روی کد نگه دار.")
        } else {
            CircularProgressIndicator(Modifier.size(56.dp), color = brandAccent)
            if (waiting.ranked) Detail("اختلاف امتیاز تا ${waiting.window.toPersianDigits()}")
        }
        Text(formatMillisAsClock(waiting.seconds * 1000L), style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
        if (waiting.botAvailable) {
            Detail("می‌تونی بیشتر منتظر بمونی یا با ربات تمرین کنی.")
            KButton("بازی با ربات · بدون رتبه", { send(DoozRequest.Bot) }, enabled = ready, accent = brandAccent)
        }
        KButton(if (code == null) "لغو جست‌وجو" else "بستن اتاق", { send(DoozRequest.Cancel) },
            style = KButtonStyle.Glass, enabled = ready, accent = brandAccent)
    }
}

@Composable
private fun MatchPanel(user: UserDto, match: DoozMatch, ui: DoozUi, send: (DoozRequest) -> Unit, back: () -> Unit) {
    val result = match.result
    val myTurn = match.turn == match.myMark
    val board = remember(match.board) { DoozBoard.of(match.board) }
    val enabled = ui.ready && result == null && myTurn && !match.opponentOffline && match.seconds > 0
    val mine = DoozMark.valueOf(match.myMark)
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Player(Modifier.weight(1f), user.displayName, mine)
            Text("در برابر", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Player(Modifier.weight(1f), if (match.bot) "ربات" else match.opponent, mine.other)
        }
        if (result == null && ui.connected) {
            val label = when {
                match.opponentOffline -> "مهلت برگشت حریف"
                myTurn -> "نوبت توئه"
                else -> "نوبت حریفه"
            }
            Text("$label  ·  ${match.seconds.toPersianDigits()} ثانیه", fontWeight = FontWeight.Bold,
                color = if (match.seconds <= 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            LinearProgressIndicator(
                progress = { match.seconds / (if (match.opponentOffline) 60f else 30f) },
                color = if (match.seconds <= 5) kiExtras.danger else brandAccent, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    key(match.id) {
        DoozBoardCanvas(
            board, 1, board.winner?.line, enabled,
            onTap = { cell ->
                if (enabled && board.canPlace(cell)) send(DoozRequest.Move(match.id, match.seq + 1, cell))
            },
            modifier = Modifier.widthIn(max = if (result == null) 360.dp else 228.dp)
                .fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "صفحهٔ دوز" },
        )
    }
    if (result == null) {
        KButton(if (ui.connected) "تسلیم" else "برگشت به حساب", back, style = KButtonStyle.Glass, accent = brandAccent)
    } else Panel {
        val won = result.winner == match.myMark
        ResultBanner(com.navidabbasian.kibord.protocol.GameKind.DOOZ.title, listOf(com.navidabbasian.kibord.protocol.Person(user.username,user.displayName,avatar=user.avatar),
            com.navidabbasian.kibord.protocol.Person("",match.opponent)),0,
            if (result.winner==null || result.reason==DoozEnd.TIME) emptyList() else listOf(if (won) 0 else 1),
            if (result.reason==DoozEnd.TIME) (if (won) 1 else 0) else null)
        val reason = when (result.reason) {
            DoozEnd.LINE -> "سه مهره در یک خط"
            DoozEnd.DRAW -> "صفحه پر شد"
            DoozEnd.TIME -> "سه نوبت غیبت پیاپی"
            DoozEnd.DISCONNECT -> "مهلت برگشت تموم شد"
            DoozEnd.RESIGN -> if (won) "حریف تسلیم شد" else "تسلیم شدی"
        }
        val points = result.delta?.let {
            val delta = when {
                it > 0 -> "${it.toPersianDigits()} امتیاز گرفتی"
                it < 0 -> "${(-it).toPersianDigits()} امتیاز از دست دادی"
                else -> "امتیازت ثابت موند"
            }
            "$delta  ·  مجموع ${ui.data.score.elo.toPersianDigits()}"
        } ?: "بازی دوستانه امتیاز نداره"
        Detail("$reason\n$points")
        if (result.canReplay) {
            KButton(when {
                result.asked -> "منتظر پاسخ حریف…"
                result.invited -> "قبول بازی دوستانه"
                else -> "دوباره بازی کنیم · دوستانه"
            }, { send(DoozRequest.Again(match.id)) }, enabled = ui.ready && !result.asked, accent = brandAccent)
        }
        KButton("برگشت به لابی", back, style = KButtonStyle.Glass, accent = brandAccent)
    }
}

@Composable
private fun Player(modifier: Modifier, name: String, mark: DoozMark) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (mark == DoozMark.X) "×" else "○", color = markColor(mark), fontSize = 30.sp,
            fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium)
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Ranking(table: DoozTable, ready: Boolean, send: (DoozRequest) -> Unit) {
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(false, true).forEach { lifetime ->
                KButton(if (lifetime) "همیشگی" else "این فصل", { send(DoozRequest.Ranks(lifetime)) },
                    Modifier.weight(1f), style = if (table.lifetime == lifetime) KButtonStyle.Primary else KButtonStyle.Glass,
                    enabled = ready, accent = brandAccent)
            }
        }
        table.mine?.let { mine ->
            val summary = mine.position?.let { place ->
                val percent = ceil(place * 100.0 / table.qualified.coerceAtLeast(1)).toInt()
                "رتبهٔ ${place.toPersianDigits()}  ·  جزو ${percent.toPersianDigits()}٪ برتر"
            } ?: "${(10 - mine.score.games).coerceAtLeast(0).toPersianDigits()} بازی دیگه تا ورود به جدول"
            Detail("امتیاز تو  ${mine.score.elo.toPersianDigits()}\n$summary")
        }
        if (table.rows.isEmpty()) {
            Heading(Icons.Default.EmojiEvents, "هنوز کسی توی جدول نیست")
            Detail("با ۱۰ بازی رتبه‌دار وارد جدول می‌شی.")
        } else {
            Detail("تا ۱۰۰ بازیکن برتر  ·  حداقل ۱۰ بازی رتبه‌دار")
            table.rows.forEach { row ->
                val color = MaterialTheme.colorScheme.onSurface
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(row.position?.toPersianDigits().orEmpty(), Modifier.width(32.dp), color = color)
                    Text(row.name + if (row.self) " (تو)" else "", Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = color)
                    Text(row.score.elo.toPersianDigits(), fontWeight = FontWeight.Black, color = color)
                }
            }
        }
    }
}
