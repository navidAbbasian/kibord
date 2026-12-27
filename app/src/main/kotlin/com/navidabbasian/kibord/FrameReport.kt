package com.navidabbasian.kibord

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import java.util.concurrent.atomic.AtomicLong

/** Local aggregate only. No account IDs, screen contents, or touch coordinates. */
object FrameReport {
    private val frames=AtomicLong()
    private val slow=AtomicLong()
    val failures=AtomicLong()

    fun summary():String {
        val runtime=Runtime.getRuntime()
        val used=(runtime.totalMemory()-runtime.freeMemory())/1048576
        val render=if(Build.VERSION.SDK_INT>=24)"${slow.get()} فریم بالای ۳۲ میلی‌ثانیه از ${frames.get()}" else "سنجش فریم در دسترس نیست"
        return "$render • حافظهٔ جاوا $used مگابایت • ${failures.get()} خطای ذخیره در این اجرا"
    }

    @androidx.annotation.RequiresApi(24)
    fun observe(window:Window):()->Unit{
        val thread=HandlerThread("FrameReport").apply { start() }
        val listener=Window.OnFrameMetricsAvailableListener { _,metrics,_ ->
            frames.incrementAndGet()
            if(metrics.getMetric(FrameMetrics.TOTAL_DURATION)>32000000)slow.incrementAndGet()
        }
        window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper))
        return {
            window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
            Unit
        }
    }
}
