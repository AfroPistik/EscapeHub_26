package com.team.mission.navigation;

import java.util.List;

/**
 * E15-S3: ό,τι χρειάζεται η οθόνη αποστολής για να δείξει τους γρίφους κάθε ξεκλείδωτης διαδρομής
 * και το περιεχόμενο των αποκαλυμμένων στοιχείων.
 * Δεν διαρρέει τίποτα που δεν έχει αποκαλυφθεί: τα στοιχεία που δεν έχουν αποκαλυφθεί δεν υπάρχουν
 * στη λίστα και ένας κλειδωμένος γρίφος δεν έχει περιγραφή.
 */
public record MissionContentView(List<StageContent> stages, List<EvidenceContent> evidences) {

    /** Μια ξεκλείδωτη διαδρομή με τους γρίφους της. */
    public record StageContent(String stageId, String title, List<PuzzleContent> puzzles) { }

    /**
     * Ένας γρίφος της διαδρομής. Αν είναι {@code locked} (έχει προαπαιτούμενο που δεν λύθηκε),
     * η περιγραφή είναι null και τα ids των προαπαιτούμενων που λείπουν είναι στο {@code missingPrerequisiteIds}.
     */
    public record PuzzleContent(String puzzleId, String puzzleType, String description, boolean solved,
                                boolean locked, List<String> missingPrerequisiteIds) { }

    /** Ένα αποκαλυμμένο στοιχείο με το περιεχόμενό του. */
    public record EvidenceContent(String evidenceId, String title, String content) { }
}