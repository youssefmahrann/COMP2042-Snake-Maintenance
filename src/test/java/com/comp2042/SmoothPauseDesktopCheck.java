package com.comp2042;

import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

import java.awt.Point;
import java.lang.reflect.Field;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Exercises pause from inside a JavaFX pulse, while a visual move is in flight. */
public final class SmoothPauseDesktopCheck {
    private final CompletableFuture<Void> finished = new CompletableFuture<>();
    private GameSession session;
    private GameView view;
    private GameController controller;
    private Scene scene;
    private Stage stage;
    private GameSession.Board pausedBoard;
    private Object savedPrevious;
    private double savedProgress;
    private int savedScore;
    private int pulses;
    private long deadline;
    private boolean challenge;
    private boolean switchingScenes;

    public static void main(String[] args) throws Exception {
        var check = new SmoothPauseDesktopCheck();
        Platform.startup(() -> Platform.runLater(check::run));
        try {
            check.finished.get(20, TimeUnit.SECONDS);
        } finally {
            Platform.exit();
        }
    }

    private void run() {
        try {
            Platform.setImplicitExit(false);
            stage = new Stage();
            open(false);
            new AnimationTimer() {
                @Override
                public void handle(long now) {
                    try {
                        sample();
                    } catch (Throwable failure) {
                        stop();
                        finished.completeExceptionally(failure);
                    }
                }
            }.start();
        } catch (Throwable failure) {
            finished.completeExceptionally(failure);
        }
    }

    private void open(boolean challengeMode) {
        challenge = challengeMode;
        Random random = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        session = challenge ? GameSession.challengeWithFixedLayouts(random)
                : new GameSession(20, 20, false, 'E', random);
        view = new GameView(20, 20, stage, session::board);
        controller = new GameController(session, view);
        scene = view.createScene(challenge);
        scene.setOnKeyPressed(controller::handle);
        stage.setScene(scene);
        stage.show();
        view.renderBoard();
        controller.refreshStatus();
        pausedBoard = null;
        pulses = 0;
        deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(7);
        press(KeyCode.LEFT);
    }

    private void sample() throws Exception {
        if (finished.isDone() || switchingScenes) {
            return;
        }
        require(System.nanoTime() < deadline, "Timed out waiting for the pause or completion sample");
        double progress = (double) read(view, "movementProgress");
        Object previous = read(view, "previousBoard");
        Animation timeline = (Animation) read(controller, "animation");
        if (pausedBoard == null) {
            if (previous == null || progress <= 0.1 || progress >= 0.9) {
                return;
            }
            pausedBoard = session.board();
            savedPrevious = previous;
            savedProgress = progress;
            savedScore = session.score();
            press(KeyCode.P);
            require(timeline.getStatus() == Animation.Status.STOPPED, "P did not stop gameplay");
            return;
        }

        if (pulses < 4) {
            require(progress == savedProgress && previous == savedPrevious, "Paused visual frame changed");
            require(timeline.getStatus() == Animation.Status.STOPPED, "Gameplay resumed during pause");
            requireGridUnchanged();
            if (++pulses == 4) {
                press(KeyCode.LEFT);
                require((double) read(view, "movementProgress") == savedProgress, "Resume jumped from saved progress");
                require(timeline.getStatus() == Animation.Status.RUNNING, "Arrow did not resume gameplay");
                // Isolate completion of this visual step from the next grid tick.
                timeline.stop();
            }
            return;
        }

        require(progress >= savedProgress, "Resumed interpolation went backwards");
        requireGridUnchanged();
        if (previous == null) {
            require(progress == 1 && read(view, "movement") == null, "Visual transition did not finish");
            System.out.printf("PASS: %s retained %.3f across four pulses, resumed, and completed%n",
                    challenge ? "Challenge" : "Classic", savedProgress);
            if (challenge) {
                finished.complete(null);
            } else {
                switchingScenes = true;
                try {
                    open(true);
                } finally {
                    switchingScenes = false;
                }
            }
        }
    }

    private void requireGridUnchanged() {
        var board = session.board();
        Point head = board.head();
        require(head.equals(pausedBoard.head()) && board.body().equals(pausedBoard.body())
                && session.score() == savedScore && !session.isDead(), "Grid, score or collision state changed");
    }

    private void press(KeyCode code) {
        javafx.event.Event.fireEvent(scene, new KeyEvent(
                KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static Object read(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
