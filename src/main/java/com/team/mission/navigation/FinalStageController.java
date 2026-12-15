package com.team.mission.navigation;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.MissionDefinition;
import com.team.mission.navigation.FinalStageNavigator.FinalStageStatus;
import com.team.mission.session.SessionAccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * E3-S4: κατάσταση του τελικού σταδίου μιας session, με μήνυμα για το τι λείπει.
 * Μόνο τα μέλη της ομάδας έχουν πρόσβαση. 404 αν δεν υπάρχει η session ή ο ορισμός, 403 αν δεν είσαι μέλος.
 */
@RestController
@RequestMapping("/api/sessions")
public class FinalStageController {

    private final SessionAccessService sessionAccessService;
    private final SessionStateReader stateReader;
    private final MissionDefinitionProvider definitionProvider;
    private final FinalStageNavigator navigator;

    public FinalStageController(SessionAccessService sessionAccessService,
                                SessionStateReader stateReader,
                                MissionDefinitionProvider definitionProvider,
                                FinalStageNavigator navigator) {
        this.sessionAccessService = sessionAccessService;
        this.stateReader = stateReader;
        this.definitionProvider = definitionProvider;
        this.navigator = navigator;
    }

    @GetMapping("/{id}/final-stage")
    public List<FinalStageStatus> finalStage(@PathVariable long id) {
        sessionAccessService.requireMemberAccess(id);
        SessionSnapshot snapshot = stateReader.snapshotOf(id);
        MissionDefinition definition = definitionProvider.findById(snapshot.missionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));
        return navigator.finalStages(definition, snapshot.state());
    }
}