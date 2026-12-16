package com.team.journal.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface JournalNoteRepository extends JpaRepository<JournalNote, Long> {

    List<JournalNote> findBySessionIdOrderByCreatedAtAscIdAsc(long sessionId);
}
