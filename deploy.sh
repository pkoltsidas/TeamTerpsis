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
  TMP="$FILE.tmp"
  # Πρώτα σε προσωρινό αρχείο και όχι «pg_dump | gzip»: σε pipe το set -e βλέπει μόνο το gzip,
  # οπότε ένα pg_dump που αποτυγχάνει θα άφηνε σιωπηλά άδειο ή μισό backup.
  if ! docker compose exec -T db pg_dump -U teamapp teamapp > "$TMP"; then
    rm -f "$TMP"
    echo "Το backup της βάσης απέτυχε. Το deploy σταμάτησε (δεν άλλαξε τίποτα)."
    exit 1
  fi
  # Το pg_dump γράφει αυτή τη γραμμή στο τέλος: αν λείπει, το αρχείο κόπηκε στη μέση.
  if ! grep -q "PostgreSQL database dump complete" "$TMP"; then
    rm -f "$TMP"
    echo "Ελλιπές backup της βάσης. Το deploy σταμάτησε (δεν άλλαξε τίποτα)."
    exit 1
  fi
  if ! gzip -c "$TMP" > "$FILE"; then
    rm -f "$TMP" "$FILE"
    echo "Η συμπίεση του backup απέτυχε. Το deploy σταμάτησε (δεν άλλαξε τίποτα)."
    exit 1
  fi
  rm -f "$TMP"
  echo "Backup βάσης: $FILE ($(du -h "$FILE" | cut -f1))"

  # Κρατάμε μόνο τα 20 πιο πρόσφατα (το όνομα έχει ημερομηνία, άρα η αλφαβητική σειρά είναι και χρονολογική)
  ls -1 backups/teamapp-*.sql.gz | sort -r | tail -n +21 | while read -r OLD; do rm -f "$OLD"; done
fi

BEFORE=$(git rev-parse --short HEAD)
git pull --ff-only origin "$BRANCH"
AFTER=$(git rev-parse --short HEAD)
echo "Έκδοση: $BEFORE → $AFTER ($BRANCH)"

docker compose up -d --build
docker image prune -f > /dev/null
docker compose ps
