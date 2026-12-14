package com.team.mission.session;

import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionState;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionSessionStateReaderTest {

    @Mock MissionSessionRepository repository;
    @InjectMocks MissionSessionStateReader reader;

    @Test
    void stateOf_existingSession_returnsItsStoredState() {
        MissionSession session = new MissionSession();
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.updateProgress(new MissionState(
                Set.of("ev-letter"), Set.of("stage-1"), Set.of("p-1"), Status.ACTIVE));
        when(repository.findById(5L)).thenReturn(Optional.of(session));

        MissionState state = reader.stateOf(5L);

        assertThat(state.revealedEvidenceIds()).containsExactly("ev-letter");
        assertThat(state.status()).isEqualTo(Status.ACTIVE);
    }

    @Test
    void stateOf_unknownSession_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reader.stateOf(99L)).isInstanceOf(NotFoundException.class);
    }
}