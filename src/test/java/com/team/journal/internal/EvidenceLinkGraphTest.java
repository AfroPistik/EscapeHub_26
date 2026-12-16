package com.team.journal.internal;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceLinkGraphTest {

    @Test
    void edge_isOrderIndependent() {
        assertThat(EvidenceLinkGraph.edge("mary-shelley", "frankenstein"))
                .isEqualTo(EvidenceLinkGraph.edge("frankenstein", "mary-shelley"));
    }

    @Test
    void edge_isStoredInAlphabeticalOrder() {
        EvidenceLinkGraph.Edge edge = EvidenceLinkGraph.edge("b", "a");
        assertThat(edge.first()).isEqualTo("a");
        assertThat(edge.second()).isEqualTo("b");
    }

    @Test
    void component_withoutLinks_isJustTheStart() {
        assertThat(EvidenceLinkGraph.componentOf("a", List.of())).containsExactly("a");
    }

    @Test
    void component_directLink_containsBoth() {
        var edges = List.of(EvidenceLinkGraph.edge("a", "b"));
        assertThat(EvidenceLinkGraph.componentOf("a", edges)).isEqualTo(Set.of("a", "b"));
        assertThat(EvidenceLinkGraph.componentOf("b", edges)).isEqualTo(Set.of("a", "b"));
    }

    @Test
    void component_chainOfLinks_isTransitive() {
        var edges = List.of(EvidenceLinkGraph.edge("a", "b"), EvidenceLinkGraph.edge("b", "c"));
        assertThat(EvidenceLinkGraph.componentOf("a", edges)).isEqualTo(Set.of("a", "b", "c"));
    }

    @Test
    void component_ignoresUnrelatedLinks() {
        var edges = List.of(EvidenceLinkGraph.edge("a", "b"), EvidenceLinkGraph.edge("x", "y"));
        assertThat(EvidenceLinkGraph.componentOf("a", edges)).isEqualTo(Set.of("a", "b"));
    }

    @Test
    void component_withCycle_terminates() {
        var edges = List.of(EvidenceLinkGraph.edge("a", "b"), EvidenceLinkGraph.edge("b", "c"),
                EvidenceLinkGraph.edge("a", "c"));
        assertThat(EvidenceLinkGraph.componentOf("c", edges)).isEqualTo(Set.of("a", "b", "c"));
    }
}
