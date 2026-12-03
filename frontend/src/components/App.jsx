import React, { useEffect, useState } from "react";
import { useParams } from "react-router-dom";

import JournalAddForm from "./JournalAddForm";
import SharedJournal from "./SharedJournal";

function JournalPage() {
  const { sessionId } = useParams();

  const [evidenceList, setEvidenceList] = useState([]);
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
        const response = await fetch(`/api/sessions/${sessionId}/evidence`, {
          signal: controller.signal,
        });

        if (!response.ok) {
          throw new Error("Αποτυχία φόρτωσης στοιχείων από τον διακομιστή.");
        }

        const data = await response.json();
        setEvidenceList(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name !== "AbortError") {
          setEvidenceError(err.message);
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
          onEntryAdded={handleEntryAdded}
        />
      )}

      <SharedJournal
        sessionId={sessionId}
        refreshTrigger={refreshTrigger}
      />
    </div>
  );
}

export default JournalPage;
