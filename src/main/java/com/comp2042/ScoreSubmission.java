package com.comp2042;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/** Offers each finished Classic round or Challenge campaign at most once. */
final class ScoreSubmission {
    record Result(UUID id, int score, HighScore.Mode mode, Instant completedAt) {
        HighScore entry(String name) {
            return new HighScore(id, name, score, mode, completedAt);
        }
    }

    private final Clock clock;
    private final Supplier<UUID> ids;
    private boolean offered;
    private int request;

    ScoreSubmission() {
        this(Clock.systemUTC(), UUID::randomUUID);
    }

    ScoreSubmission(Clock clock, Supplier<UUID> ids) {
        this.clock = clock;
        this.ids = ids;
    }

    /** Returns a result only on the first observation of an eligible terminal state. */
    Result offer(GameSession session) {
        return offer(session.challengeStatus(), session.isWon() || session.isDead(), session.score());
    }

    Result offer(GameSession.ChallengeStatus challenge, boolean terminal, int score) {
        if (offered || (challenge == null ? !terminal
                : challenge.outcome() != GameSession.ChallengeOutcome.COMPLETE)) {
            return null;
        }
        offered = true;
        return new Result(ids.get(), challenge == null ? score : challenge.bankedScore(),
                challenge == null ? HighScore.Mode.CLASSIC : HighScore.Mode.CHALLENGE, clock.instant());
    }

    /** Resets the gate for a fresh Classic round, leaving the campaign identity intact. */
    void restart(GameSession session) {
        if (session.challengeStatus() == null) {
            offered = false;
        }
    }

    int beginRequest() {
        return ++request;
    }

    boolean isCurrentRequest(int candidate) {
        return request == candidate;
    }

    void discardRequest() {
        request++;
    }
}
