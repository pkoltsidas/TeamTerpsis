# Ανέβασμα σε Oracle Cloud: QA και PROD

Δύο δωρεάν servers, ο καθένας με δική του βάση, δικό του `.env` και δικό του domain:

| Server | Branch | Shape (Always Free) | Domain (παράδειγμα) |
|---|---|---|---|
| **QA** | `qa` | 1 OCPU / 6 GB | `qa-152-70-10-20.sslip.io`* ή `qa.terpsithea.gr` |
| **PROD** | `master` | 3 OCPU / 18 GB | `152-70-10-21.sslip.io` ή `terpsithea.gr` |

\* Με sslip.io, οτιδήποτε πριν από το IP είναι ελεύθερο (`qa-152-70-10-20.sslip.io` δείχνει στο `152.70.10.20`).

Σε κάθε server τρέχουν με Docker: **PostgreSQL**, **backend** (Spring Boot) και **Caddy**
(σερβίρει το Angular, στέλνει το `/api` στο backend και βγάζει μόνος του HTTPS).

**Τα βήματα 1–6 γίνονται μία φορά για κάθε server.** Οι διαφορές QA/PROD είναι μόνο στο shape (βήμα 1),
στο branch (βήμα 5) και στις τιμές του `.env`.

---

## 1. Λογαριασμός και server

1. Κάνε λογαριασμό στο https://www.oracle.com/cloud/free/ . Ζητάει κάρτα μόνο για επιβεβαίωση ταυτότητας·
   δεν χρεώνει όσο μένεις στους πόρους «Always Free». Η **home region** δεν αλλάζει μετά: διάλεξε κάποια κοντινή (π.χ. Frankfurt).
2. Μενού → **Compute → Instances → Create instance**:
   - **Image:** Ubuntu 24.04
   - **Shape:** *Change shape* → **Ampere** → `VM.Standard.A1.Flex`: **QA 1 OCPU / 6 GB**, **PROD 3 OCPU / 18 GB**
     (μαζί 4 OCPU / 24 GB = όλο το «Always Free»· μην ξεπεράσεις αυτό το σύνολο)
   - **Όνομα:** `terpsis-qa` / `terpsis-prod`, για να τα ξεχωρίζεις
   - **Networking:** άφησε το προεπιλεγμένο VCN, με **public IPv4 address**
   - **SSH keys:** *Generate a key pair for me* και **κατέβασε το private key** (δεν ξαναδίνεται)
   - Αν βγει «Out of capacity» για Ampere: δοκίμασε άλλο *Availability domain* ή ξανά αργότερα.
3. Σημείωσε το **Public IP** του instance.

## 2. Άνοιγμα θυρών 80 και 443

**α) Στο Oracle Cloud:** Instance → *Subnet* → *Security Lists* → *Default Security List* → **Add Ingress Rules**:

| Source CIDR | IP Protocol | Destination Port |
|---|---|---|
| `0.0.0.0/0` | TCP | `80` |
| `0.0.0.0/0` | TCP | `443` |

**β) Μέσα στον server** (το Ubuntu της Oracle έχει δικό του firewall που τα κόβει). Αφού μπεις με SSH (βήμα 3):

```
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
sudo netfilter-persistent save
```

## 3. Σύνδεση με SSH (από το Mac)

```
chmod 600 ~/Downloads/ssh-key-*.key
ssh -i ~/Downloads/ssh-key-*.key ubuntu@<PUBLIC_IP>
```

## 4. Docker και git στον server

```
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
exit
```
Ξαναμπές με SSH (για να ισχύσει το group) και έλεγξε: `docker compose version`.

## 5. Κώδικας και ρυθμίσεις

QA server:
```
git clone -b qa https://github.com/pkoltsidas/TeamTerpsis.git
```
PROD server:
```
git clone -b master https://github.com/pkoltsidas/TeamTerpsis.git
```
Και στους δύο:
```
cd TeamTerpsis
cp .env.example .env
nano .env
```

Στο `.env`:

- `DOMAIN`: χωρίς δικό σου domain, χρησιμοποίησε το δωρεάν **sslip.io**: IP με παύλες + `.sslip.io`
  (π.χ. IP `152.70.10.20` → `152-70-10-20.sslip.io`). Έτσι παίρνεις κανονικό HTTPS.
  Με δικό σου domain: φτιάξε εγγραφή **A** προς το IP και βάλε εδώ το domain (π.χ. `qa.terpsithea.gr`).
