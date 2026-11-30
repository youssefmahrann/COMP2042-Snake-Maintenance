package com.comp2042;

import javafx.fxml.FXMLLoader;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.io.IOException;

public class ViewManager {

    private Stage primaryStage = new Stage();

    private Stage gameStage;

    private Image snakeLogo = new Image("resources/views/res/SnakeLogoWhite.png");

    public ViewManager() {
    }

    public void initalizeMainMenu() {
        AnchorPane menu;
        try {
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(Main.class.getResource("/resources/views/MainMenu.fxml"));
            menu = loader.load();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load the main menu", exception);
        }

        Scene mainScene = createMenuScene(menu);
        FullscreenKeys.install(primaryStage, mainScene);

        primaryStage.setScene(mainScene);
        primaryStage.setResizable(false);
        primaryStage.getIcons().add(snakeLogo);
        primaryStage.setTitle("Snake Game");
        primaryStage.show();
    }

    private Scene createMenuScene(AnchorPane menu) {
        double width = menu.getPrefWidth();
        double height = menu.getPrefHeight();
        StackPane viewport = new StackPane(new Group(menu));
        viewport.setStyle("-fx-background-color: white;");
        Scene scene = new Scene(viewport, width, height);
        Runnable resize = () -> {
            double scale = primaryStage.isFullScreen() && scene.getWidth() > 0 && scene.getHeight() > 0
                    ? GameView.fitScale(width, height, scene.getWidth(), scene.getHeight()) : 1;
            menu.setScaleX(scale);
            menu.setScaleY(scale);
        };
        primaryStage.fullScreenProperty().addListener((property, before, after) -> resize.run());
        scene.widthProperty().addListener((property, before, after) -> resize.run());
        scene.heightProperty().addListener((property, before, after) -> resize.run());
        return scene;
    }

    /** Opens the game in the menu's current display mode. */
    public void showGame() {
        showScreen(primaryStage, gameStage);
    }

    /** Returns to the menu in the game's current display mode. */
    public void showMenu() {
        showScreen(gameStage, primaryStage);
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
    }

    public Stage getGameStage() {
        return gameStage;
    }
}
