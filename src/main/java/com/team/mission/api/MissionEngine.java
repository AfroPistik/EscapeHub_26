package com.team.mission.api;

import com.team.mission.model.MissionDefinition;

public interface MissionEngine {
    /** Αρχική κατάσταση από τον ορισμό της αποστολής (E3-S1). */
    MissionState initialState(MissionDefinition definition);

    /** Καθαρή λογική: νέα κατάσταση ή σφάλμα (E3-S2). */
    ApplyResult apply(MissionState state, Action action);

    /** Κεντρικός έλεγχος για το backend enforcement (E10-S1). */
    boolean canPerform(MissionState state, Action action);
}