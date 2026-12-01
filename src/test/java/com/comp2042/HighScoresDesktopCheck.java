package com.comp2042;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Exercises the real menu, terminal score prompt, and navigation using isolated storage. */
public final class HighScoresDesktopCheck {
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private ViewManager views;
    private Robot robot;
    private HighScoreStore store;

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException("Pass a new temporary leaderboard path");
        }
        Path file = Path.of(args[0]);
        if (Files.exists(file)) {
            throw new IllegalArgumentException("The temporary leaderboard must not already exist");
        }
        HighScoresDesktopCheck check = new HighScoresDesktopCheck();
        check.store = new HighScoreStore(file);
        check.store.save(new HighScore(new UUID(0, 1), "Campaign", 250, HighScore.Mode.CHALLENGE, Instant.EPOCH));
        Platform.startup(() -> Platform.runLater(() -> check.step(0)));
        if (!check.finished.await(25, TimeUnit.SECONDS)) {
            System.err.println("High Scores desktop check timed out");
            System.exit(1);
        }
        if (check.failure.get() != null) {
            throw new AssertionError("High Scores desktop check failed", check.failure.get());
        }
    }

    private Runnable[] steps() {
        return new Runnable[]{
            () -> {
                Platform.setImplicitExit(false);
                views = new ViewManager(store);
                views.initalizeMainMenu();
                robot = new Robot();
                menu().requestFocus();
            },
            () -> press(KeyCode.F),
            () -> {
                require(menu().isFullScreen(), "Menu did not enter fullscreen");
                click(menu(), "#btn_high_scores");
            },
            () -> {
                require(menu().isFullScreen(), "Leaderboard did not retain fullscreen");
                require(table(menu(), "#classicScores").getItems().isEmpty(), "Classic board should start empty");
                tabs().getSelectionModel().select(1);
            },
            () -> {
                require(table(menu(), "#challengeScores").getItems().size() == 1, "Missing Challenge score");
                System.out.println("PASS: separate Classic and Challenge leaderboards");
                press(KeyCode.ESCAPE);
            },
            () -> {
                require(!menu().isFullScreen() && menu().getScene().lookup("#highScoreModes") != null,
                        "Fullscreen Escape should leave the leaderboard open");
                press(KeyCode.ESCAPE);
            },
            () -> {
                require(menu().getScene().lookup("#btn_high_scores") != null, "Escape did not return to menu");
                launchClassicFixture();
            },
            () -> press(KeyCode.F),
            () -> press(KeyCode.LEFT),
            () -> {
                TextField field = (TextField) game().getScene().lookup("#highScoreName");
                require(field != null && field.isFocused() && game().isFullScreen(),
                        "Name entry did not retain fullscreen and focus");
                click(game(), "#saveHighScore");
                require(((Label) game().getScene().lookup("#scorePromptStatus")).getText().contains("1–24"),
                        "Invalid name did not receive feedback");
                press(KeyCode.F);
            },
            () -> {
                TextField field = (TextField) game().getScene().lookup("#highScoreName");
                require(field.getText().equals("f") && game().isFullScreen(), "F was not typed into the name field");
                field.setText(" Faye ");
                press(KeyCode.ENTER);
            },
            () -> {
                require(game().getScene().lookup("#highScorePrompt") == null, "Save did not close the prompt");
                press(KeyCode.TAB);
                press(KeyCode.LEFT);
            },
            () -> click(game(), "#skipHighScore"),
            () -> {
                require(game().getScene().lookup("#highScorePrompt") == null, "Skip did not close the prompt");
                press(KeyCode.ESCAPE);
            },
            () -> press(KeyCode.ESCAPE),
            () -> click(menu(), "#btn_high_scores"),
            () -> {
                var saved = table(menu(), "#classicScores").getItems();
                require(saved.size() == 1 && saved.getFirst().name().equals("Faye"), "Save or Skip changed the wrong rows");
                click(menu(), "#highScoresBack");
                require(menu().getScene().lookup("#btn_high_scores") != null, "Back did not return to menu");
                System.out.println("PASS: fullscreen name focus, validation, Save, Skip, Tab retry, Escape and Back");
            }
        };
    }

    private void launchClassicFixture() {
        GameSession session = new GameSession(20, 20, false, 'N', new Random(0) {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        });
        views.initGameStage();
        GameView view = new GameView(20, 20, game(), session::board);
        GameController controller = new GameController(session, view, views);
        Scene scene = view.createScene();
        scene.setOnKeyPressed(controller::handle);
        game().setScene(scene);
        view.renderBoard();
        views.showGame();
        game().requestFocus();
    }

    private void step(int index) {
        try {
            Runnable[] actions = steps();
            actions[index].run();
            if (index + 1 == actions.length) {
                System.out.println("PASS: High Scores desktop check");
                finish();
            } else {
                // Leave time for the native window event and the terminal tick or disk callback.
                PauseTransition wait = new PauseTransition(Duration.millis(index == 8 || index == 11 ? 1750 : 425));
                wait.setOnFinished(event -> step(index + 1));
                wait.play();
            }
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

    private Stage game() {
        return views.getGameStage();
    }

    private TabPane tabs() {
        return (TabPane) menu().getScene().lookup("#highScoreModes");
    }

    @SuppressWarnings("unchecked")
    private static TableView<HighScore> table(Stage stage, String id) {
        return (TableView<HighScore>) stage.getScene().lookup(id);
    }

    private static void click(Stage stage, String id) {
        ((Button) stage.getScene().lookup(id)).fire();
    }

    private void press(KeyCode key) {
        robot.keyType(key);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
