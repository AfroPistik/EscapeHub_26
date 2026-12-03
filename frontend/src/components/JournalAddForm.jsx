
import React, { useState } from "react";
import { addJournalEntry } from "../api/journalApi";

function JournalAddForm({
  sessionId,
  evidenceList,
  onEntryAdded
}) {
  const [selectedEvidence, setSelectedEvidence] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);

  // Εμφανίζουμε μόνο τα αποκαλυμμένα στοιχεία
  const unlockedEvidence = evidenceList.filter(
    (evidence) => evidence.unlocked === true
  );

  const handleSubmit = async (e) => {
    e.preventDefault();

    setError("");
    setSuccess("");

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

    try {
      setLoading(true);

      await addJournalEntry(sessionId, selectedEvidence);

      setSuccess("Το στοιχείο προστέθηκε στο κοινό ημερολόγιο!");

      setSelectedEvidence("");

      if (onEntryAdded) {
        onEntryAdded();
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="journal-add-form">
      <h2>Προσθήκη στο κοινό ημερολόγιο</h2>

      <form onSubmit={handleSubmit}>
        <label htmlFor="evidence">
          Επίλεξε αποκαλυμμένο στοιχείο:
        </label>

        <select
          id="evidence"
          value={selectedEvidence}
          onChange={(e) => setSelectedEvidence(e.target.value)}
        >
          <option value="">-- Επιλογή στοιχείου --</option>

          {unlockedEvidence.map((evidence) => (
            <option key={evidence.id} value={evidence.id}>
              {evidence.name}
            </option>
          ))}
        </select>

        <button type="submit" disabled={loading}>
          {loading ? "Προσθήκη..." : "Προσθήκη στο ημερολόγιο"}
        </button>

        {error && <p className="error">{error}</p>}

        {success && <p className="success">{success}</p>}
      </form>

      {unlockedEvidence.length === 0 && (
        <p>Δεν υπάρχουν ακόμη αποκαλυμμένα στοιχεία.</p>
      )}
    </div>
  );
}

export default JournalAddForm;
