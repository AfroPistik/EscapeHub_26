import React, { useCallback, useEffect, useState } from "react";
import { getJournalEntries } from "../api/journalApi";

const POLL_INTERVAL_MS = 3000;

function SharedJournal({ sessionId, refreshTrigger = 0 }) {
  const [entries, setEntries] = useState([]);
  const [error, setError] = useState("");

  const loadEntries = useCallback(
    async (isCancelled = () => false) => {
      if (!sessionId) {
        if (!isCancelled()) {
          setEntries([]);
          setError("");
        }
        return;
      }

      try {
        const data = await getJournalEntries(sessionId);
        if (!isCancelled()) {
          setEntries(Array.isArray(data) ? data : []);
          setError("");
        }
      } catch (err) {
        if (!isCancelled()) {
          setError(err.message || "Σφάλμα φόρτωσης ημερολογίου.");
        }
      }
    },
    [sessionId]
  );

  useEffect(() => {
    let cancelled = false;
    const isCancelled = () => cancelled;

    loadEntries(isCancelled);

    if (!sessionId) {
      return () => {
        cancelled = true;
      };
    }

    const intervalId = setInterval(() => {
      loadEntries(isCancelled);
    }, POLL_INTERVAL_MS);

    return () => {
      cancelled = true;
      clearInterval(intervalId);
    };
  }, [sessionId, refreshTrigger, loadEntries]);

  return (
    <div className="shared-journal">
      <h2>Κοινό ημερολόγιο ομάδας</h2>

      {error && <p className="error">{error}</p>}

      {entries.length === 0 ? (
        <p>Δεν έχουν προστεθεί ακόμη στοιχεία.</p>
      ) : (
        <ul>
          {entries.map((entry, index) => {
            const entryKey =
              entry.id ??
              `${entry.sessionId ?? sessionId}-${entry.evidenceId}-${entry.addedBy}-${index}`;

            return (
              <li key={entryKey}>
                <strong>Στοιχείο #{entry.evidenceId}</strong>
                <p>Προστέθηκε από παίκτη #{entry.addedBy}</p>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}

export default SharedJournal;
