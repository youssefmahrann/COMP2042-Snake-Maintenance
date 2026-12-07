package com.comp2042;

import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.Point;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Checks presentation calculations without starting the JavaFX toolkit. */
class GameViewTest {
    @ParameterizedTest
    @CsvSource({"REGULAR, Regular +5", "GOLD, Gold +15",
            "RAINBOW, Rainbow +5 | Speed until next coin", "BLUE, Blue +5 | Wrap until next coin",
            "SILVER, Silver +5 | May add obstacles"})
    void listsEachCoinWithItsPointsAndCompactEffect(CoinType type, String description) {
        assertEquals(description, GameView.coinGuideText(type));
    }

    @ParameterizedTest
    @CsvSource({"800, 400, 1280, 960, 1.6", "400, 800, 1280, 960, 1.2",
            "1000, 800, 500, 600, 0.5", "400, 600, 400, 600, 1"})
    void fitsBothDimensionsWithTheSameScale(
            double width, double height, double viewportWidth, double viewportHeight, double expected) {
        assertEquals(expected, GameView.fitScale(width, height, viewportWidth, viewportHeight), 1e-9);
    }

    @Test
    void retainsWindowedCellSizes() {
        assertEquals(20, GameView.baseCellSize(20));
        assertEquals(20, GameView.baseCellSize(50));
        assertEquals(10, GameView.baseCellSize(51));
    }

    @ParameterizedTest
    @CsvSource({"REGULAR, DOT", "GOLD, STAR", "RAINBOW, BOLT", "BLUE, WAVES", "SILVER, DIAMOND"})
    void mapsCoinTypesToDistinctMarks(CoinType type, ArcadeSprites.CoinMark mark) {
        assertEquals(mark, ArcadeSprites.mark(type));
    }

    @ParameterizedTest
    @CsvSource({"LEFT, UP, 2", "LEFT, DOWN, 3", "RIGHT, UP, 1", "RIGHT, DOWN, 4",
            "UP, LEFT, 4", "UP, RIGHT, 3", "DOWN, LEFT, 1", "DOWN, RIGHT, 2"})
    void preservesEveryTurnSpriteRotation(KeyCode previous, KeyCode next, int quarterTurns) {
        assertEquals(quarterTurns, GameView.turnQuarterTurns(previous, next));
    }

    @Test
    void straightMovementDoesNotLeaveATurnMarker() {
        assertEquals(0, GameView.turnQuarterTurns(KeyCode.LEFT, KeyCode.LEFT));
    }

    @ParameterizedTest
    @CsvSource({"2, 1, 0", "3, 2, 90", "2, 3, 180", "1, 2, 270"})
    void preservesTailOrientation(int x, int y, int angle) {
        assertEquals(angle, GameView.tailAngle(new Point(2, 2), new Point(x, y), 20, 20));
    }

    @ParameterizedTest
    @CsvSource({"0, 4, 19, 4, 270", "19, 4, 0, 4, 90",
            "4, 0, 4, 11, 0", "4, 11, 4, 0, 180"})
    void orientsTailAcrossEitherBoardSeam(int tailX, int tailY, int nextX, int nextY, int angle) {
        assertEquals(angle, GameView.tailAngle(new Point(tailX, tailY), new Point(nextX, nextY), 20, 12));
    }

    @Test
    void packagesTheStylesheetAndMenu() {
        assertNotNull(GameView.class.getResource("/resources/views/styling.css"));
        assertNotNull(MainMenuController.class.getResource("/resources/views/MainMenu.fxml"));
    }
}
