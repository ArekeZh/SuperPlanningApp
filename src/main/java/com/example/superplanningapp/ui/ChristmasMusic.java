package com.example.superplanningapp.ui;

import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.layout.*;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.stage.Window;
import javafx.util.Duration;

public final class ChristmasMusic extends StackPane {
    private static final String PLAY = "M7 4l13 8-13 8z";
    private static final String PAUSE = "M8 4v16M16 4v16";
    private final Button toggle = Ui.iconButton(PLAY, "Воспроизвести");
    private final Slider position = new Slider();
    private final Region cover = new Region();
    private final VBox details;
    private final ObservableValue<Boolean> showing = sceneProperty().flatMap(Scene::windowProperty)
            .flatMap(Window::showingProperty).orElse(false);
    private MediaPlayer player;
    private boolean enabled = Theme.musicEnabled();
    private boolean updating;

    public ChristmasMusic() {
        StackPane village = Ui.village("winter-footer");
        village.setEffect(new GaussianBlur(2.5));
        Region shade = new Region();
        shade.getStyleClass().add("music-shade");
        cover.getStyleClass().add("music-cover");
        Ui.fix(cover, 48);

        position.setAccessibleText("Позиция воспроизведения");
        position.setMinWidth(0);
        position.setBlockIncrement(5);
        position.valueProperty().addListener((obs, old, value) -> {
            if (!updating && !position.isValueChanging()) seek();
        });
        position.valueChangingProperty().addListener((obs, was, dragging) -> { if (!dragging) seek(); });
        details = new VBox(2, Ui.label("Last Christmas", "music-title"), Ui.label("Wham!", "music-artist"), position);
        details.setMinWidth(0);
        HBox.setHgrow(details, Priority.ALWAYS);
        toggle.getStyleClass().add("music-toggle");
        toggle.setOnAction(event -> {
            enabled = !enabled;
            Theme.setMusicEnabled(enabled);
            if (enabled) player.play(); else player.pause();
            updateButton();
        });
        HBox controls = new HBox(10, cover, details, toggle);
        controls.setAlignment(Pos.CENTER);
        controls.getStyleClass().add("music-controls");
        getChildren().addAll(village, shade, controls);
        setMinHeight(82);
        setPrefHeight(96);
        Ui.clip(this);
        showing.subscribe(visible -> { if (visible) open(); else close(); });
    }

    public void setCompact(boolean compact) {
        for (Region item : new Region[]{cover, details}) {
            item.setManaged(!compact);
            item.setVisible(!compact);
        }
    }

    private void open() {
        try {
            var url = ChristmasMusic.class.getResource("/com/example/superplanningapp/music/last-christmas.mp3");
            MediaPlayer media = new MediaPlayer(new Media(url.toExternalForm()));
            player = media;
            media.volumeProperty().bind(Theme.musicVolumeProperty().divide(100));
            media.setCycleCount(MediaPlayer.INDEFINITE);
            media.setOnError(() -> { if (player == media) unavailable(); });
            media.setOnReady(() -> {
                if (player != media) return;
                position.setMax(media.getMedia().getDuration().toSeconds());
                position.setDisable(false);
                toggle.setDisable(false);
                updateButton();
                if (enabled) media.play();
            });
            media.currentTimeProperty().addListener((obs, old, time) -> {
                if (player != media || position.isPressed() || position.isValueChanging()) return;
                updating = true;
                position.setValue(time.toSeconds());
                updating = false;
            });
        } catch (MediaException ex) {
            unavailable();
        }
    }

    private void seek() {
        if (player != null && !position.isDisabled()) player.seek(Duration.seconds(position.getValue()));
    }

    private void updateButton() {
        String action = enabled ? "Пауза" : "Воспроизвести";
        toggle.setGraphic(Icons.of(enabled ? PAUSE : PLAY, 16));
        toggle.setAccessibleText(action + " · Last Christmas — Wham!");
        toggle.setTooltip(Ui.tip(action));
    }

    private void unavailable() {
        close();
        toggle.setAccessibleText("Музыка недоступна");
        toggle.setTooltip(Ui.tip("Не удалось воспроизвести MP3"));
    }

    private void close() {
        MediaPlayer previous = player;
        player = null;
        if (previous != null) {
            previous.volumeProperty().unbind();
            previous.dispose();
        }
        toggle.setDisable(true);
        position.setDisable(true);
    }
}
