package com.team.mission.navigation;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.MissionDefinition;
import com.team.mission.session.SessionAccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * E15-S3: γρίφοι ανά διαδρομή και περιεχόμενο αποκαλυμμένων στοιχείων μιας session.
 * Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση.
 * 404 αν δεν υπάρχει η session ή ο ορισμός της αποστολής, 403 αν δεν είσαι μέλος.
 */
@RestController
@RequestMapping("/api/sessions")
public class MissionContentController {

    private final SessionAccessService sessionAccessService;
    private final SessionStateReader stateReader;
    private final MissionDefinitionProvider definitionProvider;
    private final MissionContentBuilder builder;

    public MissionContentController(SessionAccessService sessionAccessService,
                                    SessionStateReader stateReader,
                                    MissionDefinitionProvider definitionProvider,
                                    MissionContentBuilder builder) {
        this.sessionAccessService = sessionAccessService;
        this.stateReader = stateReader;
        this.definitionProvider = definitionProvider;
        this.builder = builder;
    }

    @GetMapping("/{id}/content")
    public MissionContentView content(@PathVariable long id) {
        sessionAccessService.requireMemberAccess(id);
        SessionSnapshot snapshot = stateReader.snapshotOf(id);
        MissionDefinition definition = definitionProvider.findById(snapshot.missionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));
        return builder.build(definition, snapshot.state());
    }
}