#!/bin/sh
set -eu
umask 077
: "${PGDATABASE:?Set PGDATABASE}"
: "${BACKUP_DIR:?Set BACKUP_DIR to a private directory}"
mkdir -p "$BACKUP_DIR"
tmp=$(mktemp "$BACKUP_DIR/.kibord.XXXXXXXX")
trap 'rm -f "$tmp"' EXIT
pg_dump --format=custom --no-owner --no-acl --file="$tmp"
pg_restore --list "$tmp" >/dev/null
out="$BACKUP_DIR/kibord-$(date -u +%Y%m%dT%H%M%SZ)-$$.dump"
mv "$tmp" "$out"
printf '%s\n' "$out"
