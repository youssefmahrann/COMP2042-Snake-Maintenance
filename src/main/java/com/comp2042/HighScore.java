package com.comp2042;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** An immutable leaderboard entry with a stable run identity. */
record HighScore(UUID id, String name, int score, Mode mode, Instant completedAt) {
    enum Mode { CLASSIC, CHALLENGE }

    HighScore {
        Objects.requireNonNull(id);
        Objects.requireNonNull(mode);
        Objects.requireNonNull(completedAt);
        name = Objects.requireNonNull(name).strip();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 24
                || name.codePoints().anyMatch(Character::isISOControl) || score < 0) {
            throw new IllegalArgumentException("Use a name of 1–24 characters and a nonnegative score.");
        }
    }
}
