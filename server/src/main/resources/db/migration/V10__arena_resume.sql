-- Contains private deals and unrevealed dice. Never expose through public views.
create table live_arena (
  id uuid primary key,
  state text not null,
  updated_at timestamptz not null default now()
);
create table live_queue (
  singleton boolean primary key default true check(singleton),
  state text not null,
  updated_at timestamptz not null default now()
);
