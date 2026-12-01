package com.comp2042;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/** Presents the two local leaderboards in the menu window. */
final class HighScoresView {
    private final Map<HighScore.Mode, TableView<HighScore>> tables = new EnumMap<>(HighScore.Mode.class);
    private final Label status = new Label();
    private final TabPane modes = new TabPane();
    private final VBox root;

    HighScoresView(Runnable back) {
        status.setId("highScoresStatus");
        status.setWrapText(true);
        Label title = new Label("High Scores");
        title.getStyleClass().add("leaderboard-title");
        modes.setId("highScoreModes");
        modes.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (HighScore.Mode mode : HighScore.Mode.values()) {
            TableView<HighScore> table = new TableView<>();
            table.setId(mode == HighScore.Mode.CLASSIC ? "classicScores" : "challengeScores");
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            table.getColumns().addAll(java.util.List.of(column("Rank", entry -> Integer.toString(table.getItems().indexOf(entry) + 1)),
                    column("Player", HighScore::name), column("Score", entry -> Integer.toString(entry.score())),
                    column("Mode", entry -> modeName(entry.mode())),
                    column("Date", entry -> entry.completedAt().atZone(ZoneId.systemDefault()).toLocalDate().toString())));
            tables.put(mode, table);
            modes.getTabs().add(new Tab(modeName(mode), table));
        }
        Button button = new Button("Back");
        button.setId("highScoresBack");
        button.setOnAction(event -> back.run());
        root = new VBox(8, title, status, modes, button);
        root.setPadding(new Insets(16));
        root.getStyleClass().add("leaderboard");
        VBox.setVgrow(modes, javafx.scene.layout.Priority.ALWAYS);
        root.getStylesheets().add(HighScoresView.class.getResource("/resources/views/styling.css").toExternalForm());
    }

    VBox root() {
        return root;
    }

    void show(HighScoreStore.Board board) {
        for (var entry : tables.entrySet()) {
            entry.getValue().getItems().setAll(board.top(entry.getKey()));
            entry.getValue().setPlaceholder(new Label("No scores yet"));
        }
        status.setText(switch (board.health()) {
            case OK -> "Best 10 results per mode";
            case PARTIAL -> "Some saved entries could not be read.";
            case MALFORMED -> "The saved leaderboard is damaged. The original file was kept.";
        });
    }

    void showStatus(String message) {
        modes.getSelectionModel().selectFirst();
        status.setText(message);
        for (var table : tables.values()) {
            table.getItems().clear();
            table.setPlaceholder(new Label(message));
        }
    }

    private static String modeName(HighScore.Mode mode) {
        return mode == HighScore.Mode.CLASSIC ? "Classic" : "Challenge";
    }

    private static TableColumn<HighScore, String> column(String title, Function<HighScore, String> value) {
        TableColumn<HighScore, String> column = new TableColumn<>(title);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }
}
