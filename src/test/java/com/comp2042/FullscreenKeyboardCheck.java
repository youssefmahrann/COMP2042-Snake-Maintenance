package com.comp2042;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.BoundingBox;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.paint.Color;
import javafx.scene.robot.Robot;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Runs the native fullscreen keyboard checks on a desktop with JavaFX Robot. */
public final class FullscreenKeyboardCheck {
    private static final int BOARD_CELLS = 20;
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private ViewManager views;
    private Robot robot;
    private GameSession lossSession;
    private GameController lossController;
    private int menuTabPresses;

    public static void main(String[] args) throws InterruptedException {
        FullscreenKeyboardCheck check = new FullscreenKeyboardCheck();
        Platform.startup(() -> Platform.runLater(() -> check.step(check::open, 0)));
        if (!check.finished.await(75, TimeUnit.SECONDS)) {
            System.err.println("Fullscreen keyboard check timed out");
            System.exit(1);
        }
        if (check.failure.get() != null) {
            throw new AssertionError("Fullscreen keyboard check failed", check.failure.get());
        }
    }

    private void open() {
        Platform.setImplicitExit(false);
        new Main().start(new Stage());
        views = Main.getViewManager();
        robot = new Robot();
        menu().toFront();
        menu().requestFocus();
        robot.mouseMove(menu().getScene().getRoot().localToScreen(8, 8));
        menu().getScene().addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.TAB) {
                menuTabPresses++;
            }
        });
    }

    private Runnable[] steps() {
        List<Runnable> actions = new ArrayList<>(List.of(
            () -> checkMenu(false),
            this::focusClassicForTab,
            () -> press(KeyCode.TAB),
            this::checkMenuSelection,
            () -> ((Button) menu().getScene().lookup("#btn_how_to_play")).fire(),
            () -> checkHelp(false),
            () -> press(KeyCode.F),
            () -> checkHelp(true),
            () -> press(KeyCode.ESCAPE),
            () -> checkHelp(false),
            () -> press(KeyCode.ESCAPE),
            () -> checkMenu(false),
            () -> ((Button) menu().getScene().lookup("#btn_how_to_play")).fire(),
            () -> ((Button) menu().getScene().lookup("#howToBack")).fire(),
            () -> checkMenu(false),
            () -> press(KeyCode.F),
            () -> checkMenu(true),
            () -> press(KeyCode.F),
            () -> checkMenu(false),
            () -> press(KeyCode.F),
            () -> checkMenu(true),
            () -> press(KeyCode.ESCAPE),
            () -> checkMenu(false),
            () -> press(KeyCode.ESCAPE),
            () -> checkMenu(false),
            () -> press(KeyCode.F),
            () -> {
                checkMenu(true);
                startGame();
            },
            () -> checkGame(true),
            () -> {
                views.showMenu();
                menu().requestFocus();
            },
            () -> {
                checkMenu(true);
                startGame();
            },
            () -> checkGame(true),
            () -> press(KeyCode.F),
            () -> checkGame(false),
            () -> press(KeyCode.F),
            () -> checkGame(true),
            () -> press(KeyCode.ESCAPE),
            () -> checkGame(false),
            () -> press(KeyCode.ESCAPE),
            () -> {
                checkMenu(false);
                require(!views.getGameStage().isShowing(), "Windowed Escape left the game visible");
                System.out.println("Windowed game Escape returned to the menu");
            },
            this::startGame,
            () -> checkGame(false),
            () -> press(KeyCode.ESCAPE),
            () -> press(KeyCode.F),
            () -> {
                checkMenu(true);
                ((Button) menu().getScene().lookup("#btn_challenge")).fire();
                views.getGameStage().requestFocus();
            },
            () -> checkChallenge(true, "Open Grid", "0/10", "Arrow keys"),
            () -> press(KeyCode.ESCAPE),
            () -> checkChallenge(false, "Open Grid", "0/10", "Arrow keys"),
            () -> press(KeyCode.ESCAPE),
            () -> checkMenu(false),
            this::startScriptedChallenge,
            () -> press(KeyCode.ENTER),
            () -> checkChallenge(false, "Open Grid", "0/10", "Arrow keys"),
            () -> press(KeyCode.LEFT),
            () -> {},
            () -> {},
            () -> {},
            () -> checkChallenge(false, "Open Grid", "10/10", "LEVEL CLEAR"),
            () -> press(KeyCode.ENTER),
            () -> checkChallenge(false, "Chicane", "0/15", "Arrow keys"),
            () -> press(KeyCode.LEFT),
            () -> {},
            () -> checkChallenge(false, "Chicane", "0/15", "GAME OVER"),
            () -> press(KeyCode.ENTER),
            () -> checkChallenge(false, "Chicane", "0/15", "Arrow keys"),
            () -> press(KeyCode.LEFT),
            () -> {},
            () -> checkChallenge(false, "Chicane", "0/15", "GAME OVER"),
            () -> press(KeyCode.TAB),
            () -> checkChallenge(false, "Chicane", "0/15", "Arrow keys"),
            () -> require(((Label) views.getGameStage().getScene().lookup("#scoreLabel")).getText()
                    .contains("Campaign: 50"), "Retry lost banked Challenge points"),
            this::checkWrappedTailSprites,
            this::checkHeadDirections,
            this::checkCoinSilhouettes,
            () -> {
                Stage stage = views.getGameStage();
                stage.setWidth(368);
                stage.setHeight(465);
            },
            this::checkCompactChallenge,
            () -> press(KeyCode.F),
            () -> checkChallenge(true, "Chicane", "0/15", "Arrow keys"),
            () -> press(KeyCode.ESCAPE),
            this::checkCompactChallenge,
            () -> views.showMenu()
        ));
        addLossChecks(actions, false);
        addLossChecks(actions, true);
        return actions.toArray(Runnable[]::new);
    }

    private void addLossChecks(List<Runnable> actions, boolean challenge) {
        actions.add(() -> startLossCheck(challenge));
        actions.add(() -> checkLossControls(false));
        if (challenge) {
            actions.add(() -> press(KeyCode.F));
            actions.add(() -> checkLossControls(true));
        }
        actions.addAll(List.of(() -> pointAtLossAction("#gameOverRetry"), this::clickLossAction,
                this::checkRetried, this::loseAttempt));
        for (KeyCode activation : List.of(KeyCode.ENTER, KeyCode.SPACE)) {
            actions.addAll(List.of(() -> press(KeyCode.RIGHT), () -> press(KeyCode.LEFT),
                    () -> checkLossFocus("#gameOverRetry"), () -> press(activation),
                    this::checkRetried, this::loseAttempt));
        }
        actions.addAll(List.of(() -> press(KeyCode.RIGHT), () -> checkLossFocus("#gameOverMenu"),
                () -> press(KeyCode.TAB), this::checkRetried, this::loseAttempt));
        actions.addAll(List.of(() -> pointAtLossAction("#gameOverMenu"), this::clickLossAction,
                () -> checkReturnedToMenu(challenge)));
        for (KeyCode activation : List.of(KeyCode.ENTER, KeyCode.SPACE)) {
            actions.addAll(List.of(() -> startLossCheck(challenge), () -> press(KeyCode.RIGHT),
                    () -> checkLossFocus("#gameOverMenu"), () -> press(activation),
                    () -> checkReturnedToMenu(challenge)));
        }
        actions.add(() -> System.out.println("PASS: " + (challenge ? "Challenge" : "Classic")
                + " Game Over mouse, Enter, Space and Tab actions"));
    }

    private void startLossCheck(boolean challenge) {
        Random random = new Random(0) {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        lossSession = challenge ? GameSession.challengeWithFixedLayouts(random)
                : new GameSession(20, 20, true, 'N', random);
        views.initGameStage();
        Stage stage = views.getGameStage();
        GameView view = new GameView(20, 20, stage, lossSession::board);
        lossController = new GameController(lossSession, view);
        Scene scene = view.createScene(challenge);
        view.setLossActions(lossController::retry, lossController::returnToMenu);
        scene.setOnKeyPressed(lossController::handle);
        stage.setScene(scene);
        views.showGame();
        stage.requestFocus();
        loseAttempt();
    }

    private void loseAttempt() {
        for (int i = 0; i < 20 && !lossSession.isDead(); i++) {
            lossSession.tick('L');
        }
        require(lossSession.isDead(), "Script did not reach game over");
        lossController.refreshStatus();
    }

    private void checkLossControls(boolean fullscreen) {
        require(views.getGameStage().isFullScreen() == fullscreen, "Unexpected Game Over display mode");
        Scene scene = views.getGameStage().getScene();
        Bounds retry = controlBounds(scene.lookup("#gameOverRetry"));
        Bounds menu = controlBounds(scene.lookup("#gameOverMenu"));
        Bounds score = sceneBounds(scene.lookup("#scoreLabel"));
        Bounds guide = sceneBounds(scene.lookup("#gameCoinGuide"));
        Bounds board = sceneBounds(scene.getRoot().getChildrenUnmodifiable().getFirst());
        Bounds title = sceneBounds(scene.lookup("#gameOverTitle"));
        Bounds panel = sceneBounds(scene.lookup("#gameOverPanel"));
        Bounds overlay = sceneBounds(scene.lookup("#gameOverOverlay"));
        require(retry.getMaxX() <= menu.getMinX() && title.getMaxY() <= retry.getMinY()
                && board.getMaxY() <= score.getMinY() && score.getMaxY() <= guide.getMinY(),
                "Game Over controls or underlying HUD overlap");
        require(Math.abs(panel.getCenterX() - overlay.getCenterX()) < 2
                && Math.abs(panel.getCenterY() - overlay.getCenterY()) < 2
                && overlay.contains(board), "Game Over overlay is not centered over the playable board");
        checkCoinGuide(scene);
        System.out.println("PASS: side-by-side Game Over actions and five coin entries fit");
    }

    private void checkLossFocus(String selector) {
        Scene scene = views.getGameStage().getScene();
        require(lossSession.isDead() && scene.getFocusOwner() == scene.lookup(selector),
                "Focus navigation interrupted the loss or selected the wrong button");
    }

    private static void checkCoinGuide(Scene scene) {
        Bounds guide = sceneBounds(scene.lookup("#gameCoinGuide"));
        for (CoinType type : CoinType.values()) {
            Label label = (Label) scene.lookup("#gameCoin-" + type.name());
            Bounds entry = sceneBounds(label);
            require(label.getText().equals(GameView.coinGuideText(type)) && label.getGraphic() instanceof Canvas,
                    "Incorrect coin guide entry " + type);
            require(guide.contains(entry) && entry.getMinX() >= 0 && entry.getMaxX() <= scene.getWidth()
                    && entry.getMinY() >= 0 && entry.getMaxY() <= scene.getHeight(), "Clipped coin entry " + type);
        }
    }

    private static Bounds sceneBounds(javafx.scene.Node node) {
        require(node != null && node.isVisible(), "Expected a visible game control");
        return node.localToScene(node.getBoundsInLocal());
    }

    private static Bounds controlBounds(javafx.scene.Node node) {
        require(node != null && node.isVisible(), "Expected a visible Game Over button");
        return node.localToScene(node.getLayoutBounds());
    }

    private void pointAtLossAction(String selector) {
        var button = views.getGameStage().getScene().lookup(selector);
        var bounds = button.localToScreen(button.getBoundsInLocal());
        double x = (bounds.getMinX() + bounds.getMaxX()) / 2;
        double y = (bounds.getMinY() + bounds.getMaxY()) / 2;
        require(!javafx.stage.Screen.getScreensForRectangle(x, y, 1, 1).isEmpty(), "Button is off screen: " + selector);
        System.out.printf("Pointing at %s at %.0f, %.0f%n", selector, x, y);
        robot.mouseMove(x, y);
    }

    private void clickLossAction() {
        robot.mouseClick(MouseButton.PRIMARY);
    }

    private void checkRetried() {
        require(!lossSession.isDead() && lossSession.score() == 0
                && !views.getGameStage().getScene().lookup("#gameOverOverlay").isVisible(), "Retry did not reset the attempt");
    }

    private void checkReturnedToMenu(boolean fullscreen) {
        checkMenu(fullscreen);
        require(!views.getGameStage().isShowing() && views.getGameStage().getScene() == null,
                "Menu navigation kept the previous game scene attached");
    }

    private void step(Runnable action, int next) {
        try {
            action.run();
            Runnable[] actions = steps();
            if (next == actions.length) {
                System.out.println("PASS: menu and game fullscreen keyboard and transition checks");
                finish();
                return;
            }
            PauseTransition settle = new PauseTransition(Duration.millis(350));
            settle.setOnFinished(event -> step(actions[next], next + 1));
            settle.play();
        } catch (Throwable error) {
            failure.set(error);
            finish();
        }
    }

    private void finish() {
        Platform.exit();
        finished.countDown();
    }

    private Stage menu() {
        return views.getPrimaryStage();
    }

    private void startGame() {
        ((Button) menu().getScene().lookup("#btn_start")).fire();
        views.getGameStage().requestFocus();
    }

    /** Uses predictable coins with the same controller and view as the menu launch. */
    private void startScriptedChallenge() {
        GameSession session = GameSession.challengeWithFixedLayouts(new Random(0) {
            private int next;

            @Override
            public int nextInt(int bound) {
                int draw = next++;
                return draw < 19 && draw % 2 == 0 ? 205 - draw / 2 : 0;
            }
        });
        views.initGameStage();
        Stage stage = views.getGameStage();
        GameView view = new GameView(20, 20, stage, session::board);
        GameController controller = new GameController(session, view);
        Scene scene = view.createScene(true);
        view.setLossActions(controller::retry, controller::returnToMenu);
        scene.setOnKeyPressed(controller::handle);
        stage.setScene(scene);
        controller.refreshStatus();
        view.renderBoard();
        views.showGame();
        stage.requestFocus();
    }

    private void checkChallenge(boolean fullscreen, String level, String progress, String outcome) {
        Stage stage = views.getGameStage();
        require(stage.isShowing() && stage.isFullScreen() == fullscreen, "Unexpected Challenge display mode");
        Scene scene = stage.getScene();
        Label objective = (Label) scene.lookup("#challengeObjective");
        Label feedback = (Label) scene.lookup("#challengeOutcome");
        Label score = (Label) scene.lookup("#scoreLabel");
        Canvas canvas = (Canvas) scene.getRoot().getChildrenUnmodifiable().getFirst();
        checkBezel(scene, canvas);
        checkCoinGuide(scene);
        double scale = canvas.getGraphicsContext2D().getTransform().getMxx();
        require(fullscreen ? scale > 1 : scale > 0 && scale <= 1, "Unexpected Challenge canvas scale");
        require(objective.getText().contains(level) && objective.getText().contains(progress)
                        && feedback.getText().contains(outcome) && score.getText().contains("Campaign:"),
                "Unexpected Challenge HUD: " + objective.getText() + " / " + feedback.getText());
        var pixels = canvas.snapshot(null, null).getPixelReader();
        double cell = GameView.baseCellSize(20) * scale;
        int walls = 0;
        int floors = 0;
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 20; x++) {
                Color pixel = pixels.getColor((int) ((x + .5) * cell), (int) ((y + .5) * cell));
                walls += Color.web("#7373c8").equals(pixel) ? 1 : 0;
                floors += Color.web("#231b67").equals(pixel) ? 1 : 0;
            }
        }
        require(walls == (level.equals("Open Grid") ? 8 : 56) && floors > 0,
                "Expected a contrasting obstacle in " + level + " with fullscreen=" + fullscreen);
        String[] count = progress.split("/");
        ProgressBar bar = (ProgressBar) scene.lookup("#challengeProgress");
        require(Math.abs(bar.getProgress() - Double.parseDouble(count[0]) / Double.parseDouble(count[1])) < .001,
                "Challenge progress indicator disagrees with the numeric counter");
        for (var node : new javafx.scene.Node[]{canvas, objective, feedback, score}) {
            Bounds bounds = node.localToScene(node.getBoundsInLocal());
            require(bounds.getMinX() >= -1 && bounds.getMinY() >= -1
                    && bounds.getMaxX() <= scene.getWidth() + 1
                    && bounds.getMaxY() <= scene.getHeight() + 1, "Challenge content outside the viewport");
        }
        System.out.printf("Challenge: fullscreen=%s %s / %s / %s%n",
                fullscreen, objective.getText(), score.getText(), feedback.getText());
        System.out.printf("PASS: %s obstacle and floor pixels (fullscreen=%s)%n", level, fullscreen);
    }

    /** Compares the rendered tail at each seam with the equivalent interior connection. */
    private void checkWrappedTailSprites() {
        Point center = new Point(5, 5);
        checkTail(new Point(0, 5), new Point(19, 5), center, new Point(4, 5));
        checkTail(new Point(19, 5), new Point(0, 5), center, new Point(6, 5));
        checkTail(new Point(5, 0), new Point(5, 19), center, new Point(5, 4));
        checkTail(new Point(5, 19), new Point(5, 0), center, new Point(5, 6));
        System.out.println("PASS: rendered tail matches the interior sprite across all four seams");
    }

    private void checkTail(Point tail, Point next, Point referenceTail, Point referenceNext) {
        require(java.util.Arrays.equals(tailPixels(tail, next), tailPixels(referenceTail, referenceNext)),
                "Wrapped tail sprite differs from its interior equivalent at " + tail);
    }

    private int[] tailPixels(Point tail, Point next) {
        int size = GameView.baseCellSize(20);
        GameView view = new GameView(20, 20, new Stage(),
                () -> new GameSession.Board(new Point(10, 10), List.of(tail, next), 90, null, List.of()));
        Canvas canvas = (Canvas) view.createScene().getRoot().getChildrenUnmodifiable().getFirst();
        view.renderBoard();
        var pixels = canvas.snapshot(null, null).getPixelReader();
        int margin = 2;
        int interior = size - 2 * margin;
        int[] result = new int[interior * interior];
        for (int y = 0; y < interior; y++) {
            for (int x = 0; x < interior; x++) {
                result[y * interior + x] = pixels.getArgb(tail.x * size + x + margin, tail.y * size + y + margin);
            }
        }
        return result;
    }

    private void checkHeadDirections() {
        int[][] eyes = {{-4, -3}, {3, -4}, {4, 3}, {-3, 4}};
        for (int direction = 0; direction < eyes.length; direction++) {
            Canvas canvas = new Canvas(20, 20);
            ArcadeSprites.snake(canvas.getGraphicsContext2D(), ArcadeSprites.Segment.HEAD, new Point(0, 0), 20,
                    direction * 90);
            var pixels = canvas.snapshot(null, null).getPixelReader();
            Color eye = pixels.getColor(10 + eyes[direction][0], 10 + eyes[direction][1]);
            Color cheek = pixels.getColor(10 - eyes[direction][0], 10 - eyes[direction][1]);
            require(cheek.getBrightness() - eye.getBrightness() > .4, "Head eyes face the wrong direction");
        }
        System.out.println("PASS: head artwork faces all four directions");
    }

    private void checkCompactChallenge() {
        Scene scene = views.getGameStage().getScene();
        Canvas canvas = (Canvas) scene.getRoot().getChildrenUnmodifiable().getFirst();
        checkBezel(scene, canvas);
        double scale = canvas.getGraphicsContext2D().getTransform().getMxx();
        require(scale > 0 && scale < 1, "Compact board did not scale down");
        for (var node : new javafx.scene.Node[]{canvas, scene.lookup("#challengeObjective"),
                scene.lookup("#challengeProgress"), scene.lookup("#challengeOutcome"), scene.lookup("#gameCoinGuide")}) {
            Bounds bounds = node.localToScene(node.getBoundsInLocal());
            require(bounds.getMinX() >= -1 && bounds.getMinY() >= -1
                    && bounds.getMaxX() <= scene.getWidth() + 1 && bounds.getMaxY() <= scene.getHeight() + 1,
                    "Compact viewport clips " + node.getId());
        }
        System.out.printf("PASS: compact Challenge viewport %.0fx%.0f retains the board and HUD%n",
                scene.getWidth(), scene.getHeight());
    }

    private void checkCoinSilhouettes() {
        var shapes = new java.util.HashSet<String>();
        for (CoinType type : CoinType.values()) {
            Canvas canvas = new Canvas(20, 20);
            ArcadeSprites.coin(canvas.getGraphicsContext2D(), type, new Point(0, 0), 20);
            var pixels = canvas.snapshot(null, null).getPixelReader();
            StringBuilder silhouette = new StringBuilder();
            for (int y = 4; y < 16; y++) {
                for (int x = 4; x < 16; x++) {
                    silhouette.append(pixels.getColor(x, y).getBrightness() < .3 ? '#' : '.');
                }
            }
            require(shapes.add(silhouette.toString()), "Coin symbol repeats another silhouette: " + type);
        }
        System.out.println("PASS: five distinct coin silhouettes at windowed tile size");
    }

    private void press(KeyCode key) {
        System.out.println("Press " + key);
        robot.keyType(key);
    }

    private void checkMenu(boolean fullscreen) {
        Stage stage = menu();
        require(stage.isShowing() && stage.isFullScreen() == fullscreen, "Unexpected menu stage state");
        Scene scene = stage.getScene();
        var viewport = scene.getRoot();
        viewport.applyCss();
        viewport.layout();
        Bounds visible = viewport.localToScene(viewport.getLayoutBounds());
        var pane = scene.lookup("#backgroundPane");
        var title = scene.lookup("#title");
        var start = scene.lookup("#btn_start");
        double scale = pane.getScaleX();
        require(Math.abs(scale - pane.getScaleY()) < 0.001, "Menu scale is uneven");
        require(fullscreen ? scale > 1 : Math.abs(scale - 1) < .01, "Unexpected menu scale");
        for (var node : new javafx.scene.Node[]{pane, title, start, scene.lookup("#btn_challenge"),
                scene.lookup("#btn_high_scores"), scene.lookup("#btn_how_to_play")}) {
            Bounds bounds = node.localToScene(node.getBoundsInLocal());
            require(bounds.getMinX() >= visible.getMinX() - 1 && bounds.getMinY() >= visible.getMinY() - 1
                    && bounds.getMaxX() <= visible.getMaxX() + 1 && bounds.getMaxY() <= visible.getMaxY() + 1,
                    "Menu node extends past the viewport: " + node.getId() + ", bounds=" + bounds
                            + ", viewport=" + visible + ", scene=" + scene.getWidth() + "x" + scene.getHeight()
                            + ", scale=" + scale + ", translation=(" + pane.getTranslateX() + ", "
                            + pane.getTranslateY() + ")");
        }
        System.out.printf("Menu: fullscreen=%s viewport=%.1fx%.1f scale=%.4f%n",
                fullscreen, scene.getWidth(), scene.getHeight(), scale);
    }

    private void checkMenuSelection() {
        Scene scene = menu().getScene();
        Button classic = (Button) scene.lookup("#btn_start");
        Button challenge = (Button) scene.lookup("#btn_challenge");
        require(menuTabPresses > 0, "Robot Tab did not reach the menu scene; stage focused=" + menu().isFocused());
        require(challenge.isFocused() && challenge.getGraphic().isVisible()
                        && !classic.getGraphic().isVisible(),
                "Delivered Tab did not move the CRT selection arrow; focus=" + scene.getFocusOwner());
        System.out.println("PASS: Tab moves the orange selection arrow");
    }

    private void focusClassicForTab() {
        ((Button) menu().getScene().lookup("#btn_start")).requestFocus();
        System.out.println("Before Robot Tab: stage focused=" + menu().isFocused()
                + ", focus=" + menu().getScene().getFocusOwner());
    }

    private void checkHelp(boolean fullscreen) {
        Scene scene = menu().getScene();
        var panel = scene.lookup("#howToPlay");
        require(menu().isFullScreen() == fullscreen && panel != null, "Help lost its screen or display mode");
        Bounds bounds = panel.localToScene(panel.getBoundsInLocal());
        require(bounds.getMinX() >= -1 && bounds.getMinY() >= -1
                && bounds.getMaxX() <= scene.getWidth() + 1 && bounds.getMaxY() <= scene.getHeight() + 1,
                "Help extends past its viewport");
        for (CoinType type : CoinType.values()) {
            require(scene.lookup("#guide-" + type.name().toLowerCase(java.util.Locale.ROOT)) != null,
                    "Missing help entry for " + type);
        }
        System.out.println("PASS: How to Play and all five coin entries, fullscreen=" + fullscreen);
    }

    private void checkGame(boolean fullscreen) {
        Stage stage = views.getGameStage();
        require(stage.isShowing() && stage.isFullScreen() == fullscreen, "Unexpected game stage state");
        Scene scene = stage.getScene();
        Canvas canvas = (Canvas) scene.getRoot().getChildrenUnmodifiable().get(0);
        checkBezel(scene, canvas);
        checkCoinGuide(scene);
        double scale = canvas.getGraphicsContext2D().getTransform().getMxx();
        require(Math.abs(canvas.getWidth() - 400 * scale) < 0.01
                && Math.abs(canvas.getHeight() - 400 * scale) < 0.01, "Game canvas and scale differ");
        require(fullscreen ? scale > 1 : Math.abs(scale - 1) < .01, "Unexpected game scale");
        Label score = (Label) scene.lookup("#scoreLabel");
        require(score.getText().equals("Score: 0") && !scene.lookup("#gameOverLabel").isVisible()
                && !scene.lookup("#gameWonLabel").isVisible(), "Initial game status changed");
        System.out.printf("Game: fullscreen=%s canvas=%.1fx%.1f scale=%.4f score=%s%n",
                fullscreen, canvas.getWidth(), canvas.getHeight(), scale, score.getText());
    }

    private static void checkBezel(Scene scene, Canvas board) {
        Canvas bezel = (Canvas) scene.lookup("#gameBezel");
        require(bezel != null && bezel.isMouseTransparent() && bezel.getViewOrder() > board.getViewOrder(),
                "The CRT bezel must remain behind the board and outside hit testing");
        double logicalSize = BOARD_CELLS * GameView.baseCellSize(BOARD_CELLS);
        var transform = board.getGraphicsContext2D().getTransform();
        Bounds cells = board.localToScene(new BoundingBox(transform.getTx(), transform.getTy(),
                logicalSize * transform.getMxx(), logicalSize * transform.getMyy()));
        Bounds frame = bezel.localToScene(bezel.getLayoutBounds());
        double marginX = frame.getWidth() * (1 - GameView.GLASS_FRACTION) / 2;
        double marginY = frame.getHeight() * (1 - GameView.GLASS_FRACTION) / 2;
        double left = frame.getMinX() + marginX;
        double right = frame.getMaxX() - marginX;
        double top = frame.getMinY() + marginY;
        double bottom = frame.getMaxY() - marginY;
        require(cells.getMinX() >= left - .05 && cells.getMaxX() <= right + .05
                        && cells.getMinY() >= top - .05 && cells.getMaxY() <= bottom + .05,
                "Playable grid " + cells + " extends outside bezel safe area "
                        + left + "," + top + " to " + right + "," + bottom);
        // Match the original 550 × 400 glass path drawn by ArcadeSprites.
        Path glass = new Path(new MoveTo(65, 48),
                new CubicCurveTo(118, 19, 430, 17, 485, 48),
                new CubicCurveTo(505, 70, 508, 329, 486, 351),
                new CubicCurveTo(452, 385, 102, 385, 66, 351),
                new CubicCurveTo(44, 329, 44, 76, 65, 48), new ClosePath());
        glass.setFill(Color.WHITE);
        glass.setStroke(null);
        for (double x : new double[]{cells.getMinX(), cells.getMaxX()}) {
            for (double y : new double[]{cells.getMinY(), cells.getMaxY()}) {
                require(glass.contains((x - frame.getMinX()) * 550 / frame.getWidth(),
                                (y - frame.getMinY()) * 400 / frame.getHeight()),
                        "A playable grid corner extends outside the drawn CRT glass: (" + x + ", " + y + ")");
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
