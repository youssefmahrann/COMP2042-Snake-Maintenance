package com.comp2042;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HowToPlayViewTest {
    @ParameterizedTest
    @CsvSource({
        "REGULAR,5,Grow the snake",
        "GOLD,15,More points",
        "RAINBOW,5,+5 movement ticks/second until the next coin",
        "BLUE,5,Wrap across edges until the next coin",
        "SILVER,5,In Challenge"
    })
    void describesEachCoinsActualPointsAndEffects(CoinType type, int points, String effect) {
        String description = HowToPlayView.coinDescription(type);
        assertTrue(description.startsWith(points + " points."));
        assertTrue(description.contains(effect));
    }
}
