package com.team.external;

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
 * Μητρώο των διαθέσιμων εξωτερικών πηγών. Βρίσκει μια πηγή με το όνομά της
 * (χωρίς διάκριση πεζών/κεφαλαίων). Οι πηγές εγγράφονται αυτόματα: κάθε bean που
 * υλοποιεί {@link ExternalSource} μπαίνει στο μητρώο. Λειτουργεί και χωρίς καμία πηγή.
 */
@Component
public final class ExternalSourceRegistry {

    private final Map<String, ExternalSource> sources;

    @Autowired
    public ExternalSourceRegistry(ObjectProvider<ExternalSource> provider) {
        this(provider.stream().toList());
    }

    // Για τα tests: δίνεις απευθείας τις πηγές
    public ExternalSourceRegistry(Collection<ExternalSource> sources) {
        Map<String, ExternalSource> byName = new TreeMap<>();
        for (ExternalSource source : sources) {
            String key = normalize(source.name());
            if (key.isEmpty()) {
                throw new IllegalStateException("External source without a name: " + source.getClass());
            }
            if (byName.putIfAbsent(key, source) != null) {
                throw new IllegalStateException("Duplicate external source name: " + key);
            }
        }
        this.sources = Collections.unmodifiableMap(byName);
    }

    /** Η πηγή με αυτό το όνομα, ή κενό αν δεν υπάρχει. */
    public Optional<ExternalSource> find(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(sources.get(normalize(name)));
    }

    /** Η πηγή με αυτό το όνομα· αλλιώς ExternalSourceException (UNKNOWN_SOURCE). */
    public ExternalSource get(String name) {
        return find(name).orElseThrow(() -> new ExternalSourceException(
                ExternalSourceException.Kind.UNKNOWN_SOURCE, "Unknown external source: " + name));
    }

    /** Τα ονόματα των εγγεγραμμένων πηγών, ταξινομημένα. */
    public Set<String> names() {
        return sources.keySet();
    }

    private static String normalize(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }
}