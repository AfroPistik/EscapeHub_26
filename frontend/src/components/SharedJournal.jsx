
import React, { useEffect, useState } from "react";
import { getJournalEntries } from "../api/journalApi";

function SharedJournal({ sessionId }) {
  const [entries, setEntries] = useState([]);
  const [error, setError] = useState("");

  const loadEntries = async () => {
    try {
      const data = await getJournalEntries(sessionId);
      setEntries(data);
      setError("");
    } catch (err) {
      setError(err.message);
    }
  };

  useEffect(() => {
    loadEntries();
  }, [sessionId]);

  return (
    <div className="shared-journal">
      <h2>Κοινό ημερολόγιο ομάδας</h2>

      {error && <p className="error">{error}</p>}

      {entries.length === 0 ? (
        <p>Δεν έχουν προστεθεί ακόμη στοιχεία.</p>
      ) : (
        <ul>
          {entries.map((entry) => (
            <li key={entry.id}>
              <strong>{entry.evidenceName}</strong>
              <p>Προστέθηκε από: {entry.addedBy}</p>
              <small>
                {new Date(entry.timestamp).toLocaleString("el-GR")}
              </small>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export default SharedJournal;
