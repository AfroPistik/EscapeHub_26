package com.team.mission.session;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints πάνω σε μια υπάρχουσα session. Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση.
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionAccessService sessionAccessService;
    private final MissionSessionQueryService queryService;

    public SessionController(SessionAccessService sessionAccessService,
                             MissionSessionQueryService queryService) {
        this.sessionAccessService = sessionAccessService;
        this.queryService = queryService;
    }

    /** Συνέχιση αποστολής: η session με την αποθηκευμένη πρόοδο. 404 αν δεν υπάρχει, 403 αν δεν είσαι μέλος. */
    @GetMapping("/{id}")
    public SessionDetailsResponse get(@PathVariable long id) {
        sessionAccessService.requireMemberAccess(id);
        return queryService.getDetails(id);
    }
}