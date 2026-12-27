package com.navidabbasian.kibord.hub

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.navidabbasian.kibord.core.session.SessionStore
import java.io.File
import java.util.Date
import kotlinx.coroutines.*

@Composable
internal fun SavedRounds(game:String,open:()->Unit) {
    val context=LocalContext.current
    val key="session_"+if(game=="esm_ramz")"esmramz" else game
    var slots by remember(key){ mutableStateOf(emptyList<File>()) }
    var exists by remember(key){ mutableStateOf(false) }
    var busy by remember(key){ mutableStateOf(false) }
    var error by remember(key){ mutableStateOf(false) }
    var deleting by remember(key){ mutableStateOf<File?>(null) }
    val scope=rememberCoroutineScope()
    suspend fun refresh(){
        val (list,current)=withContext(Dispatchers.IO){
            SessionStore.slots(context,key) to (SessionStore.load(context,key)!=null)
        }
        slots=list
        exists=current
    }
    LaunchedEffect(key){refresh()}
    fun perform(resume:Boolean=false,task:()->Unit){
        if(busy)return
        busy=true
        scope.launch {
            try{
                withContext(Dispatchers.IO){ task() }
                refresh()
                error=false
                if(resume){
                    com.navidabbasian.kibord.core.session.LocalTable.request(game)
                    open()
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){error=true}
            finally{busy=false}
        }
    }
    if(exists && game in com.navidabbasian.kibord.core.session.LocalTable.games)
        Button(enabled=!busy,onClick={perform(true){}}){Text("ادامهٔ آخرین بازی")}
    if(exists)TextButton(enabled=!busy,onClick={perform{SessionStore.archive(context,key)}}){
        Text("نگه داشتن بازی فعلی • پنج ذخیرهٔ آخر")
    }
    if(error)Text("عملیات ذخیره انجام نشد. دوباره امتحان کن.")
    slots.forEach { slot ->
        val label=java.text.DateFormat.getDateTimeInstance().format(Date(slot.lastModified()))
        TextButton(enabled=!busy,onClick={perform(true){SessionStore.restore(context,key,slot)}}){Text("ادامه • $label")}
        TextButton(enabled=!busy,onClick={deleting=slot}){ Text("حذف ذخیره") }
    }
    deleting?.let { slot ->
        AlertDialog(onDismissRequest={deleting=null},title={Text("این ذخیره حذف بشه؟")},
            confirmButton={TextButton(onClick={deleting=null;perform{check(slot.delete())}}){Text("حذف")}},
            dismissButton={TextButton(onClick={deleting=null}){Text("لغو")}})
    }
}
