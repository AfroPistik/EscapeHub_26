# Changelog

Όλες οι σημαντικές αλλαγές του project καταγράφονται εδώ.
Η μορφή βασίζεται στο [Keep a Changelog](https://keepachangelog.com/el/1.1.0/).

## [Unreleased]

### Προστέθηκαν

- Όριο συχνότητας (Resilience4j) και cache (Caffeine) για τις εξωτερικές πηγές Wikidata και Open Library, με ρυθμιζόμενα όρια στο `application.yml`, φιλικό μήνυμα (HTTP 503 `RATE_LIMIT_EXCEEDED`, 502 `EXTERNAL_SERVICE_UNAVAILABLE`) και tests ορίων (E5-S4).
- Multi-stage Dockerfile, workflow δημοσίευσης image στο GHCR με το version tag του release (μόνο μετά από επιτυχή tests), έλεγχος του Docker build στα PR και docker-compose που τρέχει την εφαρμογή μαζί με την PostgreSQL (E12-S3).
- Frontend: μητρώο οθονών (panel registry), Layout με NavBar και Footer (έκδοση και commit) και φιλικά μηνύματα σφαλμάτων API (E15-S1, Μέρος 1).

## [Unreleased]

### Προστέθηκαν

- Decorator `ResilientExternalSource` με Resilience4j `Retry` (exponential backoff με jitter) και `CircuitBreaker` (`minimumNumberOfCalls(5)`, `CIRCUIT_OPEN` για ανοιχτό κύκλωμα, `CLIENT_ERROR` για 4xx ώστε να μη γίνονται retry ούτε να μετρούν ως αποτυχία κυκλώματος) (E5-S5, #191).
- Διαμόρφωση `ExternalResilienceConfig` (`external.resilience` από `application.yml`) για τη σύνθεση των decorators ανά πηγή (E5-S5, #191).
- Κωδικοί σφάλματος `EXTERNAL_SERVICE_UNAVAILABLE` (HTTP 503) και `EXTERNAL_BAD_GATEWAY` (HTTP 502) στο `ErrorCode` και χειρισμός τους στον `GlobalExceptionHandler` (E5-S5, #191).
- Unit και `MockMvc` tests σε `ResilientExternalSourceTest` και `GlobalExceptionHandlerTest` (E5-S5, #191).

### Άλλαξαν

- Ενιαία έκδοση Resilience4j μέσω `resilience4j.version` property στο `pom.xml` (E5-S5, #191).
- Ενημέρωση του `ErrorCode` enum στο `docs/openapi.yaml` ώστε να συμφωνεί με το `ErrorCode.java` (E5-S5, #191).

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
- Integration test για την ένταξη σε ομάδα.
- Frontend: σελίδες εγγραφής και εισόδου, API client, route guard, logout (US-18, US-19).
- Integration test για την ένταξη σε ομάδα και end-to-end test της ροής χρηστών και ομάδων.
- Frontend για ομάδες: οι ομάδες μου με φόρμα δημιουργίας, ένταξη με κωδικό, λεπτομέρειες ομάδας με λίστα μελών, αποχώρηση και αφαίρεση μέλους (US-20, US-21, US-22).
- README με οδηγίες εγκατάστασης και εκτέλεσης, CHANGELOG και QA checklist (US-03).

### Δεν ολοκληρώθηκαν στο Sprint 1

- Αφαίρεση μέλους από τον OWNER (US-14): το endpoint `DELETE /api/teams/{id}/members/{userId}` δεν έχει υλοποιηθεί.
- Frontend για ομάδες: οι ομάδες μου, δημιουργία ομάδας, ένταξη με κωδικό, λεπτομέρειες και μέλη (US-20, US-21, US-22).

### Γνωστά θέματα

Τα παρακάτω βρέθηκαν στο QA της Ημέρας 6 (`docs/qa-checklist.md`, issue #NN):

- Το `GET /api/teams` δίνει 405. Η λίστα των ομάδων του χρήστη είναι το `GET /api/teams/mine`, ενώ το `docs/openapi.yaml` ορίζει `GET /api/teams`.
- Η αποχώρηση είναι `DELETE /api/teams/{id}/members/me`, ενώ το openapi ορίζει `POST /api/teams/{id}/leave`.
- Το πεδίο `members` είναι κενό στις απαντήσεις του `POST /api/teams` και του `GET /api/teams/{id}`. Τα μέλη επιστρέφονται από το `GET /api/teams/{id}/members`.
- Το openapi δεν περιέχει τα `/api/teams/mine`, `/api/teams/{id}/members` και `/api/users/me`.
- Μικρά: `createdAt` είναι `null` στην απάντηση του join και ο κωδικός σφάλματος 403 διαφέρει ανάμεσα στα endpoints (`NOT_A_MEMBER` και `FORBIDDEN`).
- Το endpoint των στοιχείων χρήστη υποστηρίζει προσωρινά δύο paths (`/api/auth/me` και `/api/users/me`) μέχρι να αποφασίσει η ομάδα (issue #50).
- Το CSRF είναι απενεργοποιημένο στο Sprint 1 (απόφαση καταγεγραμμένη στο `SecurityConfig`). Να επανεξεταστεί πριν από πραγματική χρήση.