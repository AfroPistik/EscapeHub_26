package com.team.mission.session;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.Rejected;
import com.team.mission.api.SubmitAnswer;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    private final MissionProgressService progressService;

    public SessionController(SessionAccessService sessionAccessService,
                             MissionSessionQueryService queryService,
                             MissionProgressService progressService) {
        this.sessionAccessService = sessionAccessService;
        this.queryService = queryService;
        this.progressService = progressService;
    }
}
