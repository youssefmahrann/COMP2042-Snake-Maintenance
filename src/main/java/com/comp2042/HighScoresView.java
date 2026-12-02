package com.comp2042;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.paint.Color;

import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/** Presents the two local leaderboards in the menu window. */
final class HighScoresView {
    private final Map<HighScore.Mode, TableView<HighScore>> tables = new EnumMap<>(HighScore.Mode.class);
    private final Label status = new Label();
    private final Label date = new Label();
    private final TabPane modes = new TabPane();
    private final VBox root;

    HighScoresView(Runnable back) {
        status.setId("highScoresStatus");
        status.setWrapText(true);
        status.managedProperty().bind(status.textProperty().isNotEmpty());
        status.visibleProperty().bind(status.managedProperty());
        date.setId("highScoreDate");
        date.setWrapText(true);
        date.getStyleClass().add("score-date");
        var title = LeaderboardPixels.draw("HIGH SCORES", 4, Color.WHITE);
        modes.setId("highScoreModes");
        modes.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (HighScore.Mode mode : HighScore.Mode.values()) {
            TableView<HighScore> table = new TableView<>();
            table.setId(mode == HighScore.Mode.CLASSIC ? "classicScores" : "challengeScores");
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            table.setFixedCellSize(22);
            table.getColumns().addAll(java.util.List.of(
                    column("RANK", 84, Pos.CENTER, entry -> rank(table.getItems().indexOf(entry) + 1)),
                    column("NAME", 163, Pos.CENTER, HighScore::name),
                    column("SCORE", 110, Pos.CENTER_RIGHT, entry -> Integer.toString(entry.score()))));
            tables.put(mode, table);
            modes.getTabs().add(new Tab(modeName(mode), table));
            table.getSelectionModel().selectedItemProperty().addListener((property, before, after) -> updateDate());
        }
        modes.getSelectionModel().selectedItemProperty().addListener((property, before, after) -> updateDate());
        Button button = new Button("Back");
        button.setId("highScoresBack");
        button.setOnAction(event -> back.run());
        HBox footer = new HBox(12, date, button);
        footer.setAlignment(Pos.CENTER_RIGHT);
        date.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(date, Priority.ALWAYS);
        VBox content = new VBox(8, title, status, modes, footer);
        content.setAlignment(Pos.TOP_CENTER);
        content.setMaxWidth(376);
        root = new VBox(content);
        root.setAlignment(Pos.TOP_CENTER);
        root.setPadding(new Insets(16));
        root.getStyleClass().addAll("arcade", "leaderboard");
        status.getStyleClass().add("arcade-muted");
        VBox.setVgrow(content, Priority.ALWAYS);
        VBox.setVgrow(modes, Priority.ALWAYS);
        root.getStylesheets().add(HighScoresView.class.getResource("/resources/views/styling.css").toExternalForm());
    }

    VBox root() {
        return root;
    }

    void show(HighScoreStore.Board board) {
        for (var entry : tables.entrySet()) {
            entry.getValue().getItems().setAll(board.top(entry.getKey()));
            entry.getValue().setPlaceholder(new Label("No scores yet"));
            if (!entry.getValue().getItems().isEmpty()) {
                entry.getValue().getSelectionModel().selectFirst();
            }
        }
        status.setText(switch (board.health()) {
            case OK -> "";
            case PARTIAL -> "Some saved entries could not be read.";
            case MALFORMED -> "The saved leaderboard is damaged. The original file was kept.";
        });
        updateDate();
    }

    void showStatus(String message) {
        modes.getSelectionModel().selectFirst();
        status.setText(message);
        for (var table : tables.values()) {
            table.getItems().clear();
            table.setPlaceholder(new Label(message));
        }
        updateDate();
    }

    private void updateDate() {
        Tab tab = modes.getSelectionModel().getSelectedItem();
        HighScore entry = tables.values().stream().filter(table -> tab != null && tab.getContent() == table)
                .map(table -> table.getSelectionModel().getSelectedItem()).filter(java.util.Objects::nonNull)
                .findFirst().orElse(null);
        date.setText(entry == null ? "" : entry.name() + "  |  "
                + entry.completedAt().atZone(ZoneId.systemDefault()).toLocalDate());
    }

    private static String rank(int position) {
        return position + switch (position) {
            case 1 -> "ST";
            case 2 -> "ND";
            case 3 -> "RD";
            default -> "TH";
        };
    }

    private static String modeName(HighScore.Mode mode) {
        return mode == HighScore.Mode.CLASSIC ? "Classic" : "Challenge";
    }

    private static TableColumn<HighScore, String> column(String title, double width, Pos alignment,
            Function<HighScore, String> value) {
        TableColumn<HighScore, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setSortable(false);
        column.setReorderable(false);
        column.setResizable(false);
        column.setGraphic(LeaderboardPixels.draw(title, 2, Color.WHITE));
        column.getStyleClass().add("bitmap-column");
        if (alignment == Pos.CENTER_RIGHT) {
            column.getStyleClass().add("bitmap-score");
        }
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setCellFactory(ignored -> new TableCell<>() {
            {
                setAlignment(alignment);
                column.getTableView().getSelectionModel().selectedIndexProperty()
                        .addListener((property, before, after) -> paint());
                widthProperty().addListener((property, before, after) -> paint());
            }

            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                paint();
            }

            private void paint() {
                String text = isEmpty() ? null : getItem();
                setAccessibleText(text);
                if (text == null || !LeaderboardPixels.supports(text) || text.length() * 12 > getWidth() - 12) {
                    setText(text);
                    setGraphic(null);
                } else {
                    setText(null);
                    boolean selected = getTableView().getSelectionModel().isSelected(getIndex());
                    setGraphic(LeaderboardPixels.draw(text, 2, selected ? Color.YELLOW : Color.WHITE));
                }
            }
        });
        return column;
    }
}
