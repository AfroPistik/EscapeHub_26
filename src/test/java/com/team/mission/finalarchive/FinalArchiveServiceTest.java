package com.team.mission.finalarchive;

import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.Status;
import com.team.mission.navigation.FinalStageNavigator;
import com.team.mission.session.SessionAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FinalArchiveServiceTest {

    private static final String MISSION = "villa-diodati";

    private final SessionAccessService access = mock(SessionAccessService.class);
    private final SessionStateReader reader = mock(SessionStateReader.class);
    private final MissionDefinitionProvider definitions = mock(MissionDefinitionProvider.class);
    private final FinalArchiveRepository repository = new FinalArchiveRepository();
    private final FinalArchiveService service = new FinalArchiveService(
            access, reader, definitions, new FinalStageNavigator(), repository);

    @BeforeEach
    void stubDefinition() {
        when(definitions.findById(MISSION)).thenReturn(Optional.of(VillaDiodatiFixture.definition()));
    }

    private void sessionIn(Set<String> revealed, Set<String> unlocked, Status status) {
        MissionState state = new MissionState(revealed, unlocked, Set.of(), status);
        when(reader.snapshotOf(1L)).thenReturn(new SessionSnapshot(1L, 10L, MISSION, state));
    }

    private static final Set<String> ROUTES = Set.of(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK);
    private static final Set<String> ROUTES_AND_FINAL =
            Set.of(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK, STAGE_FINAL);
    private static final Set<String> ALL_EVIDENCE = Set.of(EV_INTRO, EV_LETTER, EV_PORTRAIT, EV_BOOK);

    @Test
    void lockedFinalStageRevealsNoText() {
        sessionIn(Set.of(EV_INTRO, EV_LETTER, EV_PORTRAIT), ROUTES, Status.ACTIVE);

        FinalArchiveView view = service.open(1L);

        assertThat(view.unlocked()).isFalse();
        assertThat(view.completed()).isFalse();
        assertThat(view.title()).isNull();
        assertThat(view.text()).isNull();
        assertThat(view.victoryMessage()).isNull();
    }

    @Test
    void unlockedButNotCompletedShowsTheTextWithoutVictoryMessage() {
        sessionIn(ALL_EVIDENCE, ROUTES_AND_FINAL, Status.ACTIVE);
        FinalArchive expected = repository.forMission(MISSION).orElseThrow();

        FinalArchiveView view = service.open(1L);

        assertThat(view.unlocked()).isTrue();
        assertThat(view.completed()).isFalse();
        assertThat(view.text()).isEqualTo(expected.text());
        assertThat(view.victoryMessage()).isNull();
    }

    @Test
    void completedMissionShowsTheVictoryMessage() {
        sessionIn(ALL_EVIDENCE, ROUTES_AND_FINAL, Status.COMPLETED);
        FinalArchive expected = repository.forMission(MISSION).orElseThrow();

        FinalArchiveView view = service.open(1L);

        assertThat(view.unlocked()).isTrue();
        assertThat(view.completed()).isTrue();
        assertThat(view.victoryMessage()).isEqualTo(expected.victoryMessage());
    }

    @Test
    void nonMemberIsRejectedBeforeAnyStateIsRead() {
        when(access.requireMemberAccess(1L))
                .thenThrow(new ForbiddenException(ErrorCode.NOT_A_MEMBER, "not a member"));

        assertThatThrownBy(() -> service.open(1L)).isInstanceOf(ForbiddenException.class);
        verify(reader, never()).snapshotOf(anyLong());
    }

    @Test
    void missionWithoutDefinitionIsNotFound() {
        sessionIn(ALL_EVIDENCE, ROUTES_AND_FINAL, Status.COMPLETED);
        when(definitions.findById(MISSION)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.open(1L)).isInstanceOf(NotFoundException.class);
    }
}