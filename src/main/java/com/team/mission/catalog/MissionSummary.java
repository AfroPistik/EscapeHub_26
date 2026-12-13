package com.team.mission.catalog;

/**
 * Μεταδεδομένα μιας αποστολής για τον κατάλογο.
 * Δεν περιέχει ποτέ απαντήσεις ή λύσεις γρίφων.
 */
public record MissionSummary(String id,
                             String title,
                             String description,
                             MissionDifficulty difficulty,
                             Integer estimatedMinutes) { }