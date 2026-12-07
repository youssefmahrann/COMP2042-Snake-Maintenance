package com.comp2042;

import javafx.fxml.FXMLLoader;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.canvas.Canvas;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.input.KeyCode;
import javafx.scene.image.Image;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.BiConsumer;

public class ViewManager {

    private Stage primaryStage = new Stage();

    private Stage gameStage;
    private Scene mainScene;
    private Parent menuRoot;
    private StackPane helpRoot;
    private Button classicMenuChoice;
    private Label menuHighScore;
    private HighScoresView highScoresView;
    private int scoresVisit;
    private final HighScoreStore scores;
    private final ScoreSaveShutdown scoreShutdown = new ScoreSaveShutdown();
    private Stage waitingStage;
    private final ExecutorService scoreIo = Executors.newSingleThreadExecutor(task -> {
        Thread worker = new Thread(task, "leaderboard-io");
        worker.setDaemon(true);
        return worker;
    });

    private Image snakeLogo = new Image("resources/views/res/SnakeLogoWhite.png");

    public ViewManager() {
        this(new HighScoreStore(HighScoreStore.defaultPath()));
    }

    ViewManager(HighScoreStore scores) {
        this.scores = scores;
    }

    public void initalizeMainMenu() {
        AnchorPane menu;
        try {
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(Main.class.getResource("/resources/views/MainMenu.fxml"));
            loader.setControllerFactory(type -> new MainMenuController(this));
            menu = loader.load();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load the main menu", exception);
        }

        mainScene = createMenuScene(menu);
        menuRoot = mainScene.getRoot();
        FullscreenKeys.install(primaryStage, mainScene);
        mainScene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                if (isShowingScores()) {
                    closeHighScores();
                } else if (mainScene.getRoot() == helpRoot) {
                    closeHowToPlay();
                }
            }
        });

        primaryStage.setScene(mainScene);
        primaryStage.setResizable(false);
        primaryStage.getIcons().add(snakeLogo);
        primaryStage.setTitle("Snake Game");
        protectPendingScore(primaryStage);
        primaryStage.show();
        classicMenuChoice.requestFocus();
        refreshMenuHighScore();
    }

    /** Keeps help in the menu scene so the fullscreen controls remain available. */
    void showHowToPlay() {
        if (helpRoot == null) {
            StackPane panel = HowToPlayView.create(this::closeHowToPlay);
            helpRoot = new StackPane(new Group(panel));
            helpRoot.getStyleClass().add("arcade");
            fitMenuContent(panel, mainScene, HowToPlayView.WIDTH, HowToPlayView.HEIGHT);
        }
        mainScene.setRoot(helpRoot);
        helpRoot.lookup("#howToScroll").requestFocus();
    }

    private void closeHowToPlay() {
        mainScene.setRoot(menuRoot);
        menuRoot.lookup("#btn_how_to_play").requestFocus();
    }

    /** Opens the local scores screen and loads the file without blocking JavaFX. */
    void showHighScores() {
        if (highScoresView == null) {
            highScoresView = new HighScoresView(this::closeHighScores);
        }
        int visit = ++scoresVisit;
        highScoresView.showStatus("Loading scores…");
        mainScene.setRoot(highScoresView.root());
        loadScores((board, error) -> {
            if (visit == scoresVisit && isShowingScores()) {
                if (error == null) {
                    highScoresView.show(board);
                } else {
                    highScoresView.showStatus("Could not read the saved scores.");
                }
            }
        });
    }

    private boolean isShowingScores() {
        return highScoresView != null && mainScene.getRoot() == highScoresView.root();
    }

    private void closeHighScores() {
        scoresVisit++;
        mainScene.setRoot(menuRoot);
        var button = menuRoot.lookup("#btn_high_scores");
        if (button != null) {
            button.requestFocus();
        }
        refreshMenuHighScore();
    }

    void loadScores(BiConsumer<HighScoreStore.Board, Exception> callback) {
        scoreTask(scores::load, callback);
    }

    void saveScore(HighScore score, BiConsumer<HighScoreStore.SaveResult, Exception> callback) {
        scoreShutdown.started();
        scoreTask(() -> scores.save(score), (result, error) -> {
            var decision = scoreShutdown.finished(error == null && result != HighScoreStore.SaveResult.NOT_QUALIFIED);
            try {
                callback.accept(result, error);
            } finally {
                finishDeferredClose(decision);
            }
        });
    }

    private <T> void scoreTask(Callable<T> task, BiConsumer<T, Exception> callback) {
        scoreIo.execute(() -> {
            T value;
            try {
                value = task.call();
            } catch (Exception error) {
                Platform.runLater(() -> callback.accept(null, error));
                return;
            }
            Platform.runLater(() -> callback.accept(value, null));
        });
    }

    private void protectPendingScore(Stage stage) {
        stage.setOnCloseRequest(event -> {
            if (scoreShutdown.deferClose()) {
                event.consume();
                waitingStage = stage;
                stage.setTitle("Snake Game — Saving score…");
            }
        });
    }

    private void finishDeferredClose(ScoreSaveShutdown.Decision decision) {
        if (decision == ScoreSaveShutdown.Decision.WAIT) {
            return;
        }
        if (waitingStage != null) {
            waitingStage.setTitle("Snake Game");
            waitingStage = null;
        }
        Stage visible = primaryStage.isShowing() ? primaryStage : gameStage;
        if (decision == ScoreSaveShutdown.Decision.CLOSE) {
            visible.close();
        } else {
            Alert alert = new Alert(Alert.AlertType.WARNING,
                    "Your high score was not saved. The game is still open so you can review the result.");
            alert.initOwner(visible);
            alert.setHeaderText("High score not saved");
            alert.show();
        }
    }

    /** Releases the background worker when JavaFX shuts down. */
    void stopScoreWorker() {
        scoreIo.shutdownNow();
    }

    private Scene createMenuScene(AnchorPane menu) {
        double width = menu.getPrefWidth();
        double height = menu.getPrefHeight();
        ArcadeSprites.menuScreen(((Canvas) menu.lookup("#crtMenuScreen")).getGraphicsContext2D());
        ArcadeSprites.menuTitle(((Canvas) menu.lookup("#title")).getGraphicsContext2D());
        classicMenuChoice = (Button) menu.lookup("#btn_start");
        menuHighScore = (Label) menu.lookup("#menuHighScore");
        for (String id : new String[]{"#btn_start", "#btn_challenge", "#btn_high_scores", "#btn_how_to_play"}) {
            Button choice = (Button) menu.lookup(id);
            Polygon arrow = new Polygon(0, 0, 8, 5, 0, 10);
            arrow.setFill(Color.web("#ffad35"));
            arrow.visibleProperty().bind(choice.focusedProperty());
            choice.setGraphic(arrow);
            choice.setOnMouseEntered(event -> choice.requestFocus());
        }
        StackPane viewport = new StackPane(new Group(menu));
        viewport.getStyleClass().add("arcade");
        Scene scene = new Scene(viewport, width, height);
        scene.getStylesheets().add(Main.class.getResource("/resources/views/styling.css").toExternalForm());
        fitMenuContent(menu, scene, width, height);
        return scene;
    }

    private void fitMenuContent(Parent content, Scene scene, double width, double height) {
        Runnable resize = () -> {
            double scale = GameView.fitScale(width, height, scene.getWidth(), scene.getHeight());
            if (!primaryStage.isFullScreen()) {
                scale = Math.min(1, scale);
            }
            content.setScaleX(scale);
            content.setScaleY(scale);
        };
        primaryStage.fullScreenProperty().addListener((property, before, after) -> resize.run());
        scene.widthProperty().addListener((property, before, after) -> resize.run());
        scene.heightProperty().addListener((property, before, after) -> resize.run());
        resize.run();
    }

    /** Opens the game in the menu's current display mode. */
    public void showGame() {
        showScreen(primaryStage, gameStage);
    }

    /** Returns to the menu in the game's current display mode. */
    public void showMenu() {
        showScreen(gameStage, primaryStage);
        Scene retiredScene = gameStage.getScene();
        if (retiredScene != null) {
            retiredScene.setOnKeyPressed(null);
            gameStage.setScene(null);
        }
        classicMenuChoice.requestFocus();
        refreshMenuHighScore();
    }

    private void refreshMenuHighScore() {
        loadScores((board, error) -> {
            if (error == null) {
                int highScore = board.entries().stream().mapToInt(HighScore::score).max().orElse(0);
                menuHighScore.setText(String.format(java.util.Locale.ROOT, "%07d", highScore));
            }
        });
    }

    private static void showScreen(Stage previous, Stage next) {
        boolean fullscreen = previous.isFullScreen();
        previous.hide();
        next.show();
        next.setFullScreen(fullscreen);
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public void initGameStage() {
        gameStage = new Stage();
        gameStage.setTitle("Snake Game");
        gameStage.getIcons().add(snakeLogo);
        gameStage.setResizable(false);
        protectPendingScore(gameStage);
    }

    public Stage getGameStage() {
        return gameStage;
    }
}
