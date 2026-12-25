create table bank_proposals (
    id bigserial primary key,
    author uuid references users(id) on delete set null,
    game text not null,
    payload jsonb not null,
    fingerprint text not null,
    status text not null default 'pending' check (status in ('pending','approved','rejected')),
    created_at timestamptz not null default now(),
    unique(author, game, fingerprint)
);
create index bank_review on bank_proposals(status, game, id);
