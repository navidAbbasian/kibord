"""Private operator console. Uses the caller's PostgreSQL role and PG* environment."""
import subprocess
from pathlib import Path

ROOT = Path(__file__).parent

def run(sql="", file=None, **values):
    args = ["psql", "-X", "-v", "ON_ERROR_STOP=1", "-P", "pager=off"]
    for key, value in values.items():
        args.extend(["-v", key + "=" + str(value)])
    if file:
        args.extend(["-f", str(ROOT / file)])
    subprocess.run(args, input=sql, text=True, check=True)

def confirm():
    return input("برای ثبت تغییر، تأیید بنویسید › ").strip() == "تأیید"

def panel():
    while True:
        action = input("۱ آمار و میزها | ۲ کاربر | ۳ گزارش | ۴ بانک | ۵ انتشار | ۰ خروج › ").strip()
        if not action or int(action)==0:
            return
        action=int(action)
        if action==1:
            run(file="dashboard.sql")
            run("""select id,state::jsonb->>'game' as game,state::jsonb->>'seq' as moves,
                updated_at from live_arena order by updated_at desc limit 100;
                select jsonb_array_length(state::jsonb) as waiting from live_queue;""")
        if action==2:
            name=input("نام کاربری › ").strip()
            run("select username,display_name,banned_until from users where username=:'name';",name=name)
            days=input("روز محرومیت، صفر برای رفع، خالی برای بازگشت › ").strip()
            if days and 0<=int(days)<=30 and confirm():
                run("""update users set banned_until=case when :days>0 then now()+:days*interval '1 day' end
                       where username=:'name' returning username,banned_until;""",name=name,days=int(days))
        if action==3:
            run(file="reports.sql")
            reporter=input("شناسهٔ گزارش‌دهنده یا خالی › ").strip()
            if reporter:
                target=input("شناسهٔ بازیکن › ")
                context=input("زمینه › ")
                decision=input("confirmed / dismissed › ")
                if decision in ("confirmed","dismissed") and confirm():
                    run(file="decide-report.sql",reporter=reporter,target=target,context=context,decision=decision)
        if action==4:
            run("select id,game,payload from bank_proposals where status='pending' order by id limit 25;")
            proposal=input("شمارهٔ پیشنهاد یا خالی › ")
            if proposal:
                decision=input("approved / rejected › ")
                if decision in ("approved","rejected") and confirm():
                    run(file="review.sql",proposal=int(proposal),decision=decision)
        if action==5:
            run("table feature_rollout;")
            key=input("قابلیت یا خالی › ")
            if key:
                percent=int(input("درصد فعال › "))
                if 0<=percent<=100 and confirm():
                    run("update feature_rollout set percent=:pct where feature=:'key' returning *;",pct=percent,key=key)

if __name__=="__main__":
    while True:
        try:
            panel()
            break
        except (EOFError,KeyboardInterrupt):
            break
        except (ValueError,subprocess.CalledProcessError):
            print("ورودی یا عملیات نامعتبر بود")
