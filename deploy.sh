#!/bin/sh
# Τρέχει ΣΤΟΝ SERVER. Φέρνει την τελευταία έκδοση του branch του server και ξαναχτίζει.
#   QA server   → branch develop
#   PROD server → branch master (πριν από κάθε ανέβασμα κρατάει backup της βάσης και της MongoDB)
set -e
cd "$(dirname "$0")"

BRANCH=$(git rev-parse --abbrev-ref HEAD)
case "$BRANCH" in
  develop|master) ;;
  *) echo "Ο server είναι στο branch '$BRANCH'. Περιμένω develop (QA) ή master (PROD)."; exit 1 ;;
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

# Backup της MongoDB (καταγραφή πληρωμών), με τον ίδιο κανόνα: αν αποτύχει, δεν συνεχίζουμε.
if [ "$BRANCH" = "master" ] && docker compose ps --status running --services 2>/dev/null | grep -qx mongo; then
  mkdir -p backups
  FILE="backups/audit-$(date +%F-%H%M).archive.gz"
  TMP="$FILE.tmp"
  # Ο κωδικός διαβάζεται μέσα στο container (από το environment του), όχι από αυτό το script.
  if ! docker compose exec -T mongo sh -c 'mongodump --quiet --archive --gzip --db teamapp_audit \
        -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' > "$TMP"; then
    rm -f "$TMP"
    echo "Το backup της MongoDB απέτυχε. Το deploy σταμάτησε (δεν άλλαξε τίποτα)."
    exit 1
  fi
  # Ελέγχει ότι το συμπιεσμένο αρχείο είναι ολόκληρο (ένα dump που κόπηκε στη μέση αποτυγχάνει εδώ).
  if [ ! -s "$TMP" ] || ! gzip -t "$TMP" 2>/dev/null; then
    rm -f "$TMP"
    echo "Ελλιπές backup της MongoDB. Το deploy σταμάτησε (δεν άλλαξε τίποτα)."
    exit 1
  fi
  mv "$TMP" "$FILE"
  echo "Backup MongoDB: $FILE ($(du -h "$FILE" | cut -f1))"
  ls -1 backups/audit-*.archive.gz | sort -r | tail -n +21 | while read -r OLD; do rm -f "$OLD"; done
fi

BEFORE=$(git rev-parse --short HEAD)
git pull --ff-only origin "$BRANCH"
AFTER=$(git rev-parse --short HEAD)
echo "Έκδοση: $BEFORE → $AFTER ($BRANCH)"

docker compose build
# Logs πληρωμών: ο ./logs γίνεται /app/logs στο backend, που τρέχει ως χρήστης «app» (όχι root).
# Αν τον φτιάξει το Docker ανήκει στον root και το backend δεν θα μπορεί να γράψει, οπότε τον δίνουμε στον «app».
mkdir -p logs
docker compose run --rm --no-deps --user root --entrypoint chown backend app /app/logs
docker compose up -d
docker image prune -f > /dev/null
docker compose ps
