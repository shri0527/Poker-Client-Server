package edu.uic.cs342.client;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/** Header shared by every screen: title, connection status pill, Theme, Rules, Back and Quit. */
public class HeaderBar extends HBox {

    private final Label title = new Label("Three Card Poker");
    private final Label statusPill = new Label();
    private final Button themeButton = new Button();
    private final Button rulesButton = new Button("Rules");
    private final Button backButton = new Button("Back");
    private final Button quitButton = new Button("Quit");
    private final CheckBox motionBox = new CheckBox("Reduce motion");
    private final CheckBox hintsBox = new CheckBox("Show hints");

    public HeaderBar() {
        getStyleClass().add("header-bar");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);
        title.getStyleClass().add("app-title");
        statusPill.getStyleClass().add("conn-pill");
        statusPill.setId("statusPill");
        rulesButton.setId("rulesButton");
        backButton.setId("rulesBackButton");
        quitButton.setId("quitButton");
        themeButton.setId("themeButton");
        for (Button b : new Button[]{themeButton, rulesButton, backButton, quitButton}) {
            b.getStyleClass().add("pill-button");
        }
        motionBox.setId("reduceMotionBox");
        hintsBox.setId("hintsBox");
        hintsBox.setSelected(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().addAll(title, spacer, hintsBox, motionBox, statusPill, themeButton, rulesButton, backButton, quitButton);
    }

    /** Chooses which parts show on the current screen. */
    public void configure(boolean showTitle, boolean showRules, boolean showQuit, boolean showBack) {
        set(title, showTitle);
        set(rulesButton, showRules);
        set(quitButton, showQuit);
        set(backButton, showBack);
    }

    public void onTheme(Runnable r, String nextThemeName) {
        themeButton.setText("Theme: " + nextThemeName);
        themeButton.setOnAction(e -> r.run());
    }

    /** Wires the two checkboxes; each callback receives the new value. */
    public void onToggles(java.util.function.Consumer<Boolean> motion, java.util.function.Consumer<Boolean> hints) {
        motionBox.setOnAction(e -> motion.accept(motionBox.isSelected()));
        hintsBox.setOnAction(e -> hints.accept(hintsBox.isSelected()));
    }

    /** "Show hints" only makes sense on the table screen. */
    public void setHintsVisible(boolean visible) {
        set(hintsBox, visible);
    }

    public void onRules(Runnable r) { rulesButton.setOnAction(e -> r.run()); }
    public void onBack(Runnable r) { backButton.setOnAction(e -> r.run()); }
    public void onQuit(Runnable r) { quitButton.setOnAction(e -> r.run()); }

    /** Updates the connection pill from the client state. */
    public void update(GameClient c) {
        statusPill.getStyleClass().removeAll("conn-pill-ok", "conn-pill-lost", "conn-pill-off");
        switch (c.connection()) {
            case ONLINE -> {
                statusPill.setText("● Connected: " + c.host() + ":" + c.port());
                statusPill.getStyleClass().add("conn-pill-ok");
            }
            case CONNECTING, JOINING -> {
                statusPill.setText("◌ Connecting…");
                statusPill.getStyleClass().add("conn-pill-off");
            }
            case LOST -> {
                statusPill.setText("✕ Disconnected");
                statusPill.getStyleClass().add("conn-pill-lost");
            }
            default -> {
                statusPill.setText("○ Not connected");
                statusPill.getStyleClass().add("conn-pill-off");
            }
        }
    }

    private static void set(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }
}
