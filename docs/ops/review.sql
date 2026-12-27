\set ON_ERROR_STOP on
begin;
set local lock_timeout='3s';
update bank_proposals set status=:'decision'
where id=:'proposal'::bigint and status='pending' and :'decision' in ('approved','rejected')
returning id,game,status;
commit;
