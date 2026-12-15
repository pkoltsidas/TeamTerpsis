# Team App: backend (Spring Boot)

Backend για το app της ποδοσφαιρικής ομάδας: ανακοινώσεις, αγώνες, βαθμολογία, ρόστερ.
Δύο ρόλοι: **ADMIN** (ανεβάζει) και **USER** (βλέπει). Ανοιχτή εγγραφή με email και κωδικό.

## Τι χρειάζεσαι

- Java 21
- Maven 3.9+ (ή το IntelliJ IDEA, που έχει ενσωματωμένο Maven)

## Εκκίνηση (ανάπτυξη)

```bash
export ADMIN_EMAIL=admin@omada.gr
export ADMIN_PASSWORD='ενας-δυνατος-κωδικος'
export JWT_SECRET='τουλαχιστον-32-τυχαιοι-χαρακτηρες-εδω!!'

mvn spring-boot:run
```

Η βάση δεδομένων είναι PostgreSQL (`localhost:5432/teamapp`, χρήστης `teamapp`).
Τοπικά: Postgres.app και μία φορά `CREATE USER teamapp; CREATE DATABASE teamapp OWNER teamapp;`.
Οι πίνακες φτιάχνονται μόνοι τους. Στην πρώτη εκκίνηση δημιουργείται αυτόματα ο admin.
Τα tests τρέχουν σε H2 στη μνήμη και δεν χρειάζονται PostgreSQL.

Windows (PowerShell): `$env:ADMIN_EMAIL="admin@omada.gr"` κ.λπ.

Tests: `mvn test`

## Παραγωγή με PostgreSQL

```bash
export DB_URL=jdbc:postgresql://HOST:5432/teamapp
export DB_USER=teamapp
export DB_PASSWORD=...
export JWT_SECRET=...            # ΥΠΟΧΡΕΩΤΙΚΟ στην παραγωγή
export CORS_ORIGINS=https://to-app-sou.gr
export FRONTEND_URL=https://to-app-sou.gr   # για τους συνδέσμους στα email
export MAIL_HOST=smtp.example.com          # χωρίς αυτό τα email γράφονται μόνο στο log
export MAIL_PORT=587
export MAIL_USERNAME=...
export MAIL_PASSWORD=...
export MAIL_FROM='ΑΟ Τερψιθέα Γλυφάδας <no-reply@to-app-sou.gr>'
mvn clean package && java -jar target/team-app-0.1.0.jar
```

## Endpoints

Όλα τα endpoints εκτός από τα `/api/auth/**` θέλουν header `Authorization: Bearer <token>`.

### Σύνδεση
| Μέθοδος | URL | Body | Σημείωση |
|---|---|---|---|
| POST | `/api/auth/register` | `{fullName, email, password}` | κωδικός ≥ 8 χαρακτήρες, επιστρέφει `{token, user}` |
| POST | `/api/auth/login` | `{email, password}` | επιστρέφει `{token, user}` |
| POST | `/api/auth/password/forgot` | `{email}` | στέλνει σύνδεσμο αλλαγής κωδικού· πάντα 202 (δεν φαίνεται αν υπάρχει το email) |
| POST | `/api/auth/password/reset/verify` | `{token}` | 204 αν ο σύνδεσμος ισχύει, 400 (`code: INVALID_RESET_LINK`) αν όχι |
| POST | `/api/auth/password/reset` | `{token, newPassword}` | 204· ακυρώνει όλες τις συνδέσεις του χρήστη |
| GET | `/api/me` | | ο συνδεδεμένος χρήστης (με `role`) |

Με την εγγραφή στέλνεται email καλωσορίσματος. Ο σύνδεσμος αλλαγής κωδικού ισχύει 30 λεπτά, για μία χρήση.

### Χρήστες (όλοι οι συνδεδεμένοι)
| Μέθοδος | URL | Οθόνη |
|---|---|---|
| GET | `/api/home` | Αρχική: επόμενος αγώνας, τελευταίο αποτέλεσμα, θέση, 3 ανακοινώσεις |
| GET | `/api/announcements` | Ανακοινώσεις (καρφιτσωμένες πρώτες) |
| GET | `/api/announcements/{id}` | Μία ανακοίνωση |
| GET | `/api/matches?view=upcoming` | Αγώνες μας: επόμενοι (`results` = αποτελέσματα). Όμιλος: `league-upcoming`, `league-results`. Όλοι χρονολογικά: `all` |
| GET | `/api/matches/{id}` | Λεπτομέρειες αγώνα: `{match, events, starters, bench}` |
| GET | `/api/standings` | Βαθμολογία |
| GET | `/api/players` | Ρόστερ (ενεργοί παίκτες) |
| GET | `/api/players/stats` | Στατιστικά σεζόν: συμμετοχές, λεπτά, γκολ, ασίστ, κίτρινες, κόκκινες |
| GET | `/api/players/{id}` | Παίκτης: `{player, totals, matches}` (αγώνας-αγώνας) |
| GET | `/api/staff` | Τεχνικό επιτελείο (ενεργοί) |
| GET | `/api/teams` | Ομάδες της κατηγορίας |
| GET | `/api/about` | «Η Ομάδα»: `{facts, intro, history, values, updatedAt}` |

