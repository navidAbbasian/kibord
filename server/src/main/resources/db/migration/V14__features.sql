create table feature_rollout (
    feature text primary key check(feature in ('cup','controls','shop','public_rooms')),
    percent int not null check(percent between 0 and 100)
);
insert into feature_rollout values ('cup',100),('controls',100),('shop',100),('public_rooms',100);
