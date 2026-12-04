package com.comp2042;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.awt.Point;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static com.comp2042.GameSession.ChallengeOutcome.*;
import static org.junit.jupiter.api.Assertions.*;

class ChallengeSessionTest {
    private static final String OPEN_ROUTE = "LLLLLLLLLL";
    private static final String CHICANE_ROUTE = "LLUUUUUURRRDDDD";
    private static final String EDGE_ROUTE = "LLLUUUURRRRRDDDDDDDL";

    @Test
    void savesOnlyTheFinishedCampaignAndKeepsOneEntryAfterRetry(@TempDir Path directory) throws Exception {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 0);
        random.level(ChallengeLevel.CHICANE, CHICANE_ROUTE, 0);
        random.level(ChallengeLevel.EDGE_RELAY, EDGE_ROUTE, 0);
        random.level(ChallengeLevel.EDGE_RELAY, EDGE_ROUTE, 0);
        GameSession session = GameSession.challengeWithFixedLayouts(random);
        ScoreSubmission submission = new ScoreSubmission(java.time.Clock.fixed(java.time.Instant.EPOCH,
                java.time.ZoneOffset.UTC), () -> new java.util.UUID(0, 1));
        HighScoreStore store = new HighScoreStore(directory.resolve("scores.json"));
        play(session, OPEN_ROUTE);
        assertNull(submission.offer(session));
        assertTrue(session.advanceLevel());
        play(session, CHICANE_ROUTE);
        assertNull(submission.offer(session));
        assertTrue(session.advanceLevel());
        play(session, EDGE_ROUTE);
        var result = submission.offer(session);
        assertEquals(225, result.score());
        assertEquals(HighScoreStore.SaveResult.SAVED, store.save(result.entry("Campaign")));
        session.restart();
        submission.restart(session);
        play(session, EDGE_ROUTE);
        assertNull(submission.offer(session));
        assertEquals(HighScoreStore.SaveResult.ALREADY_SAVED, store.save(result.entry("Campaign")));
        assertEquals(List.of(result.entry("Campaign")), store.load().top(HighScore.Mode.CHALLENGE));
    }

    @ParameterizedTest
    @EnumSource(ChallengeLevel.class)
    void approvedLayoutsLeaveASafeOpeningAndOneConnectedRegion(ChallengeLevel level) {
        List<Point> expected = new ArrayList<>();
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 20; x++) {
                boolean wall = switch (level) {
                    case OPEN_GRID -> (y == 5 && x >= 4 && x <= 7) || (y == 14 && x >= 12 && x <= 15);
                    case CHICANE -> (x == 4 && y <= 13) || (x == 7 && y >= 6 && y <= 15)
                            || (x == 12 && y >= 4 && y <= 13) || (x == 15 && y >= 6)
                            || ((y == 3 || y == 16) && x >= 8 && x <= 11);
                    case EDGE_RELAY -> ((x == 4 || x == 15) && y >= 3 && y <= 16)
                            || ((y == 5 || y == 14) && x >= 7 && x <= 12);
                };
                if (wall) {
                    expected.add(new Point(x, y));
                }
            }
        }
        List<Point> walls = level.layout();
        assertEquals(expected.size(), walls.size());
        assertEquals(new HashSet<>(expected), new HashSet<>(walls));
        Point start = new Point(10, 10);
        assertTrue(Collections.disjoint(walls, List.of(start, new Point(11, 10), new Point(9, 10))));
        assertEquals(400 - expected.size(), FreeCells.reachable(20, 20, start, walls, level.wraps).size());
    }

    @Test
    void rainbowUsesTheCurrentLevelRateAndResetsOnRegularCollectionOrRetry() {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 0);
        random.level(ChallengeLevel.CHICANE, "LLUU", 2);
        // Turn the fourth scripted coin into Rainbow as well.
        int fourthPosition = random.values.removeLast();
        random.values.removeLast();
        random.values.add(2);
        random.values.add(fourthPosition);
        random.values.add(0);
        random.values.add(0);
        random.values.add(0);
        GameSession session = GameSession.challengeWithFixedLayouts(random);
        play(session, OPEN_ROUTE);
        assertTrue(session.advanceLevel());
        play(session, "LL");
        assertEquals(14.5, session.movementRate());
        play(session, "U");
        assertEquals(9.5, session.movementRate());
        play(session, "U");
        assertEquals(14.5, session.movementRate());
        session.restart();
        assertEquals(9.5, session.movementRate());
        assertTrue(random.values.isEmpty());
    }

    @Test
    void clearsAllThreeLevelsAndCountsGoldAsOneCoin() {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 1);
        random.level(ChallengeLevel.CHICANE, CHICANE_ROUTE, 0);
        random.level(ChallengeLevel.EDGE_RELAY, EDGE_ROUTE, 0);
        GameSession session = GameSession.challengeWithFixedLayouts(random);

        assertFalse(session.advanceLevel());
        play(session, "LL");
        assertEquals(20, session.score());
        assertEquals(2, session.challengeStatus().collected());
        assertEquals(ACTIVE, session.challengeStatus().outcome());
        assertEquals(9.0, session.movementRate());
        play(session, OPEN_ROUTE.substring(2));
        assertCleared(session, 10, 60, LEVEL_CLEARED);

        assertTrue(session.advanceLevel());
        assertFalse(session.advanceLevel());
        assertEquals("Chicane", session.challengeStatus().level());
        assertEquals(60, session.challengeStatus().bankedScore());
        assertEquals(0, session.score());
        assertEquals(9.5, session.movementRate());
        play(session, CHICANE_ROUTE);
        assertCleared(session, 15, 135, LEVEL_CLEARED);

        assertTrue(session.advanceLevel());
        assertEquals("Edge Relay", session.challengeStatus().level());
        assertEquals(10.0, session.movementRate());
        play(session, EDGE_ROUTE);
        assertCleared(session, 20, 235, COMPLETE);
        assertFalse(session.advanceLevel());
        assertTrue(random.values.isEmpty());
    }

    @Test
    void retryClearsCurrentProgressAndPreservesEarlierBankedScore() {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 0);
        random.level(ChallengeLevel.CHICANE, CHICANE_ROUTE, 0);
        random.level(ChallengeLevel.CHICANE, CHICANE_ROUTE, 0);
        GameSession session = GameSession.challengeWithFixedLayouts(random);
        play(session, OPEN_ROUTE);
        assertTrue(session.advanceLevel());
        List<Point> originalWalls = session.board().obstacles();
        play(session, CHICANE_ROUTE);
        assertEquals(125, session.challengeStatus().bankedScore());
        assertEquals(originalWalls, session.board().obstacles());

        session.restart();
        assertEquals("Chicane", session.challengeStatus().level());
        assertEquals(ACTIVE, session.challengeStatus().outcome());
        assertEquals(50, session.challengeStatus().bankedScore());
        assertEquals(originalWalls, session.board().obstacles());
        assertEquals(9.5, session.movementRate());
        assertEquals(0, session.score());
        assertEquals(0, session.challengeStatus().collected());
        assertFalse(session.advanceLevel());
        play(session, CHICANE_ROUTE);
        assertEquals(125, session.challengeStatus().bankedScore());
    }

    @Test
    void solidBorderCollisionStopsTheAttemptUntilRetry() {
        GameSession session = GameSession.challengeWithFixedLayouts(new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        });
        play(session, "LLLLLLLLLLL");
        assertEquals(COLLISION, session.challengeStatus().outcome());
        assertFalse(session.advanceLevel());
        assertEquals(GameSession.TickResult.UNCHANGED, session.tick('U'));
        session.restart();
        assertEquals(ACTIVE, session.challengeStatus().outcome());
        assertEquals(0, session.score());
    }

    @Test
    void edgeRelayWrapsWithoutCollectingBlue() {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 0);
        random.level(ChallengeLevel.CHICANE, CHICANE_ROUTE, 0);
        random.values.add(0);
        GameSession session = GameSession.challengeWithFixedLayouts(random);
        play(session, OPEN_ROUTE);
        assertTrue(session.advanceLevel());
        play(session, CHICANE_ROUTE);
        assertTrue(session.advanceLevel());
        play(session, "LLLLUUUUUUUUUUU");
        assertEquals(new Point(6, 19), session.board().head());
        assertEquals(ACTIVE, session.challengeStatus().outcome());
    }

    @Test
    void silverAddsObstaclesWithoutChangingTheQuota() {
        CoinDraws random = new CoinDraws();
        random.level(ChallengeLevel.OPEN_GRID, OPEN_ROUTE, 0);
        for (int attempt = 0; attempt < 2; attempt++) {
            random.level(ChallengeLevel.CHICANE, "LL", 4);
            random.values.add(0); // Three obstacles even though Chicane has more than 50 fixed walls.
            for (int size = 340; size > 1; size--) {
                random.values.add(size - 1);
            }
            random.values.add(4); // Once the effect has fired, this roll yields a regular coin.
            random.values.add(0);
        }
        GameSession session = GameSession.challengeWithFixedLayouts(random);
        play(session, OPEN_ROUTE);
        assertTrue(session.advanceLevel());
        List<Point> fixed = session.board().obstacles();
        for (int attempt = 0; attempt < 2; attempt++) {
            assertEquals(fixed, session.board().obstacles());
            play(session, "L");
            assertEquals(CoinType.SILVER, session.board().coin().getType());
            play(session, "L");
            List<Point> walls = session.board().obstacles();
            assertEquals(59, new HashSet<>(walls).size());
            assertTrue(walls.containsAll(fixed));
            assertFalse(walls.contains(session.board().head()));
            assertTrue(Collections.disjoint(walls, session.board().body()));
            assertFalse(walls.contains(session.board().coin().getPos()));
            assertEquals(CoinType.REGULAR, session.board().coin().getType());
            assertEquals(15, session.challengeStatus().quota());
            assertEquals(2, session.challengeStatus().collected());
            assertEquals(ACTIVE, session.challengeStatus().outcome());
            if (attempt == 0) {
                session.restart();
            }
        }
        assertTrue(random.values.isEmpty());
    }

    @Test
    void silverCanLeaveFreeCellsOutsideTheReachableRegionWithoutWinning() {
        Point first = new Point(1, 0);
        Point silver = new Point(0, 0);
        List<Point> afterFirst = List.of(first, new Point(1, 1), new Point(1, 2));
        List<Point> afterSilver = new ArrayList<>(afterFirst);
        afterSilver.add(silver);
        List<Point> fixed = ChallengeLevel.OPEN_GRID.layout();
        afterSilver.addAll(fixed);
        List<Point> start = new ArrayList<>(fixed);
        start.addAll(List.of(new Point(10, 10), new Point(11, 10)));
        List<Point> beforeSilver = new ArrayList<>(afterFirst);
        beforeSilver.addAll(fixed);
        CoinDraws random = new CoinDraws();
        random.values.add(FreeCells.onBoard(20, 20, start).indexOf(first));
        random.values.add(4);
        random.values.add(FreeCells.onBoard(20, 20, beforeSilver).indexOf(silver));
        random.values.add(3); // Request six obstacles.
        List<Point> walls = List.of(new Point(0, 1), new Point(0, 2), new Point(1, 3),
                new Point(2, 2), new Point(2, 1), new Point(2, 0));
        List<Point> free = FreeCells.onBoard(20, 20, afterSilver);
        List<Point> shuffled = new ArrayList<>(walls);
        free.stream().filter(cell -> !walls.contains(cell)).forEach(shuffled::add);
        for (int i = free.size() - 1; i > 0; i--) {
            int swap = free.indexOf(shuffled.get(i));
            random.values.add(swap);
            Collections.swap(free, i, swap);
        }
        random.values.add(0); // Replacement type, with no eligible position draw.
        GameSession session = GameSession.challengeWithFixedLayouts(random);

        play(session, "LLLLLLLLLUUUUUUUUUUL");

        assertEquals(NO_REACHABLE_COIN, session.challengeStatus().outcome());
        assertEquals(2, session.challengeStatus().collected());
        assertEquals(10, session.score());
        assertFalse(session.isWon());
        assertTrue(session.isDead());
        assertNull(session.board().coin());
        assertEquals(GameSession.TickResult.UNCHANGED, session.tick('D'));
        assertFalse(session.advanceLevel());
        assertTrue(random.values.isEmpty());
    }

    @Test
    void invalidLayoutsCannotReplaceTheCurrentLayout() {
        Obstacle obstacles = new Obstacle(20, 20);
        Point head = new Point(10, 10);
        Point body = new Point(11, 10);
        Point valid = new Point(6, 4);
        obstacles.installLayout(List.of(valid), head, List.of(body));
        for (Point invalid : List.of(head, body, new Point(9, 10), new Point(-1, 2), new Point(2, 20))) {
            assertThrows(IllegalArgumentException.class,
                    () -> obstacles.installLayout(List.of(invalid), head, List.of(body)));
        }
        assertThrows(IllegalArgumentException.class,
                () -> obstacles.installLayout(List.of(valid, valid), head, List.of(body)));
        assertEquals(List.of(valid), obstacles.getObstacles());
    }

    @Test
    void reachablePlacementExcludesEnclosedCellsAndReturnsEmptyWhenOnlyThoseRemain() {
        Game game = new Game(3, 2, true, 'N');
        Obstacle obstacles = new Obstacle(3, 2);
        Snake snake = new Snake(3, 2, false, obstacles);
        obstacles.getObstacles().addAll(List.of(new Point(0, 1), new Point(1, 0)));
        var reachable = FreeCells.reachable(3, 2, snake.getHead(), obstacles.getObstacles(), false);
        assertFalse(reachable.contains(new Point(0, 0)));
        assertEquals(new Point(2, 0),
                Coin.spawn(CoinType.REGULAR, game, snake, obstacles, new Random(0), reachable::contains)
                        .orElseThrow().getPos());
        obstacles.getObstacles().add(new Point(2, 0));
        var blocked = FreeCells.reachable(3, 2, snake.getHead(), obstacles.getObstacles(), false);
        assertTrue(Coin.spawn(CoinType.REGULAR, game, snake, obstacles, new Random(0), blocked::contains).isEmpty());
        obstacles.getObstacles().add(new Point(0, 0));
        assertTrue(Coin.spawn(CoinType.REGULAR, game, snake, obstacles, new Random(0), blocked::contains).isEmpty());
    }

    @Test
    void wrapReachabilityConnectsCellsAcrossTheSeam() {
        Point start = new Point(0, 0);
        List<Point> wall = List.of(new Point(1, 0), new Point(1, 1));
        assertFalse(FreeCells.reachable(3, 2, start, wall, false).contains(new Point(2, 0)));
        assertTrue(FreeCells.reachable(3, 2, start, wall, true).contains(new Point(2, 0)));
    }

    private static void assertCleared(GameSession session, int quota, int banked, GameSession.ChallengeOutcome outcome) {
        assertEquals(quota, session.challengeStatus().collected());
        assertEquals(outcome, session.challengeStatus().outcome());
        assertEquals(banked, session.challengeStatus().bankedScore());
        assertNull(session.board().coin());
        assertEquals(GameSession.TickResult.UNCHANGED, session.tick('U'));
        assertEquals(banked, session.challengeStatus().bankedScore());
    }

    private static void play(GameSession session, String directions) {
        for (char direction : directions.toCharArray()) {
            session.tick(direction);
        }
    }

    /** Scripts each coin along a legal route and fails on any extra replacement draw. */
    private static final class CoinDraws extends Random {
        private final ArrayDeque<Integer> values = new ArrayDeque<>();

        private void level(ChallengeLevel level, String route, int firstReplacementType) {
            List<Point> occupied = new ArrayList<>(level.layout());
            Point head = new Point(10, 10);
            occupied.add(head);
            occupied.add(new Point(11, 10));
            for (int i = 0; i < route.length(); i++) {
                if (i > 0) {
                    values.add(i == 1 ? firstReplacementType : 0);
                }
                head = switch (route.charAt(i)) {
                    case 'L' -> new Point(head.x - 1, head.y);
                    case 'U' -> new Point(head.x, head.y - 1);
                    case 'R' -> new Point(head.x + 1, head.y);
                    case 'D' -> new Point(head.x, head.y + 1);
                    default -> throw new IllegalArgumentException("Unexpected scripted direction");
                };
                int position = FreeCells.onBoard(20, 20, occupied).indexOf(head);
                assertTrue(position >= 0);
                values.add(position);
                occupied.add(head);
            }
        }

        @Override
        public int nextInt(int bound) {
            assertFalse(values.isEmpty(), "Unexpected replacement draw");
            int result = values.removeFirst();
            assertTrue(result < bound);
            return result;
        }
    }
}
