package com.example.superplanningapp.ui;

import javafx.animation.AnimationTimer;
import javafx.beans.value.ObservableValue;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.concurrent.ThreadLocalRandom;

/** A single transparent canvas, active only while its window is on screen. */
public final class Snowfall extends Region {
    private static final int MAX_FLAKES = 96;
    private static final Color SNOW = Color.web("#fffaf1");
    private static final Color ICE = Color.web("#7799b4");
    private final Canvas canvas = new Canvas();
    private final Flake[] flakes = new Flake[MAX_FLAKES];
    private final boolean onIllustration;
    private final ObservableValue<Boolean> active;
    private long lastFrame;

    private final AnimationTimer timer = new AnimationTimer() {
        @Override public void handle(long now) {
            if (lastFrame != 0 && now - lastFrame < 32_000_000L) return;
            double dt = lastFrame == 0 ? 0 : Math.min(0.08, (now - lastFrame) / 1e9);
            lastFrame = now;
            draw(dt);
        }
    };

    public Snowfall(boolean onIllustration) {
        this.onIllustration = onIllustration;
        getStyleClass().add("snowfall");
        setMouseTransparent(true);
        setFocusTraversable(false);
        setMinSize(0, 0);
        getChildren().add(canvas);
        for (int i = 0; i < flakes.length; i++) flakes[i] = new Flake();

        ObservableValue<Boolean> showing = sceneProperty().flatMap(Scene::windowProperty)
                .flatMap(window -> window instanceof Stage stage
                        ? window.showingProperty().and(stage.iconifiedProperty().not())
                        : window.showingProperty());
        active = showing.flatMap(visible -> visible ? Theme.snowProperty() : null)
                .orElse(false);
        active.subscribe(enabled -> {
            lastFrame = 0;
            if (enabled) {
                timer.start();
            } else {
                timer.stop();
                canvas.getGraphicsContext2D().clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
            }
        });
    }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
    }

    private void draw(double dt) {
        double w = canvas.getWidth(), h = canvas.getHeight();
        if (w < 1 || h < 1) return;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        g.setFill(onIllustration || Theme.isDark() ? SNOW : ICE);
        int count = Math.min(MAX_FLAKES, Math.max(12, (int) (w * h / 9000)));
        for (int i = 0; i < count; i++) {
            Flake flake = flakes[i];
            flake.y = (flake.y + dt * flake.speed / h) % 1;
            flake.phase += dt * 0.7;
            flake.x = (flake.x + dt * 7 / w) % 1;
            g.setGlobalAlpha(flake.opacity * (onIllustration ? 1 : 0.58));
            g.fillOval(flake.x * w + Math.sin(flake.phase) * 8, flake.y * (h + 8) - 4,
                    flake.size, flake.size);
        }
    }

    private static final class Flake {
        private double x = ThreadLocalRandom.current().nextDouble();
        private double y = ThreadLocalRandom.current().nextDouble();
        private double phase = x * 12;
        private final double size = ThreadLocalRandom.current().nextDouble(2, 5);
        private final double speed = 8 + size * 8;
        private final double opacity = ThreadLocalRandom.current().nextDouble(0.45, 0.9);
    }
}
