package com.comp2042;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.CopyOption;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.comp2042.HighScore.Mode.CHALLENGE;
import static com.comp2042.HighScore.Mode.CLASSIC;
import static com.comp2042.HighScoreStore.Health.*;
import static com.comp2042.HighScoreStore.SaveResult.*;
import static org.junit.jupiter.api.Assertions.*;

class HighScoreStoreTest {
    @TempDir Path directory;

    @Test
    void simultaneousStoresKeepBothResults() throws Exception {
        Path path = directory.resolve("scores.json");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> saveTogether(new HighScoreStore(path), score(1, 20, CLASSIC), ready, start));
            var second = workers.submit(() -> saveTogether(new HighScoreStore(path), score(2, 30, CLASSIC), ready, start));
            try {
                assertTrue(ready.await(5, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            assertEquals(SAVED, first.get(5, TimeUnit.SECONDS));
            assertEquals(SAVED, second.get(5, TimeUnit.SECONDS));
        }
        assertEquals(List.of(score(2, 30, CLASSIC), score(1, 20, CLASSIC)),
                new HighScoreStore(path).load().top(CLASSIC));
    }

    @Test
    void overlappingLockFailsWithoutWritingAndCanBeRetried() throws IOException {
        Path path = directory.resolve("scores.json");
        HighScoreStore store = new HighScoreStore(path, Duration.ZERO);
        store.save(score(1, 20, CLASSIC));
        byte[] before = Files.readAllBytes(path);
        try (var channel = FileChannel.open(directory.resolve("scores.json.lock"), StandardOpenOption.WRITE);
             var ignored = channel.lock()) {
            IOException error = assertThrows(IOException.class, () -> store.save(score(2, 30, CLASSIC)));
            assertTrue(error.getMessage().contains("busy"));
            assertArrayEquals(before, Files.readAllBytes(path));
        }
        assertEquals(SAVED, store.save(score(2, 30, CLASSIC)));
        assertEquals(ALREADY_SAVED, new HighScoreStore(path).save(score(2, 30, CLASSIC)));
    }

    @Test
    void independentJvmCannotWriteWhileTheSidecarIsLocked() throws Exception {
        Path path = directory.resolve("scores.json");
        HighScoreStore store = new HighScoreStore(path);
        store.save(score(1, 20, CLASSIC));
        byte[] before = Files.readAllBytes(path);
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        String java = Path.of(System.getProperty("java.home"), "bin", executable).toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        try (var channel = FileChannel.open(directory.resolve("scores.json.lock"), StandardOpenOption.WRITE);
             var ignored = channel.lock()) {
            Process child = new ProcessBuilder(java, "-cp", classpath, LockProbe.class.getName(), path.toString())
                    .redirectErrorStream(true).start();
            try {
                assertTrue(child.waitFor(10, TimeUnit.SECONDS), "Lock probe timed out");
                assertEquals(0, child.exitValue(), () -> readOutput(child));
                assertArrayEquals(before, Files.readAllBytes(path));
            } finally {
                if (child.isAlive()) {
                    child.destroyForcibly();
                }
            }
        }
        assertEquals(SAVED, store.save(score(2, 30, CLASSIC)));
    }

    private static String readOutput(Process child) {
        try {
            return new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException error) {
            return error.toString();
        }
    }

    public static final class LockProbe {
        public static void main(String[] args) throws IOException {
            try {
                new HighScoreStore(Path.of(args[0]), Duration.ZERO).save(score(2, 30, CLASSIC));
            } catch (IOException busy) {
                if (busy.getMessage().contains("busy")) {
                    return;
                }
                throw busy;
            }
            throw new AssertionError("Another JVM wrote through the held lock");
        }
    }

    private static HighScoreStore.SaveResult saveTogether(HighScoreStore store, HighScore score,
            CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        assertTrue(start.await(5, TimeUnit.SECONDS));
        return store.save(score);
    }

    @Test
    void fallsBackToReplacementWhenTheProviderDoesNotSupportAtomicMove() throws IOException {
        Path path = directory.resolve("scores.json");
        HighScore first = score(1, 20, CLASSIC);
        HighScore next = score(2, 30, CLASSIC);
        new HighScoreStore(path).save(first);
        List<List<CopyOption>> attempts = new ArrayList<>();
        var store = new HighScoreStore(path, Duration.ZERO, (source, target, options) -> {
            attempts.add(List.of(options));
            if (attempts.size() == 1) {
                throw new AtomicMoveNotSupportedException(source.toString(), target.toString(), "test provider");
            }
            Files.move(source, target, options);
        });

        assertEquals(SAVED, store.save(next));
        assertEquals(List.of(List.of(StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING),
                List.of(StandardCopyOption.REPLACE_EXISTING)), attempts);
        assertEquals(List.of(next, first), new HighScoreStore(path).load().top(CLASSIC));
        assertNoTemporaryScores();
    }

    @Test
    void unrelatedMoveFailureDoesNotFallBackAndReleasesTheLock() throws IOException {
        Path path = directory.resolve("scores.json");
        HighScore first = score(1, 20, CLASSIC);
        HighScore next = score(2, 30, CLASSIC);
        new HighScoreStore(path).save(first);
        byte[] before = Files.readAllBytes(path);
        var store = new HighScoreStore(path, Duration.ZERO, (source, target, options) -> {
            assertEquals(List.of(StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING), List.of(options));
            throw new IOException("move failed before replacement");
        });

        assertThrows(IOException.class, () -> store.save(next));
        assertArrayEquals(before, Files.readAllBytes(path));
        assertNoTemporaryScores();
        assertEquals(SAVED, new HighScoreStore(path, Duration.ZERO).save(next));
    }

    private void assertNoTemporaryScores() throws IOException {
        try (var files = Files.list(directory)) {
            assertTrue(files.noneMatch(file -> file.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void missingFileIsEmptyAndUnicodeRoundTripsAcrossStoreInstances() throws IOException {
        Path file = directory.resolve("new/scores.json");
        HighScore entry = new HighScore(new UUID(0, 1), "  雪 \"Snake\"  ", 10, CLASSIC, Instant.EPOCH);
        HighScoreStore store = new HighScoreStore(file);
        assertEquals(List.of(), store.load().entries());
        assertFalse(Files.exists(file));
        assertEquals(SAVED, store.save(entry));
        assertEquals(List.of(entry), new HighScoreStore(file).load().top(CLASSIC));
        assertEquals("雪 \"Snake\"", entry.name());
    }

    @Test
    void capsEachModeAndRejectsNewestTieAtTheCutoff() throws IOException {
        HighScoreStore store = new HighScoreStore(directory.resolve("scores.json"));
        for (int i = 0; i < 10; i++) {
            assertEquals(SAVED, store.save(score(i, 10, CLASSIC)));
            assertEquals(SAVED, store.save(score(i + 20, 10, CHALLENGE)));
        }
        assertEquals(NOT_QUALIFIED, store.save(score(30, 10, CLASSIC)));
        assertEquals(SAVED, store.save(score(31, 20, CLASSIC)));
        assertEquals(10, store.load().top(CLASSIC).size());
        assertEquals(10, store.load().top(CHALLENGE).size());
        assertEquals(score(31, 20, CLASSIC), store.load().top(CLASSIC).getFirst());
        assertEquals(score(8, 10, CLASSIC), store.load().top(CLASSIC).getLast());
    }

    @Test
    void retriesUseTheSameIdAndEqualTimestampsHaveAStableOrder() throws IOException {
        Path path = directory.resolve("scores.json");
        HighScoreStore store = new HighScoreStore(path);
        HighScore laterId = new HighScore(new UUID(0, 2), "A", 10, CLASSIC, Instant.EPOCH);
        HighScore earlierId = new HighScore(new UUID(0, 1), "A", 10, CLASSIC, Instant.EPOCH);
        assertEquals(SAVED, store.save(laterId));
        assertEquals(SAVED, store.save(earlierId));
        assertEquals(ALREADY_SAVED, new HighScoreStore(path).save(laterId));
        assertEquals(List.of(earlierId, laterId), store.load().top(CLASSIC));
    }

    @Test
    void malformedFileIsBackedUpBeforeReplacement() throws IOException {
        Path path = directory.resolve("scores.json");
        String malformed = "{ broken";
        Files.writeString(path, malformed);
        HighScoreStore store = new HighScoreStore(path);
        assertEquals(MALFORMED, store.load().health());
        assertEquals(malformed, Files.readString(path));
        assertEquals(SAVED, store.save(score(1, 10, CLASSIC)));
        assertEquals(OK, store.load().health());
        try (var files = Files.list(directory)) {
            Path backup = files.filter(file -> file.getFileName().toString().startsWith("scores.json.backup-"))
                    .findFirst().orElseThrow();
            assertEquals(malformed, Files.readString(backup));
        }
    }

    @Test
    void skipsBadRowsAndPreservesValidRows() throws IOException {
        Path path = directory.resolve("scores.json");
        HighScoreStore store = new HighScoreStore(path);
        HighScore entry = score(1, 10, CLASSIC);
        store.save(entry);
        String mixed = Files.readString(path).replace("\"entries\": [",
                "\"entries\": [null, {}, {\"score\": \"10\"},");
        Files.writeString(path, mixed);
        assertEquals(PARTIAL, store.load().health());
        assertEquals(List.of(entry), store.load().entries());
        assertEquals(SAVED, store.save(score(2, 20, CHALLENGE)));
        assertEquals(List.of(entry), store.load().top(CLASSIC));
    }

    @Test
    void unsupportedVersionAndUnreadableTargetAreProtected() throws IOException {
        Path path = directory.resolve("scores.json");
        String future = "{\"version\":2,\"entries\":[]}";
        Files.writeString(path, future);
        HighScoreStore store = new HighScoreStore(path);
        assertThrows(IOException.class, store::load);
        assertThrows(IOException.class, () -> store.save(score(1, 10, CLASSIC)));
        assertEquals(future, Files.readString(path));
        HighScoreStore directoryTarget = new HighScoreStore(directory);
        assertThrows(IOException.class, directoryTarget::load);
        assertThrows(IOException.class, () -> directoryTarget.save(score(1, 10, CLASSIC)));
        assertTrue(Files.isDirectory(directory));
    }

    @Test
    void rejectsInvalidNamesAndNegativeScores() {
        assertThrows(IllegalArgumentException.class, () -> new HighScore(new UUID(0, 1), "  ", 0, CLASSIC, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new HighScore(new UUID(0, 1), "a".repeat(25), 0, CLASSIC, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new HighScore(new UUID(0, 1), "a\nb", 0, CLASSIC, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> score(1, -1, CLASSIC));
    }

    private static HighScore score(int id, int points, HighScore.Mode mode) {
        return new HighScore(new UUID(0, id), "Player", points, mode, Instant.ofEpochSecond(id));
    }
}
