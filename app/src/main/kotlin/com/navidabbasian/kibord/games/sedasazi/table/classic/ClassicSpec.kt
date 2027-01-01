package com.navidabbasian.kibord.games.sedasazi.table.classic

/** تنظیمات میز صداشو درار */
data class ClassicSpec(
    /** کلید نشستِ ذخیره‌شده برای مقاومت در برابر مرگ پروسه */
    val sessionKey: String,
    /** نام فایل بانک کلمات در بانک محتوا */
    val assetName: String,
    /** کلید محتوای سفارشی کاربر — null یعنی این بازی محتوای سفارشی ندارد */
    val customKey: String?,
    val playedWordsKey: String,
    val playedCategoriesKey: String,
    /** نام و ایموجی کارت ریسک طلایی (مثلاً «موضوع طلایی» یا «صدای طلایی») */
    val goldenName: String,
    val goldenEmoji: String,
    /** توضیح زیر حباب طلایی در صفحه‌ی انتخاب */
    val goldenHint: String,
    /** هر تیم هر خانه‌ی «کتگوری+امتیاز» را فقط یک بار بتواند بازی کند */
    val lockPlayedCells: Boolean = false,
    /** سهم تعویض کلمه‌ی هر تیم در کل بازی — ۰ یعنی این بازی تعویض ندارد */
    val wordSwapsPerTeam: Int = 0,
    /** شناسه‌ی راهنما و مشخسات کارت اشتراک برد */
    val helpGameId: String,
    val shareTitle: String,
    val shareEmoji: String,
)
