package com.team.mission.session;

import jakarta.validation.constraints.NotNull;

public record StartMissionRequest(@NotNull Long teamId) {
}