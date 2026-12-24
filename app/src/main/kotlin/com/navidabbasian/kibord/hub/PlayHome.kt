package com.navidabbasian.kibord.hub

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import com.navidabbasian.kibord.core.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.cards.DeskAvatar
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.online.ui.*
import com.navidabbasian.kibord.protocol.*

internal enum class HubTab(val title:String) { HOME("بازی‌ها"), TABLES("میزها"), PEOPLE("دوستان") }
private val gold get() = when (KiStyleHolder.current) {
    KiStyle.PATOGH -> Color(0xFFFFDD92)
    KiStyle.RETRO -> Color(0xFFFFC346)
    KiStyle.CLASSIC -> Color(0xFFFFE6B4)
}

@Composable
private fun Modifier.homeFrame(radius: Int): Modifier {
    val shape = kiShape(radius.dp)
    return when (LocalKiStyle.current) {
        KiStyle.RETRO -> kiHardShadow(shape, kiExtras.shadowColor, kiSkin.shadowOffset)
            .border(kiSkin.borderWidth, kiExtras.glassBorderStrong, shape)
        KiStyle.CLASSIC -> border(2.dp, Color.White.copy(.66f), shape)
        KiStyle.PATOGH -> this
    }.clip(shape)
}

private val ink=Color(0xFF183343)

@Composable
internal fun HomeHeader(join:()->Unit,profile:()->Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.size(33.dp)) {
            val w=size.width
            val path=Path().apply {
                moveTo(w*.07f,w*.28f);lineTo(w*.32f,w*.47f);lineTo(w*.50f,w*.14f)
                lineTo(w*.68f,w*.47f);lineTo(w*.93f,w*.28f);lineTo(w*.81f,w*.84f)
                lineTo(w*.19f,w*.84f);close()
            }
            drawPath(path,Color(0xffffbf49))
            drawPath(path,ink,style=Stroke(w*.055f,join=StrokeJoin.Round))
            drawLine(ink,Offset(w*.18f,w*.68f),Offset(w*.82f,w*.68f),w*.05f)
            for(x in listOf(.07f,.5f,.93f)) {
                val p=Offset(w*x,w*if(x==.5f) .14f else .28f)
                drawCircle(ink,w*.078f,p);drawCircle(gold,w*.046f,p)
            }
        }
        Text("کی بُرد؟",Modifier.weight(1f),fontSize=24.sp,fontWeight=FontWeight.Black,color=colors.onSurface,maxLines=1)
        Row(Modifier.heightIn(min=44.dp).homeFrame(16).background(colors.surface)
            .border(maxOf(1.dp,kiSkin.borderWidth),if(kiSkin.shadowOffset>0.dp) kiExtras.glassBorderStrong else colors.outlineVariant,kiShape(16.dp)).clickable(onClick=join).padding(horizontal=12.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Key,null,Modifier.size(19.dp),tint=colors.onSurface)
            Text("ورود به میز",color=colors.onSurface,fontSize=13.sp,fontWeight=FontWeight.Bold)
        }
        DeskAvatar(4,Modifier.size(43.dp).clip(CircleShape).clickable(onClick=profile)
            .semantics { contentDescription="حساب من" }.border(2.dp,colors.surface,CircleShape))
    }
}

