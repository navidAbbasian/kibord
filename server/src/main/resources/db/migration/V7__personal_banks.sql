create table personal_banks (
    owner uuid references users(id) on delete cascade,
    game text not null,
    revision integer not null check (revision>0),
    payload jsonb not null,
    primary key(owner,game)
);
