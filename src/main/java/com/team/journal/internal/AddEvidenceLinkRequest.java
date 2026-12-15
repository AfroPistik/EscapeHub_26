package com.team.journal.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record AddEvidenceLinkRequest(
        @NotBlank @Size(max = 100) String firstEvidenceId,
        @NotBlank @Size(max = 100) String secondEvidenceId,
        @Size(max = 200) String label) {
}
