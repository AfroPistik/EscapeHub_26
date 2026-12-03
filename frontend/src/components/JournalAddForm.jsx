import React, { useMemo, useState } from "react";
import { addJournalEntry } from "../api/journalApi";

function JournalAddForm({
  sessionId,
  evidenceList = [],
  revealedEvidenceIds = [],
  existingEntryIds = [],
  onEntryAdded,
}) {
  const [selectedEvidence, setSelectedEvidence] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);

  const safeEvidenceList = Array.isArray(evidenceList) ? evidenceList : [];
  const safeRevealedIds = Array.isArray(revealedEvidenceIds)
    ? revealedEvidenceIds
    : [];
  const safeExistingEntryIds = Array.isArray(existingEntryIds)
    ? existingEntryIds
    : [];

  const revealedSet = useMemo(
    () => new Set(safeRevealedIds.map((id) => String(id))),
    [safeRevealedIds]
  );

  const existingSet = useMemo(
    () => new Set(safeExistingEntryIds.map((id) => String(id))),
    [safeExistingEntryIds]
  );

  // Εμφανίζουμε μόνο τα αποκαλυμμένα στοιχεία
  const unlockedEvidence = useMemo(
    () =>
      safeEvidenceList.filter((evidence) =>
        revealedSet.has(String(evidence.id))
      ),
    [safeEvidenceList, revealedSet]
  );

  const isDuplicateError = (err) => {
    const status = err?.status ?? err?.response?.status;
    const message = String(err?.message || "").toLowerCase();

    return (
      status === 409 ||
      message.includes("409") ||
      message.includes("already") ||
      message.includes("duplicate") ||
      message.includes("ήδη") ||
      message.includes("διπλότυπ")
    );
  };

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
      setError("Αυτό το στοιχείο έχει ήδη προστεθεί στο κοινό ημερολόγιο.");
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
      if (isDuplicateError(err)) {
        setError("Αυτό το στοιχείο έχει ήδη προστεθεί στο κοινό ημερολόγιο.");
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
          onChange={(e) => setSelectedEvidence(e.target.value)}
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
                {evidence.title}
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
