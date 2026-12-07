import { apiClient, ApiError } from "./client.js";

function getFriendlyJournalError(error, fallbackMessage, statusMessages = {}) {
  if (error instanceof ApiError) {
    if (statusMessages[error.status]) {
      return statusMessages[error.status];
    }

    const detail = error.problemDetail?.detail || error.problemDetail?.title;
    if (typeof detail === "string" && detail.trim() && !detail.trim().startsWith("{")) {
      return detail.trim();
    }
  }

  if (
    error instanceof Error &&
    !(error instanceof ApiError) &&
    error.message &&
    !error.message.trim().startsWith("{")
  ) {
    return error.message;
  }

  return fallbackMessage;
}

export async function addJournalEntry(sessionId, evidenceId) {
  try {
    return await apiClient(`/sessions/${sessionId}/journal`, {
      method: "POST",
      body: JSON.stringify({ evidenceId }),
    });
  } catch (error) {
    const message = getFriendlyJournalError(
      error,
      "Αποτυχία προσθήκης στοιχείου στο ημερολόγιο.",
      {
        400: "Μη έγκυρα δεδομένα στοιχείου για προσθήκη στο ημερολόγιο.",
        403: "Δεν έχετε δικαίωμα να προσθέσετε στοιχείο σε αυτή τη συνεδρία.",
        404: "Η συνεδρία ή το στοιχείο δεν βρέθηκε.",
        409: "Το στοιχείο έχει ήδη προστεθεί στο ημερολόγιο.",
      }
    );
    throw new Error(message, { cause: error });
  }
}

export async function getJournalEntries(sessionId) {
  try {
    return await apiClient(`/sessions/${sessionId}/journal`, {
      method: "GET",
    });
  } catch (error) {
    const message = getFriendlyJournalError(
      error,
      "Αποτυχία φόρτωσης ημερολογίου.",
      {
        403: "Δεν έχετε πρόσβαση στο ημερολόγιο αυτής της συνεδρίας.",
        404: "Η συνεδρία ή το ημερολόγιό της δεν βρέθηκε.",
      }
    );
    throw new Error(message, { cause: error });
  }
}
