package com.navidabbasian.kibord.hub

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.navidabbasian.kibord.R
import androidx.compose.ui.graphics.*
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
        BannerArt(R.drawable.kibord_trio, Modifier.size(38.dp).clip(kiShape(12.dp)))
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
internal fun BannerArt(@DrawableRes banner: Int, modifier: Modifier) {
    Image(painterResource(banner), null, modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun Poster(game: GameInfo, modifier: Modifier) = BannerArt(game.banner, modifier)

@Composable
internal fun GameThumbnail(game: GameInfo) = Poster(game, Modifier.size(64.dp,44.dp).clip(kiShape(10.dp)))

@Composable
internal fun BrowserFilters(active: Category, onPick: (Category) -> Unit, group: String, openGroup: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            Category.entries.forEach { tab ->
                val selected = active == tab
                val icon = when(tab) {
                    Category.ALL -> Icons.Default.SportsEsports
                    Category.CARDS -> Icons.Default.Style
                    Category.BOARD -> Icons.Default.Casino
                    Category.PARTY -> Icons.Default.Groups
                    Category.ONLINE -> Icons.Default.Public
                    Category.FAVORITE -> Icons.Default.Favorite
                }
                val fg = if (selected) c.onPrimary else c.onSurfaceVariant
                Row(Modifier.homeFrame(14).background(if(selected) c.primary else c.surfaceVariant)
                    .selectable(selected, role=Role.Tab) { onPick(tab) }
                    .heightIn(min=42.dp).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Icon(icon,null,tint=fg,modifier=Modifier.size(17.dp))
                    Text(tab.label,color=fg,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Row(Modifier.clip(kiShape(13.dp)).background(if(group.isEmpty()) c.surface else c.secondaryContainer)
            .clickable(onClick=openGroup).heightIn(min=44.dp).padding(horizontal=10.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, "چند نفرید؟",tint=c.onSurface,modifier=Modifier.size(22.dp))
            if(group.isNotEmpty()) Text(group,fontSize=12.sp,color=c.onSurface,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable
internal fun HomeHero(game:GameInfo?,kicker:String,title:String,cta:String,go:()->Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(2.62f).homeFrame(20).clickable(role=Role.Button,onClick=go)) {
        BannerArt(game?.banner ?: R.drawable.banner_shuffle, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color.Transparent, .32f to Color(0x22041223), 1f to Color(0xf4071524))))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.77f).padding(horizontal=16.dp),
            verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(kicker,color=gold,fontWeight=FontWeight.Bold,fontSize=13.sp,lineHeight=19.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(title,color=Color.White,fontWeight=FontWeight.Black,fontSize=21.sp,lineHeight=31.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Row(Modifier.padding(top=4.dp).background(gold,kiShape(14.dp)).padding(horizontal=12.dp,vertical=7.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                if(game==null) Icon(Icons.Default.Shuffle,null,tint=ink,modifier=Modifier.size(17.dp))
                Text(cta,color=ink,fontWeight=FontWeight.Black,fontSize=13.sp,lineHeight=19.sp,maxLines=1)
                if(game!=null) Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=ink,modifier=Modifier.size(17.dp))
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
internal fun GameGrid(games: List<GameInfo>, remote: Boolean = false,
                      favorites: Set<String> = emptySet(), toggle: ((String)->Unit)? = null,
                      choose: (GameInfo)->Unit) {
    games.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            row.forEach { game ->
                key(game.id) {
                    Box(Modifier.weight(1f).padding(end=kiSkin.shadowOffset,bottom=kiSkin.shadowOffset)
                        .homeFrame(15).clickable(role=Role.Button) { choose(game) }) {
                        Poster(game,Modifier.matchParentSize())
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            0f to Color.Transparent,.32f to Color(0x0705101a),1f to Color(0xf805101a))))
                        Column(Modifier.fillMaxWidth().heightIn(min=94.dp).aspectRatio(1.76f)
                            .padding(horizontal=11.dp,vertical=7.dp),verticalArrangement=Arrangement.Bottom) {
                            Text(game.title, color=Color.White,fontWeight=FontWeight.Black,fontSize=16.sp,
                                lineHeight=23.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text(game.seatsLabel(remote),color=Color(0xfff0f3f5),fontSize=11.sp,
                                fontWeight=FontWeight.Medium,lineHeight=15.sp,maxLines=1)
                        }
                        if (toggle!=null) {
                            val marked = game.id in favorites
                            Box(Modifier.align(Alignment.TopEnd).size(44.dp)
                                .clickable(role=Role.Checkbox) { toggle(game.id) }
                                .semantics { selected=marked }.padding(7.dp),contentAlignment=Alignment.Center) {
                                Icon(if(marked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    (if(marked) "حذف از محبوب‌ها، " else "افزودن به محبوب‌ها، ")+game.title,
                                    tint=Color.White,modifier=Modifier.size(27.dp)
                                        .background(if(marked) Color(0xffd12f57) else Color(0x84091925),CircleShape).padding(5.dp))
                            }
                        }
                    }
                }
            }
            if (row.size==1) Spacer(Modifier.weight(1f))
        }
    }
}

internal fun GameKind.goalLabel(goal:Int,size:Int) = when {
    this==GameKind.HOKM && size==3 -> "سقف بدهی "+goal.toPersianDigits()
    goal<=1 -> "تک‌دست"
    this==GameKind.DOOZ -> "تا "+goal.toPersianDigits()+" برد"
    else -> "تا "+goal.toPersianDigits()+" امتیاز"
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
