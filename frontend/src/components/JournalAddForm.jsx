import React, { useMemo, useState } from "react";
import { addJournalEntry } from "../api/journalApi";

const DUPLICATE_MESSAGE =
  "Αυτό το στοιχείο έχει ήδη προστεθεί στο κοινό ημερολόγιο.";

/**
 * evidenceList         : στοιχεία της συνεδρίας ({ id, title })
 * revealedEvidenceIds  : (προαιρετικό) ids αποκαλυμμένων στοιχείων. Αν δεν δοθεί,
 *                        θεωρούμε ότι το evidenceList έχει ήδη μόνο αποκαλυμμένα.
 * existingEvidenceIds  : evidenceId των στοιχείων που είναι ήδη στο ημερολόγιο
 *
 * Το κρίσιμο "μόνο αποκαλυμμένα" το επιβάλλει το backend (403)· το φίλτρο εδώ
 * είναι μόνο για καλύτερη εμπειρία χρήστη.
 */
function JournalAddForm({
  sessionId,
  evidenceList,
  revealedEvidenceIds,
  existingEvidenceIds,
  onEntryAdded,
}) {
  const [selectedEvidence, setSelectedEvidence] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);

  // Εμφανίζουμε μόνο τα αποκαλυμμένα στοιχεία
  const unlockedEvidence = useMemo(() => {
    const list = Array.isArray(evidenceList) ? evidenceList : [];
    if (!Array.isArray(revealedEvidenceIds)) {
      return list;
    }
    const revealed = new Set(revealedEvidenceIds.map(String));
    return list.filter((evidence) => revealed.has(String(evidence.id)));
  }, [evidenceList, revealedEvidenceIds]);

  const existingSet = useMemo(
    () =>
      new Set(
        (Array.isArray(existingEvidenceIds) ? existingEvidenceIds : []).map(
          String
        )
      ),
    [existingEvidenceIds]
  );

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    if (!sessionId) {
      setError("Λείπει το αναγνωριστικό συνεδρίας.");
      return;
    }

    if (!selectedEvidence) {
      setError("Επίλεξε ένα στοιχείο.");
      return;
    }

    const evidence = unlockedEvidence.find(
      (item) => String(item.id) === String(selectedEvidence)
    );

    if (!evidence) {
      setError("Δεν μπορείς να προσθέσεις μη αποκαλυμμένο στοιχείο.");
      return;
    }

    if (existingSet.has(String(evidence.id))) {
      setError(DUPLICATE_MESSAGE);
      return;
    }

    try {
      setLoading(true);
      await addJournalEntry(sessionId, evidence.id);
      setSuccess("Το στοιχείο προστέθηκε στο κοινό ημερολόγιο!");
      setSelectedEvidence("");
      if (onEntryAdded) {
        onEntryAdded(evidence.id);
      }
    } catch (err) {
      if (err?.status === 409) {
        setError(DUPLICATE_MESSAGE);
      } else {
        setError(
          err?.message || "Παρουσιάστηκε σφάλμα κατά την προσθήκη στο ημερολόγιο."
        );
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="journal-add-form">
      <h2>Προσθήκη στο κοινό ημερολόγιο</h2>

      <form onSubmit={handleSubmit}>
        <label htmlFor="evidence">Επίλεξε αποκαλυμμένο στοιχείο:</label>

        <select
          id="evidence"
          value={selectedEvidence}
          onChange={(e) => {
            setSelectedEvidence(e.target.value);
            setSuccess("");
          }}
          disabled={loading}
        >
          <option value="">-- Επιλογή στοιχείου --</option>
          {unlockedEvidence.map((evidence) => {
            const alreadyAdded = existingSet.has(String(evidence.id));
            return (
              <option
                key={evidence.id}
                value={evidence.id}
                disabled={alreadyAdded}
              >
                {evidence.title ?? evidence.name ?? evidence.id}
                {alreadyAdded ? " (Ήδη στο ημερολόγιο)" : ""}
              </option>
            );
          })}
        </select>

        <button type="submit" disabled={loading || unlockedEvidence.length === 0}>
          {loading ? "Προσθήκη..." : "Προσθήκη στο ημερολόγιο"}
        </button>

        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}

        {success && (
          <p className="success" role="status">
            {success}
          </p>
        )}
      </form>

      {unlockedEvidence.length === 0 && (
        <p>Δεν υπάρχουν ακόμη αποκαλυμμένα στοιχεία.</p>
      )}
    </div>
  );
}

export default JournalAddForm;
