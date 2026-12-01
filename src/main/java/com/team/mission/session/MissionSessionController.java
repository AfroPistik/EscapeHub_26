package com.team.mission.session;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/missions")
public class MissionSessionController {

    private final MissionSessionService missionSessionService;

    public MissionSessionController(MissionSessionService missionSessionService) {
        this.missionSessionService = missionSessionService;
    }

    @PostMapping("/{id}/start")
    @ResponseStatus(HttpStatus.CREATED)
    public MissionSessionResponse start(@PathVariable String id,
                                        @Valid @RequestBody StartMissionRequest request) {
        return missionSessionService.start(id, request.teamId());
    }
}