package com.comp2042;

import java.awt.Point;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds playable positions that are not occupied. */
final class FreeCells {
    private FreeCells() {
    }

    /** Lists free cells in row order using zero-based board coordinates. */
    static List<Point> onBoard(int width, int height, Collection<Point> occupied) {
        Set<Point> blocked = new HashSet<>(occupied);
        List<Point> free = new ArrayList<>();
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                Point cell = new Point(column, row);
                if (!blocked.contains(cell)) {
                    free.add(cell);
                }
            }
        }
        return free;
    }

    /** Finds cells connected to the head through the current obstacle layout. */
    static Set<Point> reachable(int width, int height, Point head, Collection<Point> obstacles, boolean wraps) {
        Set<Point> blocked = new HashSet<>(obstacles);
        Set<Point> reached = new HashSet<>();
        ArrayDeque<Point> pending = new ArrayDeque<>();
        reached.add(head);
        pending.add(head);
        int[][] directions = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        while (!pending.isEmpty()) {
            Point cell = pending.removeFirst();
            for (int[] direction : directions) {
                int x = cell.x + direction[0];
                int y = cell.y + direction[1];
                if (wraps) {
                    x = Math.floorMod(x, width);
                    y = Math.floorMod(y, height);
                } else if (x < 0 || x >= width || y < 0 || y >= height) {
                    continue;
                }
                Point next = new Point(x, y);
                if (!blocked.contains(next) && reached.add(next)) {
                    pending.add(next);
                }
            }
        }
        return reached;
    }
}
