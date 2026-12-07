package com.example.project.journal.controller;

import com.example.project.journal.dto.JournalEntryView;
import com.example.project.journal.service.JournalService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessions")
public class JournalController {

    private final JournalService journalService;

    public JournalController(JournalService journalService) {
        this.journalService = journalService;
    }

    @GetMapping("/{id}/journal")
    public ResponseEntity<List<JournalEntryView>> listEntries(
            @PathVariable("id") String sessionId,
            @RequestParam(name = "order", defaultValue = "DESC") String order) {

        List<JournalEntryView> entries = journalService.listEntries(sessionId, order);
        return ResponseEntity.ok(entries);
    }
}
