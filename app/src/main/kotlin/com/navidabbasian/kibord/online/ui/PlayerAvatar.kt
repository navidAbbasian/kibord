package com.navidabbasian.kibord.online.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.navidabbasian.kibord.R
import com.navidabbasian.kibord.core.cards.DeskAvatar
import com.navidabbasian.kibord.online.AccountViewModel
import com.navidabbasian.kibord.protocol.Avatar
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal val LocalAvatarAccount = staticCompositionLocalOf<AccountViewModel?> { null }
internal val LocalSeatAvatars = compositionLocalOf { emptyList<String>() }
private val LocalPhotos = staticCompositionLocalOf<SessionPhotos?> { null }

// Keys change whenever a photo is replaced. Do not retain pictures on disk or across accounts.
private class SessionPhotos(private val account: AccountViewModel) {
    private val cache = LruCache<String, ImageBitmap>(24)
    private val permits = Semaphore(4)
    suspend fun load(key: String) = cache.get(key) ?: permits.withPermit {
        cache.get(key) ?: withContext(Dispatchers.IO) {
            val bytes = account.avatarPhoto(key)
            BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.asImageBitmap()?.also { cache.put(key,it) }
        }
    }
}

@Composable
internal fun AvatarScope(account: AccountViewModel, content: @Composable () -> Unit) {
    val state by account.state.collectAsStateWithLifecycle()
    val photos = remember(account,state.user?.id) { SessionPhotos(account) }
    CompositionLocalProvider(LocalAvatarAccount provides account, LocalPhotos provides photos, content=content)
}

internal val presetArt = mapOf(
    "fox" to R.drawable.avatar_fox,
    "panda" to R.drawable.avatar_panda,
    "owl" to R.drawable.avatar_owl,
    "cat" to R.drawable.avatar_cat,
    "lion" to R.drawable.avatar_lion,
    "frog" to R.drawable.avatar_frog,
    "husky" to R.drawable.avatar_husky,
    "duck" to R.drawable.avatar_duck,
    "bear" to R.drawable.avatar_bear,
)

@Composable
internal fun PlayerAvatar(key: String, modifier: Modifier, fallback: Int = 4) {
    if (key=="rareNova") {
        androidx.compose.foundation.layout.Box(modifier,contentAlignment=Alignment.Center) {
            androidx.compose.material3.Text("🐉")
        }
        return
    }
    val res=presetArt[key]
    val source=LocalPhotos.current
    val clip=modifier.clip(CircleShape)
    if (res!=null) {
        Image(painterResource(res),null,clip,contentScale=ContentScale.Crop)
    } else if (source!=null && Avatar.isPhoto(key)) {
        // Recreate state on key changes so a recycled slot never shows a previous player's picture.
        androidx.compose.runtime.key(source,key) {
            val bitmap by produceState<ImageBitmap?>(null) {
                repeat(3) { attempt ->
                    try {
                        value=source.load(key)
                        return@produceState
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { if (attempt<2) delay(900L shl attempt) }
                }
            }
            val image=bitmap
            if (image!=null) Image(image,null,clip,contentScale=ContentScale.Crop)
            else DeskAvatar(fallback,clip)
        }
    } else DeskAvatar(key.removePrefix("face").toIntOrNull()?.takeIf { it in 0..4 } ?: fallback,clip)
}

@Composable
internal fun AvatarCaption(avatar: String, title: String, bold: Boolean=true) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),
        verticalAlignment=Alignment.CenterVertically) {
        PlayerAvatar(avatar,Modifier.size(36.dp))
        Caption(title,Modifier.weight(1f,fill=false),bold)
    }
}
