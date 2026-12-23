# سرور بخش آنلاین «کی برد؟»

Ktor 3 + Postgres. موتور بازی‌ها از `:engine` می‌آید.

## اجرا و تست محلی
```bash
./gradlew :server:test                      # تست‌های پایگاه داده فقط با تنظیم متغیرهای تست اجرا می‌شوند
TEST_DB_URL=jdbc:postgresql://localhost:5432/kibord_test TEST_DB_USER=postgres TEST_DB_PASSWORD=... \
  ./gradlew :server:test --rerun            # پایگاه آزمایشی با مجوز ایجاد شِمای موقت
docker build -f server/Dockerfile -t kibord-server .
```

## متغیرهای محیطی
| نام | معنی |
|---|---|
| `DB_URL` | مثلاً `jdbc:postgresql://host:5432/kibord` |
| `DB_USER`, `DB_PASSWORD` | دسترسی دیتابیس |
| `JWT_SECRET` | دست‌کم ۳۲ نویسه‌ی تصادفی (در `APP_ENV=dev` پیش‌فرض دارد) |
| `PORT` | پیش‌فرض ۸۰۸۰ |
| `TOKEN_DAYS` | اعتبار توکن؛ پیش‌فرض ۳۰ روز |

## API (v1)
- `GET /health`
- `POST /api/v1/auth/register` · `login` · `guest` · `GET /api/v1/auth/username-available?u=`
- `GET /api/v1/me` (Bearer)
- `WS /ws/v1` با هدر `Authorization: Bearer …` و قابلیت `dooz=1` در پیام سلام

### دوز

با پیام `{"type":"dooz.open"}` وارد لابی شوید. سرور صندلی بازی قبلی را با شناسهٔ حساب بازیابی می‌کند.
فرمان‌ها و نمای کامل هر بازیکن در `:protocol/Dooz.kt` تعریف شده‌اند. شمارهٔ حرکت بعدی برابر تعداد مهره‌ها به‌علاوهٔ یک است.
هر حرکت به شناسهٔ همان مسابقه محدود است. امتیازها در یک تراکنش و فقط یک بار با قفل ردیف مسابقه ثبت می‌شوند.
در این نسخه فقط یک فرایند سرور باید فعال باشد. پیش از استقرار، وضعیت اتصال‌ها را در `/health` ببینید.
تست دو اتصال اندروید و سرور محلی با `./gradlew :online:testDebugUnitTest` اجرا می‌شود.

مهاجرت‌های دیتابیس موقع شروع اجرا می‌شوند (`src/main/resources/db/migration`).
