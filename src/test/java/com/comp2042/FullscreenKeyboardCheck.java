package com.comp2042;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Runs the native fullscreen keyboard checks on a desktop with JavaFX Robot. */
public final class FullscreenKeyboardCheck {
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private ViewManager views;
    private Robot robot;

    public static void main(String[] args) throws InterruptedException {
        FullscreenKeyboardCheck check = new FullscreenKeyboardCheck();
        Platform.startup(() -> Platform.runLater(() -> check.step(check::open, 0)));
        if (!check.finished.await(30, TimeUnit.SECONDS)) {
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
        menu().requestFocus();
    }

    private Runnable[] steps() {
        return new Runnable[]{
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
            () -> checkGame(false)
        };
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

    private void press(KeyCode key) {
        System.out.println("Press " + key);
        robot.keyType(key);
    }

    private void checkMenu(boolean fullscreen) {
        Stage stage = menu();
        require(stage.isShowing() && stage.isFullScreen() == fullscreen, "Unexpected menu stage state");
        Scene scene = stage.getScene();
        var pane = scene.lookup("#backgroundPane");
        var title = scene.lookup("#title");
        var start = scene.lookup("#btn_start");
        double scale = pane.getScaleX();
        require(Math.abs(scale - pane.getScaleY()) < 0.001, "Menu scale is uneven");
        require(fullscreen ? scale > 1 : scale == 1, "Unexpected menu scale");
        for (var node : new javafx.scene.Node[]{pane, title, start}) {
            Bounds bounds = node.localToScene(node.getBoundsInLocal());
            require(bounds.getMinX() >= -1 && bounds.getMinY() >= -1
                    && bounds.getMaxX() <= scene.getWidth() + 1
                    && bounds.getMaxY() <= scene.getHeight() + 1, "Menu node extends past the viewport: " + node.getId());
        }
        System.out.printf("Menu: fullscreen=%s viewport=%.1fx%.1f scale=%.4f%n",
                fullscreen, scene.getWidth(), scene.getHeight(), scale);
    }

    private void checkGame(boolean fullscreen) {
        Stage stage = views.getGameStage();
        require(stage.isShowing() && stage.isFullScreen() == fullscreen, "Unexpected game stage state");
        Scene scene = stage.getScene();
        Canvas canvas = (Canvas) scene.getRoot().getChildrenUnmodifiable().get(0);
        double scale = canvas.getGraphicsContext2D().getTransform().getMxx();
        require(Math.abs(canvas.getWidth() - 400 * scale) < 0.01
                && Math.abs(canvas.getHeight() - 400 * scale) < 0.01, "Game canvas and scale differ");
        require(fullscreen ? scale > 1 : scale == 1, "Unexpected game scale");
        Label score = (Label) scene.lookup("#scoreLabel");
        require(score.getText().equals("Score: 0") && !scene.lookup("#gameOverLabel").isVisible()
                && !scene.lookup("#gameWonLabel").isVisible(), "Initial game status changed");
        System.out.printf("Game: fullscreen=%s canvas=%.1fx%.1f scale=%.4f score=%s%n",
                fullscreen, canvas.getWidth(), canvas.getHeight(), scale, score.getText());
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
