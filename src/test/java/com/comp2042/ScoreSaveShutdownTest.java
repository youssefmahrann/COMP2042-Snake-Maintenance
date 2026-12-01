package com.comp2042;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static com.comp2042.ScoreSaveShutdown.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

class ScoreSaveShutdownTest {
    @Test
    void deferredCloseWaitsForEverySave() {
        var shutdown = new ScoreSaveShutdown();
        var first = new CompletableFuture<Boolean>();
        var second = new CompletableFuture<Boolean>();
        shutdown.started();
        shutdown.started();
        var firstDecision = first.thenApply(shutdown::finished);
        var secondDecision = second.thenApply(shutdown::finished);
        assertTrue(shutdown.deferClose());
        assertFalse(firstDecision.isDone());
        first.complete(true);
        assertEquals(WAIT, firstDecision.join());
        assertTrue(shutdown.deferClose());
        second.complete(true);
        assertEquals(CLOSE, secondDecision.join());
        assertFalse(shutdown.deferClose());
    }

    @Test
    void aFailedSaveKeepsTheWindowOpenAfterAllWritesComplete() {
        var shutdown = new ScoreSaveShutdown();
        shutdown.started();
        shutdown.started();
        assertTrue(shutdown.deferClose());
        assertEquals(WAIT, shutdown.finished(false));
        assertEquals(SHOW_FAILURE, shutdown.finished(true));
        assertFalse(shutdown.deferClose());
        shutdown.started();
        assertTrue(shutdown.deferClose());
        assertEquals(CLOSE, shutdown.finished(true));
    }

    @Test
    void completingWithoutACloseRequestDoesNotCloseTheApp() {
        var shutdown = new ScoreSaveShutdown();
        assertFalse(shutdown.deferClose());
        shutdown.started();
        assertEquals(WAIT, shutdown.finished(true));
        assertFalse(shutdown.deferClose());
    }
}
