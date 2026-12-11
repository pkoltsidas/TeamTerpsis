# Ανέβασμα σε Oracle Cloud (δωρεάν server για QA)

Η εφαρμογή τρέχει με Docker σε έναν server: **PostgreSQL**, **backend** (Spring Boot) και **Caddy**
(σερβίρει το Angular, στέλνει το `/api` στο backend και βγάζει μόνος του HTTPS).

---

## 1. Λογαριασμός και server

1. Κάνε λογαριασμό στο https://www.oracle.com/cloud/free/ . Ζητάει κάρτα μόνο για επιβεβαίωση ταυτότητας·
   δεν χρεώνει όσο μένεις στους πόρους «Always Free». Η **home region** δεν αλλάζει μετά: διάλεξε κάποια κοντινή (π.χ. Frankfurt).
2. Μενού → **Compute → Instances → Create instance**:
   - **Image:** Ubuntu 24.04
   - **Shape:** *Change shape* → **Ampere** → `VM.Standard.A1.Flex`, **2 OCPU / 12 GB** (αρκετό· είναι «Always Free»)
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

```
git clone https://github.com/pkoltsidas/TeamTerpsis.git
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

> Αν το repository είναι private, το `git clone` ζητάει username (`pkoltsidas`) και ως password το **token** του GitHub.

## 6. Ξεκίνημα

```
docker compose up -d --build
```

Η πρώτη φορά αργεί (5–10 λεπτά: κατεβάζει εξαρτήσεις και χτίζει backend και frontend).
Μετά άνοιξε `https://<DOMAIN>`.

Χρήσιμα:

```
docker compose ps                  # τι τρέχει
docker compose logs -f backend     # logs του backend
docker compose logs -f web         # logs του Caddy (π.χ. αν δεν βγαίνει HTTPS)
```

## 7. Ενημέρωση με νέα έκδοση

Στο Mac: commit στα projects και `./sync.sh`. Μετά στον server:

```
cd ~/TeamTerpsis
git pull
docker compose up -d --build
```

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

> **Προσοχή:** `docker compose down -v` σβήνει **και τη βάση**. Για απλό σταμάτημα: `docker compose down` (χωρίς `-v`).

## Αν κάτι δεν δουλεύει

- **Δεν ανοίγει καθόλου η σελίδα:** έλεγξε το βήμα 2 (και τα δύο: Security List **και** iptables).
- **Σφάλμα πιστοποιητικού:** το `DOMAIN` πρέπει να δείχνει στο IP του server και οι θύρες 80/443 να είναι ανοιχτές· δες `docker compose logs web`.
- **«Συμπλήρωσε … στο .env»:** λείπει τιμή στο `.env`.
- **Οι χρήστες αποσυνδέονται σε κάθε restart:** λείπει το `JWT_SECRET`.
