package com.comp2042;

import java.awt.Point;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Defines the boards and objectives for the three Challenge rounds. */
enum ChallengeLevel {
    OPEN_GRID("Open Grid", 10, 9.0, false),
    CHICANE("Chicane", 15, 9.5, false),
    EDGE_RELAY("Edge Relay", 20, 10.0, true);

    static final int SIZE = 20;
    final String title;
    final int quota;
    final double rate;
    final boolean wraps;

    ChallengeLevel(String title, int quota, double rate, boolean wraps) {
        this.title = title;
        this.quota = quota;
        this.rate = rate;
        this.wraps = wraps;
    }

    /** Returns fresh coordinates so each attempt can install its own obstacles. */
    List<Point> layout() {
        return switch (this) {
            case OPEN_GRID -> Stream.concat(row(5, 4, 7), row(14, 12, 15)).toList();
            case CHICANE -> Stream.of(column(4, 0, 13), column(7, 6, 15), column(12, 4, 13),
                    column(15, 6, 19), row(3, 8, 11), row(16, 8, 11)).flatMap(cells -> cells).toList();
            case EDGE_RELAY -> Stream.of(column(4, 3, 16), column(15, 3, 16),
                    row(5, 7, 12), row(14, 7, 12)).flatMap(cells -> cells).toList();
        };
    }

    private static Stream<Point> row(int y, int firstX, int lastX) {
        return IntStream.rangeClosed(firstX, lastX).mapToObj(x -> new Point(x, y));
    }

    private static Stream<Point> column(int x, int firstY, int lastY) {
        return IntStream.rangeClosed(firstY, lastY).mapToObj(y -> new Point(x, y));
    }

    ChallengeLevel next() {
        return switch (this) {
            case OPEN_GRID -> CHICANE;
            case CHICANE -> EDGE_RELAY;
            case EDGE_RELAY -> null;
        };
    }
}
