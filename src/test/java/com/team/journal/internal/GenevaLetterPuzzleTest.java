package com.team.journal.internal;

import com.team.external.ExternalResult;
import com.team.journal.api.JournalEntryView;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SessionStateReader;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** «Επιστολή 1816»: λύση του γρίφου external-lookup από snapshot, χωρίς internet και βάση. */
class GenevaLetterPuzzleTest {

    private static final String PUZZLE_ID = "villa-diodati-lookup-1816";
    private static final String LETTER_ID = "evidence-letter-1816";
    private static final String FINDING_ID = "geneva-1816";
    private static final String LETTER_STAGE_ID = "stage-letter";

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final StandardMissionEngine engine = new StandardMissionEngine();

    /** Stub του snapshot reader, μέχρι να παραδοθεί το E5-S6 (Squad 3). */
    private interface SnapshotStub {
        Optional<ExternalResult> forPuzzle(String puzzleId);
    }

    private final SnapshotStub snapshots = puzzleId -> {
        ClassPathResource resource = new ClassPathResource("snapshots/" + puzzleId + ".json");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try (InputStream in = resource.getInputStream()) {
            return Optional.of(mapper.readValue(in, ExternalResult.class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    };

    @Test
    void letterIsRevealedFromTheStartAndFindingIsNot() {
        MissionState state = engine.initialState(definition());

        assertThat(state.revealedEvidenceIds()).contains(LETTER_ID).doesNotContain(FINDING_ID);
        assertThat(evidence(definition(), LETTER_ID).title()).isEqualTo("Επιστολή 1816");
    }

    @Test
    void letterRouteIsUnlockedFromTheStartAndContainsThePuzzle() {
        MissionDefinition definition = definition();

        assertThat(engine.initialState(definition).unlockedStageIds()).contains(LETTER_STAGE_ID);
        assertThat(definition.stages())
                .filteredOn(stage -> stage.id().equals(LETTER_STAGE_ID))
                .singleElement()
                .satisfies(stage -> assertThat(stage.requiredPuzzleIds()).containsExactly(PUZZLE_ID));
    }

    @Test
    void missionDataContainsNoSolution() {
        assertThat(puzzle(definition()).solution()).isNull();
        assertThat(puzzle(definition()).puzzleType()).isEqualTo("external-lookup");
    }

    @Test
    void correctAnswerFromSnapshotAddsGenevaFindingToJournal() {
        MissionDefinition definition = withSolutionFromSnapshot(definition());

        ApplyResult result = engine.apply(definition, engine.initialState(definition),
                new SubmitAnswer(PUZZLE_ID, "  percy bysshe shelley "));

        assertThat(result).isInstanceOf(Applied.class);
        MissionState solved = ((Applied) result).newState();
        assertThat(solved.revealedEvidenceIds()).contains(FINDING_ID);

        JournalEntryView entry = journalFor(solved).addEntry(1L, FINDING_ID, 100L);

        assertThat(entry.evidenceId()).isEqualTo(FINDING_ID);
        assertThat(evidence(definition, entry.evidenceId()).title()).isEqualTo("Γενεύη 1816");
    }

    @Test
    void wrongAnswerRevealsNothing() {
        MissionDefinition definition = withSolutionFromSnapshot(definition());

        ApplyResult result = engine.apply(definition, engine.initialState(definition),
                new SubmitAnswer(PUZZLE_ID, "Lord Byron"));

        assertThat(result).isInstanceOfSatisfying(Rejected.class,
                r -> assertThat(r.code()).isEqualTo(RejectionReason.INCORRECT_ANSWER));
    }

    @Test
    void missingSnapshotGivesEmpty() {
        assertThat(snapshots.forPuzzle("no-such-puzzle")).isEmpty();
    }

    // ---------- Βοηθητικά ----------

    /** Η λύση είναι ο σύζυγος του πρώτου προσώπου του snapshot. */
    private MissionDefinition withSolutionFromSnapshot(MissionDefinition d) {
        String solution = snapshots.forPuzzle(PUZZLE_ID)
                .flatMap(ExternalResult::first)
                .flatMap(person -> person.values("spouse").stream().findFirst())
                .orElseThrow(() -> new AssertionError("Missing snapshot for " + PUZZLE_ID));
        Set<Puzzle> puzzles = d.puzzles().stream()
                .map(p -> p.id().equals(PUZZLE_ID)
                        ? new Puzzle(p.id(), p.description(), solution, p.puzzleType(), p.prerequisitePuzzleIds())
                        : p)
                .collect(Collectors.toSet());
        return new MissionDefinition(d.id(), d.title(), d.description(), d.evidences(), d.stages(),
                puzzles, d.rules(), d.initialUnlockedStageIds(), d.initialRevealedEvidenceIds());
    }

    /** Διαβάζει την αποστολή. Οι κανόνες φτιάχνονται με το χέρι, γιατί το Rule είναι interface. */
    private MissionDefinition definition() {
        JsonNode root;
        try (InputStream in = new ClassPathResource("missions/villa-diodati.json").getInputStream()) {
            root = mapper.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        Set<Rule> rules = new LinkedHashSet<>();
        for (JsonNode rule : root.path("rules")) {
            if (!"REVEAL_WHEN".equals(rule.path("type").asString())) {
                continue; // ο REQUIRES_ALL του τελικού σταδίου δεν αφορά αυτόν τον γρίφο
            }
            rules.add(new RevealWhen(
                    rule.path("id").asString(),
                    rule.path("targetEvidenceId").asString(),
                    rule.path("conditionPuzzleId").asString()));
        }

        return new MissionDefinition(
                root.path("id").asString(),
                root.path("title").asString(),
                root.path("description").asString(),
                mapper.convertValue(root.path("evidences"), new TypeReference<Set<Evidence>>() { }),
                mapper.convertValue(root.path("stages"), new TypeReference<Set<Stage>>() { }),
                mapper.convertValue(root.path("puzzles"), new TypeReference<Set<Puzzle>>() { }),
                rules,
                mapper.convertValue(root.path("initialUnlockedStageIds"), new TypeReference<Set<String>>() { }),
                mapper.convertValue(root.path("initialRevealedEvidenceIds"), new TypeReference<Set<String>>() { }));
    }

    private static Puzzle puzzle(MissionDefinition d) {
        return d.puzzles().stream().filter(p -> p.id().equals(PUZZLE_ID)).findFirst().orElseThrow();
    }

    private static Evidence evidence(MissionDefinition d, String id) {
        return d.evidences().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private static JournalServiceImpl journalFor(MissionState state) {
        JournalEntryRepository repository = mock(JournalEntryRepository.class);
        SessionStateReader stateReader = mock(SessionStateReader.class);
        when(stateReader.stateOf(1L)).thenReturn(state);
        when(repository.saveAndFlush(any(JournalEntry.class))).thenAnswer(invocation -> {
            JournalEntry saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });
        return new JournalServiceImpl(repository, stateReader,
                Clock.fixed(Instant.parse("2026-12-12T12:00:00Z"), ZoneOffset.UTC));
    }
}


