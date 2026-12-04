package com.comp2042;

import java.awt.Point;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;

/** Owns a round and applies its rules one move at a time. */
public final class GameSession {
    private static final ChallengeLayouts CHALLENGE_LAYOUTS = new ChallengeLayouts(new Random());
    /** Describes what changed during a tick. */
    public enum TickResult { UNCHANGED, BOARD_CHANGED, STATUS_ONLY }

    /** A detached board snapshot. The coin is null when none is active. */
    public record Board(Point head, List<Point> body, int heading, Coin coin, List<Point> obstacles) {}

    /** Outcomes shown by the Challenge HUD. */
    public enum ChallengeOutcome { ACTIVE, COLLISION, NO_REACHABLE_COIN, LEVEL_CLEARED, COMPLETE }

    /** Progress for the current attempt and score from completed levels. */
    public record ChallengeStatus(String level, int collected, int quota, int bankedScore,
                                  ChallengeOutcome outcome) {}

    private final Game game;
    private final Obstacle obstacles;
    private final Random random;
    private final BiFunction<ChallengeLevel, List<Point>, List<Point>> layoutSource;
    private List<Point> previousLayout = List.of();
    private Snake snake;
    private Coin coin;
    private double movementRate;
    private ChallengeLevel level;
    private ChallengeOutcome challengeOutcome;
    private int collected;
    private int previousLevelsScore;
    private boolean blueWrap;
    private boolean silverEffectUsed;

    /** Starts a round using the supplied board dimensions and difficulty. */
    public GameSession(int width, int height, boolean powerUps, char difficulty) {
        this(width, height, powerUps, difficulty, new Random());
    }

    /** Starts a round with a controllable source of randomness. */
    GameSession(int width, int height, boolean powerUps, char difficulty, Random random) {
        this(width, height, powerUps, difficulty, random, null, null);
    }

    private GameSession(int width, int height, boolean powerUps, char difficulty, Random random,
            ChallengeLevel level, BiFunction<ChallengeLevel, List<Point>, List<Point>> layoutSource) {
        game = new Game(width, height, powerUps, difficulty);
        obstacles = new Obstacle(width, height);
        this.random = random;
        this.level = level;
        this.layoutSource = layoutSource;
        restart();
    }

    /** Starts Challenge Mode at Open Grid. */
    public static GameSession challenge() {
        return challenge(new Random(), CHALLENGE_LAYOUTS::next);
    }

    /** Starts Challenge with controllable coin draws and layouts. */
    static GameSession challenge(Random random, BiFunction<ChallengeLevel, List<Point>, List<Point>> layouts) {
        return new GameSession(ChallengeLevel.SIZE, ChallengeLevel.SIZE, true, 'N', random,
                ChallengeLevel.OPEN_GRID, layouts);
    }

    /** Starts a scripted campaign using the level patterns as authored. */
    static GameSession challengeWithFixedLayouts(Random random) {
        return challenge(random, (level, previous) -> level.layout());
    }

    /** Returns Challenge progress, or null during Classic. */
    public ChallengeStatus challengeStatus() {
        if (level == null) {
            return null;
        }
        int bankedScore = previousLevelsScore + (isWon() ? score() : 0);
        return new ChallengeStatus(level.title, collected, level.quota, bankedScore, challengeOutcome);
    }

    /** Banks the cleared attempt and starts the next level when one is available. */
    public boolean advanceLevel() {
        if (challengeOutcome != ChallengeOutcome.LEVEL_CLEARED) {
            return false;
        }
        previousLevelsScore += score();
        level = level.next();
        restart();
        return true;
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
            if (level != null) {
                challengeOutcome = ChallengeOutcome.COLLISION;
            }
            return snake.hitSelf() ? TickResult.BOARD_CHANGED : TickResult.STATUS_ONLY;
        }

        if (snake.ateCoin(coin)) {
            int points = coin.getPoints();
            applyCoinEffect();
            if (level == null) {
                game.recordCollection(points, this::spawnReplacement);
                if (game.gameWon()) {
                    coin = null;
                }
            } else {
                game.addPoints(points);
                collected++;
                if (collected == level.quota) {
                    coin = null;
                    challengeOutcome = level.next() == null ? ChallengeOutcome.COMPLETE : ChallengeOutcome.LEVEL_CLEARED;
                } else if (!spawnReplacement()) {
                    challengeOutcome = ChallengeOutcome.NO_REACHABLE_COIN;
                }
            }
        }
        return TickResult.BOARD_CHANGED;
    }

    /** Restores the starting board and clears effects while retaining the difficulty. */
    public void restart() {
        snake = new Snake(game.getWidth(), game.getHeight(), level == null ? game.isNoBorder() : level.wraps, obstacles);
        obstacles.reset();
        if (level != null) {
            previousLayout = layoutSource.apply(level, previousLayout);
            obstacles.installLayout(previousLayout, snake.getHead(), snake.getBody());
            challengeOutcome = ChallengeOutcome.ACTIVE;
        }
        collected = 0;
        blueWrap = false;
        silverEffectUsed = false;
        game.resetScore();
        coin = placeCoin(CoinType.REGULAR);
        if (coin == null) {
            if (level == null) {
                game.markBoardFull();
            } else {
                challengeOutcome = ChallengeOutcome.NO_REACHABLE_COIN;
            }
        }
        movementRate = baseRate();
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
        return level == null ? game.gameWon()
                : challengeOutcome == ChallengeOutcome.LEVEL_CLEARED || challengeOutcome == ChallengeOutcome.COMPLETE;
    }

    public boolean isDead() {
        return snake.getDead() || challengeOutcome == ChallengeOutcome.NO_REACHABLE_COIN;
    }

    /** Returns the movement rate, including any active Rainbow bonus. */
    public double movementRate() {
        return movementRate;
    }

    private void applyCoinEffect() {
        movementRate = baseRate();
        blueWrap = coin.getType() == CoinType.BLUE;
        snake.ignoreBorders(blueWrap);
        switch (coin.getType()) {
            case RAINBOW -> movementRate += ((RainbowCoin) coin).getSpeedBonus();
            case SILVER -> {
                if (level != null && silverEffectUsed) {
                    break;
                }
                int requested = random.nextInt(Math.max(1, game.getWidth() * game.getHeight() / 20)) + 3;
                if (level == null) {
                    int placed = obstacles.newObstacles(snake.getHead(), snake.getBody(), coin.getPos(), requested, random);
                    game.decMaxScore(placed);
                } else {
                    obstacles.placeObstacles(snake.getHead(), snake.getBody(), coin.getPos(), requested, random);
                    silverEffectUsed = true;
                }
            }
            case BLUE, GOLD, REGULAR -> { }
        }
    }

    private double baseRate() {
        return level == null ? game.getSpeed() : level.rate;
    }

    private boolean spawnReplacement() {
        boolean powerUps = game.isPowerUp();
        int roll = powerUps ? random.nextInt(CoinType.ROLL_COUNT) : 0;
        boolean silverBlocked = level == null ? !obstacles.getObstacles().isEmpty() : silverEffectUsed;
        CoinType type = CoinType.select(roll, powerUps, silverBlocked);
        coin = placeCoin(type);
        return coin != null;
    }

    private Coin placeCoin(CoinType type) {
        if (level == null) {
            return Coin.spawn(type, game, snake, obstacles, random).orElse(null);
        }
        var reachable = FreeCells.reachable(game.getWidth(), game.getHeight(), snake.getHead(),
                obstacles.getObstacles(), level.wraps || blueWrap);
        return Coin.spawn(type, game, snake, obstacles, random, reachable::contains).orElse(null);
    }
}
