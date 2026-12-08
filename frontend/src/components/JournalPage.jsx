import React, { useCallback, useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import JournalAddForm from "./JournalAddForm";
import SharedJournal from "./SharedJournal";
import { getSessionEvidence } from "../api/journalApi";

function JournalPage() {
  const { sessionId } = useParams();

  const [evidenceList, setEvidenceList] = useState([]);
  const [loadingEvidence, setLoadingEvidence] = useState(true);
  const [evidenceError, setEvidenceError] = useState(null);
  const [existingEvidenceIds, setExistingEvidenceIds] = useState([]);
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  useEffect(() => {
    if (!sessionId) return undefined;

    let active = true;
    setLoadingEvidence(true);
    setEvidenceError(null);

    getSessionEvidence(sessionId)
      .then((data) => {
        if (active) setEvidenceList(Array.isArray(data) ? data : []);
      })
      .catch((err) => {
        if (active) setEvidenceError(err.message);
      })
      .finally(() => {
        if (active) setLoadingEvidence(false);
      });

    return () => {
      active = false;
    };
  }, [sessionId]);

  // Το SharedJournal μας δίνει τις τρέχουσες καταχωρήσεις· από εκεί
  // βγάζουμε ποια στοιχεία υπάρχουν ήδη, για να μην προσθέτονται διπλά.
  const handleEntriesChange = useCallback((entries) => {
    const next = entries.map((entry) => String(entry.evidenceId));
    setExistingEvidenceIds((prev) =>
      prev.length === next.length && prev.every((id, i) => id === next[i])
        ? prev
        : next
    );
  }, []);

  const handleEntryAdded = () => {
    setRefreshTrigger((prev) => prev + 1);
  };

  if (!sessionId) {
    return <div>Δεν ορίστηκε αναγνωριστικό συνεδρίας (sessionId).</div>;
  }

  return (
    <div>
      {loadingEvidence ? (
        <p>Φόρτωση στοιχείων...</p>
      ) : evidenceError ? (
        <p>Σφάλμα: {evidenceError}</p>
      ) : (
        <JournalAddForm
          sessionId={sessionId}
          evidenceList={evidenceList}
          existingEvidenceIds={existingEvidenceIds}
          onEntryAdded={handleEntryAdded}
        />
      )}

      <SharedJournal
        sessionId={sessionId}
        refreshTrigger={refreshTrigger}
        onEntriesChange={handleEntriesChange}
      />
    </div>
  );
}

export default JournalPage;
