package com.team.mission.session;

import jakarta.validation.constraints.NotBlank;

public record AnswerRequest(@NotBlank String puzzleId, @NotBlank String answer) {
}