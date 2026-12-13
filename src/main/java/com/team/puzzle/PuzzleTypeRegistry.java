package com.team.puzzle;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Μητρώο των διαθέσιμων τύπων γρίφων. Βρίσκει έναν τύπο με το όνομά του
 * (χωρίς διάκριση πεζών/κεφαλαίων). Οι τύποι εγγράφονται αυτόματα: κάθε bean που
 * υλοποιεί {@link PuzzleType} μπαίνει στο μητρώο. Λειτουργεί και χωρίς κανέναν τύπο.
 */
@Component
public final class PuzzleTypeRegistry {

    private final Map<String, PuzzleType> types;

    @Autowired
    public PuzzleTypeRegistry(ObjectProvider<PuzzleType> provider) {
        this(provider.stream().toList());
    }

    // Για τα tests: δίνεις απευθείας τους τύπους
    public PuzzleTypeRegistry(Collection<PuzzleType> types) {
        Map<String, PuzzleType> byName = new TreeMap<>();
        for (PuzzleType type : types) {
            String key = normalize(type.name());
            if (key.isEmpty()) {
                throw new IllegalStateException("Puzzle type without a name: " + type.getClass());
            }
            if (byName.putIfAbsent(key, type) != null) {
                throw new IllegalStateException("Duplicate puzzle type name: " + key);
            }
        }
        this.types = Collections.unmodifiableMap(byName);
    }

    /** Ο τύπος με αυτό το όνομα, ή κενό αν δεν υπάρχει. */
    public Optional<PuzzleType> find(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(types.get(normalize(name)));
    }

    /** Ο τύπος με αυτό το όνομα· αλλιώς IllegalArgumentException. */
    public PuzzleType get(String name) {
        return find(name).orElseThrow(() -> new IllegalArgumentException("Unknown puzzle type: " + name));
    }

    /** Τα ονόματα των εγγεγραμμένων τύπων, ταξινομημένα. */
    public Set<String> names() {
        return types.keySet();
    }

    private static String normalize(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }
}


