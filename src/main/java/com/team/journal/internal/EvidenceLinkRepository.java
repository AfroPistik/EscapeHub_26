package com.team.journal.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface EvidenceLinkRepository extends JpaRepository<EvidenceLink, Long> {

    List<EvidenceLink> findBySessionIdOrderByCreatedAtAscIdAsc(long sessionId);

    boolean existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(
            long sessionId, String firstEvidenceId, String secondEvidenceId);
}