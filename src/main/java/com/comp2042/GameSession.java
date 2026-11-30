package com.comp2042;

import java.awt.Point;
import java.util.List;
import java.util.Random;

/** Owns a round and applies its rules one move at a time. */
public final class GameSession {
    /** Describes what changed during a tick. */
    public enum TickResult { UNCHANGED, BOARD_CHANGED, STATUS_ONLY }

    /** A detached board snapshot. The coin is null when none is active. */
    public record Board(Point head, List<Point> body, int heading, Coin coin, List<Point> obstacles) {}

    private final Game game;
    private final Obstacle obstacles;
    private final Random random;
    private Snake snake;
    private Coin coin;
    private double movementRate;

    /** Starts a round using the supplied board dimensions and difficulty. */
    public GameSession(int width, int height, boolean powerUps, char difficulty) {
        this(width, height, powerUps, difficulty, new Random());
    }

    /** Starts a round with a controllable source of randomness. */
    GameSession(int width, int height, boolean powerUps, char difficulty, Random random) {
        game = new Game(width, height, powerUps, difficulty);
        obstacles = new Obstacle(width, height);
        this.random = random;
        restart();
    }

    /** Advances one tick in an accepted direction and applies any collection. */
    public TickResult tick(char direction) {
        if (isDead() || isWon()) {
            return TickResult.UNCHANGED;
        }
        if ("LRUD".indexOf(direction) < 0) {
            throw new IllegalArgumentException("Expected direction L, R, U, or D");
        }

        snake.move(direction, coin.getPos());
        if (snake.getDead()) {
            return snake.hitSelf() ? TickResult.BOARD_CHANGED : TickResult.STATUS_ONLY;
        }

        if (snake.ateCoin(coin)) {
            int points = coin.getPoints();
            applyCoinEffect();
            game.recordCollection(points, this::spawnReplacement);
            if (game.gameWon()) {
                coin = null;
            }
        }
        return TickResult.BOARD_CHANGED;
    }

    /** Restores the starting board and clears effects while retaining the difficulty. */
    public void restart() {
        snake = new Snake(game.getWidth(), game.getHeight(), game.isNoBorder(), obstacles);
        obstacles.reset();
        game.resetScore();
        coin = Coin.spawn(CoinType.REGULAR, game, snake, obstacles, random).orElse(null);
        if (coin == null) {
            game.markBoardFull();
        }
        movementRate = game.getSpeed();
    }

    /** Returns the current board without sharing mutable positions with the caller. */
    public Board board() {
        return new Board(head(), snake.getBody().stream().map(Point::new).toList(),
                snake.getSnakeDir(), coin, obstacles.getObstacles().stream().map(Point::new).toList());
    }

    Point head() {
        return snake.getHead();
    }

    public int score() {
        return game.getScorePoints();
    }

    public boolean isWon() {
        return game.gameWon();
    }

    public boolean isDead() {
        return snake.getDead();
    }

    /** Returns the movement rate, including any active Rainbow bonus. */
    public double movementRate() {
        return movementRate;
    }

    private void applyCoinEffect() {
        movementRate = game.getSpeed();
        snake.ignoreBorders(false);
        switch (coin.getType()) {
            case RAINBOW -> movementRate += ((RainbowCoin) coin).getSpeedBonus();
            case SILVER -> {
                int requested = random.nextInt(Math.max(1, game.getWidth() * game.getHeight() / 20)) + 3;
                int placed = obstacles.newObstacles(snake.getHead(), snake.getBody(), coin.getPos(), requested, random);
                game.decMaxScore(placed);
            }
            case BLUE -> snake.ignoreBorders(true);
            case GOLD, REGULAR -> { }
        }
    }

    private boolean spawnReplacement() {
        boolean powerUps = game.isPowerUp();
        int roll = powerUps ? random.nextInt(CoinType.ROLL_COUNT) : 0;
        CoinType type = CoinType.select(roll, powerUps, !obstacles.getObstacles().isEmpty());
        coin = Coin.spawn(type, game, snake, obstacles, random).orElse(null);
        return coin != null;
    }
}
