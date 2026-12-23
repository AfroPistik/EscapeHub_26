package com.team.mission.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team.external.ClasspathSnapshotStore;
import com.team.external.ExternalEntity;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.ExternalSourceRegistry;
import com.team.external.MockExternalSource;
import com.team.external.SnapshotFirstResolver;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.puzzle.ExternalLookupPuzzleType;
import com.team.puzzle.PuzzleTypeRegistry;
import com.team.user.CurrentUserService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** E5-S6: η απάντηση των external-lookup γρίφων κρίνεται από το snapshot και δεν αλλάζει με τη live απάντηση. */
class ExternalLookupProgressTest {

    private static final long SESSION_ID = 1L;
    private static final String MISSION = "villa-diodati";
    private static final String PUZZLE_ID = "book-prometheus";
    private static final String SNAPSHOT_ANSWER = "Mary Shelley 1818";
    private static final ExternalQuery BOOK_QUERY =
            new ExternalQuery(ExternalQueryType.BOOK, "The Modern Prometheus");

    private final MissionSessionRepository repository = mock(MissionSessionRepository.class);
    private final MissionSessionCompletionService completionService = mock(MissionSessionCompletionService.class);
    private final MissionDefinitionProvider definitionProvider = mock(MissionDefinitionProvider.class);
    private final CurrentUserService currentUserService = mock(CurrentUserService.class);
    private final MissionSession session = new MissionSession();

    // Η «ζωντανή» πηγή δίνει ΑΛΛΗ απάντηση από το snapshot.
    private final MockExternalSource live = new MockExternalSource("openlibrary").respondWith(BOOK_QUERY,
            List.of(new ExternalEntity("live-1", "Frankenstein", "",
                    Map.of("author", List.of("Someone Else"), "firstPublishYear", List.of("1999")))));

    private MissionProgressService service;

    /** Η λύση της μηχανής είναι αντίγραφο του snapshot (την γεμίζει ο JsonMissionDefinitionProvider). */
    private static MissionDefinition definitionWith(String solution) {
        Puzzle puzzle = new Puzzle(PUZZLE_ID, "βιβλίο", solution, "external-lookup",
                Set.of(), "{author} {firstPublishYear}");
        return new MissionDefinition(MISSION, "Villa Diodati", "test",
                Set.of(), Set.of(), Set.of(puzzle), Set.of(), Set.of(), Set.of());
    }

    @BeforeEach
    void setUp() {
        session.setTeamId(1L);
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        when(completionService.requireActive(SESSION_ID)).thenReturn(session);
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(definitionWith(SNAPSHOT_ANSWER)));
        when(currentUserService.getCurrentUserId()).thenReturn(7L);

        SnapshotFirstResolver resolver = new SnapshotFirstResolver(
                new ClasspathSnapshotStore(JsonMapper.builder().build()),
                new ExternalSourceRegistry(List.of(live)));
        PuzzleTypeRegistry puzzleTypes = new PuzzleTypeRegistry(List.of(new ExternalLookupPuzzleType(resolver)));
        service = new MissionProgressService(repository, definitionProvider, new StandardMissionEngine(),
                completionService, puzzleTypes, null, null, currentUserService);
    }

    @Test
    void liveAnswerIsNotAcceptedAndSnapshotAnswerIsAccepted() {
        ApplyResult wrong = service.applyAction(SESSION_ID, new SubmitAnswer(PUZZLE_ID, "Someone Else 1999"));

        assertEquals(new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer"), wrong);
        verify(repository, never()).save(any());

        ApplyResult right = service.applyAction(SESSION_ID, new SubmitAnswer(PUZZLE_ID, "  mary shelley 1818 "));

        Applied applied = assertInstanceOf(Applied.class, right);
        assertTrue(applied.newState().solvedPuzzleIds().contains(PUZZLE_ID));
        verify(repository).save(session);
        assertTrue(live.calls().isEmpty(), "η ζωντανή πηγή δεν καλείται για την επικύρωση");
    }

    @Test
    void changingTheLiveAnswerAgainStillDoesNotChangeTheCorrectAnswer() {
        live.respondWith(BOOK_QUERY, List.of(new ExternalEntity("live-2", "Frankenstein", "",
                Map.of("author", List.of("Another One"), "firstPublishYear", List.of("2024")))));

        ApplyResult result = service.applyAction(SESSION_ID, new SubmitAnswer(PUZZLE_ID, SNAPSHOT_ANSWER));

        assertInstanceOf(Applied.class, result);
    }

    @Test
    void theAnswerIsJudgedByTheSnapshotAndNotByTheSolutionField() {
        // Η λύση του ορισμού διαφέρει από το snapshot: αν κρινόταν από αυτήν, η πρώτη απάντηση θα περνούσε.
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(definitionWith("Something Else")));

        ApplyResult wrong = service.applyAction(SESSION_ID, new SubmitAnswer(PUZZLE_ID, "Something Else"));

        assertEquals(new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer"), wrong);
        verify(repository, never()).save(any());

        ApplyResult right = service.applyAction(SESSION_ID, new SubmitAnswer(PUZZLE_ID, SNAPSHOT_ANSWER));

        assertInstanceOf(Applied.class, right);
    }
}