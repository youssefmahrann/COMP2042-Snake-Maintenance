package com.comp2042;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;
import java.util.function.Predicate;

public class Coin {
    private final Point pos;
    private final CoinType type;
    /** Creates a coin at a position selected by the spawner. */
    Coin(Point position, CoinType type) {
        pos = new Point(position);
        this.type = type;
    }

    /** Spawns the requested type with the supplied randomness, or returns empty on a full board. */
    static Optional<Coin> spawn(CoinType type, Game game, Snake snake, Obstacle obstacle, Random random) {
        return spawn(type, game, snake, obstacle, random, cell -> true);
    }

    /** Spawns on a free cell that also meets the round's placement rule. */
    static Optional<Coin> spawn(CoinType type, Game game, Snake snake, Obstacle obstacle, Random random,
            Predicate<Point> eligible) {
        return selectPosition(game.getWidth(), game.getHeight(), snake.getHead(), snake.getBody(),
                obstacle.getObstacles(), () -> random, eligible).map(position -> at(type, position));
    }

    /** Creates the requested coin at an already selected position. */
    static Coin at(CoinType type, Point position) {
        return switch (type) {
            case GOLD -> new GoldCoin(position);
            case RAINBOW -> new RainbowCoin(position);
            case BLUE -> new BlueCoin(position);
            case SILVER -> new SilverCoin(position);
            case REGULAR -> new Coin(position, CoinType.REGULAR);
        };
    }

    /** Selects one free position uniformly, or returns empty if there is none. */
    static Optional<Point> selectPosition(int width, int height, Point head,
            Collection<Point> body, Collection<Point> obstacles, Supplier<Random> randomSource) {
        return selectPosition(width, height, head, body, obstacles, randomSource, cell -> true);
    }

    private static Optional<Point> selectPosition(int width, int height, Point head,
            Collection<Point> body, Collection<Point> obstacles, Supplier<Random> randomSource,
            Predicate<Point> eligible) {
        List<Point> occupied = new ArrayList<>(body);
        occupied.add(head);
        occupied.addAll(obstacles);
        List<Point> free = FreeCells.onBoard(width, height, occupied);
        free.removeIf(eligible.negate());
        return free.isEmpty()
                ? Optional.empty()
                : Optional.of(free.get(randomSource.get().nextInt(free.size())));
    }

    public Point getPos() {
        return new Point(pos);
    }

    /** Returns the type used to choose this coin's sprite. */
    CoinType getType() {
        return type;
    }

    public int getPoints() {
        int points = 5;
        return points;
    }

}
