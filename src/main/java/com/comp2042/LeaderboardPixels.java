package com.comp2042;

import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;

import java.util.Map;

/** Original five-by-seven bitmap lettering for the arcade leaderboard. */
final class LeaderboardPixels {
    private static final Map<Character, String> GLYPHS = Map.ofEntries(
            Map.entry('0', "ehjlphe"),
            Map.entry('1', "4c4444e"),
            Map.entry('2', "eh1248v"),
            Map.entry('3', "u11e11u"),
            Map.entry('4', "26aiv22"),
            Map.entry('5', "vggu11u"),
            Map.entry('6', "egguhhe"),
            Map.entry('7', "v124888"),
            Map.entry('8', "ehhehhe"),
            Map.entry('9', "ehhf11e"),
            Map.entry('A', "ehhvhhh"),
            Map.entry('B', "uhhuhhu"),
            Map.entry('C', "fgggggf"),
            Map.entry('D', "uhhhhhu"),
            Map.entry('E', "vgguggv"),
            Map.entry('F', "vgguggg"),
            Map.entry('G', "fggjhhf"),
            Map.entry('H', "hhhvhhh"),
            Map.entry('I', "v44444v"),
            Map.entry('J', "7222iic"),
            Map.entry('K', "hikokih"),
            Map.entry('L', "ggggggv"),
            Map.entry('M', "hrllhhh"),
            Map.entry('N', "hpljhhh"),
            Map.entry('O', "ehhhhhe"),
            Map.entry('P', "uhhuggg"),
            Map.entry('Q', "ehhhlid"),
            Map.entry('R', "uhhukih"),
            Map.entry('S', "fgge11u"),
            Map.entry('T', "v444444"),
            Map.entry('U', "hhhhhhe"),
            Map.entry('V', "hhhhha4"),
            Map.entry('W', "hhhllrh"),
            Map.entry('X', "hha4ahh"),
            Map.entry('Y', "hha4444"),
            Map.entry('Z', "v1248gv"),
            Map.entry('-', "000v000"),
            Map.entry('.', "0000066"),
            Map.entry(' ', "0000000"));

    private LeaderboardPixels() {
    }

    static boolean supports(String text) {
        return text.chars().allMatch(character -> GLYPHS.containsKey((char) character));
    }

    static Canvas draw(String text, int pixel, Color color) {
        Canvas canvas = new Canvas(Math.max(0, (text.length() * 6 - 1) * pixel), 7 * pixel);
        canvas.setMouseTransparent(true);
        canvas.setAccessibleText(text);
        var graphics = canvas.getGraphicsContext2D();
        graphics.setFill(color);
        for (int i = 0; i < text.length(); i++) {
            String glyph = GLYPHS.get(text.charAt(i));
            for (int row = 0; row < 7; row++) {
                int mask = Character.digit(glyph.charAt(row), 32);
                for (int column = 0; column < 5; column++) {
                    if ((mask & (16 >> column)) != 0) {
                        graphics.fillRect((i * 6 + column) * pixel, row * pixel, pixel, pixel);
                    }
                }
            }
        }
        return canvas;
    }
}
