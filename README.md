# EscapeHub

Διαδικτυακή πλατφόρμα συνεργατικών αποστολών μυστηρίου (escape-room challenges) με ανοιχτά δεδομένα από δημόσια APIs.

Εργασία εξαμήνου για το μάθημα Εργαστήριο Τεχνολογίας Λογισμικού, Χειμερινό Εξάμηνο 2026–2027.

## Τεχνολογίες
- Backend: Java, Spring Boot
- Βάση δεδομένων: PostgreSQL
- Έλεγχοι: JUnit, Mockito, Spring Boot Test, PIT
- CI/CD: GitHub Actions, Docker

## Κατάσταση
Το MVP λειτουργεί από άκρη σε άκρη: εγγραφή και είσοδος, ομάδες και ένταξη με invite code, κατάλογος αποστολών, παίξιμο της αποστολής Villa Diodati (γρίφοι, στοιχεία, ημερολόγιο, τελικό στάδιο) και εξωτερικά δεδομένα από Wikidata και Open Library με snapshots. Δες το [CHANGELOG](CHANGELOG.md) και το [QA checklist](docs/qa-checklist.md).

## Ομάδα και διαδικασία
- [Σύνθεση ομάδας και εναλλαγή Scrum Master](docs/team.md)
- [Definition of Done](docs/definition-of-done.md)
- [AI usage log](docs/ai-usage-log.md)
- [Πρότυπο ανάλυσης απαιτήσεων](docs/requirements/_template.md)

## Οδηγίες εγκατάστασης και εκτέλεσης

### Προαπαιτούμενα
- JDK 21
- Docker Desktop (για τη βάση με Docker Compose)
- Git

Εναλλακτικά, αντί για Docker μπορεί να εγκατασταθεί τοπικά PostgreSQL 16 με βάση `escapehub`, χρήστη `escapehub` και κωδικό `escapehub_dev` (port 5432). Δεν μπορούν να τρέχουν και οι δύο τρόποι ταυτόχρονα, γιατί και οι δύο χρησιμοποιούν το port 5432.

### Τοπική εκτέλεση

1. Λήψη του project: `git clone https://github.com/AfroPistik/EscapeHub_26.git`
2. Εκκίνηση βάσης: `docker compose up -d db`
3. Εκκίνηση εφαρμογής: `./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`)
4. Έλεγχος: http://localhost:8080/actuator/health. Πρέπει να δεις `{"status":"UP"}`.

Οι πίνακες της βάσης δημιουργούνται αυτόματα από τα migrations του Flyway όταν ξεκινά η εφαρμογή.

Η σύνδεση με τη βάση ρυθμίζεται με τις μεταβλητές περιβάλλοντος `DB_URL`, `DB_USER`, `DB_PASSWORD`.
Οι προεπιλεγμένες τιμές είναι μόνο για τοπική ανάπτυξη.

### Εκτέλεση με Docker image

Σε κάθε tag `vX.Y.Z` δημοσιεύεται στο GHCR το image της εφαρμογής (backend και χτισμένο frontend) με το ίδιο version tag, και το `docker compose up` τρέχει την εφαρμογή μαζί με την PostgreSQL, χωρίς JDK, Node ή Maven.
Linux/macOS:
```
APP_VERSION=0.3.0 docker compose up
```

Windows PowerShell:
```
$env:APP_VERSION="0.3.0"; docker compose up
```

Χωρίς `APP_VERSION` χρησιμοποιείται το tag `latest`. Η εφαρμογή (UI) ανοίγει στο http://localhost:8080 και ο έλεγχος υγείας είναι το http://localhost:8080/actuator/health (`{"status":"UP"}`).

Το Dockerfile χτίζει πρώτα το frontend (Node) και το αντιγράφει στο `classpath:/static/` του Spring Boot. Η έκδοση και το commit που φαίνονται στο footer δίνονται ως build args (`APP_VERSION`, `COMMIT_HASH`): το workflow δημοσίευσης τα βάζει αυτόματα, ενώ για τοπικό build γράφεις `docker build --build-arg APP_VERSION=local --build-arg COMMIT_HASH=<hash> -t ghcr.io/afropistik/escapehub_26:latest .`

### Tests

`./mvnw verify` (με τη βάση να τρέχει).
Προαιρετικά tests με πραγματικές κλήσεις σε Wikidata και Open Library (δεν τρέχουν στο CI): `./mvnw test -Plive-api-tests`.

## Snapshots εξωτερικών δεδομένων

Οι σωστές απαντήσεις των γρίφων external-lookup προέρχονται από αποθηκευμένα snapshots στο `src/main/resources/snapshots/` και όχι από ζωντανή κλήση σε API, ώστε το αποτέλεσμα να μένει σταθερό (δες το [ADR 004](docs/adr/004-snapshot-first-correct-answers.md)).

