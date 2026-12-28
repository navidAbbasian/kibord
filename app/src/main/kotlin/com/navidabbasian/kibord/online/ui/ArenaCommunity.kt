package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.protocol.*
import kotlin.math.ceil
import com.navidabbasian.kibord.core.cards.*

@Composable
internal fun Career(user: UserDto,data: ArenaState,ready: Boolean,send: (Command)->Unit) {
    var deleting by remember { mutableStateOf(false) }
    val wallet = data.wallet
    ArenaPanel {
        ProfilePortrait(user.avatar)
        Caption(wallet.wearing+" "+user.displayName,true)
        Caption("${wallet.played.toPersianDigits()} بازی · ${wallet.won.toPersianDigits()} برد")
        Caption("سطح ${(wallet.xp/100+1).toPersianDigits()} · ${wallet.xp.toPersianDigits()} تجربه",true)
        LinearProgressIndicator(progress={wallet.xp%100/100f},modifier=Modifier.fillMaxWidth(),color=brandAccent)
        Caption("هفت روز اخیر · ${wallet.weeklyPlayed.toPersianDigits()} بازی انسانی · ${wallet.weeklyWins.toPersianDigits()} برد")
        Caption(if(wallet.weeklyWins>=3) "چالش سه برد کامل شد" else "تا سه برد هفتگی · ${(3-wallet.weeklyWins).toPersianDigits()} برد دیگه")
        wallet.highlights.forEach { Caption(it.toPersianDigits()) }
        if (wallet.won>0) Caption(if (wallet.won>=10) "🏅 ده برد" else "🌟 اولین برد")
        if (wallet.streak>=3) Caption("🔥 سه روز پیاپی")
        data.ratings.forEach { (kind,r) ->
            Small("${kind.title} · ${r.elo.toPersianDigits()} امتیاز · ${r.games.toPersianDigits()} بازی",ready) {
                send(Command(Op.RANK,kind))
            }
        }
        if (user.isGuest) Caption("برای گرفتن امتیاز و سکه از صفحهٔ حساب ثبت‌نام کن.")
    }
    TextButton(onClick={deleting=true}) { Text("حذف حساب و داده‌ها",color=MaterialTheme.colorScheme.error) }
    if (deleting) {
        var password by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest={deleting=false},shape=kiShape(20.dp),
            title={Text("حساب برای همیشه حذف بشه؟")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("حساب، آمار شخصی، دوستان، موجودی و آیتم‌ها از دست می‌رن. این کار قابل برگشت نیست.")
                    if (!user.isGuest) OutlinedTextField(password,{password=it},label={Text("رمز حساب")},
                        singleLine=true,visualTransformation=PasswordVisualTransformation(),
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                }
            },
            dismissButton={TextButton(onClick={deleting=false}) { Text("انصراف") }},
            confirmButton={
                TextButton(enabled=ready && (user.isGuest || password.isNotEmpty()),onClick={
                    send(Command(Op.DELETE,value=password))
                    password=""
                    deleting=false
                }) { Text("حذف دائمی",color=MaterialTheme.colorScheme.error) }
            })
    }
}

