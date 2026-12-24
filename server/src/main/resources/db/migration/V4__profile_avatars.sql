-- One current portrait per player. Existing accounts keep the default; no original files.
alter table users add column avatar text not null default '',
    add column avatar_photo bytea,
    add constraint avatar_photo_size check (octet_length(avatar_photo) <= 131072);
create unique index users_photo_ref on users(avatar) where avatar_photo is not null;