@Composable
internal fun KiBordBottomNav(currentTab:HubTab,onTabSelected:(HubTab)->Unit,modifier:Modifier=Modifier,
                            invitations:Int=0,requests:Int=0) {
    val c=MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(color=c.outlineVariant)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical=6.dp)) {
            HubTab.entries.forEach { tab ->
                val active=tab==currentTab
                val color=if(active) c.primary else c.onSurfaceVariant
                val icon=when(tab) {
                    HubTab.HOME -> Icons.Default.GridView
                    HubTab.TABLES -> Icons.Default.Layers
                    HubTab.PEOPLE -> Icons.Default.People
                }
                val badge=when(tab) { HubTab.TABLES -> invitations; HubTab.PEOPLE -> requests; else -> 0 }
                Column(Modifier.weight(1f).clip(kiShape(16.dp)).clickable(role=Role.Tab) { onTabSelected(tab) }
                    .semantics { selected=active },horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(62.dp,30.dp).background(if(active)c.secondaryContainer else Color.Transparent,CircleShape),
                        contentAlignment=Alignment.Center) {
                        Icon(icon,null,tint=color,modifier=Modifier.size(22.dp))
                        if(badge>0) Badge(Modifier.align(Alignment.TopEnd)) { Text(badge.toPersianDigits()) }
                    }
                    Text(tab.title,color=color,fontSize=12.sp,lineHeight=19.sp,fontWeight=if(active) FontWeight.Black else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
internal fun Poster(game:GameInfo,modifier:Modifier,transparent:Boolean=false) {
    val kind=game.kind
    if(kind!=null) GameArt(kind,modifier,transparent)
    else Box(modifier.then(if(transparent) Modifier else Modifier.background(Brush.linearGradient(listOf(
        lerp(game.accent,Color.White,.14f),lerp(game.accentDark,ink,.28f))))),contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            if(!transparent) repeat(12) {
                drawArc(Color.White.copy(.09f),it*30f,14f,true,
                    Offset(-size.width/2,-size.height/2),size*2f)
            }
            drawCircle(gold,2.dp.toPx(),Offset(size.width*.16f,size.height*.37f))
            drawCircle(Color.White,1.5.dp.toPx(),Offset(size.width*.81f,size.height*.65f))
        }
        Text(game.emoji,fontSize=if(transparent) 54.sp else 38.sp,lineHeight=44.sp)
    }
}

@Composable
internal fun HomeHero(game:GameInfo,kicker:String,title:String,cta:String,go:()->Unit) {
    val style = LocalKiStyle.current
    val (base, glow) = when(style) {
        KiStyle.PATOGH -> Color(0xff113d42) to Color(0xff21847d)
        KiStyle.RETRO -> Color(0xff742b1d) to Color(0xffdf6c26)
        KiStyle.CLASSIC -> Color(0xff50358f) to Color(0xffb788ff)
    }
    Box(Modifier.fillMaxWidth().homeFrame(21).background(base).clickable(onClick=go)) {
        Canvas(Modifier.matchParentSize()) {
            val origin=Offset(size.width*.10f,size.height*.83f)
            drawRect(Brush.radialGradient(listOf(glow,Color.Transparent),origin,size.width*.54f))
            when(style) {
                KiStyle.RETRO -> repeat(18) {
                    drawArc(gold.copy(.12f), it*20f, 9f, true, origin-Offset(size.width,size.width),
                        androidx.compose.ui.geometry.Size(size.width*2,size.width*2))
                }
                KiStyle.CLASSIC -> repeat(7) {
                    drawCircle(Color.White.copy(.13f), (8+it*4).dp.toPx(),
                        Offset(size.width*((it*3)%8)/8, size.height*((it*5)%7)/7))
                }
                KiStyle.PATOGH -> repeat(11) { drawCircle(Color.White.copy(.095f),16.dp.toPx()*(it+1),origin,style=Stroke(1.dp.toPx())) }
            }
        }
        Poster(game,Modifier.align(Alignment.CenterEnd).fillMaxWidth(.42f).height(118.dp),true)
        Column(Modifier.fillMaxWidth(.64f).padding(start=15.dp,top=13.dp,bottom=13.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).background(gold,CircleShape))
                Text(kicker,color=gold,fontWeight=FontWeight.Bold,fontSize=12.sp,lineHeight=19.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Text(title,color=Color(0xfffff9ec),fontWeight=FontWeight.Black,fontSize=20.sp,lineHeight=30.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.height(7.dp))
            Row(Modifier.heightIn(min=43.dp).background(gold,kiShape(13.dp)).padding(horizontal=15.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(cta,color=ink,fontWeight=FontWeight.Black,fontSize=14.sp)
                Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=ink,modifier=Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun Segments(labels:List<String>,index:Int,select:(Int)->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        labels.forEachIndexed { i,label ->
            val shape=kiShape(14.dp)
            val on=i==index
            Box(Modifier.weight(1f).heightIn(min=40.dp).clip(shape).background(if(on)c.onSurface else c.surface)
                .border(1.dp,if(on)c.onSurface else c.outlineVariant,shape).clickable { select(i) }
                .semantics { selected=on },contentAlignment=Alignment.Center) {
                Text(label,color=if(on)c.background else c.onSurfaceVariant,fontSize=13.sp,fontWeight=FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun GameGrid(games:List<GameInfo>,remote:Boolean=false,choose:(GameInfo)->Unit) {
    val colors=MaterialTheme.colorScheme
    games.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            row.forEach { game ->
                Column(Modifier.weight(1f).clip(kiShape(19.dp)).clickable { choose(game) },
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Poster(game,Modifier.fillMaxWidth().height(85.dp).padding(end=kiSkin.shadowOffset,bottom=kiSkin.shadowOffset).homeFrame(17))
                    Text(game.title,Modifier.padding(top=4.dp),fontSize=14.sp,lineHeight=21.sp,fontWeight=FontWeight.Black,
                        color=colors.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(game.seatsLabel(remote),color=colors.onSurfaceVariant,fontSize=11.5.sp,lineHeight=17.sp)
                }
            }
            repeat(3-row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun ModePicker(game:GameInfo,count:Int,away:Boolean,guide:()->Unit,select:(PlayMode)->Unit) {
    game.modes(count,away).forEach { mode ->
        val icon=when(mode) {
            PlayMode.BOT -> Icons.Default.SmartToy
            PlayMode.LAN -> Icons.Default.Wifi
            PlayMode.PHONE -> Icons.Default.Smartphone
            PlayMode.PRIVATE -> Icons.Default.People
            PlayMode.MATCH -> Icons.Default.EmojiEvents
        }
        val text=when {
            mode==PlayMode.MATCH && game.kind?.party==true -> "حریف تصادفی · دوستانه"
            mode==PlayMode.PRIVATE -> mode.detail+" · "+game.seatsLabel(true)
            else -> mode.detail
        }
        GameModeRow(mode.title,text,icon,true) { select(mode) }
    }
    TextButton(onClick=guide) {
        Icon(Icons.AutoMirrored.Filled.MenuBook,null)
        Spacer(Modifier.width(6.dp))
        Text("راهنمای بازی")
    }
}

@Composable
internal fun GroupPicker(count:Int,away:Boolean,apply:(Int,Boolean)->Unit) {
    var size by rememberSaveable { mutableIntStateOf(if(count>0) count else 4) }
    var remote by rememberSaveable { mutableStateOf(away) }
    val total=playCatalog.count { it.modes(size,remote).isNotEmpty() }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        FilledTonalIconButton(onClick={size++},enabled=size<12) { Icon(Icons.Default.Add,"یک نفر بیشتر") }
        Text(size.toPersianDigits()+" نفر",fontSize=20.sp,fontWeight=FontWeight.Black)
        FilledTonalIconButton(onClick={size--},enabled=size>2) { Icon(Icons.Default.Remove,"یک نفر کمتر") }
    }
    Segments(listOf("کنار هم","از راه دور"),if(remote) 1 else 0) { remote=it==1 }
    if(total==0) Caption("برای این تعداد میز از راه دور نداریم.")
    Action("نمایش "+total.toPersianDigits()+" بازی",total>0,true) { apply(size,remote) }
    if(count>0) TextButton(onClick={apply(0,false)}) { Text("حذف فیلتر جمع") }
}
