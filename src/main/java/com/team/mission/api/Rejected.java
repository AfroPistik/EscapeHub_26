
package com.team.mission.api;

import java.util.Objects;

public record Rejected(RejectionReason code, String reason) implements ApplyResult {

    public Rejected {
        Objects.requireNonNull(code, "Rejection code must not be null");
        Objects.requireNonNull(reason, "Rejection reason must not be null");
    }

    public Rejected(String reason) {
        this(RejectionReason.INVALID_INPUT, reason);
    }
}
