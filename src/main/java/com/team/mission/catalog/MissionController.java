package com.team.mission.catalog;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/missions")
public class MissionController {

    private final MissionCatalog missionCatalog;

    public MissionController(MissionCatalog missionCatalog) {
        this.missionCatalog = missionCatalog;
    }

    @GetMapping
    public List<MissionSummary> list() {
        return missionCatalog.findAll();
    }

    @GetMapping("/{id}")
    public MissionSummary get(@PathVariable String id) {
        return missionCatalog.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission not found"));
    }
}