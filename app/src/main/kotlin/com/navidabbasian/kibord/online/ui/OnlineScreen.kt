package com.navidabbasian.kibord.online.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import com.navidabbasian.kibord.protocol.GameKind
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.online.AccountAction
import com.navidabbasian.kibord.online.AccountState
import com.navidabbasian.kibord.online.AccountViewModel
import com.navidabbasian.kibord.protocol.UserDto

@Composable
fun OnlineScreen(onHome: () -> Unit, arenaOpen: Boolean, onArena: (Boolean) -> Unit) {
    val application = LocalContext.current.applicationContext as Application
    val account = viewModel<AccountViewModel> { AccountViewModel(application) }
    AvatarScope(account) { OnlineContent(account,onHome,arenaOpen,onArena) }
}

@Composable
private fun OnlineContent(account: AccountViewModel,onHome: () -> Unit, arenaOpen: Boolean, onArena: (Boolean) -> Unit) {
    val state by account.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.SideEffect {
        com.navidabbasian.kibord.core.content.CustomContentStore.activeOwner=state.user?.takeUnless { it.isGuest }?.id
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!arenaOpen && (state.user != null || state.retryRestore)) account.restore()
    }
    val player = state.user
    var managing by rememberSaveable(player?.id) { mutableStateOf(false) }
    if (arenaOpen && player != null) {
        ArenaScreen(player,account,manage={ managing=true; onArena(false) },exit=onHome)
        return
    }
    LaunchedEffect(arenaOpen, state.busy, player, managing) {
        if (state.busy==null && !state.retryRestore) {
            if (player!=null && !managing && !arenaOpen) onArena(true)
            if (player==null && arenaOpen) onArena(false)
        }
    }
    AccountContent(
        state, onLogin = account::login, onRegister = account::register, onCheck = account::checkUsername,
        onGuest = account::guest, onLogout = account::logout, onRetry = account::restore,
        onEdit = account::clearError, onHome = onHome, onArena = { managing=false; onArena(true) },recoveryAccount=account,
    )
}

@Composable
internal fun AccountContent(
    state: AccountState,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onCheck: (String) -> Unit,
    onGuest: () -> Unit,
    onLogout: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onHome: () -> Unit,
    onArena: () -> Unit = {},
    recoveryAccount:AccountViewModel?=null,
) {
    val user = state.user
    var switchGuest by remember(user?.id) { mutableStateOf(false) }
    val form = user == null || switchGuest
    LobbyTheme {
        val colors = MaterialTheme.colorScheme
        val accent = colors.primary
        val scroll = rememberScrollState()
        LaunchedEffect(user?.id, form) { scroll.scrollTo(0) }
        BackHandler(enabled = switchGuest) { switchGuest = false; onEdit() }

        Column(
            modifier = Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(scroll).padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 106.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .background(colors.surface,kiShape(30.dp)).padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (form) {
                        Box(Modifier.size(75.dp,54.dp)) {
                            GameArt(GameKind.BACKGAMMON,Modifier.align(Alignment.CenterStart).size(48.dp,46.dp).rotate(12f).clip(kiShape(15.dp)))
                            GameArt(GameKind.LUDO,Modifier.align(Alignment.CenterEnd).size(46.dp,44.dp).rotate(-10f).clip(kiShape(15.dp)))
                        }
                    } else Icon(if (user?.isGuest==true) Icons.Default.PersonOutline else Icons.Default.AccountCircle,
                        null,tint=accent,modifier=Modifier.size(46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                form -> "کی بُرد؟ آنلاین"
                                user?.isGuest == true -> "حساب مهمان"
                                else -> "حساب من"
                            },
                            color = colors.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Black,
                        )
                        Text(
                            when {
                                state.retryRestore -> "ارتباط با سرور قطع شده"
                                state.busy == AccountAction.RESTORE -> "در حال بررسی حساب…"
                                form -> "حریف پیدا کن یا با دوستات بازی کن"
                                else -> "با موفقیت وارد شدی"
                            },
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                }

                when {
                    state.busy == AccountAction.RESTORE || state.busy == AccountAction.LOGOUT ->
                        CircularProgressIndicator(color = accent)
                    state.retryRestore -> {
                        ErrorNotice(state.error)
                        Action("تلاش دوباره",primary=true,click=onRetry)
                        LogoutButton(user, onLogout)
                    }
                    user != null && !switchGuest -> {
                        Profile(user, state, onHome, onLogout, onArena, onSwitch = { onEdit(); switchGuest = true })
                    }
                    else -> AccountForm(
                        state, onLogin, onRegister, onCheck, onGuest, onEdit,
                        onCancelSwitch = if (switchGuest) ({ switchGuest = false; onEdit() }) else null
                    )
                }
                if(recoveryAccount!=null && state.busy==null && (form || user?.isGuest==false))
                    RecoveryControl(recoveryAccount,!form)
            }
        }
    }
}

