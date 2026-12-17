#!/bin/sh
# Daily backup of MySQL + uploaded files. Cron:  30 2 * * * /opt/gram-panchayat/backup.sh
set -e
DEST="${BACKUP_DIR:-/var/backups/gram-panchayat}"; KEEP_DAYS="${KEEP_DAYS:-30}"; STAMP="$(date +%Y%m%d-%H%M)"
mkdir -p "$DEST"
mysqldump --single-transaction --default-character-set=utf8mb4 -u "${DB_USER:-gp_user}" -p"${DB_PASS:?set DB_PASS}" "${DB_NAME:-gram_panchayat}" | gzip > "$DEST/db-$STAMP.sql.gz"
tar czf "$DEST/files-$STAMP.tar.gz" -C / "${UPLOAD_DIR#/}" "${PRIVATE_DIR#/}" 2>/dev/null || tar czf "$DEST/files-$STAMP.tar.gz" /var/lib/gram-panchayat
find "$DEST" -type f -mtime +"$KEEP_DAYS" -delete
echo "Backup done: $DEST ($STAMP)"
