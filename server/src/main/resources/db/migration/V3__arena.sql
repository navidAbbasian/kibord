create table arena_ratings (
    user_id uuid not null references users(id) on delete cascade,
    game text not null, season int not null, elo int not null, games int not null,
    primary key(user_id,game,season)
);
create index arena_top on arena_ratings(game,season,elo desc) where games >= 10;
create view all_ratings as
    select user_id,game,season,elo,games from arena_ratings
    union all select user_id,'DOOZ',season,elo,games from dooz_ratings;

create table arena_matches (
    id uuid primary key, game text not null, season int not null, ranked boolean not null, bots boolean not null,
    reason text not null, finished_at timestamptz not null default now(), day date not null
);
create index arena_recent on arena_matches(game,finished_at) where ranked;
create index dooz_recent on dooz_matches(finished_at) where ranked;
create table arena_players (
    match_id uuid not null references arena_matches(id), user_id uuid not null references users(id) on delete cascade,
    won boolean not null, abandoned boolean not null, change int, coins int not null,
    primary key(match_id,user_id)
);
create index arena_history on arena_players(user_id,match_id);

create table coin_ledger (
    user_id uuid not null references users(id) on delete cascade, reason text not null, event text not null,
    amount int not null, day date not null, primary key(user_id,reason,event)
);
create index coin_day on coin_ledger(user_id,day);
create table wardrobe (
    user_id uuid not null references users(id) on delete cascade, item text not null,
    active boolean not null default false, primary key(user_id,item)
);
create unique index wearing on wardrobe(user_id) where active;
create table friends (
    sender uuid not null references users(id) on delete cascade, recipient uuid not null references users(id) on delete cascade,
    accepted boolean not null default false, check(sender<>recipient), primary key(sender,recipient)
);
create unique index friend_pair on friends(least(sender,recipient),greatest(sender,recipient));
create table blocks (
    owner uuid not null references users(id) on delete cascade, target uuid not null references users(id) on delete cascade,
    check(owner<>target), primary key(owner,target)
);
create table reports (
    reporter uuid not null references users(id) on delete cascade, target uuid not null references users(id) on delete cascade,
    context text not null, reason text not null, created_at timestamptz not null default now(),
    confirmed boolean, check(reporter<>target), primary key(reporter,target,context)
);
create function review_arena_report() returns trigger language plpgsql as $$
begin
    if new.confirmed is true and old.confirmed is distinct from true and
       (select count(distinct reporter) from reports where target=new.target and confirmed and
         created_at > now()-interval '30 days') >= 3 then
        update users set banned_until=greatest(banned_until,now()+interval '24 hours') where id=new.target;
    end if;
    return new;
end $$;
create trigger review_arena_report after update of confirmed on reports
    for each row execute function review_arena_report();
