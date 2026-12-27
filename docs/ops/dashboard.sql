\set ON_ERROR_STOP on
begin read only;
set local statement_timeout='10s';
select game,count(*) as matches,count(*) filter(where bots) as with_bots,
    count(*) filter(where ranked) as ranked_games,
    count(*) filter(where exists(select 1 from arena_players p where p.match_id=m.id and p.abandoned)) as abandoned_games
from arena_matches m where finished_at>=now()-interval '7 days' group by game order by matches desc;
with first_play as (
    select user_id,min(day) as started from arena_players p join arena_matches m on p.match_id=m.id group by user_id
)
select f.started,count(*) as players,count(*) filter(where exists(
    select 1 from arena_players p join arena_matches m on m.id=p.match_id
    where p.user_id=f.user_id and m.day=f.started+1)) as returned_next_day
from first_play f where started between current_date-30 and current_date-2 group by started order by started desc;
select u.username, u.banned_until, count(*) filter(where r.target is not null and r.confirmed is null) as pending_reports
from users u left join reports r on r.target=u.id group by u.id
having u.banned_until>now() or count(*) filter(where r.target is not null and r.confirmed is null)>0
order by pending_reports desc limit 100;
select id,game,created_at,payload from bank_proposals where status='pending' order by id limit 50;
commit;
