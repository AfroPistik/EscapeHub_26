package com.team.mission.finalarchive;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessions")
public class FinalArchiveController {

    private final FinalArchiveService service;

    public FinalArchiveController(FinalArchiveService service) {
        this.service = service;
    }

    @GetMapping("/{id}/final-archive")
    public FinalArchiveView finalArchive(@PathVariable long id) {
        return service.open(id);
    }
}