
const API_URL = "http://localhost:8080/api";

export async function addJournalEntry(sessionId, evidenceId) {
  const response = await fetch(
    `${API_URL}/sessions/${sessionId}/journal`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      credentials: "include",
      body: JSON.stringify({
        evidenceId: evidenceId,
      }),
    }
  );

  if (!response.ok) {
    const error = await response.text();
    throw new Error(error || "Αποτυχία προσθήκης στοιχείου");
  }

  return await response.json();
}

export async function getJournalEntries(sessionId) {
  const response = await fetch(
    `${API_URL}/sessions/${sessionId}/journal`,
    {
      method: "GET",
      credentials: "include",
    }
  );

  if (!response.ok) {
    throw new Error("Αποτυχία φόρτωσης ημερολογίου");
  }

  return await response.json();
}
