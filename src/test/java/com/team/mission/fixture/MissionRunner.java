package com.team.mission.fixture;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.model.MissionDefinition;

import java.util.ArrayList;
import java.util.List;

/**
 * Εκτελεί μια λίστα ενεργειών πάνω στη μηχανή, ξεκινώντας από την αρχική κατάσταση.
 * Μια απορριπτέα ενέργεια καταγράφεται αλλά δεν αλλάζει την κατάσταση, όπως ακριβώς θα γινόταν στην πράξη.
 */
public final class MissionRunner {

    public record Step(Action action, ApplyResult result) { }

    public record Run(MissionState finalState, List<Step> steps) {
        public List<Rejected> rejections() {
            return steps.stream()
                    .map(Step::result)
                    .filter(Rejected.class::isInstance)
                    .map(Rejected.class::cast)
                    .toList();
        }
    }

    private final MissionEngine engine;
    private final MissionDefinition definition;

    public MissionRunner(MissionEngine engine, MissionDefinition definition) {
        this.engine = engine;
        this.definition = definition;
    }

    public MissionState initialState() {
        return engine.initialState(definition);
    }

    public Run run(List<? extends Action> actions) {
        MissionState state = initialState();
        List<Step> steps = new ArrayList<>();
        for (Action action : actions) {
            ApplyResult result = engine.apply(definition, state, action);
            if (result instanceof Applied applied) {
                state = applied.newState();
            }
            steps.add(new Step(action, result));
        }
        return new Run(state, List.copyOf(steps));
    }
}