create table arena_epoch(singleton boolean primary key default true check(singleton), id uuid not null);
