import React, { useCallback, useEffect, useState } from "react";
import { getJournalEntries } from "../api/journalApi";

const POLL_INTERVAL_MS = 3000;

function SharedJournal({ sessionId }) {
  const [entries, setEntries] = useState([]);
  const [error, setError] = useState("");

  const loadEntries = useCallback(async () => {
    if (!sessionId) return;

    try {
      const data = await getJournalEntries(sessionId);
      setEntries(data);
      setError("");
    } catch (err) {
      setError(err.message);
    }
  }, [sessionId]);

  useEffect(() => {
    let active = true;

    const poll = async () => {
      if (!sessionId) return;

      try {
        const data = await getJournalEntries(sessionId);
        if (active) {
          setEntries(data);
          setError("");
        }
      } catch (err) {
        if (active) {
          setError(err.message);
        }
      }
    };

    poll();
    const intervalId = setInterval(poll, POLL_INTERVAL_MS);

    return () => {
      active = false;
      clearInterval(intervalId);
    };
  }, [sessionId]);

  return (
    <div className="shared-journal">
      <h2>Κοινό ημερολόγιο ομάδας</h2>

      {error && <p className="error">{error}</p>}

      {entries.length === 0 ? (
        <p>Δεν έχουν προστεθεί ακόμη στοιχεία.</p>
      ) : (
        <ul>
          {entries.map((entry) => {
            const instantValue = entry.createdAt ?? entry.timestamp;
            const formattedDate = instantValue
              ? new Date(instantValue).toLocaleString("el-GR")
              : "";

            return (
              <li key={entry.id}>
                <strong>Στοιχείο #{entry.evidenceId}</strong>
                <p>Προστέθηκε από παίκτη #{entry.addedById}</p>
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
