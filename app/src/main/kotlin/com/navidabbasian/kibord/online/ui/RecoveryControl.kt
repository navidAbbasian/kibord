package com.navidabbasian.kibord.online.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.navidabbasian.kibord.online.AccountViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun RecoveryControl(account:AccountViewModel,issue:Boolean) {
    var open by remember(issue) { mutableStateOf(false) }
    val title=if(issue) "ساخت کد بازیابی" else "رمز رو فراموش کردی؟"
    TextButton(onClick={open=true}) { Text(title) }
    if(!open)return
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var done by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    AlertDialog(onDismissRequest={if(!busy)open=false},title={Text(title)},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            if(done!=null){
                Text(if(issue)"این کد یک‌بارمصرف رو جای امن نگه دار. تا ۱۸۰ روز اعتبار داره و دوباره نمایش داده نمی‌شه." else "رمز عوض شد. با رمز تازه وارد شو و کد جدید بساز.")
                if(issue) SelectionContainer { Text(done.orEmpty()) }
            }else{
                if(issue) Text("برای ساخت کد یک‌بارمصرف رمز فعلی رو وارد کن. کد قبلی باطل می‌شه.")
                else {
                    Text("کدی رو که قبلاً از حساب گرفتی وارد کن. همهٔ نشست‌ها بسته می‌شن.")
                    OutlinedTextField(name,{name=it.take(24)},singleLine=true,label={Text("نام کاربری")})
                    OutlinedTextField(code,{code=it.trim().take(32)},singleLine=true,label={Text("کد بازیابی")})
                }
                OutlinedTextField(password,{password=it},singleLine=true,visualTransformation=PasswordVisualTransformation(),
                    label={Text(if(issue)"رمز فعلی" else "رمز تازه")})
                if(error.isNotEmpty()) Text(error)
            }
        }
    },confirmButton={
        if(done==null)TextButton(enabled=!busy && password.isNotBlank() && (issue || (name.isNotBlank() && code.length==32)),onClick={
            busy=true
            scope.launch {
                try { done=account.recovery(issue,password,name,code) }
                catch(e:CancellationException){throw e}
                catch(_:Exception){error="عملیات انجام نشد. اطلاعات حساب و اتصال رو بررسی کن."}
                finally { busy=false; password="" }
            }
        }) { Text(if(issue)"ساخت کد" else "تغییر رمز") }
    },dismissButton={TextButton(enabled=!busy,onClick={open=false}){Text("بستن")}})
}
