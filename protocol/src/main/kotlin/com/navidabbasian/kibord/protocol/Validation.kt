package com.navidabbasian.kibord.protocol

/** قواعد یوزرنیم و رمز — همان قواعد اپ: ۳ تا ۲۴ نویسه‌ی انگلیسیِ کوچک، رقم و زیرخط. */
object Validation {
    private val USERNAME = Regex("^[a-z0-9_]{3,24}$")
    private val RESERVED = setOf("admin", "root", "system", "support", "kibord", "moderator", "guest")

    private val abusive = setOf("احمق", "بیشعور", "کثافت", "حرامزاده", "مادرجنده", "کسکش", "کیر", "fuck", "asshole", "bitch")

    fun acceptableText(text: String): Boolean {
        val normalized = text.lowercase().replace('ي','ی').replace('ك','ک')
        val words = normalized.filterNot { it == '‌' || it == 'ـ' || it in 'ً'..'ْ' }
            .split(Regex("[^\\p{L}]+"))
        return words.none { it in abusive } && words.joinToString("") !in abusive
    }

    fun displayNameError(raw: String?): String? {
        val name = raw?.trim().orEmpty()
        if (name.isEmpty()) return null
        if (name.length > 24) return "نام نمایشی حداکثر ۲۴ نویسه است."
        if (!name.any { it.isLetterOrDigit() } ||
            name.any { !it.isLetterOrDigit() && it !in " ‌_.-" && it !in 'ً'..'ْ' })
            return "برای نام نمایشی از حروف، عدد، فاصله یا خط استفاده کن."
        if (!acceptableText(name)) return "یه نام نمایشی محترمانه انتخاب کن."
        return null
    }

    fun normalizeUsername(raw: String) = raw.trim().lowercase()

    /** پیام خطای فارسی یا تهی اگر درست است */
    fun username(normalized: String): String? = when {
        !USERNAME.matches(normalized) -> "نام کاربری باید ۳ تا ۲۴ نویسه از حروف انگلیسی، رقم یا زیرخط باشه."
        !acceptableText(normalized) || normalized in RESERVED || normalized.startsWith("guest_") -> "این نام کاربری مجاز نیست."
        else -> null
    }

    fun password(p: String): String? = when {
        p.length < 6 -> "رمز باید حداقل ۶ نویسه باشه."
        p.length > 100 -> "رمز باید حداکثر ۱۰۰ نویسه باشه."
        else -> null
    }

    fun displayName(raw: String?, fallback: String): String {
        val t = raw?.trim().orEmpty().replace(Regex("\\s+"), " ")
        return if (t.length in 1..24) t else fallback
    }
}
