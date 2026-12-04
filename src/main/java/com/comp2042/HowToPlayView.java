package com.comp2042;

import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.awt.Point;
import java.util.Locale;

/** CRT-styled controls and coin reference displayed inside the existing menu scene. */
final class HowToPlayView {
    static final int WIDTH = 550;
    static final int HEIGHT = 400;

    private HowToPlayView() {}

    /** Uses the same coin types, point values, and artwork as the game. */
    static String coinDescription(CoinType type) {
        Coin coin = Coin.at(type, new Point());
        return coin.getPoints() + " points. " + switch (type) {
            case REGULAR -> "Grow the snake.";
            case GOLD -> "More points per coin.";
            case RAINBOW -> "+" + java.math.BigDecimal.valueOf(((RainbowCoin) coin).getSpeedBonus())
                    .stripTrailingZeros().toPlainString() + " movement ticks/second until the next coin.";
            case BLUE -> "Wrap across edges until the next coin. Still avoid obstacles and your body.";
            case SILVER -> "Adds obstacles where space permits. Reduces the Classic win target by the number added. "
                    + "In Challenge, it can add walls once per attempt and the quota stays the same.";
        };
    }

    static StackPane create(Runnable backAction) {
        Canvas screen = new Canvas(WIDTH, HEIGHT);
        ArcadeSprites.menuScreen(screen.getGraphicsContext2D());
        screen.setMouseTransparent(true);
        Label heading = heading("HOW TO PLAY");
        VBox instructions = new VBox(6,
                text("Collect coins to grow and score. Win Classic by filling the board or reaching the winning score."),
                text("Challenge: clear all three quotas. Edge Relay always wraps at the edges."),
                text("Arrow keys: start, steer, or resume. P: pause. Tab: retry the current game or level."),
                text("Enter: advance after a nonfinal Challenge clear. Hit a solid wall, obstacle, or your own body and the run ends."),
                text("In menus, use Tab and Enter or click. F: fullscreen. Escape: leave fullscreen first, then return to the menu from play or help."),
                heading("COIN GUIDE"));
        instructions.getChildren().getLast().setId("coinGuideHeading");
        for (CoinType type : CoinType.values()) {
            Canvas sprite = new Canvas(26, 26);
            ArcadeSprites.coin(sprite.getGraphicsContext2D(), type, new Point(), 26);
            String name = type.name().charAt(0) + type.name().substring(1).toLowerCase(Locale.ROOT);
            Label description = text(name + "  |  " + coinDescription(type));
            description.setId("guide-" + type.name().toLowerCase(Locale.ROOT));
            HBox row = new HBox(8, sprite, description);
            row.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(description, Priority.ALWAYS);
            instructions.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(instructions);
        scroll.setId("howToScroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        Button back = new Button("BACK");
        back.setId("howToBack");
        back.setOnAction(event -> backAction.run());
        VBox content = new VBox(7, heading, scroll, back);
        content.setAlignment(Pos.CENTER);
        content.getStyleClass().add("how-to");
        content.setMaxSize(414, 286);
        StackPane panel = new StackPane(screen, content);
        panel.setId("howToPlay");
        panel.setPrefSize(WIDTH, HEIGHT);
        panel.setMinSize(WIDTH, HEIGHT);
        panel.setMaxSize(WIDTH, HEIGHT);
        return panel;
    }

    private static Label heading(String value) {
        Label label = text(value);
        label.getStyleClass().add("help-heading");
        return label;
    }

    private static Label text(String value) {
        Label label = new Label(value);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }
}