- `DB_PASSWORD`: τρέξε `openssl rand -base64 24` και βάλε το αποτέλεσμα
- `JWT_SECRET`: τρέξε `openssl rand -base64 48` και βάλε το αποτέλεσμα
- `ADMIN_EMAIL`, `ADMIN_PASSWORD`: ο λογαριασμός διαχειριστή (**όχι** `admin123`)
- `MONGO_PASSWORD`: τρέξε `openssl rand -hex 24` (μόνο γράμματα και αριθμοί: μπαίνει σε URL, όπου το `/` και το `+` του base64 χαλάνε τη σύνδεση)

**Διαφορετικές τιμές σε QA και PROD** για `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_PASSWORD` και `MONGO_PASSWORD`.

> Αν το repository είναι private, το `git clone` ζητάει username (`pkoltsidas`) και ως password το **token** του GitHub.

## 6. Ξεκίνημα

```
./deploy.sh
```

Η πρώτη φορά αργεί (5–10 λεπτά: κατεβάζει εξαρτήσεις και χτίζει backend και frontend).
Μετά άνοιξε `https://<DOMAIN>`.

Στο `docker compose ps` το backend πρέπει να δείχνει **(healthy)**. Ο Caddy (`web`) ξεκινά μόνο αφού
το backend απαντήσει, οπότε μετά από κάθε deploy η σελίδα μπορεί να αργήσει λίγο (έως ~1–2 λεπτά).

Χρήσιμα:

```
docker compose ps                  # τι τρέχει
docker compose logs -f backend     # logs του backend
docker compose logs -f web         # logs του Caddy (π.χ. αν δεν βγαίνει HTTPS)
```

## 7. Ενημέρωση με νέα έκδοση

**QA** (μετά από `git push` στο `qa`):
```
cd ~/TeamTerpsis && ./deploy.sh
```

**PROD** (αφού εγκριθεί το QA): στο Mac `./promote.sh`, και μετά στον PROD server:
```
cd ~/TeamTerpsis && ./deploy.sh
```
Στο PROD το `deploy.sh` κρατάει πρώτα backup της βάσης στο `backups/` και ελέγχει ότι είναι πλήρες·
αν το backup αποτύχει, το deploy σταματάει πριν αλλάξει οτιδήποτε. Κρατιούνται τα 20 πιο πρόσφατα.

Η βάση **μένει** (είναι στο volume `db-data`). Νέες στήλες προστίθενται μόνες τους στην εκκίνηση.

## 8. Αντίγραφο ασφαλείας της βάσης

```
mkdir -p ~/TeamTerpsis/backups
docker compose exec -T db pg_dump -U teamapp teamapp | gzip > ~/TeamTerpsis/backups/teamapp-$(date +%F).sql.gz
```

Επαναφορά (σβήνει ό,τι υπάρχει στη βάση του server):

```
gunzip -c backups/teamapp-ΗΜΕΡΟΜΗΝΙΑ.sql.gz | docker compose exec -T db psql -U teamapp teamapp
```

Στο PROD το `./deploy.sh` κρατάει αυτόματα πριν από κάθε ανέβασμα backup της PostgreSQL
(`backups/teamapp-….sql.gz`) και της MongoDB (`backups/audit-….archive.gz`), τα 20 πιο πρόσφατα από το καθένα.
Αν κάποιο backup αποτύχει, το deploy σταματάει χωρίς να αλλάξει τίποτα. Επαναφορά της MongoDB:

```
docker compose exec -T mongo sh -c 'mongorestore --archive --gzip --drop -u teamapp -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' < backups/audit-ΗΜΕΡΟΜΗΝΙΑ.archive.gz
```

> **Προσοχή:** `docker compose down -v` σβήνει **και τη βάση** (και τη MongoDB). Για απλό σταμάτημα: `docker compose down` (χωρίς `-v`).

## 9. Πληρωμές (Viva Wallet)

Τα μέλη πληρώνουν τη μηνιαία συνδρομή από *Ρυθμίσεις λογαριασμού → Συνδρομή*. Η κάρτα συμπληρώνεται στη σελίδα
της Viva, όχι στο app. Χωρίς τα κλειδιά της Viva το app δουλεύει κανονικά: απλώς δεν υπάρχει κουμπί πληρωμής,
και ο admin καταχωρεί πληρωμές με μετρητά από *Admin → Συνδρομές*.

