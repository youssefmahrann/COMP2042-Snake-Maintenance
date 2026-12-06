package com.comp2042;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.awt.Point;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ChallengeLayoutsTest {
    @ParameterizedTest
    @EnumSource(ChallengeLevel.class)
    void variesEachLevelWithoutChangingItsWallCountOrBlockingRoutes(ChallengeLevel level) {
        var first = new ChallengeLayouts(new Random(17));
        var replay = new ChallengeLayouts(new Random(17));
        var second = new ChallengeLayouts(new Random(29));
        List<Point> previous = List.of();
        boolean differentSeedsDiverged = false;
        Point head = new Point(10, 10);
        for (int i = 0; i < 16; i++) {
            List<Point> walls = first.next(level, previous);
            assertEquals(walls, replay.next(level, previous));
            differentSeedsDiverged |= !walls.equals(second.next(level, List.of()));
            assertNotEquals(previous, walls);
            assertEquals(level.layout().size(), walls.size());
            assertEquals(walls.size(), new HashSet<>(walls).size());
            assertTrue(walls.stream().allMatch(cell -> cell.x >= 0 && cell.x < 20 && cell.y >= 0 && cell.y < 20));
            assertFalse(walls.contains(head));
            assertFalse(walls.contains(new Point(11, 10)));
            assertFalse(walls.contains(new Point(9, 10)));
            assertEquals(400 - walls.size(), FreeCells.reachable(20, 20, head, walls, level.wraps).size());
            previous = walls;
        }
        assertTrue(differentSeedsDiverged);
    }

    @Test
    void newCampaignAndRestartBothInstallFreshWallsBeforeSpawningCoins() {
        var layouts = new ChallengeLayouts(new Random(21));
        var original = GameSession.challenge(new Random(33), layouts::next);
        var next = GameSession.challenge(new Random(33), layouts::next);
        assertNotEquals(original.board().obstacles(), next.board().obstacles());
        var initial = next.board().obstacles();
        next.restart();
        var board = next.board();
        assertNotEquals(initial, board.obstacles());
        assertFalse(board.obstacles().contains(board.head()));
        assertTrue(java.util.Collections.disjoint(board.obstacles(), board.body()));
        assertFalse(board.obstacles().contains(board.coin().getPos()));
        assertEquals(0, next.score());
        assertEquals(10, next.challengeStatus().quota());
        assertEquals(9.0, next.movementRate());
    }
}
