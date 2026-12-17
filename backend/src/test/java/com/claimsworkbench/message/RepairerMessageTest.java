package com.claimsworkbench.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class RepairerMessageTest {

    static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    static final Duration BASE = Duration.ofSeconds(10);

    RepairerMessage message() {
        return new RepairerMessage(1L, "req-1", "Smith Garage", "Please quote", NOW);
    }

    @Test
    void newMessageIsPendingAndDueAtOnce() {
        RepairerMessage m = message();
        assertThat(m.getStatus()).isEqualTo(MessageStatus.PENDING);
        assertThat(m.getAttempts()).isZero();
        assertThat(m.getNextAttemptAt()).isEqualTo(NOW);
    }

    @Test
    void sentOnFirstAttempt() {
        RepairerMessage m = message();
        m.markSent(NOW.plusSeconds(1));
        assertThat(m.getStatus()).isEqualTo(MessageStatus.SENT);
        assertThat(m.getAttempts()).isEqualTo(1);
        assertThat(m.getSentAt()).isEqualTo(NOW.plusSeconds(1));
        assertThat(m.getNextAttemptAt()).isNull();
    }

    @Test
    void threeAttemptsWithGrowingDelayThenFailed() {
        RepairerMessage m = message();

        Instant first = NOW;
        m.markAttemptFailed(first, BASE);
        assertThat(m.getStatus()).isEqualTo(MessageStatus.PENDING);
        assertThat(m.getAttempts()).isEqualTo(1);
        assertThat(m.getNextAttemptAt()).isEqualTo(first.plusSeconds(10));

        Instant second = m.getNextAttemptAt();
        m.markAttemptFailed(second, BASE);
        assertThat(m.getStatus()).isEqualTo(MessageStatus.PENDING);
        assertThat(m.getAttempts()).isEqualTo(2);
        assertThat(m.getNextAttemptAt()).isEqualTo(second.plusSeconds(20));

        m.markAttemptFailed(m.getNextAttemptAt(), BASE);
        assertThat(m.getStatus()).isEqualTo(MessageStatus.FAILED);
        assertThat(m.getAttempts()).isEqualTo(RepairerMessage.MAX_ATTEMPTS);
        assertThat(m.getNextAttemptAt()).isNull();
    }

    @Test
    void noMoreAttemptsAfterFailed() {
        RepairerMessage m = failed();
        assertThatThrownBy(() -> m.markAttemptFailed(NOW, BASE)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> m.markSent(NOW)).isInstanceOf(IllegalStateException.class);
        assertThat(m.getAttempts()).isEqualTo(3);
    }

    @Test
    void retryQueuesFailedMessageWithFreshAttempts() {
        RepairerMessage m = failed();
        Instant later = NOW.plusSeconds(300);
        m.retry(later);
        assertThat(m.getStatus()).isEqualTo(MessageStatus.PENDING);
        assertThat(m.getAttempts()).isZero();
        assertThat(m.getNextAttemptAt()).isEqualTo(later);
    }

    @Test
    void retryOnPendingChangesNothing() {
        RepairerMessage m = message();
        m.markAttemptFailed(NOW, BASE);
        Instant due = m.getNextAttemptAt();
        m.retry(NOW.plusSeconds(1));
        assertThat(m.getAttempts()).isEqualTo(1);
        assertThat(m.getNextAttemptAt()).isEqualTo(due);
    }

    @Test
    void sentMessageCannotBeRetried() {
        RepairerMessage m = message();
        m.markSent(NOW);
        assertThatThrownBy(() -> m.retry(NOW)).isInstanceOf(MessageNotRetryableException.class);
        assertThat(m.getStatus()).isEqualTo(MessageStatus.SENT);
    }

    private RepairerMessage failed() {
        RepairerMessage m = message();
        for (int i = 0; i < RepairerMessage.MAX_ATTEMPTS; i++) {
            m.markAttemptFailed(NOW, BASE);
        }
        return m;
    }
}
