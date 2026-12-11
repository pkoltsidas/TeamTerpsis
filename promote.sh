#!/bin/sh
# Τρέχει ΣΤΟ MAC. Περνάει ό,τι είναι στο qa στο master (για το PROD) και τα ανεβάζει στο GitHub.
# Μετά: στον PROD server  ./deploy.sh
set -e
cd "$(dirname "$0")"

[ -z "$(git status --porcelain)" ] || { echo "Υπάρχουν αλλαγές χωρίς commit. Κάνε πρώτα commit."; exit 1; }

START=$(git rev-parse --abbrev-ref HEAD)
git fetch origin
git checkout -q qa
git pull -q --ff-only origin qa

echo "Θα περάσουν στο PROD:"
git log --oneline origin/master..qa
printf "Συνέχεια; [ν/Ο] "
read answer
case "$answer" in ν|Ν|y|Y) ;; *) git checkout -q "$START"; echo "Ακυρώθηκε."; exit 0 ;; esac

git checkout -q master
git pull -q --ff-only origin master
git merge --no-edit qa
git push origin master qa
git checkout -q "$START"
echo "Έτοιμο. Στον PROD server: ./deploy.sh"
