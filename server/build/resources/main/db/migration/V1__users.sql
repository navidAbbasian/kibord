-- کاربران بخش آنلاین. یوزرنیم همیشه کوچک ذخیره می‌شود و یکتاست.
create table users (
    id             uuid primary key,
    username       text        not null,
    display_name   text        not null,
    password_hash  text,
    is_guest       boolean     not null default false,
    created_at     timestamptz not null default now(),
    last_seen_at   timestamptz,
    banned_until   timestamptz,
    constraint username_shape check (username ~ '^[a-z0-9_]{3,24}$')
);

create unique index users_username_key on users (username);
