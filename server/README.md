# سرور بخش آنلاین «کی برد؟»

Ktor 3 + Postgres. موتور بازی‌ها از `:engine` می‌آید.

## اجرا و تست محلی
```bash
./gradlew :server:test                      # ۱۶ تست API + واحد؛ ۲ تست Postgres بدون دیتابیس رد می‌شوند
TEST_DB_URL=jdbc:postgresql://localhost:5432/kibord_test TEST_DB_USER=postgres TEST_DB_PASSWORD=... \
  ./gradlew :server:test                    # با Postgres واقعی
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
- `WS /ws/v1` (هدر `Authorization: Bearer …` یا `?token=`) — فعلاً hello/ping

مهاجرت‌های دیتابیس موقع شروع اجرا می‌شوند (`src/main/resources/db/migration`).
