package com.navidabbasian.kibord.core.session

import android.content.Context
import android.util.Log
import java.io.File

/**
 * انبار نشستِ بازی برای مقاوم‌سازی در برابر مرگ پروسه:
 * وضعیت جاریِ بازی به‌صورت یک رشته‌ی JSON روی دیسک ذخیره می‌شود تا اگر
 * اندروید اپ را در پس‌زمینه بکشد، در بازگشت بازی از همان‌جا ادامه یابد.
 *
 * هر بازی یک کلید یکتا دارد؛ با پایان یا خروج، نشست پاک می‌شود.
 */
object SessionStore {

    private const val TAG = "SessionStore"
    private const val DIR = "session"

    private fun file(context: Context, key: String): File {
        val dir = File(context.applicationContext.filesDir, DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$key.json")
    }

    @Synchronized
    fun slots(context:Context,key:String):List<File> {
        val dir=file(context,key).parentFile ?: return emptyList()
        return dir.listFiles()?.filter { it.name.startsWith("$key-slot-") && it.extension=="json" }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
    }

    private fun replace(dest:File,bytes:ByteArray){
        val tmp=File.createTempFile("session",".tmp",dest.parentFile)
        try {
            tmp.writeBytes(bytes)
            check(tmp.renameTo(dest))
        } finally { tmp.delete() }
    }

    @Synchronized
    fun archive(context:Context,key:String) {
        val current=file(context,key)
        val snapshots=slots(context,key)
        val bytes=current.readBytes()
        require(bytes.isNotEmpty())
        if(snapshots.any { it.readBytes().contentEquals(bytes) })return
        replace(file(context,"$key-slot-"+java.util.UUID.randomUUID()),bytes)
        snapshots.drop(4).forEach { check(it.delete()) }
    }

    @Synchronized
    fun restore(context:Context,key:String,slot:File) {
        require(slot in slots(context,key))
        val bytes=slot.readBytes()
        require(bytes.isNotEmpty())
        val current=file(context,key)
        if(current.exists())archive(context,key)
        replace(current,bytes)
    }

    @Synchronized
    fun save(context: Context, key: String, json: String) {
        try {
            replace(file(context,key),json.toByteArray())
        } catch (e: Exception) {
            com.navidabbasian.kibord.FrameReport.failures.incrementAndGet()
            Log.w(TAG, "ذخیره‌ی نشست $key شکست خورد", e)
        }
    }

    /** رشته‌ی ذخیره‌شده یا تهی اگر نشستی نباشد */
    fun load(context: Context, key: String): String? = try {
        val f = file(context, key)
        if (f.exists()) f.readText().ifBlank { null } else null
    } catch (e: Exception) {
        com.navidabbasian.kibord.FrameReport.failures.incrementAndGet()
            Log.w(TAG, "خواندن نشست $key شکست خورد", e)
        null
    }

    @Synchronized
    fun clear(context: Context, key: String) {
        try {
            file(context, key).delete()
        } catch (_: Exception) {
        }
    }
}
