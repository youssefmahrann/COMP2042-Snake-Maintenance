package com.comp2042;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.awt.Point;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.Consumer;

/** Owns the JavaFX board, sprites, and status display. */
public class GameView {
    private static final String SPRITE_PATH = "/resources/views/res/";
    private static final double PADDING = 20;
    private static final double CHALLENGE_HUD_HEIGHT = 112;
    private static final Color BOARD_COLOR = Color.web("feffe4");

    private Canvas gridCanvas;
    private GraphicsContext gc;

    private Label gameOverLabel;
    private Label gameWonLabel;
    private Label scoreLabel;
    private Label challengeObjective;
    private Label challengeOutcome;
    private Parent boardRoot;
    private Label scorePromptStatus;
    private Button saveScoreButton;

    private final Stage stage;
    private final double cellSize;
    private final double boardWidth;
    private final double boardHeight;
    private final ImageView headSprite = new ImageView(loadSprite("snakehead.png"));
    private final ImageView bodySprite = new ImageView(loadSprite("snakebody.png"));
    private final ImageView turnSprite = new ImageView(loadSprite("snaketurnleft.png"));
    private final ImageView tailSprite = new ImageView(loadSprite("snaketail.png"));
    private final SnapshotParameters spriteSnapshot = new SnapshotParameters();
    private final Map<CoinType, Image> coinSprites = new EnumMap<>(CoinType.class);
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
        spriteSnapshot.setFill(Color.TRANSPARENT);
        for (CoinType type : CoinType.values()) {
            coinSprites.put(type, loadSprite(coinSpriteName(type)));
        }
    }

    /** Creates the scene and lays out the board and status labels. */
    public Scene createScene() {
        return createScene(false);
    }

    /** Creates the board scene, with space for progress and instructions in Challenge Mode. */
    Scene createScene(boolean challenge) {
        gridCanvas = new Canvas(boardWidth, boardHeight);
        gc = gridCanvas.getGraphicsContext2D();

        gameOverLabel = new Label("GAME OVER");
        gameOverLabel.setId("gameOverLabel");
        String css = GameView.class.getResource("/resources/views/styling.css").toExternalForm();
        gameOverLabel.getStylesheets().add(css);
        gameOverLabel.setVisible(false);

        gameWonLabel = new Label("YOU WON!");
        gameWonLabel.setId("gameWonLabel");
        gameWonLabel.getStylesheets().add(css);
        gameWonLabel.setVisible(false);

        scoreLabel = new Label("Score: 0");
        scoreLabel.setId("scoreLabel");
        scoreLabel.getStylesheets().add(css);
        scoreLabel.setFont(new Font("Arial", 20));
        scoreLabel.setVisible(true);
        Scene scene;
        if (challenge) {
            challengeObjective = challengeLabel("challengeObjective");
            challengeOutcome = challengeLabel("challengeOutcome");
            VBox hud = new VBox(4, challengeObjective, scoreLabel, challengeOutcome);
            hud.setAlignment(Pos.CENTER);
            hud.setMinHeight(CHALLENGE_HUD_HEIGHT);
            VBox viewport = new VBox(gridCanvas, hud);
            viewport.setAlignment(Pos.CENTER);
            viewport.setPadding(new Insets(PADDING));
            scene = new Scene(viewport, boardWidth + 2 * PADDING,
                    boardHeight + 2 * PADDING + CHALLENGE_HUD_HEIGHT);
        } else {
            StackPane pane = new StackPane(gridCanvas, gameOverLabel, gameWonLabel, scoreLabel);
            pane.setPadding(new Insets(PADDING));
            StackPane.setAlignment(gameOverLabel, Pos.TOP_CENTER);
            StackPane.setAlignment(gameWonLabel, Pos.TOP_CENTER);
            StackPane.setAlignment(scoreLabel, Pos.BOTTOM_CENTER);
            scene = new Scene(pane, boardWidth, boardHeight);
        }
        stage.fullScreenProperty().addListener((property, wasFullscreen, fullscreen) -> {
            resizeBoard(fullscreen);
            renderBoard();
        });
        FullscreenKeys.install(stage, scene);
        return scene;
    }

    private void resizeBoard(boolean enabled) {
        double scale = 1;
        if (enabled) {
            Screen screen = Screen.getScreensForRectangle(
                    stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight())
                    .stream().findFirst().orElse(Screen.getPrimary());
            Rectangle2D bounds = screen.getBounds();
            double hudHeight = challengeObjective == null ? 0 : CHALLENGE_HUD_HEIGHT;
            scale = fitScale(boardWidth, boardHeight,
                    bounds.getWidth() - 2 * PADDING, bounds.getHeight() - 2 * PADDING - hudHeight);
        }

        gridCanvas.setWidth(boardWidth * scale);
        gridCanvas.setHeight(boardHeight * scale);
        gc.setTransform(scale, 0, 0, scale, 0, 0);

        int statusSize = enabled ? 50 : 15;
        gameOverLabel.setStyle("-fx-font-size: " + statusSize + ";");
        gameWonLabel.setStyle("-fx-font-size: " + statusSize + ";");
        scoreLabel.setStyle("-fx-font-size: " + (enabled && challengeObjective == null ? 35 : 15) + ";");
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
        gc.setFill(BOARD_COLOR);
        gc.fillRect(0, 0, boardWidth, boardHeight);

        drawCoin(board.coin());

        List<Point> body = board.body();
        for (int index = 0; index < body.size(); index++) {
            drawBody(body, index, board.heading());
        }
        drawSprite(headSprite, board.head(), board.heading());

        gc.setFill(Color.BLACK);
        for (Point point : board.obstacles()) {
            gc.fillRect(point.x * cellSize, point.y * cellSize, cellSize, cellSize);
        }
    }

    /** Draws the active coin when the board has a free position for it. */
    private void drawCoin(Coin coin) {
        if (coin == null) {
            return;
        }
        Point position = coin.getPos();
        double coinSize = cellSize - 3;
        gc.drawImage(coinSprites.get(coin.getType()), position.x * cellSize, position.y * cellSize, coinSize, coinSize);
    }

    private void drawBody(List<Point> body, int index, int heading) {
        Point point = body.get(index);
        if (index == 0) {
            drawSprite(tailSprite, point, body.size() == 1 ? heading
                    : tailAngle(point, body.get(1), turnArray.length, turnArray[0].length));
            turnArray[point.x][point.y] = 0;
            return;
        }

        int turn = turnArray[point.x][point.y];
        if (turn != 0) {
            drawSprite(turnSprite, point, 90 * turn);
        } else {
            drawSprite(bodySprite, point, point.y == body.get(index - 1).y ? 270 : 0);
        }
    }

    private void drawSprite(ImageView sprite, Point point, int angle) {
        sprite.setRotate(angle);
        Image rotated = sprite.snapshot(spriteSnapshot, null);
        gc.drawImage(rotated, point.x * cellSize, point.y * cellSize, cellSize, cellSize);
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

    /** Returns the existing sprite file for a coin type. */
    static String coinSpriteName(CoinType type) {
        return switch (type) {
            case REGULAR -> "redcoin.png";
            case GOLD -> "goldcoin.png";
            case RAINBOW -> "rainbowcoin.png";
            case BLUE -> "bluecoin.png";
            case SILVER -> "silvercoin.png";
        };
    }

    private static Image loadSprite(String name) {
        return new Image(GameView.class.getResource(SPRITE_PATH + name).toExternalForm());
    }

    /** Displays the score and outcomes already calculated by gameplay. */
    public void updateStatus(int score, boolean won, boolean dead) {
        scoreLabel.setText("Score: " + score);
        gameWonLabel.setVisible(won);
        gameOverLabel.setVisible(dead);
    }

    private static Label challengeLabel(String id) {
        Label label = new Label();
        label.setId(id);
        label.setFont(new Font("Arial", 15));
        label.setWrapText(true);
        return label;
    }

    /** Displays the Challenge objective, score and available action. */
    void updateChallengeStatus(int score, GameSession.ChallengeStatus status) {
        challengeObjective.setText(status.level() + "  |  Collect coins: " + status.collected() + "/" + status.quota());
        scoreLabel.setText("Score: " + score + "  |  Campaign: " + status.bankedScore());
        challengeOutcome.setText(switch (status.outcome()) {
            case ACTIVE -> "Arrow keys to move  |  P to pause  |  Tab to retry";
            case COLLISION -> "Game over  |  Tab to retry";
            case NO_REACHABLE_COIN -> "No reachable coin  |  Tab to retry";
            case LEVEL_CLEARED -> "Level cleared  |  Enter for next level  |  Tab to retry";
            case COMPLETE -> "Challenge Complete  |  Final score: " + status.bankedScore() + "  |  Tab to retry";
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
        Button skipButton = new Button("Skip");
        skipButton.setId("skipHighScore");
        saveScoreButton.setOnAction(event -> save.accept(name.getText()));
        name.setOnAction(event -> saveScoreButton.fire());
        skipButton.setOnAction(event -> skip.run());
        VBox panel = new VBox(8, title, summary, nameLabel, name, scorePromptStatus,
                new HBox(8, saveScoreButton, skipButton));
        panel.setId("highScorePrompt");
        panel.getStyleClass().add("score-prompt");
        panel.setMaxSize(320, javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane overlay = new StackPane();
        overlay.setFocusTraversable(true);
        scene.setRoot(overlay);
        boardRoot.setDisable(true);
        overlay.getChildren().addAll(boardRoot, panel);
        scene.getStylesheets().add(HighScoresView.class.getResource("/resources/views/styling.css").toExternalForm());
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
            scene.getStylesheets().remove(HighScoresView.class.getResource("/resources/views/styling.css").toExternalForm());
            boardRoot = null;
        }
    }

}
