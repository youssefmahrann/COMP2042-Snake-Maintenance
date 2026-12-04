package com.comp2042;

import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainMenuController {

    private static final int X_VALUE = 20;
    private static final int Y_VALUE = 20;
    private static final boolean POWER_UP = true;
    private static final char DIFFICULTY = 'N';

    private Scene gameScene;

    private final ViewManager viewManager;

    MainMenuController(ViewManager viewManager) {
        this.viewManager = viewManager;
    }

    public void handleStart() {
        launch(new GameSession(X_VALUE, Y_VALUE, POWER_UP, DIFFICULTY));
    }

    /** Opens the first Challenge level from the main menu. */
    public void handleChallenge() {
        launch(GameSession.challenge());
    }

    private void launch(GameSession session) {
        viewManager.initGameStage();

        Stage gameStage = viewManager.getGameStage();
        launchSnake(gameStage, session);
        gameStage.setScene(gameScene);
        viewManager.showGame();
    }

    private void launchSnake(Stage gameStage, GameSession session) {
        GameView gameView = new GameView(X_VALUE, Y_VALUE, gameStage, session::board);
        GameController controller = new GameController(session, gameView, viewManager);

        gameScene = gameView.createScene(session.challengeStatus() != null);
        gameScene.setOnKeyPressed(controller::handle);
        gameView.renderBoard();
        controller.refreshStatus();
    }

    public ViewManager getViewManager() {
        return viewManager;
    }

    /** Shows the local Classic and Challenge leaderboard tabs. */
    public void handleHighScores() {
        viewManager.showHighScores();
    }

    /** Opens the controls and coin guide. */
    public void handleHowToPlay() {
        viewManager.showHowToPlay();
    }

}
