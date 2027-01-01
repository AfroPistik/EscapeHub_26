# Villa Diodati: περίγραμμα αποστολής

Καλοκαίρι 1816, λίμνη της Γενεύης. Τρεις ανεξάρτητες διαδρομές οδηγούν στο τελικό αρχείο.

| Διαδρομή | Γρίφος | Πηγή | Εύρημα |
|---|---|---|---|
| Επιστολή | `villa-diodati-lookup-1816` | Wikidata (snapshot) | `geneva-1816` |
| Βιβλίο | `book-prometheus` | Open Library (snapshot) | `book` |
| Πορτρέτο | `portrait-identify` → `portrait-spouse` | Wikidata (snapshot) | `person` |
| Τελικό αρχείο | `puzzle-seq-library-objects` → `puzzle-collab-cipher-lock` | τοπικά δεδομένα | ολοκλήρωση |

## Διάγραμμα εξάρτησης

```mermaid
graph TD
  Start((Έναρξη)) --> L[villa-diodati-lookup-1816]
  Start --> B[book-prometheus]
  Start --> P1[portrait-identify]
  P1 --> P2[portrait-spouse]
  L --> G[geneva-1816]
  B --> BK[book]
  P2 --> PE[person]
  G --> F[final-archive]
  BK --> F
  PE --> F
  F --> S[puzzle-seq-library-objects]
  S --> C[puzzle-collab-cipher-lock: 2 παίκτες]
  C --> Done((COMPLETED))
```