**QA:** λογαριασμός δοκιμών στο https://demo.vivapayments.com (χωρίς πραγματικά χρήματα), `VIVA_ENV=demo`.
**PROD:** κανονικός λογαριασμός Viva, `VIVA_ENV=live`. Τα live κλειδιά μπαίνουν **μόνο** στο `.env` του PROD.
Το `VIVA_ENV=fake` είναι μόνο για τοπικές δοκιμές: στον server το backend δεν ξεκινάει με αυτό (`APP_ON_SERVER=true`).

Στον λογαριασμό της Viva:

1. **Settings → API Access → Smart Checkout Credentials:** φτιάξε client ID / secret → `VIVA_CLIENT_ID`, `VIVA_CLIENT_SECRET`.
2. **Sales → Online Payments → Websites / Apps → New website/app** (payment source):
   - Domain: το `DOMAIN` του server, με HTTPS
   - Integration method: **Redirection** (Smart Checkout)
   - Success URL: `https://<DOMAIN>/payment/success`
   - Failure URL: `https://<DOMAIN>/payment/failure`
   - Ο 4ψήφιος κωδικός του source → `VIVA_SOURCE_CODE`
3. **Webhook** (ολοκληρώνει την πληρωμή ακόμα κι αν ο χρήστης κλείσει τον browser):
   - **Settings → API Access:** το Merchant ID φαίνεται πάνω-πάνω· το API Key με *Generate / Show API Key*
     → `VIVA_MERCHANT_ID`, `VIVA_API_KEY`. Κάνε `./deploy.sh` **πριν** δηλώσεις το webhook (το *Verify* τα χρειάζεται).
   - Settings → API Access → **Webhooks → Create Webhook**: URL `https://<DOMAIN>/api/payments/viva/webhook`,
     event **Transaction Payment Created**. Πάτα *Verify* και μετά αποθήκευση.
   - Το webhook θέλει δημόσιο HTTPS: δοκιμάζεται στον QA, όχι τοπικά. Δέχεται έως 60 κλήσεις/λεπτό ανά IP.

Το αρχικό μηνιαίο ποσό είναι `SUBSCRIPTION_AMOUNT_CENTS` (σε λεπτά, 1000 = 10 €). Μετά αλλάζει από *Admin → Συνδρομές*.

**Επιστροφή χρημάτων:** τα χρήματα επιστρέφονται από τη Viva (Sales → Transactions → η πληρωμή → *Refund*).
Μετά, στο app, *Admin → Συνδρομές → Πρόσφατες πληρωμές → Ακύρωση*: η πληρωμή δεν μετράει πια στη συνδρομή
και αφαιρούνται οι πόντοι που είχε δώσει. Τα δύο βήματα είναι ανεξάρτητα: η ακύρωση στο app δεν επιστρέφει χρήματα.

**Έλεγχος μετά το deploy:**

1. Στον λογαριασμό ενός μέλους (*Ρυθμίσεις λογαριασμού → Συνδρομή*) εμφανίζεται «Πληρωμή με κάρτα».
   Αν όχι, λείπει κάποιο από `VIVA_CLIENT_ID`, `VIVA_CLIENT_SECRET`, `VIVA_SOURCE_CODE`.
2. Μόνο στο QA: πλήρωσε με κάρτα δοκιμών της Viva (δες «test cards» στο developer.viva.com). Το app γυρίζει
   στο `/payment/success` και η συνδρομή δείχνει «Ενεργή έως …».
3. Μόνο στο QA: ακύρωσε την πληρωμή από *Admin → Συνδρομές*: η συνδρομή λήγει ξανά και οι πόντοι φεύγουν.

## 10. Καταγραφή πληρωμών (audit)

Κάθε βήμα μιας πληρωμής καταγράφεται σε δύο σημεία:

- **MongoDB** (service `mongo`, collection `payment_audit`): όλη η εγγραφή. Κάθε κλήση στη Viva (αίτημα,
  απάντηση, χρόνος, σφάλμα), κάθε webhook όπως ήρθε (με την IP), η επιστροφή του χρήστη από τη Viva, και οι
  αποφάσεις του app: νέα πληρωμή, ολοκλήρωση, λάθος ποσό, μετρητά, ακύρωση από τον admin.
  Οι εγγραφές μιας πληρωμής μοιράζονται το `paymentId`, και όσες έγιναν στο ίδιο αίτημα το `correlationId`.
- **`logs/payments.log`** στον server: μία γραμμή JSON ανά βήμα (χωρίς τα body), ένα αρχείο ανά μέρα, 90 μέρες.

