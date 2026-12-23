package com.navidabbasian.kibord.online

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.annotation.RequiresApi
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** فراخوانی فقط از رشتهٔ ورودی/خروجی. رمز و اطلاعات پروفایل روی دیسک ذخیره نمی‌شوند. */
internal interface SessionStore {
    fun read(): String?
    fun save(token: String): Boolean
    fun clear()
}

internal class DeviceSession(private val context: Context) : SessionStore {
    private val file by lazy { AtomicFile(File(context.noBackupFilesDir, "online-session")) }
    private val alias = "kibord.online.session.v1"

    @RequiresApi(23)
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    override fun read(): String? {
        if (Build.VERSION.SDK_INT < 23 || !file.baseFile.exists()) return null
        val bytes = file.readFully()
        require(bytes.size > IV_SIZE + 16)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        return cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString()
    }

    override fun save(token: String): Boolean {
        // روی اندروید ۵ فقط نشست حافظه‌ای داریم.
        if (Build.VERSION.SDK_INT < 23) return false
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(token.toByteArray())
        require(cipher.iv.size == IV_SIZE)
        val out = file.startWrite()
        try {
            out.write(cipher.iv)
            out.write(encrypted)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
        return true
    }

    override fun clear() {
        file.delete()
        check(!file.baseFile.exists())
    }

    private companion object {
        const val IV_SIZE = 12
    }
}
