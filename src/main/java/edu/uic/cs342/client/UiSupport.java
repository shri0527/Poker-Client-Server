package edu.uic.cs342.client;

import javafx.scene.control.Label;
import javafx.scene.layout.Pane;

import java.util.List;

/** Small display helpers shared by the controllers. No game rules live here. */
final class UiSupport {
    private UiSupport() { }

    /** "+$5", "-$5" or "$0". */
    static String signed(int amount) {
        if (amount > 0) return "+$" + amount;
        if (amount < 0) return "-$" + Math.abs(amount);
        return "$0";
    }

    /** Face-down cards: `count` of them. */
    static void fillBacks(Pane row, int count, boolean large) {
        row.getChildren().clear();
        for (int i = 0; i < count; i++) {
            row.getChildren().add(CardView.back(large));
        }
    }

    /** Face-up cards for the given codes. */
    static void fillFaces(Pane row, List<String> codes, boolean large) {
        row.getChildren().clear();
        for (String code : codes) {
            row.getChildren().add(CardView.front(code, large));
        }
    }

    static List<CardView> views(Pane row) {
        return row.getChildren().stream().map(n -> (CardView) n).toList();
    }

    static void setBar(Label bar, String text, boolean error) {
        bar.setText(text);
        bar.getStyleClass().remove("status-bar-error");
        if (error) {
            bar.getStyleClass().add("status-bar-error");
        }
    }
}
