package com.navidabbasian.kibord.hub

import androidx.core.content.edit
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.util.toPersianDigits
import org.json.JSONArray

@Composable
internal fun FriendCup(close:()->Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("friendCup",0) }
    var data by remember { mutableStateOf(prefs.getString("rounds","[]") ?: "[]") }
    val rounds = remember(data) { JSONArray(data) }
    var input by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<String,()->Unit>?>(null) }
    fun store(next:JSONArray) {
        data=next.toString()
        prefs.edit { putString("rounds",data) }
    }
    AlertDialog(onDismissRequest=close,title={Text("جام دوستان")},confirmButton={
        TextButton(onClick=close){ Text("بستن") }
    },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(rounds.length()==0){
                Text("۴، ۸ یا ۱۶ نفر یا تیم رو با ویرگول یا خط جدید جدا کن. برنده‌ها رو بعد از هر بازی روی همین دستگاه ثبت کن.")
                OutlinedTextField(input,{input=it.take(600)},label={Text("نام‌های متفاوت تا ۳۲ حرف")})
                val names=input.split('،',',','\n').map { it.trim() }.filter { it.isNotBlank() }
                Button(onClick={store(JSONArray().put(JSONArray(names.shuffled())))},
                    enabled=names.size in listOf(4,8,16) && names.distinct().size==names.size && names.all { it.length<=32 }) { Text("قرعه‌کشی") }
            } else {
                Text("برای ثبت نتیجه روی نام برنده بزن.")
                for(j in 0 until rounds.length()) {
                    val r=rounds.getJSONArray(j)
                    if(r.length()==1) {
                        Text("قهرمان · "+r.getString(0))
                        continue
                    }
                    Text(if(r.length()==2) "فینال" else "مرحلهٔ "+(j+1).toPersianDigits())
                    for(i in 0 until r.length() step 2){
                        val won=rounds.optJSONArray(j+1)?.optString(i/2,"").orEmpty()
                        Row(Modifier.fillMaxWidth()) {
                            for(n in i..i+1){
                                val name=r.getString(n)
                                val ready=r.getString(i).isNotBlank() && r.getString(i+1).isNotBlank()
                                TextButton(modifier=Modifier.weight(1f),enabled=ready && won.isEmpty(),onClick={
                                    pending="برد $name ثبت بشه؟" to {
                                        val copy=JSONArray(data)
                                        val next=copy.optJSONArray(j+1) ?: JSONArray(List(r.length()/2){""})
                                        next.put(i/2,name)
                                        copy.put(j+1,next)
                                        store(copy)
                                    }
                                }) { Text(name.ifBlank { "منتظر نتیجه" }+if(won.isNotEmpty() && won==name) " ✓" else "") }
                            }
                        }
                    }
                }
                TextButton(onClick={pending="جام فعلی حذف بشه؟" to {store(JSONArray())}}) { Text("حذف جام و شروع دوباره") }
            }
        }
    })
    pending?.let { (label,accept) ->
        AlertDialog(onDismissRequest={pending=null},title={Text(label)},confirmButton={
            TextButton(onClick={accept();pending=null}){Text("تأیید")}
        },dismissButton={TextButton(onClick={pending=null}){Text("لغو")}})
    }
}