@Composable
private fun AccountForm(
    state: AccountState,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onCheck: (String) -> Unit,
    onGuest: () -> Unit,
    onEdit: () -> Unit,
    onCancelSwitch: (() -> Unit)?,
) {
    val busy = state.busy != null
    var register by remember { mutableStateOf(onCancelSwitch != null) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember(register) { mutableStateOf("") }
    var reveal by remember(register) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        reveal = false
        if (!busy) {
            if (register) onRegister(username, password, displayName) else onLogin(username, password)
        }
    }
    val colors = MaterialTheme.colorScheme
    val latinStyle = MaterialTheme.typography.titleMedium.copy(
        color = colors.onSurface, textDirection = TextDirection.Ltr, textAlign = TextAlign.Left,
    )
    Row(Modifier.fillMaxWidth().background(colors.background,kiShape(20.dp)).padding(4.dp)) {
        listOf("ورود","ثبت‌نام").forEachIndexed { index,title ->
            val selected = register == (index==1)
            Text(title,Modifier.weight(1f).clip(kiShape(17.dp))
                .background(if(selected) colors.primary else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(enabled=!busy) { register=index==1; onEdit() }.padding(vertical=9.dp),
                color=if(selected) colors.onPrimary else colors.onSurfaceVariant,textAlign=TextAlign.Center,
                fontWeight=FontWeight.Bold)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (register) {
            OutlinedTextField(
                displayName, { if (!busy) { displayName = it; onEdit() } },
                label = { Text("نام نمایشی (اختیاری)") },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "نام نمایشی" }, enabled = !busy, singleLine = true, shape = kiShape(17.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
        }
        OutlinedTextField(
            username, { if (!busy) { username = it; onEdit() } }, label = { Text("نام کاربری") },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "نام کاربری" }, enabled = !busy, singleLine = true, shape = kiShape(17.dp),
            textStyle = latinStyle,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next
            ),
            trailingIcon = if (!register) null else ({
                TextButton(enabled = !busy, onClick = { focus.clearFocus(); onCheck(username) }) {
                    Text("بررسی", color = colors.onSurface)
                }
            }),
        )
        if (register) {
            Help(when {
                state.busy == AccountAction.CHECK_NAME -> "دارم نام کاربری رو بررسی می‌کنم…"
                state.availableName == username.trim().lowercase() -> "این نام کاربری آزاده."
                else -> "۳ تا ۲۴ نویسه از حروف انگلیسی، رقم یا زیرخط"
            })
        }
        OutlinedTextField(
            password, { if (!busy) { password = it; onEdit() } },
            label = { Text(if (register) "رمز عبور (حداقل ۶ نویسه)" else "رمز عبور") },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "رمز عبور" }, enabled = !busy, singleLine = true, shape = kiShape(17.dp),
            textStyle = latinStyle,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { reveal = !reveal }, enabled = !busy) {
                    Icon(
                        if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        if (reveal) "پنهان کردن رمز" else "نمایش رمز", tint = colors.onSurfaceVariant,
                    )
                }
            }
        )
    }
    ErrorNotice(state.error)
    if (onCancelSwitch != null) Help(if (register) "با ثبت‌نام، آمار بازی‌های مهمان به حساب جدید منتقل می‌شه." else "با ورود به حساب قبلی، دسترسی به این مهمان از دست می‌ره.")
    if (register) Help("اطلاعات شخصی‌ات رو توی نام نمایشی نذار.")
    AccountPrivacy()
    Action(
        label = when (state.busy) {
            AccountAction.LOGIN -> "در حال ورود…"
            AccountAction.REGISTER -> "در حال ساخت حساب…"
            else -> if (register) "ساخت حساب" else "ورود به حساب"
        },
        click = submit, enabled = !busy, primary=true,
    )
    if (onCancelSwitch == null) {
        Action(
            if (state.busy == AccountAction.GUEST) "در حال ورود…" else "ورود به‌عنوان مهمان",
            click={ focus.clearFocus(); onGuest() }, enabled = !busy,
        )
        Help("مهمان بدون رتبه و سکه است. بعد از خروج نمی‌تونی به همون مهمان برگردی.")
    } else {
        Action("برگشت به مهمان", click=onCancelSwitch, enabled = !busy)
    }
}

