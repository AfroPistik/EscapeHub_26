package com.team.mission.finalarchive;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import com.team.mission.navigation.FinalStageNavigator;
import com.team.mission.navigation.FinalStageNavigator.FinalStageStatus;
import com.team.mission.session.SessionAccessService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FinalArchiveService {

    private final SessionAccessService accessService;
    private final SessionStateReader stateReader;
    private final MissionDefinitionProvider definitionProvider;
    private final FinalStageNavigator navigator;
    private final FinalArchiveRepository repository;

    public FinalArchiveService(SessionAccessService accessService,
                               SessionStateReader stateReader,
                               MissionDefinitionProvider definitionProvider,
                               FinalStageNavigator navigator,
                               FinalArchiveRepository repository) {
        this.accessService = accessService;
        this.stateReader = stateReader;
        this.definitionProvider = definitionProvider;
        this.navigator = navigator;
        this.repository = repository;
    }

    /**
     * 403 αν δεν είσαι μέλος, 404 αν δεν υπάρχει η session ή ο ορισμός.
     * Το κείμενο επιστρέφεται μόνο όταν το τελικό στάδιο έχει ξεκλειδώσει (RequiresAll).
     */
    public FinalArchiveView open(long sessionId) {
        accessService.requireMemberAccess(sessionId);
        SessionSnapshot snapshot = stateReader.snapshotOf(sessionId);
        MissionDefinition definition = definitionProvider.findById(snapshot.missionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));

        boolean completed = snapshot.state().status() == Status.COMPLETED;
        List<FinalStageStatus> stages = navigator.finalStages(definition, snapshot.state());
        boolean unlocked = completed
                || (!stages.isEmpty() && stages.stream().allMatch(FinalStageStatus::unlocked));
        if (!unlocked) {
            return FinalArchiveView.locked();
        }
        FinalArchive archive = repository.forMission(snapshot.missionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Final archive not found"));
        return FinalArchiveView.of(archive, completed);
    }
}