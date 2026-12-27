package com.navidabbasian.kibord.hub

import androidx.core.content.edit
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.content.ContentBank
import com.navidabbasian.kibord.core.content.CustomContentStore
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.online.AccountViewModel
import com.navidabbasian.kibord.protocol.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.*

internal val Bank.info get() = playCatalog.first { it.id==game }
private val Bank.tiers get() = when(this) {
    Bank.GANDEGOO -> listOf(20,40,60)
    Bank.SEDA -> listOf(2,4,6)
    Bank.DOR -> listOf(1,2,3)
    else -> emptyList()
}

@Composable
internal fun ContentStudioSection(account: AccountViewModel, connected: Boolean) {
    val context = LocalContext.current
    val identity by account.state.collectAsState()
    val owner=identity.user?.takeUnless { it.isGuest }?.id
    androidx.compose.runtime.key(owner) { BankEditorScope(account,connected,owner) }
}

@Composable
private fun BankEditorScope(account:AccountViewModel,connected:Boolean,owner:String?) {
    val context=LocalContext.current
    val store=remember(owner){CustomContentStore(context,owner)}
    var selected by rememberSaveable { mutableStateOf<Bank?>(null) }
    var all by remember { mutableStateOf<Map<Bank,List<BankItem>>>(emptyMap()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        all = withContext(Dispatchers.IO) {
            store.importDorWords()
            Bank.entries.associateWith(store::items)
        }
    }
    val bank = selected
    BackHandler(bank!=null) { selected=null; status="" }
    if (bank == null) {
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {
                Text("بانک بازی‌ها",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text("بازی رو انتخاب کن و محتوای خودت رو بساز. بدون اینترنت هم می‌تونی بازی کنی.",
                    style=MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick={
                    busy=true
                    scope.launch {
                        try {
                            status=if(ContentBank.refreshNow(context)) "بانک بازی‌ها به‌روزه."
                                else "به‌روزرسانی کامل نشد. محتوای قبلی در دسترسه."
                        } finally { busy=false }
                    }
                },enabled=!busy) {
                    Icon(Icons.Default.Refresh,null)
                    Text(if(busy) " در حال بررسی…" else " به‌روزرسانی بانک عمومی")
                }
                if (status.isNotEmpty()) Text(status)
            }
            items(Bank.entries.chunked(2)) { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    for (game in pair) Box(Modifier.weight(1f).height(112.dp).clip(kiShape(17.dp))
                        .clickable(enabled=all.isNotEmpty()) { status=""; selected=game }) {
                        Image(painterResource(game.info.banner),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(.93f))))
                            .padding(10.dp),verticalArrangement=Arrangement.Bottom) {
                            Text(game.info.title,color=Color.White,fontWeight=FontWeight.Bold)
                            val count=all[game].orEmpty().size
                            Text(if(count>0) count.toPersianDigits()+" مورد شخصی" else "+ افزودن "+game.prompt,
                                color=Color.White,style=MaterialTheme.typography.labelMedium)
                        }
                    }
                    if(pair.size==1) Spacer(Modifier.weight(1f))
                }
            }
        }
        return
    }

    val mine=all[bank].orEmpty()
    val versions=remember { context.getSharedPreferences("privateBanks",0) }
    var syncing by remember(bank,owner) { mutableStateOf<Boolean?>(null) }
    val stock by produceState<Map<String,String>?>(null,bank) {
        value=withContext(Dispatchers.IO) {
            if(bank.grouped) bank.categories(ContentBank.official(context,bank.file)) else emptyMap()
        }
    }
    val groups=remember(stock,mine) { mine.filter { it.title.isNotBlank() }.associate { it.group to it.title } + stock.orEmpty() }
    var editing by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<List<BankItem>>(emptyList()) }
    var sending by remember { mutableStateOf<List<BankItem>>(emptyList()) }
    fun save(items: List<BankItem>) {
        store.save(bank,items)
        all=all+(bank to items)
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(bank.info.title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            TextButton(onClick={ selected=null; status="" }) { Text("همهٔ بازی‌ها") }
        }
        Text("محتوای من · "+mine.size.toPersianDigits(),fontWeight=FontWeight.Bold)
        Text("ذخیره روی همین گوشی برای بازی‌های بعدی. فقط مواردی که خودت پیشنهاد بدی برای بررسی فرستاده می‌شن.",
            style=MaterialTheme.typography.bodySmall)
        if(owner!=null) Row {
            TextButton(enabled=!busy,onClick={syncing=true}) { Text("ذخیره روی حساب") }
            TextButton(enabled=!busy,onClick={syncing=false}) { Text("دریافت از حساب") }
        }
        if(owner!=null) syncing?.let { upload ->
            AlertDialog(onDismissRequest={ syncing=null },title={Text(if(upload) "ذخیره روی حساب" else "دریافت از حساب")},
                text={Text(if(upload) "تغییرات این گوشی با نسخهٔ حساب ادغام بشه؟"
                    else "نسخهٔ حساب جایگزین موارد این گوشی بشه؟")},
                dismissButton={TextButton(onClick={syncing=null}){Text("لغو")}},
                confirmButton={TextButton(onClick={
                    syncing=null
                    busy=true
                    scope.launch {
                        try {
                            val key=owner+"."+bank.game
                            val base=if(upload) Json.decodeFromString<List<BankItem>>(versions.getString("$key.base","[]") ?: "[]") else null
                            val result=account.personalBank(owner,PersonalBank(bank.game,if(base!=null && !versions.contains("$key.base"))0 else versions.getInt(key,0),if(upload) mine else null,base))
                            if(result.revision==0) status="هنوز روی حساب ذخیره‌ای نداری."
                            else {
                                save(requireNotNull(result.items))
                                versions.edit { putInt(key,result.revision).putString("$key.base",Json.encodeToString(result.items)) }
                                status=if(upload) "روی حساب ذخیره شد." else "نسخهٔ حساب دریافت شد."
                            }
                        } catch(e:CancellationException){ throw e }
                        catch(e:IllegalStateException){status="وضعیت حساب یا نسخهٔ بانک تغییر کرده. نسخهٔ حساب رو بررسی کن."}
                        catch(_:Exception){status="انتقال انجام نشد. اتصال و محتوای بانک رو بررسی کن."}
                        finally { busy=false }
                    }
                }){Text("تأیید")}})
        }
        Button(onClick={ editing=-1 },enabled=!busy && stock!=null,modifier=Modifier.fillMaxWidth()) {
            Text("افزودن "+bank.prompt)
        }
        if(status.isNotBlank()) Text(status,modifier=Modifier.padding(vertical=6.dp))
        if(mine.isEmpty()) Text("هنوز چیزی برای این بازی نساختی.",Modifier.padding(vertical=18.dp))
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=20.dp)) {
            items(mine.size) { i ->
                val item=mine[i]
                Card(Modifier.fillMaxWidth(),shape=kiShape(16.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        if(bank.grouped) Text(listOfNotNull(groups[item.group],item.level.takeIf { it>0 }?.toPersianDigits())
                            .joinToString(" · "),style=MaterialTheme.typography.labelMedium)
                        Text(item.text,fontWeight=FontWeight.Bold)
                        if(item.extra.isNotEmpty()) Text(item.extra.joinToString("، "))
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            TextButton(enabled=!busy,onClick={
                                if (!connected) status="برای ارسال پیشنهاد اول وارد حساب یا حالت مهمان شو."
                                else sending=if(item.title.isNotEmpty()) mine.filter { it.group==item.group } else listOf(item)
                            }) { Text(if(item.title.isNotEmpty()) "پیشنهاد دسته" else "پیشنهاد به بانک") }
                            Spacer(Modifier.weight(1f))
                            IconButton(enabled=!busy,onClick={ editing=i }) { Icon(Icons.Default.Edit,"ویرایش") }
                            IconButton(enabled=!busy,onClick={
                                val group=mine.filter { it.group==item.group }
                                deleting=if(bank==Bank.GANDEGOO && item.title.isNotBlank() && group.count { it.level==item.level }==1)
                                    group else listOf(item)
                            }) { Icon(Icons.Default.Delete,"حذف") }
                        }
                    }
                }
            }
        }
    }
    editing?.let { index ->
        BankEditor(bank,groups,mine,index,{ editing=null }) { entries ->
            save(if(index<0) entries+mine else mine.toMutableList().apply { set(index,entries.single()) })
            status=entries.size.toPersianDigits()+" مورد ذخیره شد."
            editing=null
        }
    }
    if(deleting.isNotEmpty()) AlertDialog(onDismissRequest={deleting=emptyList()},
        title={Text(if(deleting.size==1) "این مورد حذف بشه؟" else "کل دسته حذف بشه؟")},
        text={Text(if(deleting.size==1) deleting.first().text else "این دسته به هر سه سطح نیاز داره. با حذف این سؤال، همهٔ "+deleting.size.toPersianDigits()+" سؤال دسته حذف می‌شن.")},
        confirmButton={TextButton(onClick={save(mine-deleting.toSet());deleting=emptyList();status=""}) { Text("حذف") }},
        dismissButton={TextButton(onClick={deleting=emptyList()}) { Text("لغو") }})
    if(sending.isNotEmpty()) AlertDialog(onDismissRequest={sending=emptyList()},
        title={Text("پیشنهاد برای بانک عمومی")},
        text={Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("این موارد بعد از تأیید برای همه قابل استفاده می‌شن. اطلاعات خصوصی نفرست.")
            sending.forEach { Text("• "+(listOf(it.text)+it.extra).joinToString("، ")) }
        }},
        confirmButton={TextButton(enabled=sending.size<=100,onClick={
            val proposal=BankProposal(bank.game,sending)
            sending=emptyList()
            busy=true
            status="در حال ارسال…"
            scope.launch {
                try {
                    status=if(account.proposeContent(proposal).status=="duplicate") "قبلاً فرستادی." else "برای بررسی ثبت شد."
                } catch(e: CancellationException) { throw e }
                  catch(_: Exception) { status="ارسال نشد. مورد روی گوشی ذخیره است؛ دوباره امتحان کن." }
                finally { busy=false }
            }
        }) { Text(if (sending.size>100) "حداکثر ۱۰۰ مورد" else "ارسال برای بررسی") }},
        dismissButton={TextButton(onClick={sending=emptyList()}) { Text("لغو") }})
}

