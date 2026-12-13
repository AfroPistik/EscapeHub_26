package com.team.mission.finalarchive;

/**
 * Τι βλέπει η ομάδα. Όσο το τελικό στάδιο είναι κλειδωμένο, όλα τα πεδία κειμένου είναι null.
 * Το μήνυμα νίκης εμφανίζεται μόνο όταν η αποστολή έχει ολοκληρωθεί.
 */
public record FinalArchiveView(boolean unlocked, boolean completed,
                               String title, String text, String victoryMessage) {

    public static FinalArchiveView locked() {
        return new FinalArchiveView(false, false, null, null, null);
    }

    public static FinalArchiveView of(FinalArchive archive, boolean completed) {
        return new FinalArchiveView(true, completed, archive.title(), archive.text(),
                completed ? archive.victoryMessage() : null);
    }
}