alter table wardrobe add column slot text not null default 'badge'
    check (slot in ('badge','felt','back'));
drop index wearing;
create unique index wearing on wardrobe(user_id, slot) where active;