**Τα μυστικά δεν αποθηκεύονται ποτέ:** headers `Authorization`, tokens, client secret, API key, το κλειδί
του webhook και κωδικοί γράφονται ως `***` πριν φτάσουν στη Mongo ή στο αρχείο.

**Χρόνος διατήρησης:** `PAYMENT_AUDIT_RETENTION_DAYS` στο `.env` (προεπιλογή 1825 = 5 χρόνια). Μετά η Mongo
σβήνει μόνη της τις παλιές εγγραφές. Αλλαγή: νέα τιμή στο `.env` και `./deploy.sh`.

**Η καταγραφή δεν επηρεάζει ποτέ μια πληρωμή.** Αν η Mongo δεν απαντά, η εγγραφή γράφεται ολόκληρη στο
`logs/payments.log` με τη σήμανση `AUDIT_FALLBACK`. Μόνη εξαίρεση: το backend περιμένει τη Mongo να είναι
έτοιμη πριν ξεκινήσει (`docker compose ps`).

Οι εγγραφές μιας πληρωμής, από το app: *Admin → Συνδρομές → Πρόσφατες πληρωμές → Ιστορικό*.
Από τον server (ζητάει το `MONGO_PASSWORD`):

```
docker compose exec mongo mongosh -u teamapp -p --authenticationDatabase admin teamapp_audit
db.payment_audit.find({paymentId: "PY…"}).sort({at: 1})
db.payment_audit.find({transactionId: "…"}).sort({at: 1})
```

Τα logs πληρωμών:

```
tail -f logs/payments.log
grep AUDIT_FALLBACK logs/payments.log      # εγγραφές που δεν έφτασαν στη Mongo
```

## 11. Χορηγοί

Τα λογότυπα και η λίστα (`sponsors/sponsors.yml`) είναι στον φάκελο `sponsors/` του repository και
εμφανίζονται στο κάτω μέρος κάθε σελίδας. Αλλάζουν χωρίς build:

1. Βάλε το λογότυπο στο `sponsors/` (jpg, jpeg, png ή webp· όχι svg) και μία γραμμή στο `sponsors.yml`
   (όνομα, αρχείο, και προαιρετικά σύνδεσμο `https://`). Η σειρά του αρχείου είναι η σειρά στη σελίδα.
2. `git push` και στον server `./deploy.sh`.

Για αλλαγή μόνο στον server (χωρίς git): άλλαξε τα αρχεία στο `~/TeamTerpsis/sponsors/` και
`docker compose restart backend`. Στο επόμενο `./deploy.sh` όμως ισχύει ό,τι είναι στο git.

Έλεγχος: `docker compose logs backend | grep Χορηγοί` δείχνει «Χορηγοί: N από /app/sponsors»· όποια
εγγραφή είναι λάθος (λείπει το αρχείο, σύνδεσμος χωρίς https κ.λπ.) γράφεται εκεί με τον λόγο και παραλείπεται.

## Αν κάτι δεν δουλεύει

- **Δεν ανοίγει καθόλου η σελίδα:** έλεγξε το βήμα 2 (και τα δύο: Security List **και** iptables).
- **Σφάλμα πιστοποιητικού:** το `DOMAIN` πρέπει να δείχνει στο IP του server και οι θύρες 80/443 να είναι ανοιχτές· δες `docker compose logs web`.
- **«Συμπλήρωσε … στο .env»:** λείπει τιμή στο `.env`.
- **Οι χρήστες αποσυνδέονται σε κάθε restart:** λείπει το `JWT_SECRET`.
- **Η πληρωμή έγινε στη Viva αλλά η συνδρομή δεν ενημερώθηκε:** `docker compose logs backend | grep -i viva`
  (λάθος κλειδιά, λάθος `VIVA_ENV`, ή διαφορετικό ποσό). Ο admin μπορεί να την καταχωρήσει από *Admin → Συνδρομές*.
- **Το backend δεν ξεκινάει και το `mongo` είναι unhealthy:** `docker compose logs mongo` (συνήθως λείπει ή άλλαξε
  το `MONGO_PASSWORD`: ο κωδικός ορίζεται μόνο στην πρώτη εκκίνηση της MongoDB).
- **Backend (unhealthy) στο `docker compose ps`:** δες `docker compose logs backend` (συνήθως πρόβλημα σύνδεσης με τη βάση ή λάθος τιμή στο `.env`).
