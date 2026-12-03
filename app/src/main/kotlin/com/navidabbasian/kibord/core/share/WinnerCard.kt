package com.navidabbasian.kibord.core.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.navidabbasian.kibord.R
import com.navidabbasian.kibord.core.ui.theme.KiStyleHolder
import java.io.File

/**
 * کارت بردِ قابل اشتراک: یک تصویر با هویت بصری اپ می‌سازد و
 * پنجره‌ی اشتراک‌گذاری را باز می‌کند تا برنده پزش را توی گروه بدهد.
 */
object WinnerCard {

    private const val W = 1080
    private const val H = 1350

    fun share(
        context: Context,
        gameTitle: String,
        gameEmoji: String,
        winnerText: String,
        scoreLines: List<Pair<String, String>>,
    ) {
        try {
            val bitmap = draw(context, gameTitle, gameEmoji, winnerText, scoreLines)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "kibord_win.png")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "$winnerText — $gameTitle 🏆 «کی برد؟»")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "پز بده به…"))
        } catch (_: Exception) {
        }
    }

    private fun draw(
        context: Context,
        gameTitle: String,
        gameEmoji: String,
        winnerText: String,
        scoreLines: List<Pair<String, String>>,
    ): Bitmap {
        val black = ResourcesCompat.getFont(context, R.font.vazirmatn_black) ?: Typeface.DEFAULT_BOLD
        val bold = ResourcesCompat.getFont(context, R.font.vazirmatn_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.vazirmatn_medium) ?: Typeface.DEFAULT

        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (KiStyleHolder.swiss) {
            drawSwiss(canvas, black, bold, medium, gameTitle, winnerText, scoreLines)
            return bitmap
        }

        // ---- پس‌زمینه: گرادیان بنفش برند ----
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, W.toFloat(), H.toFloat(),
                intArrayOf(0xFF8B7FD6.toInt(), 0xFF6C5FC7.toInt(), 0xFF4E4390.toInt()),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)

        // حباب‌های تزئینی
        val bubble = Paint().apply { color = Color.WHITE; alpha = 22 }
        canvas.drawCircle(120f, 180f, 150f, bubble)
        canvas.drawCircle(W - 90f, 320f, 110f, bubble)
        canvas.drawCircle(W - 200f, H - 160f, 170f, bubble)
        canvas.drawCircle(160f, H - 300f, 90f, bubble)

        val center = W / 2f

        // ---- سربرگ ----
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 150f; textAlign = Paint.Align.CENTER }
        canvas.drawText("🏆", center, 250f, emojiPaint)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; textSize = 96f; color = Color.WHITE; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("کی برد؟", center, 390f, title)

        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 52f; color = 0xFFFFE8A3.toInt(); textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$gameEmoji $gameTitle", center, 480f, sub)

        // ---- کارت سفید برنده ----
        val cardTop = 560f
        val cardBottom = (cardTop + 220f + scoreLines.size * 86f + 40f).coerceAtMost(H - 180f)
        val card = RectF(70f, cardTop, W - 70f, cardBottom)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 235 }
        canvas.drawRoundRect(card, 48f, 48f, cardPaint)

        val winnerLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium; textSize = 42f; color = 0xFF8A8798.toInt(); textAlign = Paint.Align.CENTER
        }
        canvas.drawText("برنده شد:", center, cardTop + 85f, winnerLabel)

        val winner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; textSize = 78f; color = 0xFF6C5FC7.toInt(); textAlign = Paint.Align.CENTER
        }
        canvas.drawText(clip(winnerText, 22), center, cardTop + 185f, winner)

        // ---- خط‌های امتیاز ----
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 46f; color = 0xFF3B3947.toInt(); textAlign = Paint.Align.RIGHT
        }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; textSize = 46f; color = 0xFF6C5FC7.toInt(); textAlign = Paint.Align.LEFT
        }
        var y = cardTop + 280f
        scoreLines.take(8).forEach { (name, score) ->
            if (y < cardBottom - 30f) {
                canvas.drawText(clip(name, 20), W - 140f, y, namePaint)
                canvas.drawText(score, 140f, y, scorePaint)
                y += 86f
            }
        }

        // ---- پانوشت ----
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 44f; color = Color.WHITE; alpha = 220; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("🎲 «کی برد؟» — بازی‌های دورهمی ایرانی", center, H - 90f, footer)

        return bitmap
    }

    /**
     * کارت بردِ سوئیسی: بالا یک بلوک قرمز تمام‌عرض با نام برنده‌ی درشتِ سفید، زیرش
     * جدول امتیاز با خط‌های ساده، و پایین نشان و نام اپ — بدون ایموجی و تزئین.
     */
    private fun drawSwiss(
        canvas: Canvas,
        black: Typeface,
        bold: Typeface,
        medium: Typeface,
        gameTitle: String,
        winnerText: String,
        scoreLines: List<Pair<String, String>>,
    ) {
        val ink = 0xFF111111.toInt()
        val red = 0xFFE63B2E.toInt()
        val grey = 0xFF6B6B6B.toInt()
        val right = W - 80f

        canvas.drawColor(Color.WHITE)

        // بلوک قرمز
        val blockBottom = 700f
        canvas.drawRect(0f, 0f, W.toFloat(), blockBottom, Paint().apply { color = red })

        val gamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 46f; color = Color.WHITE; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(clip(gameTitle, 26), right, 130f, gamePaint)

        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium; textSize = 52f; color = Color.WHITE; alpha = 220; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("برنده شد", right, blockBottom - 250f, label)

        val winner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; color = Color.WHITE; textAlign = Paint.Align.RIGHT
            textSize = 150f
        }
        // اگر نام بلند بود، اندازه کم می‌شود تا در قاب بماند
        val maxWidth = W - 160f
        val name = clip(winnerText, 22)
        while (winner.measureText(name) > maxWidth && winner.textSize > 64f) winner.textSize -= 6f
        canvas.drawText(name, right, blockBottom - 90f, winner)

        // جدول امتیاز
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 50f; color = ink; textAlign = Paint.Align.RIGHT
        }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; textSize = 50f; color = red; textAlign = Paint.Align.LEFT
        }
        val rule = Paint().apply { color = ink; alpha = 40; strokeWidth = 3f }
        var y = blockBottom + 120f
        scoreLines.take(6).forEach { (n, score) ->
            if (y < H - 230f) {
                canvas.drawText(clip(n, 20), right, y, namePaint)
                canvas.drawText(score, 80f, y, scorePaint)
                canvas.drawLine(80f, y + 28f, right, y + 28f, rule)
                y += 100f
            }
        }

        // پانوشت: نشان + نام
        val u = 0.26f
        val markLeft = right - 372f * u
        val markTop = H - 150f
        val body = android.graphics.Path().apply {
            moveTo(markLeft, markTop)
            lineTo(markLeft + 248f * u, markTop)
            arcTo(
                RectF(markLeft + 124f * u, markTop, markLeft + 372f * u, markTop + 248f * u),
                -90f, -180f, false
            )
            lineTo(markLeft, markTop + 248f * u)
            close()
        }
        canvas.drawPath(body, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink })
        val half = android.graphics.Path().apply {
            moveTo(markLeft + 248f * u, markTop)
            arcTo(
                RectF(markLeft + 124f * u, markTop, markLeft + 372f * u, markTop + 248f * u),
                -90f, 180f, false
            )
            close()
        }
        canvas.drawPath(half, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = red })
        val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = black; textSize = 56f; color = ink; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("کی برد؟", markLeft - 28f, markTop + 54f, brand)
        val tag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium; textSize = 34f; color = grey; textAlign = Paint.Align.LEFT
        }
        canvas.drawText("بازی‌های دورهمی ایرانی", 80f, markTop + 54f, tag)
    }

    private fun clip(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max - 1) + "…"
}
