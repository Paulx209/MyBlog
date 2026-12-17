#!/bin/bash
set -euo pipefail
umask 077
backup_dir=/srv/backups/my-blog
mkdir -p "$backup_dir"
stamp=$(date -u +%Y%m%dT%H%M%SZ)
target="$backup_dir/my-blog-$stamp.sql.gz"
mysqldump --protocol=socket --single-transaction --routines --triggers --events \
  --set-gtid-purged=OFF --no-tablespaces my_blog | gzip > "$target.partial"
mv "$target.partial" "$target"
sha256sum "$target" > "$target.sha256"
printf 'Database backup completed: %s\n' "$target"
