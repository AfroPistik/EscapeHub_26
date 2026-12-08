import React, { useEffect, useRef, useState } from "react";
import { getJournalEntries } from "../api/journalApi";

const POLL_INTERVAL_MS = 3000;
// Σε 403 (όχι μέλος) ή 404 δεν έχει νόημα να συνεχίσουμε το polling.
const STOP_POLLING_STATUSES = [403, 404];

function SharedJournal({ sessionId, refreshTrigger = 0, onEntriesChange }) {
  const [entries, setEntries] = useState([]);
  const [error, setError] = useState("");

  // Κρατάμε το callback σε ref ώστε να μην ξαναστήνεται το polling σε κάθε render.
  const onEntriesChangeRef = useRef(onEntriesChange);
  useEffect(() => {
    onEntriesChangeRef.current = onEntriesChange;
  }, [onEntriesChange]);

  // Φορτώνει αμέσως (και ξανά όταν αλλάζει το refreshTrigger μετά από νέα
  // προσθήκη) και μετά ανά POLL_INTERVAL_MS, ώστε να βλέπουν όλα τα μέλη
  // τις νέες καταχωρήσεις.
  useEffect(() => {
    if (!sessionId) return undefined;

    let active = true;
    let intervalId = null;

    const load = async () => {
      try {
        const data = await getJournalEntries(sessionId);
        if (!active) return;
        const list = Array.isArray(data) ? data : [];
        setEntries(list);
        setError("");
        onEntriesChangeRef.current?.(list);
      } catch (err) {
        if (!active) return;
        setError(err.message);
        if (STOP_POLLING_STATUSES.includes(err.status)) {
          clearInterval(intervalId);
        }
      }
    };

    load();
    intervalId = setInterval(load, POLL_INTERVAL_MS);

    return () => {
      active = false;
      clearInterval(intervalId);
    };
  }, [sessionId, refreshTrigger]);

  return (
    <div className="shared-journal">
      <h2>Κοινό ημερολόγιο ομάδας</h2>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {entries.length === 0 ? (
        <p>Δεν έχουν προστεθεί ακόμη στοιχεία.</p>
      ) : (
        // Η σειρά (ταξινόμηση) έρχεται έτοιμη από το backend.
        <ul>
          {entries.map((entry) => {
            const formattedDate = entry.createdAt
              ? new Date(entry.createdAt).toLocaleString("el-GR")
              : "";

            return (
              <li key={entry.id}>
                <strong>Στοιχείο #{entry.evidenceId}</strong>
                <p>Προστέθηκε από παίκτη #{entry.addedByUserId}</p>
                {formattedDate && <small>{formattedDate}</small>}
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}

export default SharedJournal;
