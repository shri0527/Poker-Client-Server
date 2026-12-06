package edu.uic.cs342.client;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Four-step progress indicator (Betting, Decision, Reveal, Results). Completed steps get a check mark
 * and the current step is bold, so progress is not shown by color alone. It only displays the phase the server reported.
 */
public class PhaseTracker extends HBox {

    private static final String[] NAMES = {"Betting", "Decision", "Reveal", "Results"};

    private final Region[] bars = new Region[NAMES.length];
    private final Label[] labels = new Label[NAMES.length];

    public PhaseTracker() {
        setSpacing(14);
        setAlignment(Pos.CENTER);
        for (int i = 0; i < NAMES.length; i++) {
            Region bar = new Region();
            bar.getStyleClass().add("phase-bar");
            bar.setMinHeight(10);
            bar.setPrefHeight(10);
            bar.setMaxWidth(Double.MAX_VALUE);
            Label label = new Label(NAMES[i]);
            label.getStyleClass().add("phase-label");
            VBox box = new VBox(4, bar, label);
            box.setAlignment(Pos.CENTER);
            HBox.setHgrow(box, Priority.ALWAYS);
            box.setMaxWidth(Double.MAX_VALUE);
            getChildren().add(box);
            bars[i] = bar;
            labels[i] = label;
        }
        setStep(0);
    }

    /** Server phase to step: BETTING = 0, DECISION = 1, RESULTS = 3 (the dealer reveal is part of the result). */
    public static int stepFor(String phase) {
        return switch (phase) {
            case "DECISION" -> 1;
            case "RESULTS" -> 3;
            default -> 0;
        };
    }

    public void setStep(int current) {
        for (int i = 0; i < NAMES.length; i++) {
            bars[i].getStyleClass().removeAll("phase-bar-done", "phase-bar-current", "phase-bar-upcoming");
            labels[i].getStyleClass().remove("phase-label-current");
            if (i < current) {
                bars[i].getStyleClass().add("phase-bar-done");
                labels[i].setText("✓ " + NAMES[i]);
            } else if (i == current) {
                bars[i].getStyleClass().add("phase-bar-current");
                labels[i].getStyleClass().add("phase-label-current");
                labels[i].setText(NAMES[i]);
            } else {
                bars[i].getStyleClass().add("phase-bar-upcoming");
                labels[i].setText(NAMES[i]);
            }
        }
        setAccessibleText("Round progress: step " + (current + 1) + " of " + NAMES.length + ", " + NAMES[current]);
    }
}
