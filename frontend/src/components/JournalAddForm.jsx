import React, { useMemo, useState } from "react";
import { addJournalEntry } from "../api/journalApi";

// Σταθερές default αναφορές εκτός component ώστε τα useMemo να μην ακυρώνονται σε κάθε render
const EMPTY_ARRAY = [];

function normalizeId(value) {
  return value === undefined || value === null ? "" : String(value);
}

function isDuplicateError(err) {
  const status = err?.status ?? err?.response?.status ?? err?.data?.status;
  const code = String(err?.code ?? err?.data?.code ?? "").toUpperCase();

  return (
    status === 409 ||
    code === "CONFLICT" ||
    code === "DUPLICATE_ENTRY" ||
    code === "ALREADY_EXISTS" ||
    err?.isDuplicate === true
  );
}

function JournalAddForm({
  sessionId,
  evidenceList = EMPTY_ARRAY,
  revealedEvidenceIds,
  existingEntryIds = EMPTY_ARRAY,
  onEntryAdded,
}) {
  const [selectedEvidence, setSelectedEvidence] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);

  const safeEvidenceList = useMemo(
    () => (Array.isArray(evidenceList) ? evidenceList : EMPTY_ARRAY),
    [evidenceList]
  );

  // Αν δεν περνιέται καθόλου revealedEvidenceIds από το App.jsx (undefined),
  // κάνουμε fallback σε στοιχεία που φέρουν σημαία αποκάλυψης ή σε όλη τη λίστα
  // ώστε να μην μένει μόνιμα άδεια και απενεργοποιημένη η φόρμα.
  const hasExplicitRevealedProp = Array.isArray(revealedEvidenceIds);

  const revealedSet = useMemo(() => {
    if (!hasExplicitRevealedProp) {
      return null;
    }
    return new Set(revealedEvidenceIds.map(normalizeId).filter(Boolean));
  }, [hasExplicitRevealedProp, revealedEvidenceIds]);

  const existingSet = useMemo(() => {
    const list = Array.isArray(existingEntryIds)
      ? existingEntryIds
      : EMPTY_ARRAY;
    return new Set(list.map(normalizeId).filter(Boolean));
  }, [existingEntryIds]);

  // Εμφανίζουμε μόνο τα αποκαλυμμένα στοιχεία
  const unlockedEvidence = useMemo(() => {
    if (revealedSet !== null) {
      return safeEvidenceList.filter((evidence) =>
        revealedSet.has(normalizeId(evidence?.id))
      );
    }

    const flaggedEvidence = safeEvidenceList.filter(
      (evidence) =>
        Boolean(evidence?.revealed) ||
        Boolean(evidence?.isRevealed) ||
        Boolean(evidence?.unlocked)
    );

    return flaggedEvidence.length > 0 ? flaggedEvidence : safeEvidenceList;
  }, [safeEvidenceList, revealedSet]);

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
      (item) => normalizeId(item?.id) === normalizeId(selectedEvidence)
    );

    if (!evidence) {
      setError("Δεν μπορείς να προσθέσεις μη αποκαλυμμένο στοιχείο.");
      return;
    }

    const evidenceId = normalizeId(evidence.id);

    if (existingSet.has(evidenceId)) {
      setError("Αυτό το στοιχείο έχει ήδη προστεθεί στο κοινό ημερολόγιο.");
      return;
    }

    try {
      setLoading(true);

      await addJournalEntry(sessionId, evidence.id);

      setSuccess("Το στοιχείο προστέθηκε στο κοινό ημερολόγιο!");
      setSelectedEvidence("");

      if (typeof onEntryAdded === "function") {
        onEntryAdded(evidence.id);
      }
    } catch (err) {
      if (isDuplicateError(err)) {
        setError("Αυτό το στοιχείο έχει ήδη προστεθεί στο κοινό ημερολόγιο.");
      } else {
        setError(
          err?.message ||
            "Παρουσιάστηκε σφάλμα κατά την προσθήκη στο ημερολόγιο."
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
          onChange={(e) => setSelectedEvidence(e.target.value)}
          disabled={loading}
        >
          <option value="">-- Επιλογή στοιχείου --</option>

          {unlockedEvidence.map((evidence) => {
            const idStr = normalizeId(evidence.id);
            const alreadyAdded = existingSet.has(idStr);

            return (
              <option
                key={evidence.id}
                value={evidence.id}
                disabled={alreadyAdded}
              >
                {evidence.title}
                {alreadyAdded ? " (Ήδη στο ημερολόγιο)" : ""}
              </option>
            );
          })}
        </select>

        <button
          type="submit"
          disabled={loading || unlockedEvidence.length === 0}
        >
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
