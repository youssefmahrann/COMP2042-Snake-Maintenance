package com.comp2042;

import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.util.List;
import java.util.Random;

import static com.comp2042.GameSession.TickResult.BOARD_CHANGED;
import static com.comp2042.GameSession.TickResult.STATUS_ONLY;
import static com.comp2042.GameSession.TickResult.UNCHANGED;
import static org.junit.jupiter.api.Assertions.*;

/** Checks the complete game tick without opening JavaFX. */
class GameSessionTest {
    @Test
    void movesWithoutGrowthOrScoring() {
        GameSession session = session(draws(0));

        assertEquals(BOARD_CHANGED, session.tick('L'));
        assertEquals(new Point(2, 2), session.board().head());
        assertEquals(List.of(new Point(3, 2)), session.board().body());
        assertEquals(new Point(0, 0), session.board().coin().getPos());
        assertEquals(0, session.score());
    }

    @Test
    void fatalMoveAndLaterTicksLeaveCoinAndScoreUnchanged() {
        GameSession session = session(draws(0));
        session.tick('L');
        session.tick('L');
        session.tick('L');

        assertEquals(STATUS_ONLY, session.tick('L'));
        assertTrue(session.isDead());
        GameSession.Board terminal = session.board();
        assertEquals(UNCHANGED, session.tick('U'));
        assertEquals(terminal, session.board());
        assertEquals(0, session.score());
    }

    @Test
    void selfCollisionKeepsTheCollisionFrameAndDoesNotCollect() {
        GameSession session = new GameSession(3, 3, true, 'E', draws(1, 0, 0, 0, 2));
        session.tick('U');
        session.tick('L');
        session.tick('L');

        assertEquals(BOARD_CHANGED, session.tick('L'));
        assertTrue(session.isDead());
        assertEquals(new Point(1, 0), session.board().head());
        assertEquals(10, session.score());
        assertEquals(UNCHANGED, session.tick('D'));
    }

    @Test
    void growsBeforeSelectingReplacementAndAwardsGoldPoints() {
        GameSession session = session(draws(14, 1, 13, 0, 12));

        session.tick('L');
        assertEquals(5, session.score());
        assertEquals(List.of(new Point(4, 2), new Point(3, 2)), session.board().body());
        assertEquals(new Point(1, 2), session.board().coin().getPos());
        assertEquals(CoinType.GOLD, session.board().coin().getType());

        session.tick('L');
        assertEquals(20, session.score());
        assertEquals(new Point(0, 2), session.board().coin().getPos());
    }

    @Test
    void rainbowRatePersistsUntilTheNextCoin() {
        GameSession session = session(draws(14, 2, 13, 0, 6, 0, 0));
        session.tick('L');
        session.tick('L');
        assertEquals(13.5, session.movementRate());

        session.tick('L');
        assertEquals(13.5, session.movementRate());
        assertEquals(10, session.score());
        session.tick('U');
        assertEquals(8.5, session.movementRate());
        assertEquals(15, session.score());
    }

    @Test
    void blueWrapsUntilTheNextCollection() {
        GameSession session = session(draws(14, 3, 13, 0, 13, 0, 0));
        session.tick('L');
        session.tick('L');
        session.tick('L');
        session.tick('L');

        assertEquals(new Point(5, 2), session.board().head());
        assertEquals(15, session.score());
        session.tick('U');
        session.tick('U');
        assertEquals(STATUS_ONLY, session.tick('U'));
        assertTrue(session.isDead());
    }

    @Test
    void silverPlacesObstaclesBeforeChoosingTheNextCoinAndRestartClearsThem() {
        Random random = new Random(42) {
            private final Random opening = draws(14, 4, 13, 0);
            private int count;

            @Override
            public int nextInt(int bound) {
                int draw = count++;
                if (draw < 4) {
                    return opening.nextInt(bound);
                }
                if (draw == 30) {
                    assertEquals(23, bound, "The replacement draw excludes the three new obstacles");
                }
                return 0;
            }
        };
        GameSession session = session(random);
        session.tick('L');
        session.tick('L');

        assertEquals(3, session.board().obstacles().size());
        assertEquals(10, session.score());
        assertFalse(session.board().obstacles().contains(session.board().coin().getPos()));
        assertEquals(CoinType.REGULAR, session.board().coin().getType());

        session.restart();
        assertEquals(0, session.score());
        assertTrue(session.board().obstacles().isEmpty());
        assertEquals(new Point(3, 2), session.board().head());
        assertFalse(session.isWon());
    }

    @Test
    void silverWinsAtTheTargetAdjustedByTheActualObstacleCount() {
        // Leave two free cells after Silver so only one of the three requested obstacles fits.
        GameSession session = new GameSession(3, 2, true, 'N', draws(3, 4, 0, 0, 0, 0, 0));
        session.tick('L');
        assertEquals(CoinType.SILVER, session.board().coin().getType());
        session.tick('U');
        assertEquals(List.of(new Point(2, 0)), session.board().obstacles());
        assertEquals(new Point(1, 0), session.board().coin().getPos());
        assertFalse(session.isWon());

        // A third collection wins only if Silver lowered the target from four to three.
        assertEquals(BOARD_CHANGED, session.tick('R'));
        assertTrue(session.isWon());
        assertEquals(15, session.score());
        assertNull(session.board().coin());
    }

    @Test
    void finalCoinScoresOnceAndDoesNotDrawAnotherPosition() {
        GameSession session = new GameSession(3, 2, false, 'N', draws(3, 0, 0, 0));
        session.tick('L');
        session.tick('U');
        session.tick('R');
        assertEquals(BOARD_CHANGED, session.tick('R'));

        assertTrue(session.isWon());
        assertEquals(20, session.score());
        assertNull(session.board().coin());
        GameSession.Board terminal = session.board();
        assertEquals(UNCHANGED, session.tick('D'));
        assertEquals(terminal, session.board());
        assertEquals(20, session.score());
    }

    @Test
    void restartClearsRainbowAndRetainsHardDifficulty() {
        GameSession session = new GameSession(6, 5, true, 'H', draws(14, 2, 13, 0, 0, 0));
        session.tick('L');
        session.tick('L');
        assertEquals(18, session.movementRate());

        session.restart();
        assertEquals(13, session.movementRate());
        assertEquals(0, session.score());
        assertEquals(CoinType.REGULAR, session.board().coin().getType());
        for (int move = 0; move < 4; move++) {
            session.tick('L');
        }
        assertTrue(session.isDead());
    }

    @Test
    void snapshotCoordinatesCannotModifyTheSession() {
        GameSession session = session(draws(0));
        GameSession.Board frame = session.board();
        frame.head().move(0, 0);
        frame.body().getFirst().move(0, 0);

        assertEquals(new Point(3, 2), session.board().head());
        assertEquals(List.of(new Point(4, 2)), session.board().body());
    }

    private static GameSession session(Random random) {
        return new GameSession(6, 5, true, 'N', random);
    }

    /** Supplies exact draws and rejects unexpected random calls. */
    private static Random draws(int... values) {
        return new Random(0) {
            private int next;

            @Override
            public int nextInt(int bound) {
                assertTrue(next < values.length, "Unexpected random draw with bound " + bound);
                int value = values[next++];
                assertTrue(value >= 0 && value < bound, "Scripted draw outside bound " + bound);
                return value;
            }
        };
    }
}
