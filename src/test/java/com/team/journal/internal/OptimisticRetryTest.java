package com.team.journal.internal;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OptimisticRetryTest {

    private final OptimisticRetry retry = new OptimisticRetry(3, Duration.ofMillis(1));

    private static ObjectOptimisticLockingFailureException conflict() {
        return new ObjectOptimisticLockingFailureException(String.class, 1L);
    }

    @Test
    void successOnFirstAttempt_runsOnce() {
        AtomicInteger calls = new AtomicInteger();
        String result = retry.execute(() -> {
            calls.incrementAndGet();
            return "ok";
        });
        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(1);
    }

    @Test
    void optimisticConflict_isRetried_untilItSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        String result = retry.execute(() -> {
            if (calls.incrementAndGet() < 3) {
                throw conflict();
            }
            return "ok";
        });
        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(3);
    }

    @Test
    void persistentConflict_givesUpAfterMaxAttempts_andRethrows() {
        AtomicInteger calls = new AtomicInteger();
        assertThatThrownBy(() -> retry.execute(() -> {
            calls.incrementAndGet();
            throw conflict();
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(calls).hasValue(3);
    }

    @Test
    void otherErrors_areNotRetried() {
        AtomicInteger calls = new AtomicInteger();
        assertThatThrownBy(() -> retry.execute(() -> {
            calls.incrementAndGet();
            throw new ConflictException(ErrorCode.EVIDENCE_ALREADY_LINKED, "already linked");
        })).isInstanceOf(ConflictException.class);
        assertThat(calls).hasValue(1);
    }
}