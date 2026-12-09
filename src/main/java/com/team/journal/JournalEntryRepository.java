package com.team.journal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    boolean existsBySessionIdAndEvidenceId(long sessionId, String evidenceId);

    List<JournalEntry> findBySessionIdOrderByCreatedAtAscIdAsc(long sessionId);
}