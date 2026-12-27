package com.navidabbasian.kibord.core.session

import android.app.Application
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Only an explicit resume in the hub can load a local table. Never persist LAN seats. */
internal object LocalTable {
    val games=setOf("uno","hokm","shelem","ludo","backgammon","dooz","haft","jarime","khaj")
    private val format=Json { ignoreUnknownKeys=true }
    private var requested:String?=null
    fun request(game:String?) { requested=game }

    fun consume(game:String):Boolean {
        if(requested!=game)return false
        requested=null
        return true
    }

    fun <T> attach(app:Application,scope:CoroutineScope,game:String,state:StateFlow<T>,
                   codec:KSerializer<T>,local:(T)->Boolean,normalize:(T)->T={it},resume:(T)->Unit) {
        val key="session_$game"
        if(requested==game){
            requested=null
            val saved=SessionStore.load(app,key)
            val snapshot=saved?.let { runCatching { format.decodeFromString(codec,it) }.getOrNull() }
            if(snapshot!=null && local(snapshot)) resume(snapshot)
            else android.widget.Toast.makeText(app,"این ذخیره قابل بازیابی نیست",android.widget.Toast.LENGTH_SHORT).show()
        }
        scope.launch(Dispatchers.IO) {
            state.filter(local).conflate().collect { value ->
                val record=format.encodeToString(codec,normalize(value))
                SessionStore.save(app,key,record)
                delay(300)
            }
        }
    }
}
