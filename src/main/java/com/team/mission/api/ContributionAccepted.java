package com.team.mission.api;

import com.team.puzzle.CollaborativeStatus;

/**
 * Σωστό κομμάτι σε γρίφο συνεργασίας: ο γρίφος δεν λύθηκε ακόμη (περιμένει συνεργάτη)
 * και η κατάσταση της αποστολής δεν αλλάζει.
 */
public record ContributionAccepted(CollaborativeStatus status) implements ApplyResult {
}
