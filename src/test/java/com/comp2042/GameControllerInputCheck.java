package com.comp2042;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

import java.awt.Point;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Checks the controller's keyboard gate with its real JavaFX timeline. */
public final class GameControllerInputCheck {
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private GameSession session;
    private Scene scene;
    private int activeFrames;
    private boolean observing;

    public static void main(String[] args) throws InterruptedException {
        GameControllerInputCheck check = new GameControllerInputCheck();
        Platform.startup(() -> Platform.runLater(check::start));
        if (!check.finished.await(15, TimeUnit.SECONDS)) {
            System.err.println("Controller input check timed out");
            System.exit(1);
        }
        if (check.failure.get() != null) {
            throw new AssertionError("Controller input check failed", check.failure.get());
        }
    }

    private void start() {
        try {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> finish(error));
            session = new GameSession(6, 5, false, 'N', new Random(0) {
                @Override
                public int nextInt(int bound) {
                    return 0; // The opening coin stays out of the movement path at (0, 0).
                }
            });
            Stage stage = new Stage();
            GameView view = new GameView(6, 5, stage, this::observeBoard);
            GameController controller = new GameController(session, view);
            scene = view.createScene();
            scene.setOnKeyPressed(controller::handle);
            stage.setScene(scene);
            stage.show();
            view.renderBoard();

            observing = true;
            press(KeyCode.RIGHT); // Reverse while heading left, before any turn is accepted.
            press(KeyCode.UP);
            press(KeyCode.RIGHT);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private GameSession.Board observeBoard() {
        GameSession.Board board = session.board();
        if (!observing) {
            return board;
        }

        try {
            if (++activeFrames == 1) {
                expectHead(board, new Point(3, 1), "Reverse must be rejected and only the first turn accepted");
                System.out.println("First active tick: reverse Right rejected, Up accepted, second Right ignored, head=(3,1)");
                press(KeyCode.DOWN); // Reverse while heading up, after the input gate reopens.
                press(KeyCode.LEFT);
            } else {
                expectHead(board, new Point(2, 1), "A new turn should be accepted after the active tick");
                press(KeyCode.P);
                System.out.println("Second active tick: reverse Down rejected, Left accepted, head=(2,1)");
                observing = false;
                Platform.runLater(() -> {
                    if (finished.getCount() != 0) {
                        System.out.println("PASS: one accepted turn per active tick");
                        finish(null);
                    }
                });
            }
        } catch (Throwable error) {
            finish(error);
        }
        return board;
    }

    private static void expectHead(GameSession.Board board, Point expected, String message) {
        if (!expected.equals(board.head())) {
            throw new AssertionError(message + ": expected " + expected + ", got " + board.head());
        }
    }

    private void press(KeyCode key) {
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
    }

    private void finish(Throwable error) {
        observing = false;
        failure.set(error);
        Platform.exit();
        finished.countDown();
    }
}
