alter table wardrobe drop constraint wardrobe_slot_check;
alter table wardrobe add constraint wardrobe_slot_check check(slot in ('badge','felt','back','trim','rare','clap','deco','winx'));
