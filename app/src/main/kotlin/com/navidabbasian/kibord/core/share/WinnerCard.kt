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
import androidx.compose.ui.graphics.toArgb
import com.navidabbasian.kibord.core.ui.theme.KiPalette
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.KiStyleHolder
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.paletteFor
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

    internal fun draw(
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
        // سبک‌های پوسته‌دار (رترو، پیکسلی): پالت و قابِ همان سبک؛ حالت تیره/روشن از تنظیم اپ
        paletteFor(KiStyleHolder.current, isDarkMode(context))?.let { palette ->
            drawSkinned(canvas, palette, KiStyleHolder.current, black, bold, gameTitle, winnerText, scoreLines)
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

    /** حالت تیره‌ی اپ: تنظیم کاربر (یا سیستم)؛ برای کارت اشتراک همان چیزی که کاربر روی صفحه می‌بیند */
    private fun isDarkMode(context: Context): Boolean {
        val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * کارت بردِ سبک‌های پوسته‌دار: زمینه‌ی پالت، بلوک اکسنت با قابِ ضخیم و سایه‌ی سخت،
     * جدول امتیاز روی سطح مات. فرمِ گوشه از سبک می‌آید (گرد، پله‌ای، بریده).
     */
    private fun drawSkinned(
        canvas: Canvas,
        p: KiPalette,
        skin: KiStyle,
        black: Typeface,
        bold: Typeface,
        gameTitle: String,
        winnerText: String,
        scoreLines: List<Pair<String, String>>,
    ) {
        val center = W / 2f
        val ink = p.ink.toArgb()
        val shadow = p.shadow.toArgb()
        val frame = 14f
        val lift = 22f

        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { color = p.background.toArgb() })

        // یک «جعبه»: سایه‌ی سخت، پُرکننده و قاب — با گوشه‌ی سبک
        fun box(r: RectF, fill: Int) {
            fun path(rect: RectF): android.graphics.Path = android.graphics.Path().apply {
                when (skin) {
                    KiStyle.PIXEL -> {
                        val u = 12f
                        moveTo(rect.left, rect.top + 2 * u); lineTo(rect.left + u, rect.top + 2 * u); lineTo(rect.left + u, rect.top + u)
                        lineTo(rect.left + 2 * u, rect.top + u); lineTo(rect.left + 2 * u, rect.top); lineTo(rect.right - 2 * u, rect.top)
                        lineTo(rect.right - 2 * u, rect.top + u); lineTo(rect.right - u, rect.top + u); lineTo(rect.right - u, rect.top + 2 * u)
                        lineTo(rect.right, rect.top + 2 * u); lineTo(rect.right, rect.bottom - 2 * u); lineTo(rect.right - u, rect.bottom - 2 * u)
                        lineTo(rect.right - u, rect.bottom - u); lineTo(rect.right - 2 * u, rect.bottom - u); lineTo(rect.right - 2 * u, rect.bottom)
                        lineTo(rect.left + 2 * u, rect.bottom); lineTo(rect.left + 2 * u, rect.bottom - u); lineTo(rect.left + u, rect.bottom - u)
                        lineTo(rect.left + u, rect.bottom - 2 * u); lineTo(rect.left, rect.bottom - 2 * u); close()
                    }
                    else -> addRoundRect(rect, 34f, 34f, android.graphics.Path.Direction.CW)
                }
            }
            val sh = RectF(r.left + lift, r.top + lift, r.right + lift, r.bottom + lift)
            canvas.drawPath(path(sh), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shadow })
            canvas.drawPath(path(r), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
            canvas.drawPath(
                path(RectF(r.left + frame / 2, r.top + frame / 2, r.right - frame / 2, r.bottom - frame / 2)),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.STROKE; strokeWidth = frame },
            )
        }
        fun text(t: String, x: Float, y: Float, size: Float, face: Typeface, color: Int, align: Paint.Align) {
            canvas.drawText(t, x, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = face; textSize = size; this.color = color; textAlign = align
            })
        }

        val accent = p.accents[0]
        val onAccent = bestContent(accent).toArgb()

        // سربرگ: بلوک اکسنت با نام اپ
        box(RectF(70f, 80f, W - 100f, 400f), accent.toArgb())
        text("کی برد؟", center - 14f, 270f, 130f, black, onAccent, Paint.Align.CENTER)
        text(clip(gameTitle, 24), center - 14f, 355f, 52f, bold, onAccent, Paint.Align.CENTER)

        // کارت برنده
        val top = 480f
        val bottom = (top + 260f + scoreLines.take(8).size * 86f + 30f).coerceAtMost(H - 200f)
        box(RectF(70f, top, W - 100f, bottom), p.surface.toArgb())
        text("برنده شد:", center - 14f, top + 95f, 44f, bold, p.textSoft.toArgb(), Paint.Align.CENTER)
        text(clip(winnerText, 20), center - 14f, top + 200f, 86f, black, p.text.toArgb(), Paint.Align.CENTER)

        var y = top + 300f
        scoreLines.take(8).forEach { (name, score) ->
            if (y < bottom - 30f) {
                text(clip(name, 18), W - 150f, y, 46f, bold, p.text.toArgb(), Paint.Align.RIGHT)
                text(score, 150f, y, 46f, black, p.accents[0].toArgb().let { if (bestContent(p.surface) == androidx.compose.ui.graphics.Color.White) p.secondary.toArgb() else it }, Paint.Align.LEFT)
                y += 86f
            }
        }

        // پانوشت
        text("«کی برد؟» — بازی‌های دورهمی ایرانی", center, H - 90f, 44f, bold, p.text.toArgb(), Paint.Align.CENTER)
    }

    private fun clip(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max - 1) + "…"
}
