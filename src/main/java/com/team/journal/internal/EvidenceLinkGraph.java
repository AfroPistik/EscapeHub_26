package com.team.journal.internal;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Καθαρή λογική των συνδέσεων (χωρίς Spring ή βάση): κανονικοποίηση ζεύγους και εύρεση του
 * συνδεδεμένου συνόλου στοιχείων. Αν ο παίκτης συνδέσει A↔B και B↔C, τότε τα A, B, C
 * θεωρούνται ένα σύνολο για τους κανόνες συνδυασμού.
 */
final class EvidenceLinkGraph {

    private EvidenceLinkGraph() {
    }

    /** Μη διατεταγμένο ζεύγος: first &lt; second. */
    record Edge(String first, String second) {
    }

    /** Κανονικοποιεί το ζεύγος ώστε A↔B και B↔A να είναι η ίδια σύνδεση. */
    static Edge edge(String a, String b) {
        return a.compareTo(b) <= 0 ? new Edge(a, b) : new Edge(b, a);
    }

    /** Όλα τα στοιχεία που συνδέονται (άμεσα ή έμμεσα) με το start, μαζί με το ίδιο το start. */
    static Set<String> componentOf(String start, Collection<Edge> edges) {
        Map<String, Set<String>> adjacency = new HashMap<>();
        for (Edge e : edges) {
            adjacency.computeIfAbsent(e.first(), k -> new TreeSet<>()).add(e.second());
            adjacency.computeIfAbsent(e.second(), k -> new TreeSet<>()).add(e.first());
        }
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (String next : adjacency.getOrDefault(current, Set.of())) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return Set.copyOf(visited);
    }
}
