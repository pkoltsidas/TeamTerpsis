#!/bin/sh
# Τρέχει ΣΤΟΝ SERVER. Φέρνει την τελευταία έκδοση του branch του server και ξαναχτίζει.
#   QA server   → branch qa
#   PROD server → branch master (πριν από κάθε ανέβασμα κρατάει backup της βάσης)
set -e
cd "$(dirname "$0")"

BRANCH=$(git rev-parse --abbrev-ref HEAD)
case "$BRANCH" in
  qa|master) ;;
  *) echo "Ο server είναι στο branch '$BRANCH'. Περιμένω qa (QA) ή master (PROD)."; exit 1 ;;
esac
[ -f .env ] || { echo "Λείπει το .env (δες .env.example)."; exit 1; }

if [ "$BRANCH" = "master" ] && docker compose ps --status running --services 2>/dev/null | grep -qx db; then
  mkdir -p backups
  FILE="backups/teamapp-$(date +%F-%H%M).sql.gz"
  docker compose exec -T db pg_dump -U teamapp teamapp | gzip > "$FILE"
  echo "Backup βάσης: $FILE"
fi

BEFORE=$(git rev-parse --short HEAD)
git pull --ff-only origin "$BRANCH"
AFTER=$(git rev-parse --short HEAD)
echo "Έκδοση: $BEFORE → $AFTER ($BRANCH)"

docker compose up -d --build
docker image prune -f > /dev/null
docker compose ps
