package com.team.mission.villadiodati;

import com.team.mission.model.RequiresAll;
import com.team.mission.model.Stage;

import java.util.Set;

/**
 * Το τελικό στάδιο του Villa Diodati και ο κανόνας ξεκλειδώματός του.
 * Τα ids των ευρημάτων πρέπει να συμφωνηθούν με όσους γράφουν τις διαδρομές (E7-S1 έως S3):
 * το εύρημα κάθε διαδρομής πρέπει να έχει ακριβώς αυτό το id.
 */
public final class VillaDiodatiFinalStage {

    public static final String STAGE_ID = "final-archive";
    public static final String EV_GENEVA_1816 = "geneva-1816";
    public static final String EV_PERSON = "person";
    public static final String EV_BOOK = "book";

    private VillaDiodatiFinalStage() { }

    public static Stage stage() {
        return new Stage(STAGE_ID, "Τελικό αρχείο", Set.of(), Set.of());
    }

    /** Ξεκλειδώνει το τελικό στάδιο μόνο όταν αποκαλυφθούν και τα τρία ευρήματα. */
    public static RequiresAll rule() {
        return new RequiresAll("r-final-archive", STAGE_ID,
                Set.of(EV_GENEVA_1816, EV_PERSON, EV_BOOK));
    }
}