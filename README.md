# Team App: frontend (Angular)

Το app της ομάδας για κινητό: Αρχική, Ανακοινώσεις, Αγώνες, Βαθμολογία, Ρόστερ, και περιοχή Admin.
Μιλάει με το Spring Boot backend (`team-backend`).

Angular 22 · standalone components · signals · `httpResource` · zoneless.

## Εκκίνηση (ανάπτυξη)

1. Ξεκίνα πρώτα το backend (θύρα 8080), δες το README του `team-backend`.
2. Μετά:

```bash
npm install
npm start          # http://localhost:4200
```

Οι κλήσεις στο `/api` προωθούνται αυτόματα στο `http://localhost:8080` (`proxy.conf.json`),
οπότε δεν χρειάζεται ρύθμιση CORS στην ανάπτυξη.

Σύνδεση ως admin με το `ADMIN_EMAIL` / `ADMIN_PASSWORD` που έδωσες στο backend.
Το γρανάζι πάνω δεξιά στην Αρχική ανοίγει τη Διαχείριση (το βλέπει μόνο ο admin).

## Πρώτα βήματα ως admin

1. **Ομάδες:** πρόσθεσε τη δική σας ομάδα (τσέκαρε «Αυτή είναι η δική μας ομάδα») και όλους τους αντιπάλους της κατηγορίας.
2. **Αγώνες:** πέρασε το πρόγραμμα όλης της κατηγορίας, όχι μόνο τους δικούς σας, για να βγαίνει σωστή βαθμολογία.
3. **Αποτελέσματα:** μετά από κάθε αγωνιστική πέρασε τα σκορ· η βαθμολογία ενημερώνεται μόνη της.
4. **Ρόστερ** και **Ανακοινώσεις:** όποτε χρειάζεται.

## Αλλαγές που θα θέλεις να κάνεις

| Τι | Πού |
|---|---|
| Όνομα ομάδας στην κορυφή | `src/app/core/config.ts` → `TEAM_NAME` (και `<title>` στο `src/index.html`) |
| Χρώματα | `src/styles.scss`, οι μεταβλητές στην αρχή (`--green`, `--lime`, …) |
| Διεύθυνση του API | `src/app/core/config.ts` → `API_BASE` |

## Build για παραγωγή

```bash
npm run build      # βγαίνει στο dist/team-frontend/browser
```

Ο πιο απλός τρόπος: ο ίδιος server σερβίρει τα αρχεία και προωθεί το `/api` στο backend.
Παράδειγμα Nginx:

```nginx
server {
    listen 80;
    server_name to-app-sou.gr;
    root /var/www/team-frontend/browser;

    location /api/ {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
    }

    # Angular routing: κάθε άλλη διεύθυνση πάει στο index.html
    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

Αν το frontend και το backend είναι σε διαφορετικά domains, βάλε στο `API_BASE` την πλήρη διεύθυνση
(π.χ. `https://api.to-app-sou.gr/api`) και στο backend `CORS_ORIGINS=https://to-app-sou.gr`.

## Δομή

```
src/app
├── core/        config, models, AuthService, interceptor (token), guards, AdminApi, format (ημερομηνίες κ.λπ.)
├── layout/      Shell: οι οθόνες του χρήστη με το κάτω μενού
├── pages/       login, register, home, news, matches, standings, roster
├── admin/       admin-shell (καρτέλες) + results, announcements, matches, teams, players, users
└── shared/      Crest (σήμα ομάδας)
```

## Επόμενα βήματα

- **Εγκατάσταση στο κινητό (PWA):** `ng add @angular/pwa`, μετά «Προσθήκη στην αρχική οθόνη».
- Ειδοποιήσεις push για νέες ανακοινώσεις και αποτελέσματα (θέλει και υποστήριξη στο backend).
- Ανέβασμα φωτογραφιών αντί για σύνδεσμο.
