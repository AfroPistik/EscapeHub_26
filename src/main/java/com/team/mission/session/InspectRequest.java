package com.team.mission.session;

import jakarta.validation.constraints.NotBlank;

public record InspectRequest(@NotBlank String itemId) {
}