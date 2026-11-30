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
    private String coinSoundPath = "resources/views/res/coinSound.wav";

    private KeyCode key = KeyCode.LEFT;
    private boolean keyPressed = false;

    private int legacyScoreMultiplier = 2;

    private void calculateBonusScore() {
        int bonus = session.score() * legacyScoreMultiplier;
        System.out.println("Bonus score: " + bonus);
    }

    public GameController(GameSession session, GameView gameView) {
        this.session = session;
        this.gameView = gameView;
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

        if (animation.getRate() != session.movementRate()) {
            animation.setRate(session.movementRate());
        }
        if (session.isWon()) {
            animation.stop();
        }
        keyPressed = false;

        if (result == GameSession.TickResult.BOARD_CHANGED) {
            gameView.renderBoard();
        }
        gameView.updateStatus(session.score(), session.isWon(), session.isDead());
    }

    public void handle(KeyEvent event) {
        if (event.getCode().isArrowKey() && !session.isWon()) animation.play();

        if (!session.isWon() && valKey(event.getCode()) && !keyPressed) {
            KeyCode previous = key;
            key = event.getCode();
            keyPressed = true;
            gameView.recordTurn(session.head(), previous, key);
        }

        if (event.getCode().equals(KeyCode.P)) {
            animation.stop();
        }

        if (event.getCode().equals(KeyCode.TAB)) {
            reset();
        }

        if (event.getCode().equals(KeyCode.ESCAPE)) {
            Main.getViewManager().showMenu();
        }
    }

    private boolean valKey(KeyCode requested) {
        return DirectionValidator.isValid(key, requested);
    }

    private void reset() {

        animation.jumpTo(Duration.ZERO);
        animation.stop();

        session.restart();
        animation.setRate(session.movementRate());
        key = KeyCode.LEFT;
        keyPressed = false;
        gameView.clearTurns();

        gameView.updateStatus(session.score(), session.isWon(), session.isDead());
        gameView.renderBoard();
    }
}
