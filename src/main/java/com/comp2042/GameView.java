package com.comp2042;

import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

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
    private static final double CHALLENGE_HUD_HEIGHT = 148;
    private static final double CLASSIC_HUD_HEIGHT = 104;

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

    private final Stage stage;
    private final double cellSize;
    private final double boardWidth;
    private final double boardHeight;
    private final int[][] turnArray;
    private final Supplier<GameSession.Board> boardSource;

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
        hud.setMinHeight(hudHeight);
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
            gameOverLabel.setText("GAME OVER  |  Tab to retry");
            gameOverLabel.getStyleClass().addAll("outcome", "outcome-loss");
            gameWonLabel = statusLabel("gameWonLabel");
            gameWonLabel.setText("YOU WON  |  Tab to play again");
            gameWonLabel.getStyleClass().addAll("outcome", "outcome-win");
            hud.getChildren().addAll(scoreLabel, gameOverLabel, gameWonLabel);
            updateStatus(0, false, false);
        }
        Canvas bezel = new Canvas();
        bezel.setId("gameBezel");
        bezel.setManaged(false);
        bezel.setMouseTransparent(true);
        bezel.setViewOrder(1);
        VBox viewport = new VBox(HUD_GAP, gridCanvas, hud, bezel);
        viewport.setAlignment(Pos.CENTER);
        viewport.getStyleClass().addAll("arcade", "crt-game");
        viewport.setFocusTraversable(true);
        Scene scene = new Scene(viewport, Math.max(350, Math.ceil(boardWidth / GLASS_FRACTION)),
                Math.ceil((boardHeight + hudHeight + HUD_GAP) / GLASS_FRACTION));
        scene.getStylesheets().add(GameView.class.getResource(STYLESHEET).toExternalForm());
        Runnable resize = () -> {
            resizeBoard(scene, hudHeight, hud, bezel);
            renderBoard();
        };
        stage.fullScreenProperty().addListener((property, before, after) -> resize.run());
        scene.widthProperty().addListener((property, before, after) -> resize.run());
        scene.heightProperty().addListener((property, before, after) -> resize.run());
        FullscreenKeys.install(stage, scene);
        resize.run();
        viewport.requestFocus();
        return scene;
    }

    private void resizeBoard(Scene scene, double hudHeight, VBox hud, Canvas bezel) {
        double width = scene.getWidth();
        double height = scene.getHeight();
        if (stage.isFullScreen()) {
            Screen screen = Screen.getScreensForRectangle(
                    stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight())
                    .stream().findFirst().orElse(Screen.getPrimary());
            Rectangle2D bounds = screen.getBounds();
            width = bounds.getWidth();
            height = bounds.getHeight();
        }
        if (width <= 0 || height <= 0) {
            return;
        }
        bezel.setWidth(width);
        bezel.setHeight(height);
        ArcadeSprites.gameScreen(bezel.getGraphicsContext2D(), width, height);
        hud.setMaxWidth(Math.min(540, width * GLASS_FRACTION));
        double scale = fitScale(boardWidth, boardHeight, width * GLASS_FRACTION,
                Math.max(1, height * GLASS_FRACTION - hudHeight - HUD_GAP));
        if (!stage.isFullScreen()) {
            scale = Math.min(1, scale);
        }
        gridCanvas.setWidth(boardWidth * scale);
        gridCanvas.setHeight(boardHeight * scale);
        gc.setTransform(scale, 0, 0, scale, 0, 0);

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
        GameSession.Board board = boardSource.get();
        ArcadeSprites.board(gc, boardWidth, boardHeight, cellSize);

        drawCoin(board.coin());

        List<Point> body = board.body();
        for (int index = 0; index < body.size(); index++) {
            drawBody(body, index, board.heading());
        }
        ArcadeSprites.snake(gc, ArcadeSprites.Segment.HEAD, board.head(), cellSize, board.heading());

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
        if (index == 0) {
            ArcadeSprites.snake(gc, ArcadeSprites.Segment.TAIL, point, cellSize, body.size() == 1 ? heading
                    : tailAngle(point, body.get(1), turnArray.length, turnArray[0].length));
            turnArray[point.x][point.y] = 0;
            return;
        }

        int turn = turnArray[point.x][point.y];
        if (turn != 0) {
            ArcadeSprites.snake(gc, ArcadeSprites.Segment.TURN, point, cellSize, 90 * turn);
        } else {
            ArcadeSprites.snake(gc, ArcadeSprites.Segment.BODY, point, cellSize,
                    point.y == body.get(index - 1).y ? 270 : 0);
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
            case COLLISION -> "GAME OVER  |  Tab to retry";
            case NO_REACHABLE_COIN -> "No reachable coin  |  Tab to retry";
            case LEVEL_CLEARED -> "LEVEL CLEAR  |  Enter for next level  |  Tab to retry";
            case COMPLETE -> "CHALLENGE COMPLETE  |  Final score: " + status.bankedScore() + "  |  Tab to retry";
        });
        challengeOutcome.getStyleClass().setAll("label", "outcome", switch (status.outcome()) {
            case ACTIVE -> "arcade-muted";
            case COLLISION, NO_REACHABLE_COIN -> "outcome-loss";
            case LEVEL_CLEARED, COMPLETE -> "outcome-win";
        });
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
            boardRoot.requestFocus();
            boardRoot = null;
        }
    }

}
