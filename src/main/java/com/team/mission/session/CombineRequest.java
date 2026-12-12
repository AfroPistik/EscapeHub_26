package com.team.mission.session;

import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record CombineRequest(@NotEmpty Set<String> evidenceIds) {
}
