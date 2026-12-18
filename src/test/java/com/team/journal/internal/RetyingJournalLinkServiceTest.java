package com.team.journal.internal;

import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceLinkView;
import com.team.journal.api.JournalLinkService;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RetryingJournalLinkServiceTest {

    private final JournalLinkService delegate = mock(JournalLinkService.class);
    private final RetryingJournalLinkService service =
            new RetryingJournalLinkService(delegate, new OptimisticRetry(3, Duration.ofMillis(1)));

    private static final EvidenceLinkResult RESULT = new EvidenceLinkResult(
            new EvidenceLinkView(1L, 7L, "ev-a", "ev-b", null, 100L, Instant.parse("2026-12-18T10:00:00Z")),
            List.of("stage-final"));

    private static ObjectOptimisticLockingFailureException conflict() {
        return new ObjectOptimisticLockingFailureException(String.class, 1L);
    }

    @Test
    void addLink_isRetried_afterOptimisticConflict() {
        when(delegate.addLink(7L, "ev-a", "ev-b", null, 100L))
                .thenThrow(conflict())
                .thenThrow(conflict())
                .thenReturn(RESULT);

        assertThat(service.addLink(7L, "ev-a", "ev-b", null, 100L)).isSameAs(RESULT);
        verify(delegate, times(3)).addLink(7L, "ev-a", "ev-b", null, 100L);
    }

    @Test
    void addLink_givesUp_whenConflictPersists() {
        when(delegate.addLink(7L, "ev-a", "ev-b", null, 100L)).thenThrow(conflict());

        assertThatThrownBy(() -> service.addLink(7L, "ev-a", "ev-b", null, 100L))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        verify(delegate, times(3)).addLink(7L, "ev-a", "ev-b", null, 100L);
    }

    @Test
    void otherOperations_areDelegatedOnce() {
        service.addNote(7L, null, "x", 100L);
        service.listNotes(7L);
        service.listLinks(7L);

        verify(delegate, times(1)).addNote(7L, null, "x", 100L);
        verify(delegate, times(1)).listNotes(7L);
        verify(delegate, times(1)).listLinks(7L);
    }
}