import React, { useEffect, useState, useCallback } from "react";
import { useParams } from "react-router-dom";

import apiClient from "./apiClient";
import JournalAddForm from "./JournalAddForm";
import SharedJournal from "./SharedJournal";

function JournalPage() {
  const { sessionId } = useParams();

  const [evidenceList, setEvidenceList] = useState([]);
  const [entriesList, setEntriesList] = useState([]);
  const [loadingEvidence, setLoadingEvidence] = useState(true);
  const [evidenceError, setEvidenceError] = useState(null);
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  useEffect(() => {
    if (!sessionId) return;

    const controller = new AbortController();

    async function loadEvidence() {
      setLoadingEvidence(true);
      setEvidenceError(null);

      try {
        const data = await apiClient(`/api/sessions/${sessionId}/evidence`, {
          signal: controller.signal,
        });

        setEvidenceList(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name !== "AbortError") {
          setEvidenceError(
            err.message || "Σφάλμα κατά τη φόρτωση των στοιχείων."
          );
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoadingEvidence(false);
        }
      }
    }

    loadEvidence();

    return () => controller.abort();
  }, [sessionId]);

  const loadEntries = useCallback(
    async (signal) => {
      if (!sessionId) return;

      try {
        const data = await apiClient(`/api/sessions/${sessionId}/journal`, {
          signal,
        });
        setEntriesList(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name !== "AbortError") {
          console.error("Αποτυχία φόρτωσης καταχωρήσεων ημερολογίου:", err);
        }
      }
    },
    [sessionId]
  );

  useEffect(() => {
    if (!sessionId) return;

    const controller = new AbortController();
    loadEntries(controller.signal);

    return () => controller.abort();
  }, [sessionId, refreshTrigger, loadEntries]);

  const handleEntryAdded = () => {
    setRefreshTrigger((prev) => prev + 1);
  };

  if (!sessionId) {
    return <div>Δεν ορίστηκε αναγνωριστικό συνεδρίας (sessionId).</div>;
  }

  // Προσαρμόστε το φίλτρο εάν τα στοιχεία έχουν πεδίο όπως `revealed` ή `isRevealed`
  const revealedEvidenceIds = evidenceList
    .filter((item) => item.revealed !== false && item.isRevealed !== false)
    .map((item) => item.id ?? item.evidenceId);

  const existingEntryIds = entriesList.map((entry) => entry.id ?? entry.entryId);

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
          revealedEvidenceIds={revealedEvidenceIds}
          existingEntryIds={existingEntryIds}
          onEntryAdded={handleEntryAdded}
        />
      )}

      <SharedJournal sessionId={sessionId} entries={entriesList} />
    </div>
  );
}

export default JournalPage;