@Composable
internal fun Shop(wallet: Wallet,ready: Boolean,send: (Command)->Unit) {
    var purchase by remember { mutableStateOf<Pair<String,String>?>(null) }
    purchase?.let { (item,label) ->
        val price=ArenaWire.frames[item] ?: ArenaWire.skins.getValue(item)
        AlertDialog(onDismissRequest={purchase=null},title={Text("خرید و استفاده")},
            text={Text("$label · ${price.toPersianDigits()} سکه‏\nموجودی بعد از خرید · ${(wallet.coins-price).toPersianDigits()} سکه")},
            confirmButton={TextButton(enabled=ready && item !in wallet.items && wallet.coins>=price,onClick={
                purchase=null
                send(Command(Op.BUY,value=item))
            }){Text("خرید")}},dismissButton={TextButton(onClick={purchase=null}){Text("لغو")}})
    }
    ArenaPanel {
        Caption("جایزهٔ روزانه",true)
        Caption("${wallet.streak.toPersianDigits()} روز پیاپی · هر سه روز ۵۰ سکهٔ اضافه")
        Action(if (wallet.claimed) "جایزه رو گرفتی" else "دریافت ۲۰ سکه",ready && !wallet.claimed,true) {
            send(Command(Op.DAILY))
        }
    }
    ArenaPanel {
        Caption("مأموریت‌های امروز",true)
        for (m in wallet.missions) {
            val total = m.done.coerceAtMost(m.goal)
            Caption("${m.title}  ·  ${total.toPersianDigits()} از ${m.goal.toPersianDigits()}  ·  ${m.reward.toPersianDigits()} سکه")
            LinearProgressIndicator(progress={total.toFloat()/m.goal},modifier=Modifier.fillMaxWidth(),color=brandAccent)
        }
        Caption("جایزه‌ها خودکار ثبت می‌شن. سقف روزانهٔ بازی انسانی ۱۵۰ و تمرین با ربات ۵ سکه است.")
    }
    ArenaPanel {
        Caption("نشان کنار نام",true)
        Caption("این نشان فقط ظاهر اسم تو روی میز رو عوض می‌کنه.")
        if ("🏆" in wallet.items) {
            Small("🏆 نشان صد نفر برتر فصل",ready) {
                send(Command(Op.WEAR,value=if (wallet.wearing=="🏆") "" else "🏆"))
            }
        }
        val labels=mapOf("rareNova" to "آواتار اژدها","clapFire" to "واکنش آتش","decoStar" to "برچسب تشویق","winxGold" to "جلوهٔ پیروزی","trimAmber" to "کهربا • صفحه، مهره، تاس، قاب و دوز","trimIce" to "یخی • صفحه، مهره، تاس، قاب و دوز","feltSpring" to "میز نوروز","backSpring" to "پشت کارت نوروز","feltYalda" to "میز یلدا","backYalda" to "پشت کارت یلدا","feltRuby" to "میز یاقوت","feltIris" to "میز زنبق","backRuby" to "پشت کارت یاقوت","backIris" to "پشت کارت زنبق")
        (ArenaWire.frames + ArenaWire.skins).forEach { (item,price) ->
            if(item=="feltRuby") Caption("طرح میز و پشت کارت در نوبت تو برای همه دیده می‌شه",true)
            val owned = item in wallet.items
            val active = item in listOf(wallet.wearing,wallet.felt,wallet.back,wallet.trim,wallet.rare,wallet.clap,wallet.deco,wallet.winx)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                if(item in ArenaWire.extras) Text(ArenaWire.extras.getValue(item),modifier=Modifier.weight(.7f)) else if(item.startsWith("trim")) androidx.compose.foundation.Canvas(Modifier.size(48.dp)) {
                    drawCircle(requireNotNull(trimTone(item)),size.width*.35f)
                } else if(item in labels)CompositionLocalProvider(
                    LocalFeltSkin provides (item.takeIf { it.startsWith("felt") } ?: wallet.felt),
                    LocalBackSkin provides (item.takeIf { it.startsWith("back") } ?: wallet.back)
                ){
                    Box(Modifier.size(72.dp,60.dp),contentAlignment=Alignment.Center){
                        FeltBoard(false,Modifier.fillMaxSize())
                        DeskBack(24.dp)
                    }
                }
                Text(labels[item] ?: item,Modifier.weight(1f),style=if(item in labels) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.headlineMedium)
                Small(when {
                    active -> "برداشتن"
                    owned -> "انتخاب"
                    else -> "خرید و استفاده · ${price.toPersianDigits()} سکه"
                },ready && (owned || wallet.coins>=price)) {
                    if(!owned) purchase=item to (labels[item] ?: item)
                    else send(Command(Op.WEAR,value=if(active) ArenaWire.slot(item).takeUnless { it=="badge" }.orEmpty() else item))
                }
            }
        }
    }
}

