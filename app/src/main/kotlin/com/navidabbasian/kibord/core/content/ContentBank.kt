package com.navidabbasian.kibord.core.content

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import com.navidabbasian.kibord.online.Endpoints
import com.navidabbasian.kibord.protocol.Bank
import com.navidabbasian.kibord.protocol.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ContentBank {
    private const val TAG = "ContentBank"
    private val refreshLock = Mutex()
    private val FILES = Bank.entries.map { it.file } + "pantomime.json"

    private const val PREFS = "kibord_content_bank"
    private const val KEY_LAST_CHECK = "last_check_millis"
    private const val KEY_ETAG_PREFIX = "etag_"
    private const val KEY_APP_VERSION = "app_version_code_expanded_1"
    private const val CHECK_INTERVAL_MILLIS = 24L * 60 * 60 * 1000

    /**
     * اگر نسخه‌ی اپ عوض شده، کش دانلودی پاک می‌شود تا بانک‌های تازه‌ی
     * داخل اپ زیر کشِ کهنه پنهان نمانند؛ اولین چک بعدی دوباره دانلود می‌کند.
     */
    @Synchronized private fun dropStaleCacheOnAppUpdate(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
        } catch (_: Exception) {
            return
        }
        if (prefs.getLong(KEY_APP_VERSION, -1L) != current) {
            File(context.filesDir, "content").deleteRecursively()
            prefs.edit().clear().putLong(KEY_APP_VERSION, current).apply()
        }
    }

    /** متن یک فایل بانک: اول کش دانلودشده، بعد نسخه‌ی داخل اپ */
    fun open(context: Context, name: String): String {
        val raw = official(context,name)
        val bank = Bank.entries.find { it.file == name } ?: return raw
        return runCatching { bank.merge(raw,CustomContentStore(context).items(bank)) }.getOrDefault(raw)
    }

    internal fun official(context: Context, name: String): String {
        dropStaleCacheOnAppUpdate(context)
        val cached = cacheFile(context, name)
        if (cached.exists()) {
            try {
                val text = cached.readText()
                if (text.isNotBlank()) return text
            } catch (e: Exception) {
                Log.w(TAG, "خواندن کش $name شکست خورد", e)
            }
        }
        return context.assets.open(name).bufferedReader().use { it.readText() }
    }

    /**
     * اگر از آخرین بررسی بیش از یک روز گذشته، بانک‌ها را از سرور بازی تازه می‌کند.
     * خطای شبکه بی‌صدا نادیده گرفته می‌شود؛ بازی همیشه با بانک موجود بالا می‌آید.
     */
    suspend fun refreshIfStale(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastCheck = prefs.getLong(KEY_LAST_CHECK, 0L)
        if (System.currentTimeMillis() - lastCheck < CHECK_INTERVAL_MILLIS) return
        refreshNow(context)
    }

    /** به‌روزرسانی فوری همه‌ی بانک‌ها (بانک محتوا) — true یعنی همه با موفقیت بررسی شدند */
    suspend fun refreshNow(context: Context): Boolean = withContext(Dispatchers.IO) {
        refreshLock.withLock { refresh(context) }
    }

    private fun refresh(context: Context): Boolean {
        dropStaleCacheOnAppUpdate(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var anyFailure = false
        for (name in FILES) {
            try {
                downloadIfChanged(context, name)
            } catch (e: Exception) {
                anyFailure = true
                Log.w(TAG, "به‌روزرسانی $name شکست خورد", e)
            }
        }
        // فقط وقتی همه‌ی فایل‌ها بررسی شدند زمان چک ثبت می‌شود تا خطاها دوباره تلاش شوند
        if (!anyFailure) {
            prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
        }
        return !anyFailure
    }

    private fun downloadIfChanged(context: Context, name: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val connection = URL("${Endpoints.api}/api/v1/content/$name").openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        // فقط وقتی کشِ سالم داریم ۳۰۴ معنا دارد؛ وگرنه دانلود کامل لازم است
        if (cacheFile(context, name).exists()) {
            prefs.getString(KEY_ETAG_PREFIX + name, null)?.let {
                connection.setRequestProperty("If-None-Match", it)
            }
        }
        try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> return
                HttpURLConnection.HTTP_OK -> {
                    val payload = connection.inputStream.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16384)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(out.size()+n <= 12*1024*1024)
                            out.write(buffer,0,n)
                        }
                        out.toByteArray()
                    }
                    // Do not let an older remote bank replace the expanded bundled version.
                    val bundledBytes = context.assets.open(name).use { it.available() }
                    require(payload.size >= bundledBytes / 2) { "بانک $name از نسخهٔ داخلی خیلی کوچک‌تر است" }
                    val text = payload.decodeToString()
                    require(isValidBank(text)) { "پاسخ $name یک آرایه‌ی JSON معتبر نیست" }
                    val target = cacheFile(context, name)
                    val temp = File(target.parentFile, "$name.tmp")
                    temp.writeText(text)
                    check(temp.renameTo(target))
                    connection.getHeaderField("ETag")?.let {
                        prefs.edit().putString(KEY_ETAG_PREFIX + name, it).apply()
                    }
                    Log.i(TAG, "بانک $name به‌روز شد (${text.length} بایت)")
                }
                else -> error("HTTP ${connection.responseCode} برای $name")
            }
        } finally {
            connection.disconnect()
        }
    }

    /** پاسخ باید آرایه‌ی JSON غیرخالی باشد تا یک بانک خراب جای بانک سالم را نگیرد */
    private fun isValidBank(text: String): Boolean = try {
        Json.parseToJsonElement(text).jsonArray.isNotEmpty()
    } catch (_: Exception) {
        false
    }

    private fun cacheFile(context: Context, name: String): File {
        val dir = File(context.filesDir, "content")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, name)
    }
}

@androidx.compose.runtime.Composable
internal fun simpleBankWords(bank: Bank): List<String> {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(bank) {
        val stock = Json.parseToJsonElement(ContentBank.official(context,bank.file)).jsonArray
            .map { it.jsonObject.getValue("word").jsonPrimitive.content }
        (CustomContentStore(context).items(bank).map { it.text } + stock).distinct()
    }
}
