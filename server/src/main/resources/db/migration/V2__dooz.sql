-- Single game, one human per seat. A null O is the explicitly selected practice bot.
create table dooz_matches (
    id uuid primary key,
    x_id uuid not null references users(id),
    o_id uuid references users(id),
    ranked boolean not null,
    season integer not null,
    started_at timestamptz not null default now(),
    finished_at timestamptz,
    board char(9),
    reason text,
    winner char(1),
    x_before integer, o_before integer, x_after integer, o_after integer,
    check (x_id <> o_id),
    check (not ranked or o_id is not null)
);

-- Season 0 is lifetime. Other seasons are consecutive half-years (UTC).
create table dooz_ratings (
    user_id uuid not null references users(id),
    season integer not null,
    elo integer not null,
    games integer not null check (games >= 0),
    primary key(user_id, season)
);
create index dooz_top on dooz_ratings(season, elo desc) where games >= 10;
