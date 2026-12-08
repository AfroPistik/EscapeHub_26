import { apiClient, ApiError } from "./client.js";

function getFriendlyJournalError(error, fallbackMessage, statusMessages = {}) {
  if (error instanceof ApiError) {
    if (statusMessages[error.status]) {
      return statusMessages[error.status];
    }

    // Αν το backend επιστρέφει ProblemDetail με detail/title, χρησιμοποίησέ το μόνο αν δεν είναι ωμό JSON
    const detail = error.problemDetail?.detail || error.problemDetail?.title;
    if (detail && !detail.trim().startsWith("{")) {
      return detail;
    }
  }

  if (error?.message && !error.message.trim().startsWith("{")) {
    return error.message;
  }

  return fallbackMessage;
}

// Επιστρέφει Error με φιλικό μήνυμα ΚΑΙ με το HTTP status, ώστε οι components
// να αποφασίζουν με βάση το status (π.χ. 409, 403) και όχι με βάση το κείμενο.
function toJournalError(error, fallbackMessage, statusMessages) {
  const journalError = new Error(
    getFriendlyJournalError(error, fallbackMessage, statusMessages)
  );
  journalError.status = error?.status;
  return journalError;
}

// POST /api/sessions/{id}/journal
// Ο χρήστης (addedByUserId) ορίζεται από το backend, όχι από τον client.
export async function addJournalEntry(sessionId, evidenceId) {
  try {
    return await apiClient(
      `/sessions/${encodeURIComponent(sessionId)}/journal`,
      {
        method: "POST",
        body: JSON.stringify({ evidenceId }),
      }
    );
  } catch (error) {
    throw toJournalError(
      error,
      "Αποτυχία προσθήκης στοιχείου στο ημερολόγιο.",
      {
        400: "Μη έγκυρα δεδομένα στοιχείου για προσθήκη στο ημερολόγιο.",
        403: "Το στοιχείο δεν έχει αποκαλυφθεί ή δεν είστε μέλος αυτής της συνεδρίας.",
        404: "Η συνεδρία ή το στοιχείο δεν βρέθηκε.",
        409: "Το στοιχείο έχει ήδη προστεθεί στο ημερολόγιο.",
      }
    );
  }
}

// GET /api/sessions/{id}/journal
export async function getJournalEntries(sessionId) {
  try {
    return await apiClient(
      `/sessions/${encodeURIComponent(sessionId)}/journal`,
      { method: "GET" }
    );
  } catch (error) {
    throw toJournalError(error, "Αποτυχία φόρτωσης ημερολογίου.", {
      403: "Δεν έχετε πρόσβαση στο ημερολόγιο αυτής της συνεδρίας.",
      404: "Η συνεδρία ή το ημερολόγιό της δεν βρέθηκε.",
    });
  }
}

// Στοιχεία της συνεδρίας (το backend πρέπει να επιστρέφει μόνο όσα έχουν αποκαλυφθεί).
export async function getSessionEvidence(sessionId) {
  try {
    return await apiClient(
      `/sessions/${encodeURIComponent(sessionId)}/evidence`,
      { method: "GET" }
    );
  } catch (error) {
    throw toJournalError(error, "Αποτυχία φόρτωσης στοιχείων από τον διακομιστή.", {
      403: "Δεν έχετε πρόσβαση στα στοιχεία αυτής της συνεδρίας.",
      404: "Η συνεδρία δεν βρέθηκε.",
    });
  }
}
