# کی برد؟ (KiBord)

اپ اندرویدی فارسی‌زبان برای بازی‌های دورهمی، کارتی و تخته‌ای — هم روی یک گوشی، هم چندگوشی روی
وای‌فای/هات‌اسپات و هم اینترنتی با کد اتاق. ساخته‌شده با Kotlin و Jetpack Compose.

## بازی‌ها

| دسته | بازی‌ها |
|---|---|
| تخته‌ای و کارتی | تخته‌نرد (استاندارد، هلندی، هایپرگمون، ایرانی)، حکم (با مردآبادی)، شلم، اونو، منچ، دوز |
| دورهمی | کَلَمز، دُور، گنده‌گو، اسم فامیل (و نسخه‌ی سرعتی)، پانتومیم (کلاسیک و رقابتی)، صداشو درار، کلمه ممنوعه، حدس روی پیشونی، اسم‌رمز، ضرب‌المثل نصفه، من کی‌ام؟ |
| اجتماعی | شب مافیا، کلمه‌ی نفوذی، جاسوس |

## ساخت و اجرا

نیازمندی‌ها: JDK 17 و Android SDK 36.

```bash
./gradlew assembleDebug          # APK دیباگ
./gradlew testDebugUnitTest      # تست‌های واحد
./gradlew lintDebug              # لینت (هشدار تازه = شکست؛ هشدارهای قدیمی در app/lint-baseline.xml)
```

بخش آنلاین اختیاری است. بدون کلید، اپ آفلاین (و LAN) کار می‌کند. برای فعال‌کردنش
`SUPABASE_URL` و `SUPABASE_ANON_KEY` را در `local.properties` یا متغیر محیطی بگذارید و
فایل‌های `supabase/*.sql` را به ترتیب `schema.sql` ← `online_stats.sql` ← `analytics.sql` ←
`hardening.sql` اجرا کنید.

## معماری

```
app/src/main/kotlin/com/navidabbasian/kibord/
├── core/          کدهای مشترک: net، cloud (Supabase)، cards، content، ui، stats، analytics
└── games/<بازی>/  هر بازی در پکیج خودش
    ├── engine/    قوانین بازی؛ توابع خالص، بدون اندروید و شبکه (قابل تست)
    ├── model/     داده‌ها و عکس وضعیت (Serializable)
    ├── net/       پیام‌های شبکه‌ی بازی
    ├── viewmodel/ وضعیت UI + هماهنگی میزبان/مهمان
    └── ui/        صفحه‌های Compose
```

### چندگوشی

- **میزبان مرجع حقیقت است.** مهمان فقط فرمان می‌فرستد و عکس وضعیت می‌گیرد.
- `core/net/NetSession` همه‌ی کارهای مشترک را می‌کند: میزبانی/پیوستن روی LAN (سوکت + NSD) یا
  اینترنت (کانال Realtime سوپابیس)، اتاق پایدار، وصل‌شدن دوباره و آمار اتصال.
  ViewModel بازی فقط `HostCallbacks` و `GuestCallbacks` را پیاده می‌کند.
- صفحه‌های ورود/پیوستن/لابی/قطعی در `core/ui/net/NetScreens.kt` مشترک‌اند.
- **بازی‌های اطلاعات‌پنهان** (حکم، شلم، اونو، مافیا، نفوذی) برای هر مهمان عکس سانسورشده می‌فرستند
  (`stateFor(name)`)؛ هرچه نباید بداند اصلاً از شبکه رد نمی‌شود. هر بازی تست سانسور دارد.

## افزودن بازی چندگوشی جدید

1. قوانین را در `games/<بازی>/engine/` به‌صورت توابعِ خالص روی یک `Snapshot` بنویسید و تست کنید.
   اگر اطلاعات پنهان دارد، `viewFor(snapshot, viewer)` بنویسید و تست کنید که چیزی لو نمی‌رود.
2. پیام‌ها را در یک `sealed class` با `@Serializable` تعریف کنید.
3. ViewModel بسازید که `NetSession` را با `HostCallbacks`/`GuestCallbacks` بسازد
   (نمونه‌ی کامل: `games/mafia/viewmodel/MafiaViewModel.kt`).
4. UI را با `NetEntryScreen` / `NetJoinScreen` / `NetLobbyScreen` / `NetConnectionOverlays` بسازید.
5. بازی را در کاتالوگ `KiBordApp.kt` ثبت کنید و راهنمای بازی را اضافه کنید.

## انتشار

با زدن یک تگ، CI (`.github/workflows/release.yml`) تست‌ها را اجرا می‌کند و APK و AAB امضاشده می‌سازد.
اگر secretهای امضا (`KEYSTORE_BASE64`، `KEYSTORE_PASSWORD`، `KEY_ALIAS`، `KEY_PASSWORD`) تنظیم نباشند،
بیلد عمداً شکست می‌خورد.