- Ανάγνωση: `SnapshotFirstResolver.resolve(puzzleId)`. Fallback σε ζωντανή κλήση μόνο όταν δεν υπάρχει snapshot.
- Επικύρωση: `SnapshotFirstResolver.checkAgainstLive(puzzleId)` συγκρίνει με το API χωρίς να αλλάζει το αποτέλεσμα.
- Ανανέωση (από τη ρίζα του project):
  * Το εργαλείο ανανεώνει μόνο οντότητες που υπάρχουν ήδη στο snapshot (ίδιο id) και δεν γράφει όταν η live απάντηση θα έσβηνε οντότητα ή ιδιότητα. Snapshots με `"refreshable": false` (χειροκίνητες λίστες, π.χ. villa-diodati) παραλείπονται.
  * Το `checkAgainstLive` συγκρίνει με τους ίδιους κανόνες. Περνά από το μητρώο πηγών, άρα μπορεί να εξυπηρετηθεί από την cache τους (έως 10 λεπτά).

  ```
  ./mvnw -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=com.team.external.SnapshotRefreshTool" "-Dexec.args=--puzzle=portrait-spouse"
  ```
  Το εργαλείο δεν γράφει αν χάνεται οντότητα ή ιδιότητα, και παραλείπει snapshots με "refreshable": false.

  Χωρίς `--write` είναι dry-run. Με `--write` γράφει τα αρχεία. Έλεγξε το `git diff` πριν το commit. Στο IntelliJ τρέχεις την κλάση `SnapshotRefreshTool` με Program arguments `--puzzle=<id> [--write]`.

## API

Η περιγραφή της σύμβασης (αιτήματα, απαντήσεις, κωδικοί σφαλμάτων) βρίσκεται στο [`docs/openapi.yaml`](docs/openapi.yaml). Ο παρακάτω πίνακας δείχνει τα endpoints χρηστών και ομάδων. Το openapi περιγράφει όλα τα endpoints του κώδικα, και το `OpenApiSyncIntegrationTest` αποτυγχάνει αν ένα endpoint του κώδικα λείπει από το openapi ή το αντίστροφο (#228).

Η ταυτοποίηση γίνεται με session cookie (`JSESSIONID`). Τα σφάλματα επιστρέφονται σε κοινή μορφή `{ code, message, timestamp, fieldErrors }`.

| Μέθοδος | Διαδρομή | Πρόσβαση | Περιγραφή |
|---------|----------|----------|-----------|
| POST | `/api/auth/register` | Δημόσιο | Εγγραφή χρήστη |
| POST | `/api/auth/login` | Δημόσιο | Είσοδος και δημιουργία session |
| POST | `/api/auth/logout` | Συνδεδεμένος | Έξοδος |
| GET | `/api/users/me` | Συνδεδεμένος | Στοιχεία τρέχοντος χρήστη |
| GET | `/api/auth/me` | Συνδεδεμένος | Deprecated: ίδιο με το `/api/users/me`, αφαιρείται μετά το v1.0.0 (#50, #228) |
| POST | `/api/teams` | Συνδεδεμένος | Δημιουργία ομάδας (ο δημιουργός γίνεται OWNER) |
| GET | `/api/teams/mine` | Συνδεδεμένος | Οι ομάδες μου |
| POST | `/api/teams/join` | Συνδεδεμένος | Ένταξη με invite code |
| GET | `/api/teams/{id}` | Μέλος ομάδας | Λεπτομέρειες ομάδας |
| GET | `/api/teams/{id}/members` | Μέλος ομάδας | Λίστα μελών |
| DELETE | `/api/teams/{id}/members/me` | Μέλος (όχι OWNER) | Αποχώρηση από ομάδα |

## Συνηθισμένα προβλήματα

| Πρόβλημα | Λύση |
|----------|------|
| `Connection refused` ή η εφαρμογή δεν συνδέεται στη βάση | Η βάση δεν τρέχει. Ξεκίνα το container (`docker compose up -d`) ή την υπηρεσία `postgresql-x64-16` |
| Το port 5432 είναι πιασμένο | Τρέχει ήδη άλλη Postgres ή container. Σταμάτα το (`docker compose stop`) |
| `Migration checksum mismatch` | Σβήσε και ξαναφτιάξε τη βάση `escapehub` |
| Σφάλμα Java έκδοσης ή `JAVA_HOME is not defined correctly` | Χρειάζεται Java 21. Έλεγξε με `java -version` και το `JAVA_HOME` |
