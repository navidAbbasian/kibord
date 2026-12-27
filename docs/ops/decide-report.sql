\set ON_ERROR_STOP on
begin;
set local lock_timeout='3s';
update reports set confirmed=:'decision'='confirmed'
where reporter=:'reporter'::uuid and target=:'target'::uuid and context=:'context'
and confirmed is null and :'decision' in ('confirmed','dismissed')
returning target,confirmed;
commit;