### Admin
| Μέθοδος | URL | Body |
|---|---|---|
| POST / PUT / DELETE | `/api/admin/announcements[/{id}]` | `{title, body, imageUrl?, pinned}` |
| POST / PUT / DELETE | `/api/admin/teams[/{id}]` | `{name, logoUrl?, ourTeam}` |
| POST / PUT / DELETE | `/api/admin/matches[/{id}]` | `{homeTeamId, awayTeamId, kickoff: "2026-12-14T15:00:00", venue?, round?}` |
| GET | `/api/admin/rounds` | όλες οι αγωνιστικές με τους αγώνες τους |
| GET | `/api/admin/rounds/summary` | μόνο οι αγωνιστικές: `[{round, finished, total}]` |
| GET | `/api/admin/rounds/{round}` | οι αγώνες μίας αγωνιστικής: `{round, finished, total, matches}` |
| PUT | `/api/admin/matches/{id}/result` | `{homeScore, awayScore}`: καταχώριση ή διόρθωση σκορ· ενημερώνει αυτόματα τη βαθμολογία |
| PUT | `/api/admin/matches/{id}/status` | `{status: "POSTPONED" \| "SCHEDULED"}`: αναβολή ή ακύρωση σκορ |
| POST | `/api/admin/matches/{id}/events` | `{type, minute, teamId, playerId?, playerName?, otherPlayerId?, otherPlayerName?}` |
| DELETE | `/api/admin/matches/{id}/events/{eventId}` | |
| PUT | `/api/admin/matches/{id}/lineup` | `{starters: [{playerId, number}...], bench: [...]}`: αντικαθιστά όλη τη σύνθεση. `number` 1–20, μοναδικό ανά αγώνα. Μόνο σε αγώνες της ομάδας μας (όπως και τα γεγονότα) |
| GET / POST / PUT / DELETE | `/api/admin/players[/{id}]` | `{firstName, lastName, shirtNumber?, position, photoUrl?, active?}` |
| PUT | `/api/admin/about` | `{facts: [{label, value}], intro: [κείμενο...], history: [{year, title, text}], values: [{title, text}]}`: αντικαθιστά όλη τη σελίδα |
| GET / DELETE | `/api/admin/users[/{id}]` | λίστα χρηστών, αφαίρεση χρήστη |

Γεγονότα (`type`): `GOAL`, `PENALTY_GOAL`, `OWN_GOAL`, `YELLOW_CARD`, `RED_CARD`, `SUBSTITUTION`.
Δικός μας παίκτης → `playerId` (από το ρόστερ), αντίπαλος → `playerName`. `otherPlayer` = ασίστ σε γκολ, αυτός που βγαίνει σε αλλαγή.
Στο αυτογκόλ, `teamId` είναι η ομάδα που ΠΑΙΡΝΕΙ το γκολ. Παίκτης που έχει παίξει σε αγώνα δεν σβήνεται (409): κάν' τον ανενεργό.

`position`: `GOALKEEPER`, `DEFENDER`, `MIDFIELDER`, `FORWARD`.

Κάθε γραμμή του `/api/standings`:
`{position, teamId, teamName, ourTeam, played, wins, draws, losses, goalsFor, goalsAgainst, goalDifference, points}`
(`goalsFor` = γκολ που έβαλε, `goalsAgainst` = γκολ που δέχτηκε).

Σφάλματα: JSON με `status` και `detail` (π.χ. 409 «Υπάρχει ήδη λογαριασμός με αυτό το email»).

## Γρήγορη δοκιμή με curl

```bash
# σύνδεση admin
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@omada.gr","password":"ενας-δυνατος-κωδικος"}' | jq -r .token)

# η δική μας ομάδα και ένας αντίπαλος
curl -X POST localhost:8080/api/admin/teams -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"name":"Η ομάδα μας","ourTeam":true}'
curl -X POST localhost:8080/api/admin/teams -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"name":"Ομάδα Β","ourTeam":false}'

# αγώνας και αποτέλεσμα
curl -X POST localhost:8080/api/admin/matches -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"homeTeamId":1,"awayTeamId":2,"kickoff":"2026-12-14T15:00:00","venue":"Δημοτικό","round":9}'
curl -X PUT localhost:8080/api/admin/matches/1/result -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"homeScore":2,"awayScore":1}'

curl localhost:8080/api/standings -H "Authorization: Bearer $TOKEN"
```

## Δομή

```
gr.team.app
├── model/        entities: AppUser, Team, Match, Player, Announcement (+ enums)
├── repository/   Spring Data JPA
├── dto/          τι στέλνει και τι δέχεται το API (records)
├── service/      AuthService, LeagueService, ContentService, StandingsService
├── security/     JwtService, JwtAuthFilter, LoginAttemptService
├── mail/         αποστολή email (SMTP ή log), κείμενα email, αποστολή μετά το commit
├── config/       SecurityConfig (κανόνες πρόσβασης, CORS), AdminSeeder
├── web/          AuthController, AppController (χρήστες)
│   └── admin/    controllers του admin
└── exception/    χειρισμός σφαλμάτων
```

## Επόμενα βήματα (δεν περιλαμβάνονται ακόμα)

- Επιβεβαίωση email κατά την εγγραφή
- Ανέβασμα φωτογραφιών (τώρα δέχεται URL εικόνας)
- Ειδοποιήσεις push στο κινητό (Web Push / Firebase)
- Migrations με Flyway αντί για `ddl-auto=update`, πριν από την παραγωγή
