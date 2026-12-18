package com.team.mission.session;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teams/{teamId}/sessions")
public class TeamSessionController {

    private final SessionAccessService sessionAccessService;
    private final MissionSessionQueryService queryService;

    public TeamSessionController(SessionAccessService sessionAccessService,
                                 MissionSessionQueryService queryService) {
        this.sessionAccessService = sessionAccessService;
        this.queryService = queryService;
    }

    @GetMapping("/active")
    public SessionDetailsResponse getActive(@PathVariable Long teamId) {
        sessionAccessService.requireTeamMember(teamId);
        return queryService.getActiveDetails(teamId);
    }
}