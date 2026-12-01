package com.comp2042;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Reads and updates the local leaderboard. Call on a background thread. */
final class HighScoreStore {
    private static final int LIMIT = 10;
    private static final int VERSION = 1;
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT)
            .setPrettyPrinting().create();
    private static final Comparator<HighScore> RANKING = Comparator.comparingInt(HighScore::score).reversed()
            .thenComparing(HighScore::completedAt).thenComparing(HighScore::id);

    enum SaveResult { SAVED, ALREADY_SAVED, NOT_QUALIFIED }
    enum Health { OK, PARTIAL, MALFORMED }

    /** A detached leaderboard and its recovery status. */
    record Board(List<HighScore> entries, Health health) {
        Board {
            entries = List.copyOf(entries);
        }

        List<HighScore> top(HighScore.Mode mode) {
            return entries.stream().filter(entry -> entry.mode() == mode).sorted(RANKING).limit(LIMIT).toList();
        }

        boolean qualifies(HighScore candidate) {
            List<HighScore> top = top(candidate.mode());
            return entries.stream().noneMatch(score -> score.id().equals(candidate.id()))
                    && (top.size() < LIMIT || candidate.score() > top.getLast().score());
        }
    }

    private final Path path;
    private final Duration lockTimeout;
    private final FileMover move;

    @FunctionalInterface
    interface FileMover {
        void move(Path source, Path target, CopyOption... options) throws IOException;
    }

    HighScoreStore(Path path) {
        this(path, Duration.ofSeconds(2));
    }

    HighScoreStore(Path path, Duration lockTimeout) {
        this(path, lockTimeout, Files::move);
    }

    HighScoreStore(Path path, Duration lockTimeout, FileMover move) {
        this.path = path.toAbsolutePath().normalize();
        this.lockTimeout = lockTimeout;
        this.move = move;
    }

    static Path defaultPath() {
        String appData = System.getenv("LOCALAPPDATA");
        return appData == null || appData.isBlank()
                ? Path.of(System.getProperty("user.home"), ".comp2042-snake", "high-scores.json")
                : Path.of(appData, "COMP2042Snake", "high-scores.json");
    }

    /** Loads valid entries, distinguishing damaged data from a missing file. */
    Board load() throws IOException {
        String contents;
        try {
            contents = Files.readString(path);
        } catch (NoSuchFileException missing) {
            return new Board(List.of(), Health.OK);
        }
        JsonElement document;
        try {
            document = JSON.fromJson(contents, JsonElement.class);
        } catch (JsonParseException malformed) {
            return new Board(List.of(), Health.MALFORMED);
        }
        if (document == null || !document.isJsonObject()) {
            return new Board(List.of(), Health.MALFORMED);
        }
        JsonObject root = document.getAsJsonObject();
        int version;
        try {
            version = integer(root, "version");
        } catch (IllegalArgumentException invalid) {
            return new Board(List.of(), Health.MALFORMED);
        }
        if (version != VERSION) {
            throw new IOException("Unsupported leaderboard version: " + version);
        }
        JsonElement rows = root.get("entries");
        if (rows == null || !rows.isJsonArray()) {
            return new Board(List.of(), Health.MALFORMED);
        }
        List<HighScore> entries = new ArrayList<>();
        var ids = new HashSet<UUID>();
        Health health = Health.OK;
        for (JsonElement row : rows.getAsJsonArray()) {
            try {
                if (!row.isJsonObject()) {
                    throw new IllegalArgumentException("Expected a score object");
                }
                JsonObject item = row.getAsJsonObject();
                HighScore entry = new HighScore(UUID.fromString(string(item, "id")), string(item, "name"),
                        integer(item, "score"), HighScore.Mode.valueOf(string(item, "mode")),
                        Instant.parse(string(item, "completedAt")));
                if (!ids.add(entry.id())) {
                    throw new IllegalArgumentException("Duplicate score ID");
                }
                entries.add(entry);
            } catch (IllegalArgumentException | java.time.DateTimeException invalid) {
                health = Health.PARTIAL;
            }
        }
        return new Board(entries, health);
    }

    /** Reloads and rechecks the candidate before replacing the saved board. */
    SaveResult save(HighScore candidate) throws IOException {
        Files.createDirectories(path.getParent());
        // Keep the sidecar stable across writes. Replacing the JSON changes its file identity.
        Path lockPath = path.resolveSibling(path.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock ignored = acquireLock(channel)) {
            return saveUnderLock(candidate);
        }
    }

    private FileLock acquireLock(FileChannel channel) throws IOException {
        long deadline = System.nanoTime() + lockTimeout.toNanos();
        while (!Thread.currentThread().isInterrupted()) {
            try {
                FileLock lock = channel.tryLock();
                if (lock != null) {
                    return lock;
                }
            } catch (OverlappingFileLockException busy) {
                // Another store in this JVM holds the same lock.
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                throw new IOException("The leaderboard is busy. Try saving again.");
            }
            try {
                TimeUnit.NANOSECONDS.sleep(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(20)));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        throw new InterruptedIOException("Leaderboard save was interrupted while waiting for the lock.");
    }

    private SaveResult saveUnderLock(HighScore candidate) throws IOException {
        Board board = load();
        if (board.entries().stream().anyMatch(entry -> entry.id().equals(candidate.id()))) {
            return SaveResult.ALREADY_SAVED;
        }
        if (!board.qualifies(candidate)) {
            return SaveResult.NOT_QUALIFIED;
        }
        if (board.health() != Health.OK) {
            Files.copy(path, path.resolveSibling(path.getFileName() + ".backup-" + UUID.randomUUID()));
        }
        List<HighScore> updated = new ArrayList<>(board.entries());
        updated.add(candidate);
        Board ranked = new Board(updated, Health.OK);
        JsonArray entries = new JsonArray();
        for (HighScore.Mode mode : HighScore.Mode.values()) {
            for (HighScore entry : ranked.top(mode)) {
                JsonObject item = new JsonObject();
                item.addProperty("id", entry.id().toString());
                item.addProperty("name", entry.name());
                item.addProperty("score", entry.score());
                item.addProperty("mode", entry.mode().name());
                item.addProperty("completedAt", entry.completedAt().toString());
                entries.add(item);
            }
        }
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.add("entries", entries);
        Path temporary = Files.createTempFile(path.getParent(), "scores-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(root));
            try (FileChannel output = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                output.force(true);
            }
            try {
                move.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                move.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return SaveResult.SAVED;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Expected string: " + key);
        }
        return value.getAsString();
    }

    private static int integer(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected integer: " + key);
        }
        try {
            return Integer.parseInt(value.getAsString());
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Expected integer: " + key, invalid);
        }
    }
}
