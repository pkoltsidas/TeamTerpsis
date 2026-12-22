# TeamTerpsis

Εφαρμογή για την ομάδα ΑΟ ΤΕΡΨΙΘΕΑ ΓΛΥΦΑΔΑΣ.

| Φάκελος | Τι είναι |
|---|---|
| `backend/` | Spring Boot 3 (Java 21) + PostgreSQL. Δες `backend/README.md`. Άνοιξέ το στο IntelliJ. |
| `frontend/` | Angular. Δες `frontend/README.md`. Τοπικά: `cd frontend && npm install && npx ng serve`. |

## Branches και περιβάλλοντα

| Branch | Περιβάλλον | Πότε αλλάζει |
|---|---|---|
| `develop` | **QA** server (δοκιμές) | κάθε φορά που κάνεις push στο `develop` |
| `master` | **PROD** server | μόνο με `./promote.sh`, αφού εγκριθεί το QA |

## Ροή μιας αλλαγής

1. Δουλεύεις στο branch **`develop`**: αλλαγή, δοκιμή τοπικά, commit, `git push`.
2. Στον QA server: `./deploy.sh` → οι testers δοκιμάζουν.
3. Όταν το QA είναι εντάξει, στο Mac: `./promote.sh` (περνάει το `develop` στο `master` και κάνει push).
4. Στον PROD server: `./deploy.sh` (κρατάει πρώτα backup της βάσης).

Ποτέ commit απευθείας στο `master`.

## Ανέβασμα σε server

Δες το `DEPLOY.md` (Oracle Cloud, Docker).
