package com.comp2042;

import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.ContentDisplay;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Point;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.Consumer;

/** Owns the JavaFX board, sprites, and status display. */
public class GameView {
    private static final String STYLESHEET = "/resources/views/styling.css";
    static final double GLASS_FRACTION = .74;
    private static final double HUD_GAP = 10;
    private static final double CHALLENGE_HUD_HEIGHT = 88;
    private static final double CLASSIC_HUD_HEIGHT = 58;
    private static final double COIN_GUIDE_HEIGHT = 88;

    private Canvas gridCanvas;
    private GraphicsContext gc;

    private Label gameOverLabel;
    private Label gameWonLabel;
    private Label scoreLabel;
    private Label challengeObjective;
    private Label challengeOutcome;
    private ProgressBar challengeProgress;
    private Parent boardRoot;
    private Label scorePromptStatus;
    private Button saveScoreButton;
    private Button retryButton;
    private Button menuButton;
    private HBox lossActions;
    private StackPane lossOverlay;

    private final Stage stage;
    private final double cellSize;
    private final double boardWidth;
    private final double boardHeight;
    private final int[][] turnArray;
    private final Supplier<GameSession.Board> boardSource;
    private GameSession.Board renderedBoard;
    private GameSession.Board previousBoard;
    private MovementTransition movement;
    private double movementProgress = 1;
    private double movementRate;

    private final class MovementTransition extends Transition {
        private final double start;

        MovementTransition(double start) {
            this.start = start;
            setCycleDuration(Duration.seconds((1 - start) / movementRate));
            setInterpolator(Interpolator.LINEAR);
        }

        @Override
        protected void interpolate(double fraction) {
            if (movement == this) {
                movementProgress = start + (1 - start) * fraction;
                redrawBoard();
            }
        }
    }

    /** Sets up a view for the board on the JavaFX Application Thread. */
    public GameView(int width, int height, Stage stage, Supplier<GameSession.Board> boardSource) {
        this.stage = stage;
        this.boardSource = boardSource;
        cellSize = baseCellSize(height);
        boardWidth = width * cellSize;
        boardHeight = height * cellSize;
        turnArray = new int[width][height];
    }

    /** Creates the scene and lays out the board and status labels. */
    public Scene createScene() {
        return createScene(false);
    }

    /** Creates the board scene, with space for progress and instructions in Challenge Mode. */
    Scene createScene(boolean challenge) {
        gridCanvas = new Canvas(boardWidth, boardHeight);
        gc = gridCanvas.getGraphicsContext2D();

        scoreLabel = statusLabel("scoreLabel");
        scoreLabel.setText("Score: 0");
        VBox hud = new VBox(5);
        hud.setAlignment(Pos.CENTER);
        hud.getStyleClass().add("game-hud");
        hud.setMaxWidth(540);
        double hudHeight = challenge ? CHALLENGE_HUD_HEIGHT : CLASSIC_HUD_HEIGHT;
        hud.setMinHeight(hudHeight + COIN_GUIDE_HEIGHT);
        lossOverlay = createLossOverlay();
        if (challenge) {
            challengeObjective = statusLabel("challengeObjective");
            challengeOutcome = statusLabel("challengeOutcome");
            challengeOutcome.getStyleClass().add("outcome");
            challengeProgress = new ProgressBar(0);
            challengeProgress.setId("challengeProgress");
            challengeProgress.setAccessibleText("Challenge coin progress");
            challengeProgress.setFocusTraversable(false);
            challengeProgress.setMouseTransparent(true);
            challengeProgress.setPrefWidth(250);
            challengeProgress.setMaxWidth(Double.MAX_VALUE);
            hud.getChildren().addAll(challengeObjective, challengeProgress, scoreLabel, challengeOutcome);
        } else {
            gameOverLabel = statusLabel("gameOverLabel");
            gameOverLabel.setText("GAME OVER");
            gameOverLabel.getStyleClass().addAll("outcome", "outcome-loss");
            gameWonLabel = statusLabel("gameWonLabel");
            gameWonLabel.setText("YOU WON  |  Tab to play again");
            gameWonLabel.getStyleClass().addAll("outcome", "outcome-win");
            hud.getChildren().addAll(scoreLabel, gameOverLabel, gameWonLabel);
            updateStatus(0, false, false);
        }
        hud.getChildren().add(createCoinGuide());
        Canvas bezel = new Canvas();
        bezel.setId("gameBezel");
        bezel.setManaged(false);
        bezel.setMouseTransparent(true);
        bezel.setViewOrder(1);
        Pane viewport = new Pane(gridCanvas, hud, bezel, lossOverlay) {
            @Override
            protected void layoutChildren() {
                layoutBoard(getWidth(), getHeight(), hud, bezel);
            }
        };
        viewport.setMinSize(0, 0);
        viewport.getStyleClass().addAll("arcade", "crt-game");
        viewport.setFocusTraversable(true);
        Scene scene = new Scene(viewport, Math.max(350, Math.ceil(boardWidth / GLASS_FRACTION)),
                Math.ceil((boardHeight + hudHeight + COIN_GUIDE_HEIGHT + HUD_GAP)
                        / GLASS_FRACTION));
        scene.getStylesheets().add(GameView.class.getResource(STYLESHEET).toExternalForm());
        stage.fullScreenProperty().addListener((property, before, after) -> viewport.requestLayout());
        FullscreenKeys.install(stage, scene);
        viewport.layout();
        viewport.requestFocus();
        return scene;
    }

