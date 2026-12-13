
package com.team.puzzle;

import com.team.external.ExternalResult;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Διαβάζει το snapshot ενός γρίφου από το αρχείο {@code snapshots/<puzzleId>.json}
 
 * του classpath. Προσωρινή υλοποίηση μέχρι το E5-S6 (Squad 3).
 
 * Αναγνωρίζονται μόνο ασφαλή ids (γράμματα, αριθμοί, «-» και «_»), ώστε ένα id
 * να μη μπορεί να δείξει σε άλλο αρχείο.
 */
@Component
public class ClasspathSnapshotProvider implements SnapshotProvider {

    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_-]+");

    private final ObjectMapper mapper = JsonMapper.builder().build();

    @Override
    public Optional<ExternalResult> forPuzzle(String puzzleId) {
        if (puzzleId == null || !SAFE_ID.matcher(puzzleId).matches()) {
            return Optional.empty();
        }
        ClassPathResource resource = new ClassPathResource("snapshots/" + puzzleId + ".json");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try (InputStream in = resource.getInputStream()) {
            return Optional.of(mapper.readValue(in, ExternalResult.class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
