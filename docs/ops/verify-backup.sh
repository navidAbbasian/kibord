#!/bin/sh
set -eu
: "${1:?Pass a dump produced by backup.sh on a trusted host}"
db="kibord_check_$(date +%s)_$$"
createdb "$db"
trap 'dropdb "$db"' EXIT
pg_restore --single-transaction --exit-on-error --no-owner --no-acl --dbname="$db" "$1"
psql -X -v ON_ERROR_STOP=1 -d "$db" -c 'select (select count(*) from users) as accounts, (select count(avatar_photo) from users) as portraits, (select count(*) from wardrobe) as items, (select count(*) from arena_matches) as matches;'
psql -X -d "$db" -f "$(dirname "$0")/dashboard.sql" >/dev/null
