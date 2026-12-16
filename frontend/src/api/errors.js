const BY_CODE = {
    UNAUTHORIZED: 'Πρέπει να συνδεθείς για να συνεχίσεις.',
    INVALID_CREDENTIALS: 'Λάθος email ή κωδικός.',
    EMAIL_TAKEN: 'Αυτό το email χρησιμοποιείται ήδη.',
    USERNAME_TAKEN: 'Αυτό το όνομα χρήστη χρησιμοποιείται ήδη.',
    VALIDATION_ERROR: 'Κάποια στοιχεία δεν είναι σωστά. Έλεγξε τη φόρμα.',
    RATE_LIMIT_EXCEEDED: 'Πολλά αιτήματα προς την εξωτερική υπηρεσία. Δοκίμασε ξανά σε λίγο.',
    EXTERNAL_SERVICE_UNAVAILABLE: 'Μια εξωτερική υπηρεσία δεν απάντησε. Δοκίμασε ξανά σε λίγο.',

    NOT_FOUND: 'Δεν βρέθηκε αυτό που ζήτησες.',
    FORBIDDEN: 'Δεν έχεις δικαίωμα να κάνεις αυτή την ενέργεια.',

    TEAM_NOT_FOUND: 'Η ομάδα δεν βρέθηκε.',
    ALREADY_MEMBER: 'Είσαι ήδη μέλος αυτής της ομάδας.',
    INVALID_INVITE_CODE: 'Ο κωδικός πρόσκλησης είναι άκυρος.',


    NOT_A_MEMBER: 'Δεν είσαι μέλος της ομάδας αυτής της αποστολής.',
    EVIDENCE_NOT_REVEALED: 'Αυτό το στοιχείο δεν έχει αποκαλυφθεί ακόμα.',
    EVIDENCE_ALREADY_IN_JOURNAL: 'Το στοιχείο υπάρχει ήδη στο ημερολόγιο.',
    SESSION_NOT_ACTIVE: 'Η αποστολή δεν είναι πλέον ενεργή.',
    INCORRECT_ANSWER: 'Λάθος απάντηση. Δοκίμασε ξανά.',
    PUZZLE_NOT_FOUND: 'Δεν βρέθηκε αυτός ο γρίφος.',
    PUZZLE_ALREADY_SOLVED: 'Αυτός ο γρίφος έχει ήδη λυθεί.',
    PREREQUISITE_NOT_SOLVED: 'Πρώτα πρέπει να λυθεί ένας προηγούμενος γρίφος.',
    STAGE_LOCKED: 'Αυτό το στάδιο είναι ακόμα κλειδωμένο.',
    MISSION_NOT_ACTIVE: 'Η αποστολή δεν είναι πλέον ενεργή.',
}

const BY_STATUS = {
    0: 'Δεν μπορώ να συνδεθώ με τον διακομιστή. Έλεγξε τη σύνδεσή σου και δοκίμασε ξανά.',
    429: 'Πολλά αιτήματα σε λίγο χρόνο. Περίμενε λίγο και δοκίμασε ξανά.',
    502: 'Μια εξωτερική υπηρεσία δεν απάντησε. Δοκίμασε ξανά σε λίγο.',
    503: 'Η υπηρεσία είναι προσωρινά μη διαθέσιμη. Δοκίμασε ξανά σε λίγο.',
}

const FALLBACK = {
    401: 'Πρέπει να συνδεθείς για να συνεχίσεις.',
    403: 'Δεν έχεις δικαίωμα να κάνεις αυτή την ενέργεια.',
    404: 'Δεν βρέθηκε αυτό που ζήτησες.',
}
const DEFAULT = 'Κάτι πήγε στραβά. Δοκίμασε ξανά.'

export function friendlyMessage(status, body) {
    if (body?.code && BY_CODE[body.code]) return BY_CODE[body.code]
    if (BY_STATUS[status]) return BY_STATUS[status]

    if (status >= 500) return 'Προέκυψε πρόβλημα στον διακομιστή. Δοκίμασε ξανά σε λίγο.'
    if (body?.message) return body.message
    return FALLBACK[status] || DEFAULT
}