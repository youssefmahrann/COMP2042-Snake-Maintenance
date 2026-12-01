package com.comp2042;

/** Tracks an outstanding score write and a deferred close on the JavaFX thread. */
final class ScoreSaveShutdown {
    private int pending;
    private boolean closeRequested;
    private boolean failed;

    void started() {
        pending++;
    }

    boolean deferClose() {
        if (pending == 0) {
            return false;
        }
        closeRequested = true;
        return true;
    }

    /** Returns the deferred close decision once all pending saves have finished. */
    Decision finished(boolean saved) {
        failed |= !saved;
        if (--pending != 0) {
            return Decision.WAIT;
        }
        Decision decision = !closeRequested ? Decision.WAIT : failed ? Decision.SHOW_FAILURE : Decision.CLOSE;
        closeRequested = false;
        failed = false;
        return decision;
    }

    enum Decision { WAIT, CLOSE, SHOW_FAILURE }
}
