package com.comp2042;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ScoreSubmissionTest {
    private final AtomicInteger sequence = new AtomicInteger();
    private final ScoreSubmission submission = new ScoreSubmission(
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), () -> new UUID(0, sequence.incrementAndGet()));

    @Test
    void classicDeathOffersOnceAndTheNextRoundGetsANewId() {
        GameSession session = new GameSession(3, 2, false, 'N', new Random(0));
        assertNull(submission.offer(session));
        session.tick('D');
        ScoreSubmission.Result first = submission.offer(session);
        assertEquals(HighScore.Mode.CLASSIC, first.mode());
        assertEquals(Instant.EPOCH, first.completedAt());
        assertNull(submission.offer(session));
        session.restart();
        submission.restart(session);
        assertNull(submission.offer(session));
        session.tick('D');
        assertNotEquals(first.id(), submission.offer(session).id());
    }

    @Test
    void classicVictoryUsesTheFinalScore() {
        GameSession session = new GameSession(3, 2, false, 'N', new Random() {
            private boolean first = true;

            @Override
            public int nextInt(int bound) {
                if (first) {
                    first = false;
                    return 3;
                }
                return 0;
            }
        });
        for (char direction : "LURR".toCharArray()) {
            session.tick(direction);
        }
        assertTrue(session.isWon());
        assertEquals(20, submission.offer(session).score());
        assertNull(submission.offer(session));
    }

    @Test
    void onlyCampaignCompletionOffersTheBankedScoreEvenAcrossRetry() {
        for (GameSession.ChallengeOutcome outcome : GameSession.ChallengeOutcome.values()) {
            if (outcome != GameSession.ChallengeOutcome.COMPLETE) {
                assertNull(submission.offer(status(outcome), true, 5));
            }
        }
        var complete = status(GameSession.ChallengeOutcome.COMPLETE);
        ScoreSubmission.Result result = submission.offer(complete, true, 5);
        assertEquals(235, result.score());
        assertEquals(HighScore.Mode.CHALLENGE, result.mode());
        assertEquals(result.entry("A").id(), result.entry("B").id());
        submission.restart(GameSession.challengeWithFixedLayouts(new Random(0)));
        assertNull(submission.offer(complete, true, 5));
        assertNotNull(new ScoreSubmission().offer(complete, true, 5));
    }

    private static GameSession.ChallengeStatus status(GameSession.ChallengeOutcome outcome) {
        return new GameSession.ChallengeStatus("Edge Relay", 20, 20, 235, outcome);
    }

    @Test
    void aDelayedCallbackCannotBecomeCurrentAgainAfterDiscard() {
        int first = submission.beginRequest();
        var delayed = new CompletableFuture<Void>();
        var accepted = delayed.thenApply(ignored -> submission.isCurrentRequest(first));
        submission.discardRequest();
        int next = submission.beginRequest();
        delayed.complete(null);
        assertFalse(accepted.join());
        assertTrue(submission.isCurrentRequest(next));
    }
}
