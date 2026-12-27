alter table users add column auth_version integer not null default 0,
    add column recovery_hash bytea, add column recovery_until timestamptz;
