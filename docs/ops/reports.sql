\set ON_ERROR_STOP on
begin read only;
select r.reporter,r.target,u.username,r.context,r.reason,r.created_at
from reports r join users u on u.id=r.target
where r.confirmed is null order by r.created_at limit 50;
commit;
