package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.ui.theme.*
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.protocol.*

internal enum class LobbyPage(val title:String, val icon:ImageVector) {
    HOME("بازی‌ها", Icons.Default.SportsEsports),
    PEOPLE("دوستان", Icons.Default.People),
    RANK("رتبه‌بندی", Icons.Default.EmojiEvents),
    SHOP("فروشگاه", Icons.Default.Storefront),
    PROFILE("کارنامه", Icons.Default.AccountCircle),
    GAME("انتخاب بازی", Icons.Default.Casino),
    ROOM("اتاق خصوصی", Icons.Default.VpnKey)
}

@Composable
internal fun LobbyTheme(content: @Composable () -> Unit) {
    com.navidabbasian.kibord.core.ui.components.KiBackground { content() }
}

@Composable
internal fun LobbyTabs(user:UserDto, selected:LobbyPage, requests:Int, open:(LobbyPage)->Unit) {
    val colors=MaterialTheme.colorScheme
    val tabs=listOf(LobbyPage.HOME,LobbyPage.PEOPLE,LobbyPage.RANK,LobbyPage.SHOP,LobbyPage.PROFILE)
    Surface(color=colors.surface,shadowElevation=5.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical=4.dp),
            horizontalArrangement=Arrangement.SpaceEvenly) {
            tabs.filterNot { user.isGuest && it in listOf(LobbyPage.PEOPLE,LobbyPage.SHOP) }.forEach { page ->
                val active=page==selected
                val tint=if(active) colors.primary else colors.onSurfaceVariant
                Column(Modifier.weight(1f).clickable(role=Role.Tab) { open(page) }.padding(vertical=4.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(54.dp,30.dp).background(if(active) colors.secondaryContainer else Color.Transparent,
                        kiShape(22.dp)),contentAlignment=Alignment.Center) {
                        Icon(page.icon,null,tint=tint,modifier=Modifier.size(23.dp))
                        if(page==LobbyPage.PEOPLE && requests>0) Badge(Modifier.align(Alignment.TopEnd)) {
                            Text(requests.toPersianDigits())
                        }
                    }
                    Text(page.title,color=tint,fontSize=12.sp,maxLines=1,fontWeight=if(active) FontWeight.Black else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Portrait(name:String,online:Boolean) {
    Box(Modifier.size(43.dp)) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF4779F9),Color(0xFF6944CE))),CircleShape),
            contentAlignment=Alignment.Center) {
            Text(name.take(1),color=Color.White,fontWeight=FontWeight.Black,fontSize=20.sp)
        }
        if(online) Box(Modifier.align(Alignment.BottomEnd).size(13.dp)
            .background(Color(0xFF24CF8A),CircleShape).border(2.dp,MaterialTheme.colorScheme.surface,CircleShape))
    }
}

@Composable
internal fun LobbyHome(user:UserDto,data:ArenaState,ready:Boolean,open:(LobbyPage)->Unit,choose:(GameKind)->Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(1f).clip(kiShape(14.dp)).clickable { open(LobbyPage.PROFILE) },
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Portrait(user.displayName,true)
            Column {
                Text(data.wallet.wearing+user.displayName,color=colors.onSurface,fontWeight=FontWeight.Black,
                    fontSize=18.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(user.isGuest) "مهمان · بازی دوستانه" else "آنلاین",color=colors.onSurfaceVariant,fontSize=12.sp)
            }
        }
        if(!user.isGuest) Row(Modifier.clip(kiShape(24.dp)).background(colors.surface).clickable { open(LobbyPage.SHOP) }
            .padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.MonetizationOn,null,tint=Color(0xFFEBA907),modifier=Modifier.size(20.dp))
            Text(data.wallet.coins.toPersianDigits(),color=colors.onSurface,fontWeight=FontWeight.Black)
        }
        FilledTonalButton(onClick={open(LobbyPage.ROOM)},enabled=ready,shape=kiShape(22.dp),
            contentPadding=PaddingValues(horizontal=12.dp)) {
            Icon(Icons.Default.VpnKey,null,Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("کد اتاق",maxLines=1)
        }
    }
    if(!user.isGuest) {
        val friends=data.contacts.friends.sortedBy { when(it.status) { "آنلاین" -> 0; "آفلاین" -> 2; else -> 1 } }
        if(friends.isEmpty()) {
            Row(Modifier.fillMaxWidth().clip(kiShape(18.dp)).background(colors.surface).clickable { open(LobbyPage.PEOPLE) }
                .padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.PersonAdd,null,tint=colors.primary)
                Text("دوستات رو پیدا کن",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=colors.onSurface)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=colors.onSurfaceVariant)
            }
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                friends.forEach { friend ->
                    Column(Modifier.width(68.dp).clickable { open(LobbyPage.PEOPLE) },horizontalAlignment=Alignment.CenterHorizontally) {
                        Portrait(friend.name,friend.status=="آنلاین")
                        Text(friend.name,fontSize=12.sp,color=colors.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    for (party in listOf(false,true)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(party) "دورهمی" else "بازی‌های آنلاین",color=colors.onSurface,fontWeight=FontWeight.Black,fontSize=19.sp)
            if(!user.isGuest) Text(if(party) "دوستانه" else "دوستانه و رتبه‌دار",color=colors.onSurfaceVariant,fontSize=12.sp)
        }
        val count=if(party) 4 else 3
        GameKind.entries.filter { it.party==party }.chunked(count).forEach { row ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                row.forEach { game ->
                    Column(Modifier.weight(1f).clip(kiShape(22.dp)).background(colors.surface)
                        .clickable(enabled=ready,role=Role.Button) { choose(game) }.padding(bottom=6.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        GameArt(game,Modifier.fillMaxWidth().aspectRatio(if(party) 1.06f else 1.28f))
                        Spacer(Modifier.height(5.dp))
                        Text(game.title,fontWeight=FontWeight.Black,color=colors.onSurface,fontSize=if(party) 13.sp else 15.sp,
                            maxLines=1,overflow=TextOverflow.Ellipsis)
                        val seats=game.seats
                        val group=if(seats.first==seats.last) "${seats.first}" else "${seats.first} تا ${seats.last}"
                        Text(("$group نفر").toPersianDigits(),color=colors.onSurfaceVariant,fontSize=11.sp,maxLines=1,lineHeight=16.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Modifier.lobbyPanel(radius: Int): Modifier {
    val shape = kiShape(radius.dp)
    val color = MaterialTheme.colorScheme.surface
    return when (LocalKiStyle.current) {
        KiStyle.RETRO -> padding(end=kiSkin.shadowOffset,bottom=kiSkin.shadowOffset)
            .kiHardShadow(shape,kiExtras.shadowColor,kiSkin.shadowOffset)
            .border(kiSkin.borderWidth,kiExtras.glassBorderStrong,shape)
        KiStyle.CLASSIC -> border(1.dp,kiExtras.glassBorderStrong,shape)
        KiStyle.PATOGH -> border(1.dp,MaterialTheme.colorScheme.outlineVariant,shape)
    }.clip(shape).background(color)
}

@Composable
internal fun GameModeRow(title:String,subtitle:String,icon:ImageVector,enabled:Boolean,onClick:()->Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().lobbyPanel(20).clickable(enabled=enabled,onClick=onClick)
        .padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).background(colors.secondaryContainer,kiShape(14.dp)),contentAlignment=Alignment.Center) {
            Icon(icon,null,tint=colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title,color=colors.onSurface,fontWeight=FontWeight.Black,fontSize=16.sp)
            Text(subtitle,color=colors.onSurfaceVariant,fontSize=12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=colors.onSurfaceVariant)
    }
}
