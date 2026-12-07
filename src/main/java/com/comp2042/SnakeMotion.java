package com.comp2042;

import java.awt.Point;
import java.util.List;

/** Calculates visual positions between consecutive grid snapshots. */
final class SnakeMotion {
    private SnakeMotion() {}

    /** Finds a body segment's starting cell, keeping the tail in place on growth. */
    static Point previousBodyCell(List<Point> previous, int nextSize, int index) {
        return previous.get(Math.max(0, index - (nextSize - previous.size())));
    }

    /** Interpolates along a single grid step, including a step across an edge. */
    static double position(int from, int to, int size, double progress) {
        int step = to - from;
        if (size > 2 && Math.abs(step) == size - 1) {
            step = step > 0 ? -1 : 1;
        }
        if (progress >= 1) {
            return to;
        }
        return from + step * Math.max(0, progress);
    }

    /** Gives the offset of the other visible part of a segment crossing an edge. */
    static int seamOffset(double position, int size) {
        if (position < 0) {
            return size;
        }
        return position > size - 1 ? -size : 0;
    }
}