@Composable
private fun BankEditor(bank: Bank, groups: Map<String,String>, existing: List<BankItem>, index: Int,
                       close: () -> Unit, save: (List<BankItem>) -> Unit) {
    val old = existing.getOrNull(index)
    var text by rememberSaveable { mutableStateOf(old?.text.orEmpty()) }
    var extra by rememberSaveable { mutableStateOf(old?.extra?.joinToString("، ").orEmpty()) }
    var group by rememberSaveable { mutableStateOf(old?.group ?: groups.keys.firstOrNull().orEmpty()) }
    var newGroup by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf("") }
    var q40 by rememberSaveable { mutableStateOf("") }
    var q60 by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableIntStateOf(old?.level ?: bank.tiers.firstOrNull() ?: 0) }
    var choosing by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val newId = rememberSaveable { "custom-"+java.util.UUID.randomUUID() }
    val personal=existing.firstOrNull { it.group==group }
    val questions=newGroup && bank==Bank.GANDEGOO
    val batch=old==null && !questions && bank!=Bank.TABOO && bank!=Bank.PAIR
    val extraWords=extra.split('،',',','\n').map { it.trim() }.filter { it.isNotEmpty() }
    fun entry(value:String,points:Int) = BankItem(value.trim(),extraWords,points,
        if(newGroup) newId else group, if(newGroup) title.trim() else personal?.title.orEmpty(),
        if(newGroup) icon.trim() else personal?.icon.orEmpty())
    val entries=when {
        questions -> listOf(entry(text,20),entry(q40,40),entry(q60,60))
        batch -> text.lines().flatMap { if(bank==Bank.PROVERB || bank==Bank.GANDEGOO) listOf(it) else it.split('،',',') }
            .filter { it.isNotBlank() }.map { entry(it,level) }
        else -> listOf(entry(text,level))
    }
    val keys=remember(existing,index) { existing.filterIndexed { i,_ -> i!=index }.mapTo(hashSetOf()) { it.key() } }
    val error=when {
        newGroup && title.isBlank() -> "اسم دسته رو بنویس."
        newGroup && groups.values.any { bankKey(it)==bankKey(title) } -> "این دسته رو از فهرست انتخاب کن."
        entries.isEmpty() -> "حداقل یک مورد بنویس."
        entries.size>100 -> "هر بار تا ۱۰۰ مورد اضافه کن."
        entries.any { it.key() in keys } || entries.distinctBy { it.key() }.size!=entries.size -> "مورد تکراری توی فهرست شخصی هست."
        else -> entries.firstNotNullOfOrNull(bank::error)
    }
    AlertDialog(onDismissRequest=close,title={Text(if(old==null) "افزودن "+bank.prompt else "ویرایش")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            @Composable fun field(label:String,value:String,lines:Int=1,change:(String)->Unit) =
                OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},singleLine=lines==1,minLines=lines,maxLines=if(lines==1) 1 else 6)
            if(bank.grouped) {
                if(!newGroup) OutlinedButton(onClick={choosing=true},enabled=old==null,modifier=Modifier.fillMaxWidth()) {
                    Text("دسته · "+groups[group].orEmpty())
                }
                if(old==null && bank!=Bank.SEDA) TextButton(onClick={newGroup=!newGroup}) {
                    Text(if(newGroup) "انتخاب دستهٔ موجود" else "+ ساخت دستهٔ تازه")
                }
                if(newGroup) {
                    field("نام دسته",title) {title=it}
                    field("نماد اختیاری",icon) {icon=it}
                }
            }
            if(bank.tiers.isNotEmpty() && !questions && old==null) {
                Segments(if(bank==Bank.DOR) listOf("آسان","متوسط","سخت")
                    else bank.tiers.map { it.toPersianDigits()+" امتیاز" },bank.tiers.indexOf(level)) { level=bank.tiers[it] }
            }
            if(questions) {
                field("سؤال ۲۰ امتیازی",text) {text=it}
                field("سؤال ۴۰ امتیازی",q40) {q40=it}
                field("سؤال ۶۰ امتیازی",q60) {q60=it}
            } else {
                field(bank.prompt,text,if(batch) 3 else 1) {text=it}
                if(batch) Text("هر مورد در یک خط · "+entries.size.toPersianDigits()+" مورد")
            }
            if(bank==Bank.PAIR) field("کلمهٔ شبیه برای نفوذی",extra) {extra=it}
            if(bank==Bank.TABOO) field("۵ کلمهٔ ممنوعه با ویرگول",extra,2) {extra=it}
            if(text.isNotBlank() && error!=null) Text(error,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={Button(enabled=error==null,onClick={save(entries)}) {Text("ذخیره روی گوشی")}},
        dismissButton={TextButton(onClick=close) { Text("لغو") }})
    if(choosing) AlertDialog(onDismissRequest={choosing=false},title={Text("انتخاب دسته")},
        text={Column {
            OutlinedTextField(search,{search=it},label={Text("جست‌وجو")},singleLine=true)
            LazyColumn(Modifier.heightIn(max=300.dp)) {
                items(groups.filterValues { bankKey(it).contains(bankKey(search)) }.keys.toList()) { id ->
                    Text(groups.getValue(id),Modifier.fillMaxWidth().clickable { group=id;choosing=false;search="" }.padding(14.dp))
                }
            }
        }},confirmButton={TextButton(onClick={choosing=false}) {Text("برگشت")}})
}
