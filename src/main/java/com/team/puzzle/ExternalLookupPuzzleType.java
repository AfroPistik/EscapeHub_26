package com.team.puzzle;

import com.team.external.ExternalEntity;
import com.team.external.ExternalResult;
import com.team.external.SnapshotFirstResolver;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Γρίφος με εξωτερικά δεδομένα: ο παίκτης ψάχνει στο Wikidata ή στο Open Library
 * και η απάντησή του ελέγχεται με το αποθηκευμένο snapshot, ώστε η σωστή απάντηση
 * να μένει σταθερή ακόμη κι αν αλλάξει η εξωτερική πηγή (ADR 004, E5-S6).
 *
 * <p>Η σωστή απάντηση δίνεται από τον {@link SnapshotFirstResolver}: πάντα από το snapshot,
 * χωρίς ζωντανή κλήση. Αν δεν υπάρχει snapshot, είναι σφάλμα δεδομένων.</p>
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "answerTemplate"} (υποχρεωτικό, κείμενο με
 * τουλάχιστον ένα {@code {ιδιότητα}}), π.χ. {@code "{spouse}"} ή
 * {@code "{author} {firstPublishYear}"}. Κάθε {@code {ιδιότητα}} αντικαθίσταται από την
 * πρώτη τιμή της ιδιότητας στην πρώτη οντότητα του snapshot του γρίφου.
 * Η σύγκριση αγνοεί κενά στην αρχή και στο τέλος και διάκριση πεζών/κεφαλαίων.
 * Δεν επιστρέφει ποτέ PENDING, γιατί η απάντηση κρίνεται αμέσως.</p>
 */
@Component
public class ExternalLookupPuzzleType implements PuzzleType {

    public static final String NAME = "external-lookup";
    public static final String ANSWER_TEMPLATE_KEY = "answerTemplate";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_]+)\\}");

    private final SnapshotFirstResolver resolver;

    public ExternalLookupPuzzleType(SnapshotFirstResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        String template = templateOf(puzzleConfig);
        String expected = expectedAnswer(template, context.puzzleId());
        if (answer == null) {
            return PuzzleResult.WRONG;
        }
        return expected.equalsIgnoreCase(answer.strip()) ? PuzzleResult.SOLVED : PuzzleResult.WRONG;
    }

    private String expectedAnswer(String template, String puzzleId) {
        ExternalResult snapshot;
        try {
            snapshot = resolver.resolve(puzzleId).result();
        } catch (IllegalStateException e) {
            // Το contract του PuzzleType: σφάλμα δεδομένων = IllegalArgumentException.
            throw new IllegalArgumentException(e.getMessage(), e);
        }
        ExternalEntity entity = snapshot.first().orElseThrow(() -> new IllegalArgumentException(
                "Snapshot of puzzle '" + puzzleId + "' has no entities"));
        return PLACEHOLDER.matcher(template)
                .replaceAll(match -> Matcher.quoteReplacement(valueOf(entity, match.group(1), puzzleId)))
                .strip();
    }

    private static String valueOf(ExternalEntity entity, String property, String puzzleId) {
        List<String> values = entity.values(property);
        if (values.isEmpty() || values.get(0).isBlank()) {
            throw new IllegalArgumentException(
                    "Snapshot of puzzle '" + puzzleId + "' has no value for property '" + property + "'");
        }
        return values.get(0).strip();
    }

    private static String templateOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(ANSWER_TEMPLATE_KEY) instanceof String template)
                || template.isBlank()) {
            throw new IllegalArgumentException(
                    "Puzzle type '" + NAME + "' requires a non-blank text config '" + ANSWER_TEMPLATE_KEY + "'");
        }
        if (!PLACEHOLDER.matcher(template).find()) {
            throw new IllegalArgumentException(
                    "Config '" + ANSWER_TEMPLATE_KEY + "' must contain at least one {property}");
        }
        return template;
    }
}