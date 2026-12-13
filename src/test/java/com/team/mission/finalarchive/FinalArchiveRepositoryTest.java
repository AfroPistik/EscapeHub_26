package com.team.mission.finalarchive;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FinalArchiveRepositoryTest {

    private final FinalArchiveRepository repository = new FinalArchiveRepository();

    @Test
    void loadsTheVillaDiodatiFinalArchive() {
        FinalArchive archive = repository.forMission("villa-diodati").orElseThrow();

        assertThat(archive.title()).isNotBlank();
        assertThat(archive.text()).isNotBlank();
        assertThat(archive.victoryMessage()).isNotBlank();
    }

    @Test
    void greekTextIsNotCorruptedByTheFileEncoding() {
        FinalArchive archive = repository.forMission("villa-diodati").orElseThrow();

        for (String value : new String[]{archive.title(), archive.text(), archive.victoryMessage()}) {
            assertThat(value).containsPattern("\\p{IsGreek}").doesNotContain("\uFFFD");
        }
    }

    @Test
    void unknownMissionHasNoArchive() {
        assertThat(repository.forMission("no-such-mission")).isEmpty();
    }

    @Test
    void unsafeMissionIdsAreRejected() {
        assertThat(repository.forMission("../application")).isEmpty();
        assertThat(repository.forMission(null)).isEmpty();
    }
}