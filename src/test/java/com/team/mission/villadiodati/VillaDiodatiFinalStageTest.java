package com.team.mission.villadiodati;

import com.team.mission.model.RequiresAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.team.mission.villadiodati.VillaDiodatiFinalStage.*;
import static org.assertj.core.api.Assertions.assertThat;

class VillaDiodatiFinalStageTest {

    private final RequiresAll rule = VillaDiodatiFinalStage.rule();

    @Test
    void ruleTargetsTheFinalStageAndRequiresExactlyThreeEvidence() {
        assertThat(rule.targetStageId()).isEqualTo(STAGE_ID);
        assertThat(rule.requiredEvidenceIds())
                .containsExactlyInAnyOrder(EV_GENEVA_1816, EV_PERSON, EV_BOOK);
        assertThat(VillaDiodatiFinalStage.stage().id()).isEqualTo(STAGE_ID);
    }

    @Test
    void unlocksOnlyWhenAllThreeEvidenceAreRevealed() {
        assertThat(rule.missingEvidence(Set.of())).hasSize(3);
        assertThat(rule.missingEvidence(Set.of(EV_GENEVA_1816))).hasSize(2);
        assertThat(rule.missingEvidence(Set.of(EV_GENEVA_1816, EV_PERSON))).containsExactly(EV_BOOK);
        assertThat(rule.missingEvidence(Set.of(EV_PERSON, EV_BOOK))).containsExactly(EV_GENEVA_1816);
        assertThat(rule.missingEvidence(Set.of(EV_GENEVA_1816, EV_PERSON, EV_BOOK))).isEmpty();
    }

    @Test
    void unrelatedEvidenceDoesNotSatisfyTheRule() {
        assertThat(rule.missingEvidence(Set.of("ev-x", "ev-y", "ev-z"))).hasSize(3);
    }
}