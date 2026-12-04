package com.comp2042;

import java.awt.Point;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Chooses playable variations of each level's existing wall pattern. */
final class ChallengeLayouts {
    private static final Map<ChallengeLevel, List<Set<Point>>> OPTIONS = buildOptions();
    private final Map<ChallengeLevel, Set<Point>> latest = new EnumMap<>(ChallengeLevel.class);
    private final Random random;

    ChallengeLayouts(Random random) {
        this.random = random;
    }

    /** Excludes both the last choice for this level and the layout being retried. */
    synchronized List<Point> next(ChallengeLevel level, List<Point> previous) {
        Set<Point> retry = new HashSet<>(previous);
        List<Set<Point>> choices = OPTIONS.get(level).stream()
                .filter(layout -> !layout.equals(latest.get(level)) && !layout.equals(retry)).toList();
        Set<Point> chosen = choices.get(random.nextInt(choices.size()));
        latest.put(level, chosen);
        return chosen.stream().sorted(java.util.Comparator.comparingInt((Point cell) -> cell.y)
                .thenComparingInt(cell -> cell.x)).map(Point::new).toList();
    }

    private static Map<ChallengeLevel, List<Set<Point>>> buildOptions() {
        Map<ChallengeLevel, List<Set<Point>>> options = new EnumMap<>(ChallengeLevel.class);
        for (ChallengeLevel level : ChallengeLevel.values()) {
            List<Set<Point>> layouts = new ArrayList<>();
            List<Point> pattern = level.layout();
            for (int reflection = 0; reflection < 4; reflection++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        Set<Point> candidate = transform(pattern, reflection, dx, dy);
                        if (isPlayable(level, candidate) && !layouts.contains(candidate)) {
                            layouts.add(candidate);
                        }
                    }
                }
            }
            if (layouts.size() < 3) {
                throw new IllegalStateException("Too few playable layouts for " + level.title);
            }
            options.put(level, layouts);
        }
        return options;
    }

    private static Set<Point> transform(List<Point> pattern, int reflection, int dx, int dy) {
        Set<Point> cells = new HashSet<>();
        for (Point cell : pattern) {
            int x = (reflection & 1) == 0 ? cell.x : ChallengeLevel.SIZE - 1 - cell.x;
            int y = (reflection & 2) == 0 ? cell.y : ChallengeLevel.SIZE - 1 - cell.y;
            cells.add(new Point(x + dx, y + dy));
        }
        return cells;
    }

    private static boolean isPlayable(ChallengeLevel level, Set<Point> walls) {
        int size = ChallengeLevel.SIZE;
        Point head = new Point(size / 2, size / 2);
        if (walls.contains(head) || walls.contains(new Point(head.x + 1, head.y))
                || walls.contains(new Point(head.x - 1, head.y))
                || walls.stream().anyMatch(point -> point.x < 0 || point.y < 0 || point.x >= size || point.y >= size)) {
            return false;
        }
        return FreeCells.reachable(size, size, head, walls, level.wraps).size() == size * size - walls.size();
    }
}
