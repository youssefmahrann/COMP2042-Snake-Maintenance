package com.comp2042;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.TextInputControl;
import javafx.stage.Stage;

/** Shares fullscreen shortcuts across the menu and the game. */
final class FullscreenKeys {
    private final Stage stage;
    private boolean justLeftFullscreen;

    private FullscreenKeys(Stage stage, Scene scene) {
        this.stage = stage;
        stage.fullScreenProperty().addListener((property, before, fullscreen) -> {
            if (!fullscreen) {
                // JavaFX can exit fullscreen before dispatching the Escape press.
                justLeftFullscreen = true;
                Platform.runLater(() -> justLeftFullscreen = false);
            }
        });
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handle);
    }

    /** Installs the shortcuts before the screen's input handler. */
    static void install(Stage stage, Scene scene) {
        new FullscreenKeys(stage, scene);
    }

    private void handle(KeyEvent event) {
        if (event.getCode() == KeyCode.F) {
            if (event.getTarget() instanceof TextInputControl input && input.isEditable()) {
                return;
            }
            stage.setFullScreen(!stage.isFullScreen());
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE && (stage.isFullScreen() || justLeftFullscreen)) {
            stage.setFullScreen(false);
            event.consume();
        }
    }
}