@Composable
internal fun People(data: ArenaState,ready: Boolean,send: (Command)->Unit) {
    val people = data.contacts
    if(data.watching.isNotEmpty())ArenaPanel {
        data.watching.forEach { Caption(it,true) }
        Small("خروج از تماشا",ready){send(Command(Op.WATCH))}
    }else data.watchable.forEach { name ->
        Small("تماشای میز • $name",ready){send(Command(Op.WATCH,target=name))}
    }
    ArenaPanel {
        Small(if(people.hidden)"نمایش وضعیت آنلاین" else "مخفی کردن وضعیت آنلاین",ready){
            send(Command(Op.PRIVACY,value=if(people.hidden)"show" else "hide"))
        }
        if(people.recent.isNotEmpty())Caption("هم‌بازی‌های اخیر",true)
        people.recent.forEach { p -> Small(p.frame+p.name,ready){send(Command(Op.SEARCH,target=p.username))} }
    }
    if(data.cup.isNotEmpty() || data.cupOptions.isNotEmpty())ArenaPanel {
        if(data.cup.isEmpty())Caption("جام آنلاین • ۳، ۷ یا ۱۵ دوست آماده را به جمع ثابت اضافه کن")
        data.cup.forEach { Caption(it) }
        data.cupOptions.forEach { (key,title) -> Small(title,ready) { send(Command(Op.CUP,value=key)) } }
    }
    var search by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Person?>(null) }
    ArenaPanel {
        OutlinedTextField(search,{search=it.take(24)},singleLine=true,label={Text("نام کاربری دوستت")},
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii),
            modifier=Modifier.fillMaxWidth(),shape=kiShape(16.dp))
        Action("جست‌وجو",ready && search.trim().length>=3,true) { send(Command(Op.SEARCH,target=search)) }
        data.found?.let { p ->
            AvatarCaption(p.avatar,"${p.frame}${p.name} · ${p.username}",true)
            if (people.friends.none { it.username==p.username } && p.username !in people.outgoing &&
                people.requests.none { it.username==p.username })
                Small("درخواست دوستی",ready) { send(Command(Op.FRIEND,target=p.username)) }
            Small("گزارش یا مسدود کردن") { selected=p }
        }
    }
    if (people.requests.isNotEmpty()) ArenaPanel {
        Caption("درخواست‌های دوستی",true)
        people.requests.forEach { p ->
            AvatarCaption(p.avatar,"${p.frame}${p.name} · ${p.username}",false)
            Wrap {
                Small("قبول",ready) { send(Command(Op.ACCEPT,target=p.username)) }
                Small("رد",ready) { send(Command(Op.REMOVE,target=p.username)) }
                Small("گزارش") { selected=p }
            }
        }
    }
    ArenaPanel {
        Caption("دوستان من",true)
        if (people.friends.isEmpty()) Caption("دوستت رو با نام کاربری پیدا کن. وقتی دوست شدید از اتاق خصوصی دعوتش کن.")
        else Caption("از «با دوست‌ها بازی کن» یه میز بساز و از همون‌جا دعوت بفرست.")
        people.friends.forEach { p ->
            AvatarCaption(p.avatar,"${p.frame}${p.name} · ${p.username} · ${p.status}",true)
            if (p.duelWins+p.duelLosses>0) Caption("رودررو در دوز و تخته · ${p.duelWins.toPersianDigits()} برد · ${p.duelLosses.toPersianDigits()} باخت")
            Wrap {
                Small(if(p.grouped)"حذف از جمع ثابت" else "افزودن به جمع ثابت",ready) {
                    send(Command(Op.GROUP,target=p.username,value=if(p.grouped)"remove" else "add"))
                }
                Small("حذف از دوستان",ready) {send(Command(Op.REMOVE,target=p.username))}
                Small("گزارش یا مسدود کردن") {selected=p}
            }
        }
        people.outgoing.forEach { name ->
            Small("لغو درخواست · $name",ready) {send(Command(Op.REMOVE,target=name))}
        }
        people.blocked.forEach { p ->
            Small("رفع مسدودی · ${p.name}",ready) {send(Command(Op.UNBLOCK,target=p.username))}
        }
    }
    selected?.let { SafetyMenu(it,"",send) { selected=null } }
}

@Composable
internal fun SafetyMenu(person: Person,matchId: String,send:(Command)->Unit,close:()->Unit) {
    AlertDialog(onDismissRequest=close,shape=kiShape(20.dp),title={Text("گزارش ${person.name}")},
        text={
            Column {
                ArenaWire.reasons.forEach { reason ->
                    TextButton(onClick={
                        send(Command(Op.REPORT,id=matchId,value=reason,target=person.username))
                        close()
                    }) {Text(reason)}
                }
            }
        },confirmButton={
            TextButton(onClick={send(Command(Op.BLOCK,target=person.username)); close()}) {Text("مسدود کردن")}
        },dismissButton={TextButton(onClick=close) {Text("انصراف")}})
}

@Composable
internal fun ArenaRank(rank: Standings,ready: Boolean,send: (Command)->Unit) {
    val table = rank.table
    fun load(lifetime: Boolean=rank.lifetime,friends: Boolean=rank.friends) {
        send(Command(Op.RANK,rank.game,lifetime=lifetime,friends=friends,overall=rank.overall))
    }
    ArenaPanel {
        Wrap {
            FilterChip(!rank.lifetime,{load(false)},{Text("این فصل")},enabled=ready)
            FilterChip(rank.lifetime,{load(true)},{Text("همیشگی")},enabled=ready)
            if (table.mine!=null) FilterChip(rank.friends,{load(friends=!rank.friends)},{Text("دوستان")},enabled=ready)
        }
        table.mine?.let { mine ->
            AvatarCaption(mine.avatar,"${mine.name} · امتیاز تو  ${mine.score.elo.toPersianDigits()}",true)
            val place=mine.position
            if (place!=null) {
                val percent=ceil(100.0*place/table.qualified.coerceAtLeast(1)).toInt()
                Caption("رتبهٔ ${place.toPersianDigits()}  ·  جزو ${percent.toPersianDigits()}٪ برتر")
            } else Caption("${(10-mine.score.games).coerceAtLeast(0).toPersianDigits()} بازی تا ورود به جدول")
        }
        if (table.rows.isEmpty()) Caption("هنوز کسی توی جدول نیست. برای ورود باید ۱۰ بازی رتبه‌دار انجام بدی.")
        table.rows.forEach { row ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Caption(row.position?.toPersianDigits().orEmpty(),Modifier.width(38.dp),true)
                PlayerAvatar(row.avatar,Modifier.size(30.dp))
                Text(row.name + if(row.self) " (تو)" else "",Modifier.weight(1f),maxLines=1,
                    overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurface)
                Caption(row.score.elo.toPersianDigits(),true)
            }
        }
    }
}
