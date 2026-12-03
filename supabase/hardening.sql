-- سخت‌گیری روی آمار (بعد از schema.sql و online_stats.sql اجرا شود؛ idempotent)
--
-- مشکل: سیاست‌های insert/update روی game_stats به هر کاربر اجازه می‌داد
-- مستقیم هر عددی برای plays/wins بنویسد و لیدربورد را دستکاری کند.
-- اپ فقط از RPC ـِ record_online_result (security definer، +۱ در هر بازی)
-- می‌نویسد؛ پس نوشتن مستقیم را کاملاً می‌بندیم.

drop policy if exists "هر کس آمار خودش را می‌نویسد"     on public.game_stats;
drop policy if exists "هر کس آمار خودش را به‌روز می‌کند" on public.game_stats;

revoke insert, update, delete on public.game_stats from anon, authenticated;
grant  select                 on public.game_stats to anon, authenticated;
