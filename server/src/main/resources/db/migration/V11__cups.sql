create table cups(
    id uuid primary key,
    bracket text not null,
    created_at timestamptz not null default now()
);
create table cup_players(
    player uuid primary key references users(id) on delete cascade,
    cup uuid not null references cups(id) on delete cascade
);
create index cup_players_cup on cup_players(cup);
create function drop_orphan_cup() returns trigger language plpgsql as $$
begin
    delete from cups where id=(select cup from cup_players where player=old.id);
    return old;
end $$;
create trigger cup_account_closed before delete on users for each row execute function drop_orphan_cup();
