package com.navidabbasian.kibord.online.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.online.AccountAction
import com.navidabbasian.kibord.online.AccountViewModel
import com.navidabbasian.kibord.protocol.Avatar
import kotlinx.coroutines.*

private val names=listOf("روباه","پاندا","جغد","گربه","شیر","قورباغه","هاسکی","اردک","خرس",
    "چهرهٔ ۱","چهرهٔ ۲","چهرهٔ ۳","چهرهٔ ۴","چهرهٔ ۵","پیش‌فرض")

@Composable
internal fun ProfilePortrait(key: String) {
    val account=LocalAvatarAccount.current
    var editing by remember { mutableStateOf(false) }
    val colors=MaterialTheme.colorScheme
    Column(Modifier.clip(kiShape(16.dp)).clickable(enabled=account!=null) {
        account?.clearError()
        editing=true
    }.padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Box {
            PlayerAvatar(key,Modifier.size(86.dp).border(2.dp,colors.primary,CircleShape).padding(4.dp))
            Icon(Icons.Default.Edit,null,Modifier.align(Alignment.BottomEnd).size(28.dp)
                .background(colors.primary,CircleShape).padding(6.dp),tint=colors.onPrimary)
        }
        Text("تغییر عکس پروفایل",color=colors.primary,fontSize=14.sp,fontWeight=FontWeight.Bold)
    }
    if(editing && account!=null) AvatarEditor(account,key) { editing=false }
}

@Composable
internal fun AvatarEditor(account: AccountViewModel, initial: String, dismiss: () -> Unit) {
    val state by account.state.collectAsStateWithLifecycle()
    val colors=MaterialTheme.colorScheme
    val scope=rememberCoroutineScope()
    val resolver=LocalContext.current.contentResolver
    var key by remember { mutableStateOf(initial) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var crop by remember { mutableStateOf(AvatarCrop()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val busy=loading || state.busy!=null
    fun choose(value: String, photo: Bitmap?=null) {
        key=value
        bitmap=photo
        crop=AvatarCrop()
        error=null
        account.clearError()
    }
    val picker=rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if(uri!=null) scope.launch {
            loading=true
            try {
                choose("photo",withContext(Dispatchers.IO) { readAvatar(resolver,uri) })
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error="عکس باز نشد. یه عکس دیگه انتخاب کن." }
            finally { loading=false }
        }
    }
    val close={ if(!busy) { account.clearError(); dismiss() } }
    Dialog(onDismissRequest=close) {
        Surface(shape=kiShape(28.dp),color=colors.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("عکس پروفایل",Modifier.weight(1f),fontSize=19.sp,fontWeight=FontWeight.Black)
                    IconButton(onClick=close,enabled=!busy) { Icon(Icons.Default.Close,"بستن") }
                }
                val photo=bitmap
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    if(photo==null) {
                        PlayerAvatar(key,Modifier.size(92.dp).border(2.dp,colors.primary,CircleShape).padding(5.dp))
                    } else {
                        Canvas(Modifier.size(206.dp).clip(CircleShape).border(2.dp,colors.primary,CircleShape)
                            .semantics { contentDescription="تنظیم کادر عکس" }
                            .pointerInput(photo,busy) {
                                if(!busy) detectTransformGestures { _,pan,zoom,_ ->
                                    crop=crop.adjust(photo.width,photo.height,crop.zoom*zoom,pan.x/size.width,pan.y/size.height)
                                }
                            }) {
                            crop.render(drawContext.canvas.nativeCanvas,photo,size.width)
                        }
                        Text("عکس رو جابه‌جا کن یا با دو انگشت بزرگش کن",fontSize=13.sp,textAlign=TextAlign.Center)
                        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                Icon(Icons.Default.Remove,null)
                                Slider(value=crop.zoom,onValueChange={
                                    crop=crop.adjust(photo.width,photo.height,it,0f,0f)
                                },valueRange=1f..5f,enabled=!busy,modifier=Modifier.weight(1f).semantics { contentDescription="بزرگ‌نمایی" })
                                Icon(Icons.Default.Add,null)
                            }
                        }
                    }
                    OutlinedButton(onClick={ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                        enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PhotoLibrary,null,Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if(photo==null) "انتخاب از گالری" else "انتخاب عکس دیگر")
                    }
                    if(photo==null) {
                        (Avatar.presets+"").chunked(5).forEachIndexed { row,items ->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                items.forEachIndexed { index,item ->
                                    val selected=key==item
                                    val label=names[5*row+index]
                                    Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                        .then(if(selected) Modifier.border(2.dp,colors.primary,CircleShape) else Modifier)
                                        .clickable(enabled=!busy) { choose(item) }
                                        .semantics { contentDescription=label; this.selected=selected }
                                        .padding(3.dp),contentAlignment=Alignment.Center) {
                                        if(item.isEmpty()) Icon(Icons.Default.RestartAlt,null,
                                            Modifier.fillMaxSize().background(colors.surfaceVariant,CircleShape).padding(7.dp))
                                        else PlayerAvatar(item,Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                    if(photo!=null || initial.isNotEmpty()) {
                        TextButton(enabled=!busy,onClick={ choose(if(photo!=null) initial else "") }) {
                            Text(if(photo!=null) "بازگشت به آواتارها" else "حذف عکس و بازگشت به پیش‌فرض")
                        }
                    }
                    Text("این تصویر رو بقیهٔ بازیکن‌ها هم می‌بینن.",color=colors.onSurfaceVariant,fontSize=12.sp)
                }
                (error ?: state.error)?.let { Text(it,color=colors.error,fontSize=14.sp) }
                Spacer(Modifier.height(8.dp))
                Button(onClick={
                    scope.launch {
                        loading=true
                        try {
                            val bytes=photo?.let { withContext(Dispatchers.Default) { crop.jpeg(it) } }
                            account.changeAvatar(key,bytes,dismiss)
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { error="آماده‌سازی عکس انجام نشد." }
                        finally { loading=false }
                    }
                },enabled=!busy && (photo!=null || key!=initial),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                    Text(when {
                        loading -> "آماده‌سازی عکس…"
                        state.busy==AccountAction.AVATAR -> "در حال ذخیره…"
                        else -> "ذخیرهٔ عکس"
                    })
                }
            }
        }
    }
}
