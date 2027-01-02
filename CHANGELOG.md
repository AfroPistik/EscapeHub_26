# Changelog

Όλες οι σημαντικές αλλαγές του project καταγράφονται εδώ.
Η μορφή βασίζεται στο [Keep a Changelog](https://keepachangelog.com/el/1.1.0/).

## [Unreleased]
### Άλλαξαν
- Frontend: ονόματα αντί για εσωτερικούς κωδικούς, σύνδεσμος από την ομάδα προς τις αποστολές και οδηγία στο ημερολόγιο.

## [0.3.0] - 2027-01-01

### Προστέθηκαν
- Test συμφωνίας `OpenApiSyncIntegrationTest`: συγκρίνει τα endpoints του κώδικα (από το Spring) με το `docs/openapi.yaml` και προς τις δύο κατευθύνσεις, και ελέγχει ότι οι κωδικοί σφαλμάτων είναι ίδιοι με το `ErrorCode`, ότι κάθε `$ref` υπάρχει και ότι το `securitySchemes` δεν έχει ξένα πεδία (E13, #228).
- Στο `docs/openapi.yaml`: τα endpoints `routes`, `final-stage`, `final-archive`, `content`, `lookup` και `GET`/`POST /journal`, που υπήρχαν στον κώδικα χωρίς τεκμηρίωση (E13, #228).

### Υπό κατάργηση
- `GET /api/auth/me`: deprecated alias του `GET /api/users/me` (ίδια απάντηση), που είναι το κύριο endpoint και το χρησιμοποιεί το frontend. Αφαιρείται μετά το v1.0.0. Το `GET /api/teams/mine` μένει όπως είναι (απόφαση στο #228 για το #50).

### Διορθώθηκαν
- `docs/openapi.yaml` (E13, #228): αφαιρέθηκε το `DELETE /api/teams/{id}`, που δεν υπάρχει στον κώδικα· προστέθηκαν τα 400 στο login και στο join, το 401 στο `/users/me` και τα όρια μήκους των πεδίων· 201 και 422 (`EVIDENCE_NOT_REVEALED`) στα `journal/notes` και `journal/links`· το enum των κωδικών σφάλματος έγινε ίδιο με το `ErrorCode` (χωρίς διπλότυπο)· τα κοινά responses 502/503 μετακινήθηκαν από το `securitySchemes` στο `components.responses`.
- Συσχέτιση πηγών: `GET /api/sessions/{id}/lookup/author?title=...` βρίσκει τον συγγραφέα ενός βιβλίου στο Open Library και το πρόσωπό του με τις σχέσεις του στο Wikidata, μόνο για μέλη της ομάδας (E5-S7).
- Villa Diodati: γρίφοι sequence και collaborative, ολοκλήρωση αποστολής (χρειάζονται 2 παίκτες), στοιχείο «Η κρύπτη» και πεδίο `puzzleType` στο `GET /api/sessions/{id}/content` (E6, E7).
- Frontend: ένδειξη «περιμένει συνεργάτη» στους συνεργατικούς γρίφους, με περιοδική και χειροκίνητη ανανέωση και αποτροπή δεύτερης συνεισφοράς του ίδιου παίκτη (E15, #268).
- Γρίφος συνεργασίας δύο χρηστών (τύπος `collaborative`): κάθε μέλος δίνει ένα διαφορετικό κομμάτι της λύσης (`PART_A:1816`) χωρίς να παίζουν την ίδια στιγμή, ο γρίφος λύνεται μόνο αν συνεισφέρουν ≥2 διαφορετικοί χρήστες, κλείδωμα για ταυτόχρονες υποβολές, νέοι κωδικοί σφάλματος `ALREADY_CONTRIBUTED` και `PART_ALREADY_TAKEN` και κατάσταση «περιμένει συνεργάτη» στο `GET /api/sessions/{id}/collaborative/{puzzleId}` (E6-S4).
- Frontend: μπάρα προόδου αποστολής στην οθόνη αποστολής, με `role="progressbar"`, ουδέτερη κατάσταση όταν το `progressPercent` είναι `null` και ένδειξη ολοκλήρωσης στο 100% (E15, E2-S4, #246).
- Plugin Checkstyle στο `pom.xml` (έλεγχος μόνο του κώδικα Java στο `src/main`, με το `checkstyle.xml`) και βήμα Checkstyle στο CI. Τα resources (π.χ. `final-archives/*.properties` με μεγάλες γραμμές κειμένου) και τα tests εξαιρούνται (E12).
- Προαιρετικά tests `@Tag("live-api")` με πραγματικές κλήσεις σε Wikidata και Open Library, εκτός του βασικού CI (`./mvnw test -Plive-api-tests`) (E5).
- Frontend: σελίδα καταλόγου αποστολών και εκκίνηση αποστολής (E15-S1, #243).
- Frontend: ολοκλήρωση του κοινού ημερολογίου με συνδυασμό στοιχείων (E15-S2, #245).
- Villa Diodati: τοποθεσία/έτος και τελικά κείμενα της αποστολής (E7-S1).

### Άλλαξαν
- Οι απαντήσεις των γρίφων `external-lookup` κρίνονται από το snapshot μέσω του `SnapshotFirstResolver`, οπότε αλλαγή της live απάντησης δεν αλλάζει τη σωστή απάντηση (E5-S6).
- Το Dockerfile χτίζει πρώτα το frontend (Node) και το αντιγράφει στο `classpath:/static/` του Spring Boot. Η έκδοση και το commit που φαίνονται στο footer δίνονται ως build args (`APP_VERSION`, `COMMIT_HASH`): το workflow δημοσίευσης τα βάζει αυτόματα, ενώ για τοπικό build γράφεις `docker build --build-arg APP_VERSION=local --build-arg COMMIT_HASH=<hash> -t ghcr.io/afropistik/escapehub_26:latest .`
- Frontend: ασφαλής χειρισμός 401/403 στην οθόνη αποστολής (επιστροφή στη διαδρομή με query και hash μετά το login, άδειασμα της οθόνης σε `NOT_A_MEMBER`, συγχρονισμός με τον server σε `EVIDENCE_LOCKED` / `STAGE_LOCKED`), φιλτράρισμα περιεχομένου που δεν έχει αποκαλυφθεί πριν μπει στο state και αυτόματος έλεγχος για μυστικά και αποθήκευση στον browser (E10, E15, #247).

## [0.2.0] - 2026-12-19

### Προστέθηκαν
- Frontend: οθόνη αποστολής με γρίφους ανά διαδρομή (κλειδωμένοι αν έχουν προαπαιτούμενο), άνοιγμα στοιχείων με `POST /api/sessions/{id}/inspect`, προεπιλογή του κωδικού γρίφου στη φόρμα απάντησης και φιλικά μηνύματα για `EVIDENCE_LOCKED`, `ALREADY_REVEALED`, `EVIDENCE_NOT_FOUND`. Νέο endpoint `GET /api/sessions/{id}/content` με τους γρίφους των ξεκλείδωτων σταδίων και το περιεχόμενο μόνο των αποκαλυμμένων στοιχείων (E15, #244).
- Σημειώσεις και συσχετίσεις στο κοινό ημερολόγιο: `POST/GET /api/sessions/{id}/journal/notes` και `/journal/links`, σύνδεση δύο στοιχείων ανεξαρτήτως σειράς (μοναδική και στη βάση, ακόμη και σε ταυτόχρονα αιτήματα), αποστολή του συνδεδεμένου συνόλου ως `CombineEvidence` και νέοι κωδικοί σφάλματος `EVIDENCE_NOT_IN_JOURNAL` και `EVIDENCE_ALREADY_LINKED` (E4-S3).
- Retry με εκθετική αναμονή και jitter και circuit breaker για τις εξωτερικές πηγές, με αντιστοίχιση σφαλμάτων σε HTTP 503 (προσωρινή μη διαθεσιμότητα) και 502 (μη έγκυρη απάντηση) (E5-S5, #191).
- Snapshot-first για τις σωστές απαντήσεις των γρίφων: `SnapshotStore`, `SnapshotFirstResolver` (με fallback και επικύρωση με live), εργαλείο ανανέωσης `SnapshotRefreshTool`, ADR 004 και test ότι η αλλαγή της ζωντανής απάντησης δεν αλλάζει τη σωστή απάντηση (E5-S6, #197).
- Όριο συχνότητας (Resilience4j) και cache (Caffeine) για τις εξωτερικές πηγές Wikidata και Open Library, με ρυθμιζόμενα όρια στο `application.yml`, φιλικό μήνυμα (HTTP 503 `RATE_LIMIT_EXCEEDED`, 503 `EXTERNAL_SERVICE_UNAVAILABLE` (timeout, ανοιχτό κύκλωμα) και 502 `EXTERNAL_BAD_GATEWAY`) και tests ορίων (E5-S4).
- Multi-stage Dockerfile, workflow δημοσίευσης image στο GHCR με το version tag του release (μόνο μετά από επιτυχή tests), έλεγχος του Docker build στα PR και docker-compose που τρέχει την εφαρμογή μαζί με την PostgreSQL (E12-S3).
- Frontend: μητρώο οθονών (panel registry), Layout με NavBar και Footer (έκδοση και commit) και φιλικά μηνύματα σφαλμάτων API (E15-S1, Μέρος 1).
- Γρίφος διαδοχικών ενεργειών (τύπος `sequence`): λύνεται μόνο με τη σωστή σειρά ενεργειών (π.χ. A→B→C), με αποθήκευση της προόδου της ακολουθίας στο session, επαναφορά και ενημέρωση του παίκτη σε λάθος σειρά και tests για σωστή, λάθος και μερική σειρά (E6-S3).
- Η αποστολή Villa Diodati παίζεται πλέον μέσα στην εφαρμογή: ο `JsonMissionDefinitionProvider` φορτώνει τους ορισμούς από τα `missions/*.json` στην εκκίνηση (κανόνες `REVEAL_WHEN` και `REQUIRES_ALL`), οι λύσεις των γρίφων external-lookup βγαίνουν από τα snapshots με `answerTemplate`, και το τελικό στάδιο `final-archive` ξεκλειδώνει όταν βρεθούν τα ευρήματα και των τριών διαδρομών. Χαλασμένο αρχείο ή γρίφος χωρίς λύση σταματούν την εκκίνηση. Αφαιρέθηκε η προσωρινή `EmptyMissionDefinitionProvider` (E7, #237).
- Frontend: οθόνη αποστολής `/sessions/:id` με πάνελ διαδρομών και προόδου, φόρμα απάντησης γρίφου και κοινό ημερολόγιο στοιχείων, με φιλικά μηνύματα σφαλμάτων (E15-S2, #138)
- Client Open Library (`OpenLibraryExternalSource`): αναζήτηση βιβλίου ανά τίτλο με συγγραφείς και πρώτη χρονιά έκδοσης, στην κοινή διεπαφή `ExternalSource` με το Wikidata (E5-S3).

### Διορθώθηκαν
- Το `ci.yml` δηλώνει `workflow_call`, ώστε το workflow δημοσίευσης του Docker image να τρέχει τα tests πριν το publish (E12-S3).

## [0.1.0] - 2026-11-30

### Προστέθηκαν

- Σύμβαση API σε OpenAPI (`docs/openapi.yaml`) για αυθεντικοποίηση και ομάδες (US-01).
- Αρχιτεκτονικές αποφάσεις (ADR): session αντί για JWT, ο ρόλος στο TeamMember, κανόνες invite code και ένταξης (US-02).
- Βάση δεδομένων PostgreSQL με migrations Flyway για χρήστες, ομάδες και μέλη, με περιορισμούς (μοναδικό email χωρίς διάκριση πεζών/κεφαλαίων, μοναδικό username, μοναδικός invite code) (US-04).
- Repositories, Docker Compose για την Postgres και υποδομή integration tests (US-05, US-16).
- Εγγραφή χρήστη (`POST /api/auth/register`) με validation, κωδικό σε BCrypt και χειρισμό διπλού email/username (409) ακόμη και σε ταυτόχρονες εγγραφές (US-06).
- Είσοδος, έξοδος και στοιχεία τρέχοντος χρήστη με session (`/api/auth/login`, `/api/auth/logout`, `/api/auth/me`) (US-07).
- Ρύθμιση ασφαλείας (SecurityConfig), `CurrentUserService` και απάντηση 401 στην κοινή μορφή σφάλματος (US-08).
- Δημιουργία ομάδας με invite code, ο δημιουργός γίνεται OWNER (US-09).
- Λίστα των ομάδων μου (`GET /api/teams/mine`) και λεπτομέρειες ομάδας (US-10).
- Ένταξη σε ομάδα με invite code (US-11).
- Λίστα μελών ομάδας (`GET /api/teams/{id}/members`) (US-12).
- Αποχώρηση μέλους από ομάδα, με απαγόρευση για τον OWNER (`DELETE /api/teams/{id}/members/me`) (US-13).
- Αφαίρεση μέλους από τον OWNER (`DELETE /api/teams/{id}/members/{userId}`) (US-14).
- Κοινή μορφή σφαλμάτων (`ErrorResponse`) και `GlobalExceptionHandler` (US-15).
- Frontend: σελίδες εγγραφής και εισόδου, API client, route guard, logout (US-18, US-19).
- Integration test για την ένταξη σε ομάδα και end-to-end test της ροής χρηστών και ομάδων.
- Frontend για ομάδες: οι ομάδες μου με φόρμα δημιουργίας, ένταξη με κωδικό, λεπτομέρειες ομάδας με λίστα μελών, αποχώρηση και αφαίρεση μέλους (US-20, US-21, US-22).
- README με οδηγίες εγκατάστασης και εκτέλεσης, CHANGELOG και QA checklist (US-03).
- Ταυτοχρονισμός στο κοινό ημερολόγιο: ADR 005 (unique constraints, optimistic locking με `@Version` και retry), αυτόματη επανάληψη της σύνδεσης όταν δύο μέλη αλλάζουν ταυτόχρονα την κατάσταση της session (`OptimisticRetry`, `RetryingJournalLinkService`) και integration tests με δύο threads (E4-S4).

### Γνωστά θέματα

Τα παρακάτω βρέθηκαν στο QA της Ημέρας 6 (`docs/qa-checklist.md`, issue #NN):

- Το `GET /api/teams` δίνει 405. Η λίστα των ομάδων του χρήστη είναι το `GET /api/teams/mine`, ενώ το `docs/openapi.yaml` ορίζει `GET /api/teams`. (Το openapi διορθώθηκε στο #228.)
- Η αποχώρηση είναι `DELETE /api/teams/{id}/members/me`, ενώ το openapi ορίζει `POST /api/teams/{id}/leave`. (Το openapi διορθώθηκε στο #228.)
- Το πεδίο `members` είναι κενό στις απαντήσεις του `POST /api/teams` και του `GET /api/teams/{id}`. Τα μέλη επιστρέφονται από το `GET /api/teams/{id}/members`.
- Το openapi δεν περιέχει τα `/api/teams/mine`, `/api/teams/{id}/members` και `/api/users/me`. (Προστέθηκαν· από το #228 ένα test κρατά το openapi ίδιο με τον κώδικα.)
- Μικρά: `createdAt` είναι `null` στην απάντηση του join και ο κωδικός σφάλματος 403 διαφέρει ανάμεσα στα endpoints (`NOT_A_MEMBER` και `FORBIDDEN`).
- Το endpoint των στοιχείων χρήστη υποστηρίζει προσωρινά δύο paths (`/api/auth/me` και `/api/users/me`) μέχρι να αποφασίσει η ομάδα (issue #50). (Αποφασίστηκε στο #228: κύριο το `/api/users/me`, το `/api/auth/me` deprecated και αφαιρείται μετά το v1.0.0.)
- Το CSRF είναι απενεργοποιημένο στο Sprint 1 (απόφαση καταγεγραμμένη στο `SecurityConfig`). Να επανεξεταστεί πριν από πραγματική χρήση.
- Το endpoint των στοιχείων χρήστη υποστηρίζει προσωρινά δύο paths (`/api/auth/me` και `/api/users/me`) μέχρι να αποφασίσει η ομάδα (issue #50).
- Το CSRF είναι απενεργοποιημένο στο Sprint 1 (απόφαση καταγεγραμμένη στο `SecurityConfig`). Να επανεξεταστεί πριν από πραγματική χρήση.
