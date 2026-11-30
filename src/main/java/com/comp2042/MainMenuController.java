package com.comp2042;

import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainMenuController {

    private static final int X_VALUE = 20;
    private static final int Y_VALUE = 20;
    private static final boolean POWER_UP = true;
    private static final char DIFFICULTY = 'N';

    private Scene gameScene;

    private ViewManager viewManager = Main.getViewManager();

    public void handleStart() {
        viewManager.initGameStage();

        Stage gameStage = viewManager.getGameStage();
        launchSnake(gameStage);
        gameStage.setScene(gameScene);
        viewManager.showGame();
    }

    private void launchSnake(Stage gameStage) {
        GameSession session = new GameSession(X_VALUE, Y_VALUE, POWER_UP, DIFFICULTY);
        GameView gameView = new GameView(X_VALUE, Y_VALUE, gameStage, session::board);
        GameController controller = new GameController(session, gameView);

        gameScene = gameView.createScene();
        gameScene.setOnKeyPressed(controller::handle);
        gameView.renderBoard();
        gameView.updateStatus(session.score(), session.isWon(), session.isDead());
    }

    public ViewManager getViewManager() {
        return viewManager;
    }

}
