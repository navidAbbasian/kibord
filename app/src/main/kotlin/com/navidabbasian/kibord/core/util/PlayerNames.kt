package com.navidabbasian.kibord.core.util

private val EXTRA_WHITESPACE = Regex("\\s+")

/**
 * کلید مقایسه‌ی آسان‌گیر اسم‌ها — بی‌تفاوت به بزرگی حروف انگلیسی،
 * فاصله‌های اضافه‌ی کیبورد و ی/ک عربی؛ تا هیچ بازیکنی سر جزئیات تایپ گم نشود.
 * مشترک بین همه‌ی بازی‌های چندگوشی.
 */
fun nameKey(name: String): String = name
    .trim()
    .replace(EXTRA_WHITESPACE, " ")
    .replace('ي', 'ی')
    .replace('ك', 'ک')
    .lowercase()

/** آیا این دو اسم همان یک نفرند؟ */
fun sameName(a: String, b: String): Boolean = nameKey(a) == nameKey(b)
