import React, { useState, useEffect } from 'react';

const JournalPanel = ({ sessionId }) => {
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const fetchJournalEntries = async () => {
      setLoading(true);
      setError(null);

      try {
        const response = await fetch(`/api/sessions/${sessionId}/journal`, {
          method: 'GET',
          headers: {
            'Content-Type': 'application/json',
            // Προσθήκη token αν χρησιμοποιείτε Bearer authentication:
            // 'Authorization': `Bearer ${localStorage.getItem('token')}`
          },
        });

        if (response.status === 403) {
          throw new Error('Δεν έχετε δικαίωμα προβολής. Μόνο τα μέλη της ομάδας έχουν πρόσβαση.');
        }

        if (!response.ok) {
          throw new Error('Αποτυχία φόρτωσης των καταχωρήσεων του ημερολογίου.');
        }

        const data = await response.json();
        setEntries(Array.isArray(data) ? data : []);
      } catch (err) {
        setError(err.message);
      } finally {
        setLoading(false);
      }
    };

    if (sessionId) {
      fetchJournalEntries();
    }
  }, [sessionId]);

  if (loading) {
    return <div className="p-4 text-gray-500">Φόρτωση ημερολογίου ομάδας...</div>;
  }

  if (error) {
    return (
      <div className="p-4 bg-red-50 border border-red-200 text-red-700 rounded-md">
        <strong>Σφάλμα:</strong> {error}
      </div>
    );
  }

  return (
    <div className="journal-panel bg-white shadow rounded-lg p-6">
      <div className="flex justify-between items-center border-b pb-4 mb-4">
        <h2 className="text-xl font-semibold text-gray-800">Ημερολόγιο Ομάδας</h2>
        <span className="text-sm text-gray-500">
          Σύνολο: {entries.length} {entries.length === 1 ? 'καταχώρηση' : 'καταχωρήσεις'}
        </span>
      </div>

      {entries.length === 0 ? (
        <p className="text-gray-500 text-center py-6">
          Δεν υπάρχουν ακόμα καταχωρήσεις σε αυτό το ημερολόγιο.
        </p>
      ) : (
        <ul className="space-y-4">
          {entries.map((entry, index) => {
            const entryKey = entry.id ?? `${entry.sessionId ?? sessionId}-${entry.evidenceId ?? index}`;

            return (
              <li
                key={entryKey}
                className="p-4 bg-gray-50 rounded-md border border-gray-200 hover:bg-gray-100 transition"
              >
                <div className="flex justify-between items-start mb-2">
                  <span className="font-medium text-blue-700">
                    Χρήστης #{entry.addedByUserId ?? '—'}
                  </span>
                  {entry.createdAt && (
                    <time className="text-xs text-gray-400">
                      {new Date(entry.createdAt).toLocaleString('el-GR', {
                        dateStyle: 'medium',
                        timeStyle: 'short',
                      })}
                    </time>
                  )}
                </div>
                <p className="text-gray-700">
                  Στοιχείο: <span className="font-mono">{entry.evidenceId ?? '—'}</span>
                </p>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
};

export default JournalPanel;
