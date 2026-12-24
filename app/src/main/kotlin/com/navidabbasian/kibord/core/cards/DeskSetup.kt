package com.navidabbasian.kibord.core.cards

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import com.navidabbasian.kibord.core.ui.theme.kiShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.GameHelpButton
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.hub.Segments
import com.navidabbasian.kibord.online.ui.*
import com.navidabbasian.kibord.protocol.GameKind

@Composable
internal fun DeskSetup(game:GameKind,name:String,onName:(String)->Unit,onStart:()->Unit,
                       onNetwork:(()->Unit)?,content:@Composable ()->Unit) {
    val back=LocalOnBackPressedDispatcherOwner.current
    val sound=LocalSoundManager.current
    LobbyTheme {
        val c=MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Spacer(Modifier.size(48.dp))
                    Text(game.title+" با ربات",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Black,
                        textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=c.onSurface)
                    IconButton(onClick={back?.onBackPressedDispatcher?.onBackPressed()}) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack,"بازگشت",tint=c.onSurface)
                    }
                }
                Column(Modifier.weight(1f).widthIn(max=520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    GameArt(game,Modifier.fillMaxWidth().height(116.dp).clip(kiShape(22.dp)))
                    OutlinedTextField(name,onName,label={Text("اسم تو")},singleLine=true,
                        modifier=Modifier.fillMaxWidth(),shape=kiShape(16.dp))
                    ArenaPanel { content() }
                    if (onNetwork != null) TextButton(onClick=onNetwork) {
                        Icon(Icons.Default.Wifi,null)
                        Spacer(Modifier.width(6.dp))
                        Text("چند گوشی نزدیک")
                    }
                }
                Box(Modifier.widthIn(max=520.dp).padding(horizontal=16.dp,vertical=10.dp)) {
                    Action("شروع "+game.title,primary=true) { sound?.playButtonClick();onStart() }
                }
            }
            GameHelpButton(game.name.lowercase(),Modifier.align(Alignment.TopStart))
        }
    }
}

@Composable
internal fun DeskOption(title:String,options:List<String>,index:Int,select:(Int)->Unit) {
    Text(title,Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Bold)
    Segments(options,index,select)
}

@Composable
internal fun DeskTarget(targets:List<Int>,value:Int,set:(Int)->Unit,label:String="تا چند امتیاز؟") {
    DeskOption(label,targets.map { if(it==0) "تک‌دست" else it.toPersianDigits() },targets.indexOf(value)) { set(targets[it]) }
}
