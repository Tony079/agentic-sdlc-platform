#!/usr/bin/env bash
# Garuda pilot database backup: a compressed pg_dump of the sdlc database, kept 14 days on the VM and copied to a
# Cloud Storage bucket when BACKUP_BUCKET is set in .env (gs://your-bucket). Run from the repository root; the
# garuda-backup.timer installed by vm-setup.sh runs it daily.
#
# Restore (into an empty database, stack stopped except db): see docs/operations/database-backup-and-restore.md.
set -euo pipefail
cd "$(dirname "$0")/../.."

BACKUP_DIR="${BACKUP_DIR:-$HOME/garuda-backups}"
mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
FILE="$BACKUP_DIR/sdlc-$STAMP.dump"

COMPOSE=(docker compose -f docker-compose.yml -f deploy/gcp/docker-compose.gcp.yml)
"${COMPOSE[@]}" exec -T db pg_dump -U postgres -d sdlc -Fc > "$FILE"
echo "Backup written: $FILE ($(du -h "$FILE" | cut -f1))"

BUCKET="$(grep -E '^BACKUP_BUCKET=' .env 2>/dev/null | cut -d= -f2- || true)"
if [ -n "${BUCKET}" ]; then
  gcloud storage cp "$FILE" "${BUCKET%/}/db/" && echo "Copied to ${BUCKET%/}/db/"
fi

find "$BACKUP_DIR" -name 'sdlc-*.dump' -mtime +14 -delete
