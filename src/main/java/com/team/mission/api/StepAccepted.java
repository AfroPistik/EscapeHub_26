package com.team.mission.api;

/**
 * Σωστό ενδιάμεσο βήμα σε γρίφο διαδοχής: ο γρίφος δεν λύθηκε ακόμη
 * και η κατάσταση της αποστολής δεν αλλάζει.
 */
public record StepAccepted(String puzzleId, int completedSteps, int totalSteps) implements ApplyResult {}


