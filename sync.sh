#!/bin/sh
# Φέρνει τα τελευταία commits του backend και του frontend στο TeamTerpsis και κάνει push.
set -e
cd "$(dirname "$0")"

BACKEND=/Users/panteliskoltsidas/IdeaProjects/team-backend
FRONTEND=/Users/panteliskoltsidas/Angular/team-frontend

for p in "$BACKEND" "$FRONTEND"; do
  if [ -n "$(git -C "$p" status --porcelain)" ]; then
    echo "Προσοχή: στο $p υπάρχουν αλλαγές χωρίς commit· δεν θα ανέβουν."
  fi
done

git subtree pull --prefix=backend "$BACKEND" master -m "Ενημέρωση backend"
git subtree pull --prefix=frontend "$FRONTEND" master -m "Ενημέρωση frontend"
git push origin master
