alter table friends add column sender_group boolean not null default false,
    add column recipient_group boolean not null default false;
