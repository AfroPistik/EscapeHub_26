package com.team.external;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Κοινοί κανόνες σύγκρισης snapshot με live απάντηση, για τον {@link SnapshotFirstResolver}
 * και το {@link SnapshotRefreshTool}, ώστε και τα δύο να συγκρίνουν τα ίδια πράγματα.
 */
final class SnapshotComparison {

    private SnapshotComparison() {
    }

    /** Οι οντότητες της live απάντησης που υπάρχουν ήδη στο snapshot (ίδιο id), με τη σειρά της live. */
    static List<ExternalEntity> knownEntities(ExternalResult snapshot, ExternalResult live) {
        Set<String> knownIds = new LinkedHashSet<>();
        for (ExternalEntity entity : snapshot.entities()) {
            knownIds.add(entity.id());
        }
        List<ExternalEntity> known = new ArrayList<>();
        for (ExternalEntity entity : live.entities()) {
            if (knownIds.contains(entity.id())) {
                known.add(entity);
            }
        }
        return known;
    }

    /** Ίδιες οντότητες και ιδιότητες, ανεξάρτητα από τη σειρά. */
    static boolean sameContent(List<ExternalEntity> snapshotEntities, List<ExternalEntity> liveKnown) {
        return fingerprint(snapshotEntities).equals(fingerprint(liveKnown));
    }

    /** Τι θα χανόταν αν το snapshot αντικαθιστούνταν: οντότητες ή ιδιότητες που η live απάντηση δεν έχει. */
    static List<String> lostData(ExternalResult snapshot, List<ExternalEntity> liveKnown) {
        Map<String, ExternalEntity> liveById = new HashMap<>();
        for (ExternalEntity entity : liveKnown) {
            liveById.put(entity.id(), entity);
        }
        List<String> lost = new ArrayList<>();
        for (ExternalEntity entity : snapshot.entities()) {
            ExternalEntity liveEntity = liveById.get(entity.id());
            if (liveEntity == null) {
                lost.add("λείπει η οντότητα " + entity.id() + " (" + entity.label() + ")");
                continue;
            }
            for (String key : entity.properties().keySet()) {
                if (!entity.values(key).isEmpty() && liveEntity.values(key).isEmpty()) {
                    lost.add("λείπει η ιδιότητα '" + key + "' της " + entity.id());
                }
            }
        }
        return lost;
    }

    private static Set<String> fingerprint(List<ExternalEntity> entities) {
        Set<String> out = new TreeSet<>();
        for (ExternalEntity entity : entities) {
            Map<String, Set<String>> properties = new TreeMap<>();
            entity.properties().forEach((key, values) -> properties.put(key, new TreeSet<>(values)));
            out.add(entity.id() + "|" + entity.label() + "|" + properties);
        }
        return out;
    }
}