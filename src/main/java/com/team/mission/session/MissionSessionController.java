package com.team.mission.session;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/missions")
public class MissionSessionController {

    private final MissionSessionService missionSessionService;

    public MissionSessionController(MissionSessionService missionSessionService) {
        this.missionSessionService = missionSessionService;
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<MissionSessionResponse> start(@PathVariable String id,
                                                        @Valid @RequestBody StartMissionRequest request) {
        MissionSessionService.StartResult result = missionSessionService.start(id, request.teamId());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.session());
    }
}