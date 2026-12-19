
[change-impact.md](https://github.com/user-attachments/files/36594261/change-impact.md)
# Αλλαγή απαιτήσεων: επιπτώσεις και regression baseline

Προετοιμασία για το E14-S2 (#253) και ανάλυση «ποια modules και tests αγγίζονται» (E14-S1, T2).
Βασίζεται στον κώδικα του `master` στο commit `4f9d676` (PR #249). Δεν περιγράφει την ίδια την αλλαγή του
διδάσκοντα, που δεν έχει ανακοινωθεί στο repo, αλλά τι αγγίζει κάθε κατηγορία αλλαγής.

## 1. Regression baseline (η κατάσταση «πριν»)

| Στοιχείο | Τιμή |
|---|---|
| Commit | `4f9d676` (Merge PR #249) |
| Εντολή CI | `mvn -B clean verify` (build, tests, SpotBugs) |
| Αποτέλεσμα CI | `ΣΥΜΠΛΗΡΩΣΕ: πράσινο ή κόκκινο` |
| Αριθμός tests που έτρεξαν | `ΣΥΜΠΛΗΡΩΣΕ: αριθμός από το Actions` |
| Αρχεία tests στο repo | 98 (`*Test.java`) |

### Πώς επαναλαμβάνεται (πριν και μετά από κάθε PR της αλλαγής)
1. Ενημέρωση του `master` και έλεγχος ότι το CI του τελευταίου merge είναι πράσινο.
2. Καταγραφή commit, αριθμού tests και αποτελέσματος, όπως στον πίνακα παραπάνω.
3. Μετά το PR της αλλαγής: νέο τρέξιμο και σύγκριση. Κανένα test δεν αποτυγχάνει, δεν διαγράφεται και δεν
   αποδυναμώνεται· ο αριθμός των tests μόνο αυξάνεται.
4. Τοπικά απαιτείται JDK 21 και PostgreSQL (`docker-compose.yml`).

## 2. Επιπτώσεις ανά κατηγορία αλλαγής

### Α. Νέος τύπος γρίφου
- **Κώδικας:** νέα κλάση `@Component` που υλοποιεί το `puzzle/PuzzleType`. Το `PuzzleTypeRegistry` τη βρίσκει μόνο του.
- **Προσοχή:** η μηχανή (`StandardMissionEngine.submitAnswer`) συγκρίνει πάντα το `Puzzle.solution()` ως κείμενο.
  Μόνο ο τύπος `sequence` περνά από το registry, μέσα στο `MissionProgressService.applyAction`. Άρα ένας νέος τύπος
  που δεν είναι σύγκριση κειμένου χρειάζεται και ενσωμάτωση στο `MissionProgressService` ή αλλαγή στη μηχανή.
- **Δεδομένα:** το `Puzzle` έχει μόνο `solution` και `puzzleType` (όχι χάρτη ρυθμίσεων). Νέα πεδία θέλουν αλλαγή στο
  `Puzzle` και στο `PuzzleFile` του `JsonMissionDefinitionProvider`.
- **Tests:** `PuzzleTypeRegistryTest`, `PuzzleTypeRegistryWiringTest`, `TextAnswerPuzzleTypeTest`,
  `SequencePuzzleTypeTest`, `JsonMissionDefinitionProviderTest`, `SessionActionsIntegrationTest`.

### Β. Νέος τύπος κανόνα
- **Κώδικας:** το `mission/model/Rule` είναι `sealed` (`permits RequiresAll, RevealWhen`). Χρειάζονται νέο record και
  προσθήκη στο `permits`.
- **Loader:** το `switch` στο `JsonMissionDefinitionProvider.toRule` (και το `RuleFile`). Ένας άγνωστος τύπος
  σταματά την εκκίνηση με `IllegalStateException`.
- **Μηχανή:** οι κανόνες εφαρμόζονται με `filter(X.class::isInstance)` στα `applyRevealRules`, `applyUnlockRules`
  και `matchingRules`. Ένας νέος κανόνας **αγνοείται σιωπηλά** αν δεν προστεθεί νέα μέθοδος. Το ίδιο ισχύει για το
  `FinalStageNavigator`, που φιλτράρει μόνο `RequiresAll`.
- **Tests:** `RuleTest`, `StandardMissionEngineTest`, `StandardMissionEngineTransitionTest`, `FinalStageNavigatorTest`,
  `JsonMissionDefinitionProviderTest`.

### Γ. Νέα ενέργεια παίκτη
- **Κώδικας:** το `mission/api/Action` είναι απλό interface (όχι sealed). Νέα κλάση, και νέος κλάδος στα `validate`,
  `apply` και `canPerform` της `StandardMissionEngine`. Αν προστεθεί μόνο στο `validate`, το `apply` τη θεωρεί
  `CombineEvidence` (cast) και αποτυγχάνει.
- **Session:** `MissionProgressService.applyAction`, νέο endpoint στο `SessionController`, νέο request DTO,
  `ActionRejectedResponse`.
- **Σφάλματα:** κάθε νέος `RejectionReason` θέλει γραμμή στο `RejectionStatusMapper` (το `switch` είναι
  εξαντλητικό και δεν μεταγλωττίζεται αλλιώς).
- **Φρουρός:** κάθε νέο endpoint κάτω από `/api/sessions` πρέπει να μπει στη λίστα `ENDPOINTS` του
  `SessionEndpointsAccessIntegrationTest` και να καλεί `requireMemberAccess`.
- **Τεκμηρίωση:** `docs/openapi.yaml`.
- **Tests:** `StandardMissionEngineTest`, `RejectionStatusMapperTest`, `SessionControllerTest`,
  `SessionActionsIntegrationTest`, `SessionBypassIntegrationTest`, `SessionEndpointsAccessIntegrationTest`.

### Δ. Νέο πεδίο στο session
- **Βάση:** νέο migration Flyway. Σήμερα υπάρχουν τα `V1` έως `V10`, άρα ο επόμενος αριθμός είναι ο `V11`.
  Ο αριθμός συντονίζεται με την ομάδα πριν χρησιμοποιηθεί, γιατί ίδιος αριθμός χαλάει το build.
- **Κώδικας:** `MissionSession` (entity), `MissionState` και οι `toState`/`updateProgress`, `SessionSnapshot`,
  `MissionSessionStateReader`, DTO `SessionDetailsResponse`.
- **Τεκμηρίωση:** schemas στο `docs/openapi.yaml`.
- **Tests:** `MissionSessionRepositoryIntegrationTest`, `SessionDetailsIntegrationTest`,
  `MissionSessionStateReaderTest`, `SessionVersionIntegrationTest`.

### Ε. Αλλαγή δεδομένων αποστολής (JSON)
- **Αρχεία:** `src/main/resources/missions/villa-diodati.json` και `src/main/resources/snapshots/*.json`.
- **Προσοχή:** τα αρχεία του loader έχουν `@JsonIgnoreProperties(ignoreUnknown = true)`. Ένα νέο πεδίο στο JSON
  αγνοείται σιωπηλά μέχρι να προστεθεί στα records `MissionFile`, `PuzzleFile` ή `RuleFile`.
- **Tests:** `JsonMissionDefinitionProviderTest`, `VillaDiodatiPlayableIntegrationTest`, `VillaDiodatiOrderTest`,
  `VillaDiodatiRoutesTest`, `JsonMissionCatalogTest`.

## 3. Γνωστά κενά που αυξάνουν τον κίνδυνο
1. **Η μετάβαση σε `COMPLETED` δεν παράγεται από τη μηχανή.** Η `StandardMissionEngine` βάζει μόνο `Status.ACTIVE`.
   Ο έλεγχος `status() == Status.COMPLETED` στο `MissionProgressService` δεν ενεργοποιείται ποτέ (#255).
2. **Το τελικό στάδιο δεν ορίζεται στα δεδομένα.** Το `FinalStageNavigator` το συμπεραίνει: κάθε `RequiresAll` με
   στόχο που δεν είναι αρχικά ξεκλείδωτος. Στο Villa Diodati υπάρχουν και σταθερές στο `VillaDiodatiFinalStage`.
3. **Ο loader δεν ελέγχει αναφορές** (π.χ. ότι ένας κανόνας δείχνει σε υπαρκτό στάδιο, στοιχείο ή γρίφο). Ελέγχει
   μόνο διπλό id αποστολής, έλλειψη id, άγνωστο τύπο κανόνα και έλλειψη λύσης ή `answerTemplate` (E8).

## 4. Σειρά εργασίας όταν ανακοινωθεί η αλλαγή
1. Εντοπισμός της κατηγορίας (Α έως Ε) και των αρχείων από την ενότητα 2.
2. Κοινό issue ανά module, για να φαίνεται ποιος αναλαμβάνει τι.
3. Μικρά PR, ένα ανά module. Migration μόνο με συμφωνημένο αριθμό.
4. Regression run πριν και μετά από κάθε merge (ενότητα 1) και ενημέρωση του OpenAPI, του README και του
   CHANGELOG όπου χρειάζεται.
