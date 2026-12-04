package com.navidabbasian.kibord.server

/** قواعد یوزرنیم و رمز — همان قواعد اپ: ۳ تا ۲۴ نویسه‌ی انگلیسیِ کوچک، رقم و زیرخط. */
object Validation {
    private val USERNAME = Regex("^[a-z0-9_]{3,24}$")
    private val RESERVED = setOf("admin", "root", "system", "support", "kibord", "moderator", "guest")

    fun normalizeUsername(raw: String) = raw.trim().lowercase()

    /** پیام خطای فارسی یا تهی اگر درست است */
    fun username(normalized: String): String? = when {
        !USERNAME.matches(normalized) -> "یوزرنیم باید ۳ تا ۲۴ حرف انگلیسی کوچک، رقم یا _ باشد"
        normalized in RESERVED || normalized.startsWith("guest_") -> "این یوزرنیم مجاز نیست"
        else -> null
    }

    fun password(p: String): String? = when {
        p.length < 6 -> "رمز باید دست‌کم ۶ نویسه باشد"
        p.length > 100 -> "رمز خیلی بلند است"
        else -> null
    }

    fun displayName(raw: String?, fallback: String): String {
        val t = raw?.trim().orEmpty().replace(Regex("\\s+"), " ")
        return if (t.length in 1..24) t else fallback
    }
}
