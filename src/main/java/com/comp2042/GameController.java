package com.comp2042;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.io.File;

public class GameController {
    private final GameSession session;
    private final GameView gameView;
    private final ViewManager views;
    private final ScoreSubmission scoreSubmission = new ScoreSubmission();
    private String coinSoundPath = "resources/views/res/coinSound.wav";

    private KeyCode key = KeyCode.LEFT;
    private boolean keyPressed = false;

    private int legacyScoreMultiplier = 2;

    private void calculateBonusScore() {
        int bonus = session.score() * legacyScoreMultiplier;
        System.out.println("Bonus score: " + bonus);
    }

    public GameController(GameSession session, GameView gameView) {
        this(session, gameView, null);
    }

    GameController(GameSession session, GameView gameView, ViewManager views) {
        this.session = session;
        this.gameView = gameView;
        this.views = views;
        animation.setCycleCount(Animation.INDEFINITE);
        animation.setRate(session.movementRate());
    }

    private final Timeline animation = new Timeline(new KeyFrame(Duration.seconds(1), event -> tick()));

    private void tick() {
        char direction = switch (key) {
            case LEFT -> 'L';
            case RIGHT -> 'R';
            case UP -> 'U';
            case DOWN -> 'D';
            default -> throw new IllegalStateException("Expected an accepted arrow key");
        };
        GameSession.TickResult result = session.tick(direction);
        if (result == GameSession.TickResult.UNCHANGED) {
            return;
        }

        boolean terminal = session.isWon() || session.isDead();
        if (animation.getRate() != session.movementRate()) {
            animation.setRate(session.movementRate());
        }
        if (terminal) {
            animation.stop();
        }
        keyPressed = false;

        if (terminal) {
            gameView.renderBoard();
        } else if (result == GameSession.TickResult.BOARD_CHANGED) {
            gameView.animateMove(session.movementRate());
            if (animation.getStatus() != Animation.Status.RUNNING) {
                gameView.pauseMovement();
            }
        }
        refreshStatus();
        offerHighScore();
    }

    public void handle(KeyEvent event) {
        if (gameView.isScorePromptOpen() && event.getCode() != KeyCode.ESCAPE) {
            return;
        }
        if (gameView.focusLossAction(event.getCode())) {
            event.consume();
            return;
        }
        boolean acceptsTurns = !session.isWon() && !session.isDead();
        if (event.getCode().isArrowKey() && acceptsTurns) {
            animation.play();
            gameView.resumeMovement();
        }

        if (acceptsTurns && valKey(event.getCode()) && !keyPressed) {
            KeyCode previous = key;
            key = event.getCode();
            keyPressed = true;
            gameView.recordTurn(session.head(), previous, key);
        }

        if (event.getCode().equals(KeyCode.P)) {
            animation.stop();
            gameView.pauseMovement();
        }

        if (event.getCode().equals(KeyCode.TAB)) {
            retry();
            if (session.challengeStatus() != null) {
                event.consume();
            }
        }

        if (event.getCode() == KeyCode.ENTER && session.advanceLevel()) {
            resetPresentation();
            event.consume();
        }

        if (event.getCode().equals(KeyCode.ESCAPE)) {
            returnToMenu();
        }
    }

    /** Restarts the current attempt through the same path as Tab. */
    void retry() {
        discardScorePrompt();
        session.restart();
        scoreSubmission.restart(session);
        resetPresentation();
    }

    /** Stops gameplay and invalidates pending UI callbacks before leaving the game. */
    void returnToMenu() {
        animation.stop();
        gameView.clearMovement();
        discardScorePrompt();
        (views == null ? Main.getViewManager() : views).showMenu();
    }

    private void offerHighScore() {
        if (views == null) {
            return;
        }
        ScoreSubmission.Result result = scoreSubmission.offer(session);
        if (result == null) {
            return;
        }
        int request = scoreSubmission.beginRequest();
        views.loadScores((board, error) -> {
            if (!currentScoreRequest(request)) {
                return;
            }
            if (error != null) {
                gameView.showScoreNotice("Could not check high scores. Your score was not saved.");
            } else if (board.qualifies(result.entry("Player"))) {
                gameView.showScorePrompt(result, name -> saveHighScore(request, result, name), this::discardScorePrompt);
            }
        });
    }

    private void saveHighScore(int request, ScoreSubmission.Result result, String name) {
        HighScore entry;
        try {
            entry = result.entry(name);
        } catch (IllegalArgumentException invalid) {
            gameView.scorePromptStatus(invalid.getMessage(), false);
            return;
        }
        gameView.scorePromptStatus("Saving…", true);
        views.saveScore(entry, (outcome, error) -> {
            if (!currentScoreRequest(request)) {
                return;
            }
            if (error != null) {
                gameView.scorePromptStatus("Could not save. Try again or skip.", false);
            } else if (outcome == HighScoreStore.SaveResult.NOT_QUALIFIED) {
                gameView.scorePromptStatus("This score no longer qualifies. Select Skip to close.", true);
            } else {
                discardScorePrompt();
            }
        });
    }

    private boolean currentScoreRequest(int request) {
        return scoreSubmission.isCurrentRequest(request) && gameView.isShowing();
    }

    private void discardScorePrompt() {
        scoreSubmission.discardRequest();
        gameView.closeScorePrompt();
    }

    private boolean valKey(KeyCode requested) {
        return DirectionValidator.isValid(key, requested);
    }

    private void resetPresentation() {
        animation.jumpTo(Duration.ZERO);
        animation.stop();

        animation.setRate(session.movementRate());
        key = KeyCode.LEFT;
        keyPressed = false;
        gameView.clearTurns();

        refreshStatus();
        gameView.renderBoard();
    }

    /** Displays the current session state, including the objective in Challenge Mode. */
    void refreshStatus() {
        var challenge = session.challengeStatus();
        if (challenge == null) {
            gameView.updateStatus(session.score(), session.isWon(), session.isDead());
        } else {
            gameView.updateChallengeStatus(session.score(), challenge);
        }
    }
}