@Composable
private fun AccountPrivacy() {
    var show by remember { mutableStateOf(false) }
    TextButton(onClick = { show = true }) {
        Text("قوانین و حریم خصوصی", color = MaterialTheme.colorScheme.onSurface)
    }
    if (show) {
        AlertDialog(
            onDismissRequest = { show = false },
            shape = kiShape(24.dp),
            title = { Text("قوانین و حریم خصوصی") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("اسم محترمانه انتخاب کن. نام نمایشی برای بازیکن‌های دیگه قابل دیدنه. شماره یا اطلاعات شخصی رو توی اسم ننویس.")
                    Text("برای ورود، اطلاعات حساب از راه اتصال امن به سرور کی بُرد؟ می‌ره. سرور نام کاربری، نام نمایشی، زمان ورود و نسخهٔ هش‌شدهٔ رمز رو نگه می‌داره. رمز روی گوشی ذخیره نمی‌شه.")
                    Text("عکس پروفایل اختیاریه و بقیهٔ بازیکن‌ها می‌بیننش. فقط برش کوچک‌شدهٔ عکس به سرور می‌ره. از «حساب من» می‌تونی عوضش کنی یا حذفش کنی.")
                    Text("برای مهمان یک شناسه و نام تصادفی روی سرور ساخته می‌شه. اگه از حساب مهمان خارج بشی، راهی برای ورود دوباره به همون حساب نداری.")
                    Text("نام کاربری، نام نمایشی و حضور برای هم‌بازی‌ها و دوستان دیده می‌شن. آمار، امتیاز، سکه، دوستی و گزارش‌ها روی سرور ذخیره می‌شن. توی سرنخ و پاسخ‌ها اطلاعات شخصی ننویس.")
                    Text("برای حذف حساب و داده‌های شخصی از بازی‌های آنلاین وارد کارنامه شو و حذف دائمی رو انتخاب کن.")
                    Text("خروج، دسترسی روی این گوشی رو پاک می‌کنه. حساب روی سرور باقی می‌مونه. برای بازی‌های محلی حساب لازم نیست.")
                }
            },
            confirmButton = { TextButton(onClick = { show = false }) { Text("فهمیدم") } },
        )
    }
}

@Composable
private fun Profile(user: UserDto, state: AccountState, onHome: () -> Unit, onLogout: () -> Unit, onArena: () -> Unit, onSwitch: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.background,kiShape(18.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProfilePortrait(user.avatar)
        Text(user.displayName, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
        if (!user.isGuest) {
            Text("@" + user.username, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Help(if (user.isGuest) "تمرینی، بدون رتبه و سکه" else "حساب بازیکن")
    }
    ErrorNotice(state.error)
    if (state.temporary) Help("ورود فقط تا بسته شدن برنامه روی این دستگاه باقی می‌مونه.")
    Action("انتخاب بازی",primary=true,click=onArena)
    if (user.isGuest) Action("ورود یا ساخت حساب",click=onSwitch)
    Action("برگشت به خانه",click=onHome)
    LogoutButton(user, onLogout)
}

@Composable
private fun LogoutButton(user: UserDto?, onLogout: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }) { Text("خروج از حساب", color = MaterialTheme.colorScheme.onSurface) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            shape = kiShape(24.dp),
            title = { Text("از حساب خارج می‌شی؟") },
            text = { Text(if (user?.isGuest != false) "حساب مهمان بعد از خروج قابل بازیابی نیست." else "برای برگشت باید دوباره وارد بشی.") },
            confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("خروج") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("انصراف") } },
        )
    }
}

@Composable
private fun Help(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ErrorNotice(error: String?) {
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
