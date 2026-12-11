# TeamTerpsis

Εφαρμογή για την ομάδα ΑΟ ΤΕΡΨΙΘΕΑ ΓΛΥΦΑΔΑΣ.

| Φάκελος | Τι είναι |
|---|---|
| `backend/` | Spring Boot 3 (Java 21) + PostgreSQL. Δες `backend/README.md`. |
| `frontend/` | Angular. Δες `frontend/README.md`. |

## Ενημέρωση του repository

Η δουλειά γίνεται στα δύο projects (`team-backend`, `team-frontend`), το καθένα με το δικό του git.
Αφού κάνεις commit εκεί, τρέξε από αυτόν τον φάκελο:

```
./sync.sh
```

Φέρνει τα νέα commits και των δύο εδώ (στους φακέλους `backend/` και `frontend/`) και κάνει push στο GitHub.

## Ανέβασμα σε server

Δες το `DEPLOY.md` (Oracle Cloud, Docker).
