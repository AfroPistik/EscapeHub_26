package com.team.mission.session;

import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;

import java.time.Duration;
import java.time.Instant;

public final class MissionProgress {

    private MissionProgress() {
    }

    /**
     * Ποσοστό προόδου 0-100: λυμένοι γρίφοι / συνολικοί γρίφοι της αποστολής.
     * Μετράνε μόνο γρίφοι που υπάρχουν στον ορισμό. Χωρίς γρίφους το ποσοστό είναι 0.
     */
    public static int progressPercent(MissionDefinition definition, MissionState state) {
        int total = definition.puzzles().size();
        if (total == 0) {
            return 0;
        }
        long solved = definition.puzzles().stream()
                .filter(puzzle -> state.solvedPuzzleIds().contains(puzzle.id()))
                .count();
        return (int) Math.round(solved * 100.0 / total);
    }

    /**
     * Διάρκεια σε δευτερόλεπτα = completedAt - startedAt (μετράνε και τα διαλείμματα).
     * Αν η session δεν έχει ολοκληρωθεί ακόμα (completedAt = null), επιστρέφει null.
     */
    public static Long durationSeconds(Instant startedAt, Instant completedAt) {
        if (startedAt == null || completedAt == null) {
            return null;
        }
        return Duration.between(startedAt, completedAt).getSeconds();
    }
}