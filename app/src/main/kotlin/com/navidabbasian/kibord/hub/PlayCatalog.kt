package com.navidabbasian.kibord.hub

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.protocol.GameKind

internal enum class PlayMode(val title:String,val detail:String) {
    PHONE("همین گوشی","همه کنار هم، بدون اینترنت"),
    BOT("با ربات","تمرین روی گوشی، بدون اینترنت"),
    LAN("چند گوشی نزدیک","وای‌فای مشترک یا هات‌اسپات"),
    PRIVATE("با دوست‌ها از راه دور","میز خصوصی آنلاین"),
    MATCH("حریف‌یابی آنلاین","حریف تصادفی یا رقابت رتبه‌دار")
}
internal enum class Category(val label:String) {
    ALL("همه"), ONLINE("آنلاین"), OFFLINE("آفلاین"), CARDS("کارتی"), BOARD("رومیزی"), PARTY("دورهمی")
}

internal val playCatalog:List<GameInfo> = run {
    val first=listOf("uno","backgammon","kalamz","ludo","esm_famil","hokm","dor","dooz","mafia","shelem","khaj","haft","jarime","spy","nofoozi")
    (gameCatalog+moreGamesCatalog).filter { it.route!=null }.sortedBy {
        first.indexOf(it.id).takeIf { i -> i>=0 }?:Int.MAX_VALUE
    }
}
internal val GameInfo.kind:GameKind? get()=when(id) {
    "esm_famil" -> GameKind.NAMES
    "nofoozi" -> GameKind.INFILTRATOR
    else -> GameKind.entries.find { it.name.equals(id,true) }
}
internal val GameInfo.category get()=when(id) {
    "uno","hokm","shelem","khaj","haft","jarime" -> Category.CARDS
    "backgammon","ludo","dooz" -> Category.BOARD
    else -> Category.PARTY
}
private val GameInfo.nearbySeats get()=when(id) {
    "uno","hokm","ludo","khaj" -> 2..4
    "haft" -> 2..6
    "jarime" -> 2..10
    "dooz","backgammon" -> 2..2
    "shelem" -> 4..4
    "kalamz" -> 4..20
    "dor" -> 4..12
    "nofoozi" -> 3..12
    "mafia" -> 5..8
    "esm_famil" -> 2..12
    "esm_famil_sorati","who_am_i" -> 2..8
    "spy" -> 3..8
    "gandegoo" -> 4..6
    else -> 4..Int.MAX_VALUE
}
private val GameInfo.pairs get()=id=="gandegoo"
internal fun GameInfo.seatsLabel(remote:Boolean=false):String {
    val seats=if(remote) kind?.seats?:nearbySeats else nearbySeats
    return (when {
        id=="khaj" -> "۲ یا ۴"
        pairs -> "۴ یا ۶"
        seats.last==Int.MAX_VALUE -> "حداقل ۴"
        seats.first==seats.last -> seats.first.toString()
        else -> "${seats.first} تا ${seats.last}"
    }+" نفر").toPersianDigits()
}

/** A group is looking for a way to play together, so exclude solo practice and public queues. */
internal fun GameInfo.modes(count:Int=0,away:Boolean=false):List<PlayMode> = buildList {
    if(count==0 || (!away && count in nearbySeats && (!pairs || count%2==0))) {
        if(id !in listOf("uno","hokm","shelem","khaj","who_am_i","esm_famil","nofoozi","mafia")) add(PlayMode.PHONE)
        if(count==0 && id in listOf("uno","hokm","shelem","khaj","ludo","dooz","haft","jarime")) add(PlayMode.BOT)
        if((kind!=null && kind?.traditional!=true && id!="spy" && id!="khaj") || id=="who_am_i") add(PlayMode.LAN)
    }
    kind?.let {
        if(count==0 || (away && count in it.sizes)) add(PlayMode.PRIVATE)
        if(count==0) add(PlayMode.MATCH)
    }
}

internal fun GameInfo.tabModes(tab: Category, count: Int, away: Boolean) = modes(count,away).filter { mode ->
    val online = mode == PlayMode.MATCH || mode == PlayMode.PRIVATE
    when (tab) {
        Category.ALL -> true
        Category.ONLINE -> online
        Category.OFFLINE -> !online
        else -> category == tab
    }
}

internal fun GameInfo.localRoute(mode:PlayMode,count:Int):String {
    val base=checkNotNull(route)
    return if(category!=Category.PARTY) "$base?play=${mode.name}&count=$count" else base
}

internal data class PlayChoice(val mode:PlayMode?,val count:Int=0)
internal val LocalPlayChoice=staticCompositionLocalOf { PlayChoice(null) }

@Composable
internal fun ApplyPlayChoice(enter:(PlayMode,Int)->Unit) {
    val choice=LocalPlayChoice.current
    var applied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(choice) {
        if(!applied && choice.mode!=null) {
            applied=true
            enter(choice.mode,choice.count)
        }
    }
}