    private StackPane createLossOverlay() {
        Label title = new Label("GAME OVER", LeaderboardPixels.draw("GAME OVER", 4, Color.WHITE));
        title.setId("gameOverTitle");
        title.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        retryButton = lossButton("gameOverRetry", "TRY AGAIN");
        menuButton = lossButton("gameOverMenu", "MAIN MENU");
        lossActions = new HBox(8, retryButton, menuButton);
        lossActions.setAlignment(Pos.CENTER);
        lossActions.getStyleClass().add("game-over-actions");
        Label help = new Label("Arrows to select  |  Tab to retry");
        help.getStyleClass().add("game-over-hint");
        VBox panel = new VBox(12, title, lossActions, help);
        panel.setId("gameOverPanel");
        panel.setAlignment(Pos.CENTER);
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        panel.getStyleClass().add("game-over-panel");
        StackPane overlay = new StackPane(panel);
        overlay.setId("gameOverOverlay");
        overlay.setManaged(false);
        overlay.setVisible(false);
        overlay.getStyleClass().add("game-over-scrim");
        return overlay;
    }

    private static Button lossButton(String id, String text) {
        Label selection = new Label("›");
        selection.getStyleClass().add("game-over-selection");
        HBox graphic = new HBox(4, selection, LeaderboardPixels.draw(text, 2, Color.web("#8cecff")));
        graphic.setAlignment(Pos.CENTER);
        graphic.setMouseTransparent(true);
        Button button = new Button(text, graphic);
        button.setId(id);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        selection.opacityProperty().bind(javafx.beans.binding.Bindings.when(button.focusedProperty())
                .then(1.0).otherwise(0.0));
        return button;
    }

    private VBox createCoinGuide() {
        VBox guide = new VBox(1);
        guide.setId("gameCoinGuide");
        guide.getStyleClass().add("game-coin-guide");
        for (CoinType type : CoinType.values()) {
            Canvas icon = new Canvas(14, 14);
            ArcadeSprites.coin(icon.getGraphicsContext2D(), type, new Point(), 14);
            Label entry = new Label(coinGuideText(type), icon);
            entry.setId("gameCoin-" + type.name());
            guide.getChildren().add(entry);
        }
        return guide;
    }

    /** Supplies the compact coin reference from live point values. */
    static String coinGuideText(CoinType type) {
        String name = switch (type) {
            case REGULAR -> "Regular";
            case GOLD -> "Gold";
            case RAINBOW -> "Rainbow";
            case BLUE -> "Blue";
            case SILVER -> "Silver";
        };
        return name + " +" + Coin.at(type, new Point()).getPoints() + switch (type) {
            case RAINBOW -> " | Speed until next coin";
            case BLUE -> " | Wrap until next coin";
            case SILVER -> " | May add obstacles";
            default -> "";
        };
    }

    private void showLossActions(boolean visible) {
        if (lossOverlay.isVisible() == visible) {
            return;
        }
        lossOverlay.setVisible(visible);
        if (visible && !isScorePromptOpen()) {
            retryButton.requestFocus();
        } else if (!visible && lossOverlay.getParent() != null) {
            lossOverlay.getParent().requestFocus();
        }
    }

