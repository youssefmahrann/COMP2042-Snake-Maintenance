package com.comp2042;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.Point;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnakeMotionTest {
    @ParameterizedTest
    @CsvSource({"7, 8, 20, 7.5, 0", "8, 7, 20, 7.5, 0",
            "0, 19, 20, -0.5, 20", "19, 0, 20, 19.5, -20",
            "0, 6, 7, -0.5, 7", "6, 0, 7, 6.5, -7"})
    void followsOneCellAndSplitsWrappedSteps(int from, int to, int size, double midpoint, int offset) {
        assertEquals(from, SnakeMotion.position(from, to, size, 0));
        assertEquals(midpoint, SnakeMotion.position(from, to, size, .5));
        assertEquals(offset, SnakeMotion.seamOffset(midpoint, size));
        assertEquals(to, SnakeMotion.position(from, to, size, 1));
        assertEquals(0, SnakeMotion.seamOffset(to, size));
    }

    @Test
    void keepsTheTailStillWhenTheSnakeGrows() {
        List<Point> previous = List.of(new Point(4, 3), new Point(4, 4), new Point(3, 4));
        assertEquals(previous.get(0), SnakeMotion.previousBodyCell(previous, 4, 0));
        assertEquals(previous.get(0), SnakeMotion.previousBodyCell(previous, 4, 1));
        assertEquals(previous.get(1), SnakeMotion.previousBodyCell(previous, 4, 2));
        assertEquals(previous.get(2), SnakeMotion.previousBodyCell(previous, 4, 3));
        assertEquals(previous.get(2), SnakeMotion.previousBodyCell(previous, 3, 2));
    }
}
