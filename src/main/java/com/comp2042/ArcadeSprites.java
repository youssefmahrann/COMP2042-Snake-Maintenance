package com.comp2042;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.awt.Point;

/** Draws original arcade artwork in logical board cells on the JavaFX thread. */
final class ArcadeSprites {
    private static final Color FLOOR = Color.web("#231b67");
    private static final Color GRID = Color.web("#413996");
    private static final Color WALL = Color.web("#7373c8");
    private static final Color WALL_EDGE = Color.web("#b5aaf5");
    private static final Color SNAKE = Color.web("#54b5a0");
    private static final Color HEAD = Color.web("#8be6bb");
    private static final Color INK = Color.web("#171331");
    private static final Color AMBER = Color.web("#ffad35");
    private static final Color GOLD = Color.web("#ffd286");
    private static final double CRT_WIDTH = 550;
    private static final double CRT_HEIGHT = 400;

    enum Segment { HEAD, BODY, TURN, TAIL }

    /** Identifies the silhouette drawn inside each coin tile. */
    enum CoinMark { DOT, STAR, BOLT, WAVES, DIAMOND }

    private ArcadeSprites() {
    }

    /** Paints the menu's original CRT bezel and curved display onto its backing canvas. */
    static void menuScreen(GraphicsContext gc) {
        gc.setFill(Color.web("#18162e"));
        gc.fillRect(0, 0, CRT_WIDTH, CRT_HEIGHT);
        gc.setFill(Color.web("#252143"));
        gc.fillPolygon(new double[]{0, 72, 61, 0}, new double[]{0, 55, 351, 400}, 4);
        gc.fillPolygon(new double[]{550, 478, 489, 550}, new double[]{0, 55, 351, 400}, 4);
        gc.setFill(Color.web("#28234c"));
        gc.fillPolygon(new double[]{0, 72, 478, 550}, new double[]{400, 337, 337, 400}, 4);
        gc.save();
        traceGlass(gc);
        gc.clip();
        gc.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#231b67")), new Stop(.57, Color.web("#332d98")),
                new Stop(1, Color.web("#29237c"))));
        gc.fillRect(0, 0, CRT_WIDTH, CRT_HEIGHT);
        gc.setFill(Color.rgb(170, 169, 255, .14));
        for (int x = 55; x < 503; x += 44) {
            gc.fillRect(x, 20, 1, 355);
        }
        for (int y = 25; y < 380; y += 44) {
            gc.fillRect(49, y, 452, 1);
        }
        gc.setFill(Color.rgb(16, 11, 45, .13));
        for (int y = 25; y < 380; y += 4) {
            gc.fillRect(49, y, 452, 1);
        }
        gc.setFill(Color.rgb(171, 170, 255, .18));
        gc.beginPath();
        gc.moveTo(72, 82);
        gc.bezierCurveTo(110, 50, 350, 55, 440, 69);
        gc.bezierCurveTo(430, 153, 244, 220, 69, 240);
        gc.closePath();
        gc.fill();
        gc.restore();
        traceGlass(gc);
        gc.setStroke(INK);
        gc.setLineWidth(3);
        gc.stroke();
    }

    /** Draws the same bezel behind gameplay at the size of its viewport. */
    static void gameScreen(GraphicsContext gc, double width, double height) {
        gc.save();
        gc.scale(width / CRT_WIDTH, height / CRT_HEIGHT);
        menuScreen(gc);
        gc.restore();
    }

    private static void traceGlass(GraphicsContext gc) {
        gc.beginPath();
        gc.moveTo(65, 48);
        gc.bezierCurveTo(118, 19, 430, 17, 485, 48);
        gc.bezierCurveTo(505, 70, 508, 329, 486, 351);
        gc.bezierCurveTo(452, 385, 102, 385, 66, 351);
        gc.bezierCurveTo(44, 329, 44, 76, 65, 48);
        gc.closePath();
    }

    /** Draws the title with original 5-by-7 pixel glyphs and a hard shadow. */
    static void menuTitle(GraphicsContext gc) {
        String title = "START GAME";
        int pixel = 5;
        int left = (330 - (title.length() * 6 - 1) * pixel) / 2;
        for (int i = 0; i < title.length(); i++) {
            String glyph = switch (title.charAt(i)) {
                case 'S' -> "01111 10000 10000 01110 00001 00001 11110";
                case 'T' -> "11111 00100 00100 00100 00100 00100 00100";
                case 'A' -> "01110 11011 10001 11111 10001 10001 10001";
                case 'R' -> "11110 10001 10001 11110 10100 10010 10001";
                case 'G' -> "01111 10000 10000 10111 10001 10001 01111";
                case 'M' -> "10001 11011 10101 10101 10001 10001 10001";
                case 'E' -> "11111 10000 10000 11110 10000 10000 11111";
                default -> "00000 00000 00000 00000 00000 00000 00000";
            };
            for (int row = 0; row < 7; row++) {
                for (int column = 0; column < 5; column++) {
                    if (glyph.charAt(row * 6 + column) == '1') {
                        double x = left + (i * 6 + column) * pixel;
                        double y = 4 + row * pixel;
                        gc.setFill(INK);
                        gc.fillRect(x + 3, y + 5, pixel + 1, pixel + 1);
                    }
                }
            }
            for (int row = 0; row < 7; row++) {
                for (int column = 0; column < 5; column++) {
                    if (glyph.charAt(row * 6 + column) == '1') {
                        gc.setFill(row < 2 ? GOLD : AMBER);
                        gc.fillRect(left + (i * 6 + column) * pixel, 4 + row * pixel, pixel, pixel);
                    }
                }
            }
        }
    }

    static CoinMark mark(CoinType type) {
        return switch (type) {
            case REGULAR -> CoinMark.DOT;
            case GOLD -> CoinMark.STAR;
            case RAINBOW -> CoinMark.BOLT;
            case BLUE -> CoinMark.WAVES;
            case SILVER -> CoinMark.DIAMOND;
        };
    }

    static void board(GraphicsContext gc, double width, double height, double tile) {
        gc.setFill(FLOOR);
        gc.fillRect(0, 0, width, height);
        gc.setFill(GRID);
        for (double x = 0; x < width; x += tile) {
            gc.fillRect(x, 0, 0.6, height);
        }
        for (double y = 0; y < height; y += tile) {
            gc.fillRect(0, y, width, 0.6);
        }
    }

    static void obstacle(GraphicsContext gc, Point cell, double tile) {
        double x = cell.x * tile;
        double y = cell.y * tile;
        gc.setFill(WALL);
        gc.fillRoundRect(x + tile * .08, y + tile * .08, tile * .84, tile * .84, tile * .2, tile * .2);
        gc.setFill(WALL_EDGE);
        gc.fillRoundRect(x + tile * .18, y + tile * .19, tile * .64, tile * .13, tile * .08, tile * .08);
    }

    /** Rotates a north-facing segment without creating a snapshot or image. */
    static void snake(GraphicsContext gc, Segment segment, Point cell, double tile, int angle) {
        snake(gc, segment, cell.x, cell.y, tile, angle);
    }

    /** Draws a segment at a fractional cell position using the existing artwork. */
    static void snake(GraphicsContext gc, Segment segment, double x, double y, double tile, int angle) {
        gc.save();
        gc.translate((x + .5) * tile, (y + .5) * tile);
        gc.rotate(angle);
        gc.scale(tile, tile);
        gc.setFill(SNAKE);
        switch (segment) {
            case HEAD -> {
                gc.setFill(HEAD);
                gc.fillRoundRect(-.42, -.43, .84, .94, .3, .3);
                gc.setFill(INK);
                gc.fillOval(-.28, -.27, .17, .19);
                gc.fillOval(.11, -.27, .17, .19);
            }
            case BODY -> gc.fillRect(-.28, -.51, .56, 1.02);
            case TURN -> {
                gc.fillRect(-.51, -.28, .51, .56);
                gc.fillRect(-.28, 0, .56, .51);
                gc.fillOval(-.28, -.28, .56, .56);
            }
            case TAIL -> gc.fillPolygon(new double[]{-.28, .28, .10, 0, -.10},
                    new double[]{-.51, -.51, .29, .46, .29}, 5);
        }
        gc.restore();
    }

    static void coin(GraphicsContext gc, CoinType type, Point cell, double tile) {
        gc.save();
        gc.translate(cell.x * tile, cell.y * tile);
        gc.scale(tile, tile);
        Color color = switch (type) {
            case REGULAR -> Color.web("#ff8792");
            case GOLD -> Color.web("#ffcf68");
            case RAINBOW -> Color.web("#dca8ff");
            case BLUE -> Color.web("#6bdcfb");
            case SILVER -> Color.web("#dce8f5");
        };
        gc.setFill(color);
        gc.fillOval(.09, .09, .82, .82);
        gc.setFill(INK);
        switch (mark(type)) {
            case DOT -> gc.fillOval(.34, .34, .32, .32);
            case STAR -> gc.fillPolygon(new double[]{.5, .58, .76, .63, .68, .5, .32, .37, .24, .42},
                    new double[]{.23, .41, .42, .54, .75, .63, .75, .54, .42, .41}, 10);
            case BOLT -> {
                gc.setFill(Color.web("#6bdcfb"));
                gc.fillArc(.09, .09, .82, .82, 30, 120, javafx.scene.shape.ArcType.ROUND);
                gc.setFill(Color.web("#ffcf68"));
                gc.fillArc(.09, .09, .82, .82, 150, 120, javafx.scene.shape.ArcType.ROUND);
                gc.setFill(INK);
                gc.fillPolygon(new double[]{.52, .32, .48, .40, .70, .56},
                        new double[]{.19, .54, .54, .81, .44, .44}, 6);
            }
            case WAVES -> {
                gc.fillRoundRect(.24, .34, .46, .10, .10, .10);
                gc.fillRoundRect(.30, .56, .46, .10, .10, .10);
            }
            case DIAMOND -> gc.fillPolygon(new double[]{.50, .74, .50, .26},
                    new double[]{.23, .50, .77, .50}, 4);
        }
        gc.restore();
    }
}