    /** Connects the two loss actions to the same commands used by the game shortcuts. */
    void setLossActions(Runnable retry, Runnable menu) {
        retryButton.setOnAction(event -> retry.run());
        menuButton.setOnAction(event -> menu.run());
        lossActions.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.TAB && !event.isShiftDown()) {
                event.consume();
                retry.run();
            } else if (focusLossAction(event.getCode())) {
                event.consume();
            } else if ((event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE)
                    && event.getTarget() instanceof Button button) {
                event.consume();
                button.fire();
            }
        });
    }

    /** Selects a loss action without using Tab, which remains an immediate retry shortcut. */
    boolean focusLossAction(KeyCode key) {
        if (!lossOverlay.isVisible() || (key != KeyCode.LEFT && key != KeyCode.RIGHT)) {
            return false;
        }
        (key == KeyCode.LEFT ? retryButton : menuButton).requestFocus();
        return true;
    }

    private void layoutBoard(double width, double height, VBox hud, Canvas bezel) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (bezel.getWidth() != width || bezel.getHeight() != height) {
            bezel.setWidth(width);
            bezel.setHeight(height);
            ArcadeSprites.gameScreen(bezel.getGraphicsContext2D(), width, height);
        }
        lossOverlay.resizeRelocate(0, 0, width, height);
        double hudWidth = Math.min(540, width * GLASS_FRACTION);
        double hudHeight = Math.max(hud.minHeight(hudWidth), hud.prefHeight(hudWidth));
        double scale = fitScale(boardWidth, boardHeight, width * GLASS_FRACTION,
                Math.max(1, height * GLASS_FRACTION - hudHeight - HUD_GAP));
        if (!stage.isFullScreen()) {
            scale = Math.min(1, scale);
        }
        gridCanvas.setWidth(boardWidth * scale);
        gridCanvas.setHeight(boardHeight * scale);
        gc.setTransform(scale, 0, 0, scale, 0, 0);
        double boardTop = (height - gridCanvas.getHeight() - HUD_GAP - hudHeight) / 2;
        gridCanvas.relocate((width - gridCanvas.getWidth()) / 2, boardTop);
        hud.resizeRelocate((width - hudWidth) / 2, boardTop + gridCanvas.getHeight() + HUD_GAP,
                hudWidth, hudHeight);
        redrawBoard();
    }

    /** Chooses the existing windowed cell size for the board height. */
    static int baseCellSize(int height) {
        return height > 50 ? 10 : 20;
    }

    /** Returns the uniform scale that fits both dimensions within the viewport. */
    static double fitScale(double width, double height, double availableWidth, double availableHeight) {
        return Math.min(availableWidth / width, availableHeight / height);
    }

    /** Draws the current board without exposing the canvas or graphics context. */
    public void renderBoard() {
        clearMovement();
        updateRenderedBoard();
        redrawBoard();
    }

    /** Animates only the visual positions between the old and newly committed board. */
    void animateMove(double ticksPerSecond) {
        clearMovement();
        previousBoard = renderedBoard;
        updateRenderedBoard();
        movementProgress = 0;
        movementRate = ticksPerSecond;
        redrawBoard();
        resumeMovement();
    }

    /** Invalidates any callback already queued for the current JavaFX pulse. */
    void pauseMovement() {
        if (movement != null) {
            MovementTransition running = movement;
            movement = null;
            running.stop();
        }
    }

    /** Continues the unfinished visual step from its last rendered fraction. */
    void resumeMovement() {
        if (movement != null || previousBoard == null) {
            return;
        }
        MovementTransition next = new MovementTransition(movementProgress);
        movement = next;
        next.setOnFinished(event -> {
            if (movement == next) {
                movement = null;
                previousBoard = null;
                movementProgress = 1;
                redrawBoard();
            }
        });
        next.play();
    }

    /** Discards a visual transition when leaving or resetting the board. */
    void clearMovement() {
        pauseMovement();
        previousBoard = null;
        movementProgress = 1;
    }

    private void updateRenderedBoard() {
        renderedBoard = boardSource.get();
        if (!renderedBoard.body().isEmpty()) {
            Point tail = renderedBoard.body().getFirst();
            turnArray[tail.x][tail.y] = 0;
        }
    }

    private void redrawBoard() {
        if (renderedBoard == null) {
            updateRenderedBoard();
        }
        GameSession.Board board = renderedBoard;
        ArcadeSprites.board(gc, boardWidth, boardHeight, cellSize);

        drawCoin(board.coin());

        List<Point> body = board.body();
        for (int index = 0; index < body.size(); index++) {
            drawBody(body, index, board.heading());
        }
        drawSegment(ArcadeSprites.Segment.HEAD, previousBoard == null ? board.head() : previousBoard.head(),
                board.head(), board.heading());

        for (Point point : board.obstacles()) {
            ArcadeSprites.obstacle(gc, point, cellSize);
        }
    }

    /** Draws the active coin when the board has a free position for it. */
    private void drawCoin(Coin coin) {
        if (coin == null) {
            return;
        }
        ArcadeSprites.coin(gc, coin.getType(), coin.getPos(), cellSize);
    }

    private void drawBody(List<Point> body, int index, int heading) {
        Point point = body.get(index);
        Point from = previousBoard == null ? point
                : SnakeMotion.previousBodyCell(previousBoard.body(), body.size(), index);
        if (index == 0) {
            drawSegment(ArcadeSprites.Segment.TAIL, from, point, body.size() == 1 ? heading
                    : tailAngle(point, body.get(1), turnArray.length, turnArray[0].length));
            return;
        }

        int turn = turnArray[point.x][point.y];
        if (turn != 0) {
            drawSegment(ArcadeSprites.Segment.TURN, from, point, 90 * turn);
        } else {
            drawSegment(ArcadeSprites.Segment.BODY, from, point,
                    point.y == body.get(index - 1).y ? 270 : 0);
        }
    }

    private void drawSegment(ArcadeSprites.Segment segment, Point from, Point to, int heading) {
        int width = turnArray.length;
        int height = turnArray[0].length;
        double x = SnakeMotion.position(from.x, to.x, width, movementProgress);
        double y = SnakeMotion.position(from.y, to.y, height, movementProgress);
        ArcadeSprites.snake(gc, segment, x, y, cellSize, heading);
        int dx = SnakeMotion.seamOffset(x, width);
        int dy = SnakeMotion.seamOffset(y, height);
        if (dx != 0 || dy != 0) {
            ArcadeSprites.snake(gc, segment, x + dx, y + dy, cellSize, heading);
        }
    }

    /** Finds the tail orientation, including connections across a board seam. */
    static int tailAngle(Point tail, Point next, int width, int height) {
        int dx = next.x - tail.x;
        int dy = next.y - tail.y;
        if (dx == 0 && (dy == -1 || (height > 2 && dy == height - 1))) {
            return 0;
        }
        if (dx == 0 && (dy == 1 || (height > 2 && dy == 1 - height))) {
            return 180;
        }
        return dy == 0 && (dx == -1 || (width > 2 && dx == width - 1)) ? 270 : 90;
    }

    /** Records an accepted turn at the current head cell. */
    public void recordTurn(Point position, KeyCode previous, KeyCode next) {
        turnArray[position.x][position.y] = turnQuarterTurns(previous, next);
    }

    /** Clears visual turn markers from the previous round. */
    public void clearTurns() {
        for (int[] column : turnArray) {
            Arrays.fill(column, 0);
        }
    }

    /** Maps the existing turn artwork to quarter turns. */
    static int turnQuarterTurns(KeyCode previous, KeyCode next) {
        return switch (previous) {
            case LEFT -> next == KeyCode.UP ? 2 : next == KeyCode.DOWN ? 3 : 0;
            case RIGHT -> next == KeyCode.UP ? 1 : next == KeyCode.DOWN ? 4 : 0;
            case UP -> next == KeyCode.LEFT ? 4 : next == KeyCode.RIGHT ? 3 : 0;
            case DOWN -> next == KeyCode.LEFT ? 1 : next == KeyCode.RIGHT ? 2 : 0;
            default -> 0;
        };
    }

    /** Displays the score and outcomes already calculated by gameplay. */
    public void updateStatus(int score, boolean won, boolean dead) {
        scoreLabel.setText("Score: " + score);
        gameWonLabel.setVisible(won);
        gameWonLabel.setManaged(won);
        gameOverLabel.setVisible(dead);
        gameOverLabel.setManaged(dead);
        showLossActions(dead);
    }

    private static Label statusLabel(String id) {
        Label label = new Label();
        label.setId(id);
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        label.setWrapText(true);
        return label;
    }

    /** Displays the Challenge objective, score and available action. */
    void updateChallengeStatus(int score, GameSession.ChallengeStatus status) {
        challengeObjective.setText(status.level() + "  |  Collect coins: " + status.collected() + "/" + status.quota());
        challengeProgress.setProgress((double) status.collected() / status.quota());
        scoreLabel.setText("Score: " + score + "  |  Campaign: " + status.bankedScore());
        challengeOutcome.setText(switch (status.outcome()) {
            case ACTIVE -> "Arrow keys to move  |  P to pause  |  Tab to retry";
            case COLLISION -> "GAME OVER";
            case NO_REACHABLE_COIN -> "No reachable coin";
            case LEVEL_CLEARED -> "LEVEL CLEAR  |  Enter for next level  |  Tab to retry";
            case COMPLETE -> "CHALLENGE COMPLETE  |  Final score: " + status.bankedScore() + "  |  Tab to retry";
        });
        challengeOutcome.getStyleClass().setAll("label", "outcome", switch (status.outcome()) {
            case ACTIVE -> "arcade-muted";
            case COLLISION, NO_REACHABLE_COIN -> "outcome-loss";
            case LEVEL_CLEARED, COMPLETE -> "outcome-win";
        });
        showLossActions(status.outcome() == GameSession.ChallengeOutcome.COLLISION
                || status.outcome() == GameSession.ChallengeOutcome.NO_REACHABLE_COIN);
    }

    /** Opens a name entry inside the current scene, retaining the active fullscreen stage. */
    void showScorePrompt(ScoreSubmission.Result result, Consumer<String> save, Runnable skip) {
        Scene scene = stage.getScene();
        boardRoot = scene.getRoot();
        Label title = new Label("New High Score");
        title.getStyleClass().add("leaderboard-title");
        Label summary = new Label((result.mode() == HighScore.Mode.CLASSIC ? "Classic" : "Challenge")
                + " score: " + result.score());
        TextField name = new TextField();
        name.setId("highScoreName");
        name.setPromptText("Player name");
        Label nameLabel = new Label("Player name");
        nameLabel.setLabelFor(name);
        scorePromptStatus = new Label("Enter 1–24 characters.");
        scorePromptStatus.setId("scorePromptStatus");
        scorePromptStatus.setWrapText(true);
        saveScoreButton = new Button("Save");
        saveScoreButton.setId("saveHighScore");
        saveScoreButton.getStyleClass().add("arcade-primary");
        Button skipButton = new Button("Skip");
        skipButton.setId("skipHighScore");
        saveScoreButton.setOnAction(event -> save.accept(name.getText()));
        name.setOnAction(event -> saveScoreButton.fire());
        skipButton.setOnAction(event -> skip.run());
        VBox panel = new VBox(8, title, summary, nameLabel, name, scorePromptStatus,
                new HBox(8, saveScoreButton, skipButton));
        panel.setId("highScorePrompt");
        panel.getStyleClass().addAll("arcade", "score-prompt");
        panel.setMaxSize(320, javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane overlay = new StackPane();
        overlay.setFocusTraversable(true);
        javafx.scene.layout.Region scrim = new javafx.scene.layout.Region();
        scrim.getStyleClass().add("score-scrim");
        scene.setRoot(overlay);
        boardRoot.setDisable(true);
        overlay.getChildren().addAll(boardRoot, scrim, panel);
        name.requestFocus();
    }

    boolean isScorePromptOpen() {
        return boardRoot != null;
    }

    /** Displays a leaderboard lookup failure beside the terminal score. */
    void showScoreNotice(String message) {
        scoreLabel.setText(scoreLabel.getText() + "\n" + message);
    }

    boolean isShowing() {
        return stage.isShowing();
    }

    void scorePromptStatus(String message, boolean saving) {
        scorePromptStatus.setText(message);
        saveScoreButton.setDisable(saving);
    }

    void closeScorePrompt() {
        if (boardRoot != null) {
            Scene scene = stage.getScene();
            ((StackPane) scene.getRoot()).getChildren().remove(boardRoot);
            boardRoot.setDisable(false);
            scene.setRoot(boardRoot);
            if (lossOverlay.isVisible()) {
                retryButton.requestFocus();
            } else {
                boardRoot.requestFocus();
            }
            boardRoot = null;
        }
    }

}
