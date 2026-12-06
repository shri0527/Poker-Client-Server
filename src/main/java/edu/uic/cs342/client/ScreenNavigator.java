package edu.uic.cs342.client;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Region;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

/**
 * Owns the Scene. A permanent shell holds the header (title, connection pill, Theme, Rules, Quit), the
 * current screen, and two in-window popups (error, connection lost). Screens swap as the {@link GameClient}
 * state changes. Everything here runs on the JavaFX thread: GameClient only notifies listeners on the UI executor.
 */
public final class ScreenNavigator {

    public enum Theme {
        CLASSIC("theme-classic.css", "Classic"),
        DARK("theme-dark.css", "Dark");

        private final String file;
        private final String label;

        Theme(String file, String label) {
            this.file = file;
            this.label = label;
        }

        Theme other() {
            return this == CLASSIC ? DARK : CLASSIC;
        }
    }

    private static final String BASE = "/edu/uic/cs342/client/";

    private final Stage stage;
    private final GameClient client;
    private final StackPane shell = new StackPane();
    private final BorderPane page = new BorderPane();
    private final HeaderBar header = new HeaderBar();
    private final Scene scene = new Scene(shell, 1120, 780);

    private final StackPane errorOverlay = new StackPane();
    private final Label errorTitle = new Label();
    private final Label errorMessage = new Label();
    private final StackPane lostOverlay = new StackPane();
    private final Label lostMessage = new Label();
    private final Button reconnectButton = new Button("Reconnect");

    private final StackPane confirmOverlay = new StackPane();
    private final Label confirmTitle = new Label();
    private final Label confirmMessage = new Label();
    private final Button confirmCancel = new Button("Cancel");
    private final Button confirmOk = new Button();
    private Runnable onConfirm;

    private boolean reduceMotion;
    private boolean introPending;
    private boolean showHints = true;
    private Theme theme = Theme.CLASSIC;
    private GameClient.Screen shown;
    private ScreenController controller;
    private boolean rulesOpen;

    public ScreenNavigator(Stage stage, GameClient client) {
        this.stage = stage;
        this.client = client;
        shell.getStyleClass().add("screen");
        page.setPadding(new Insets(16, 32, 32, 32));
        page.setTop(header);
        BorderPane.setMargin(header, new Insets(0, 0, 12, 0));
        buildErrorOverlay();
        buildLostOverlay();
        buildConfirmOverlay();
        shell.getChildren().addAll(page, errorOverlay, lostOverlay, confirmOverlay);
        applyTheme();
        header.onTheme(this::toggleTheme, theme.other().label);
        header.onRules(this::showRules);
        header.onBack(this::closeRules);
        header.onQuit(this::requestQuit);
        header.onToggles(on -> { reduceMotion = on; }, on -> { showHints = on; refreshCurrent(); });
        stage.setMinWidth(1120);
        stage.setMinHeight(720);
    }

    public void start() {
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (client.isOnline()) {
                e.consume();
                confirm("Quit the game?", "You will leave the table and close the game.", "Quit", this::quit);
            }
        });
        client.addListener(this::onChange);
        show(client.screen());
        updateOverlays();
        stage.show();
    }

    public GameClient.Screen currentScreen() {
        return shown;
    }

    // ------------------------------------------------------------------ reacting to client changes

    private void onChange() {
        header.update(client);
        updateOverlays();
        if (rulesOpen) {
            return;
        }
        if (client.screen() != shown) {
            show(client.screen());
        } else if (controller != null) {
            controller.refresh();
        }
    }

    private void show(GameClient.Screen screen) {
        String file = switch (screen) {
            case MENU -> "menu.fxml";
            case CONNECTION -> "connection.fxml";
            case GAME -> "game.fxml";
            case RESULTS -> "results.fxml";
        };
        load(file);
        shown = screen;
        stage.setTitle("Three Card Poker");
        header.setHintsVisible(screen == GameClient.Screen.GAME);
        if (page.getCenter() != null) {
            Animations.screenFadeIn(page.getCenter(), reduceMotion);
        }
        header.update(client);
        switch (screen) {
            case MENU -> header.configure(false, false, false, false);
            case CONNECTION -> header.configure(true, false, true, false);
            default -> header.configure(true, true, true, false);
        }
    }

    private void load(String file) {
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource(BASE + file), "Missing " + file));
        loader.setControllerFactory(type -> {
            try {
                try {
                    return type.getConstructor(GameClient.class, ScreenNavigator.class).newInstance(client, this);
                } catch (NoSuchMethodException e) {
                    return type.getConstructor(GameClient.class).newInstance(client);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot create controller " + type, e);
            }
        });
        try {
            Parent root = loader.load();
            Object c = loader.getController();
            controller = c instanceof ScreenController sc ? sc : null;
            page.setCenter(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load " + file, e);
        }
    }

    // ------------------------------------------------------------------ rules, theme, quit

    public void showRules() {
        if (rulesOpen) {
            return;
        }
        rulesOpen = true;
        load("rules.fxml");
        controller = null;
        header.setHintsVisible(false);
        header.configure(true, false, true, true);
    }

    public void closeRules() {
        if (!rulesOpen) {
            return;
        }
        rulesOpen = false;
        show(client.screen());
    }

    public boolean isRulesOpen() {
        return rulesOpen;
    }

    private void toggleTheme() {
        theme = theme.other();
        applyTheme();
        header.onTheme(this::toggleTheme, theme.other().label);
    }

    private void applyTheme() {
        scene.getStylesheets().setAll(css("client.css"), css(theme.file));
    }

    private String css(String name) {
        return Objects.requireNonNull(getClass().getResource(BASE + name), "Missing " + name).toExternalForm();
    }

    /** Leaves the table politely (sends QUIT) and closes the application. */
    public void quit() {
        if (client.isOnline()) {
            client.disconnect();
        }
        Platform.exit();
    }

    // ------------------------------------------------------------------ popups

    private void buildErrorOverlay() {
        errorOverlay.getStyleClass().add("modal-backdrop");
        errorOverlay.setId("errorOverlay");
        Label icon = new Label("⚠");
        icon.getStyleClass().add("modal-icon");
        errorTitle.getStyleClass().add("modal-title");
        errorTitle.setId("errorTitle");
        errorMessage.getStyleClass().add("modal-text");
        errorMessage.setId("errorMessage");
        errorMessage.setWrapText(true);
        Button cont = new Button("Continue");
        cont.setId("errorContinueButton");
        cont.getStyleClass().addAll("pill-button", "modal-button");
        cont.setDefaultButton(true);
        cont.setOnAction(e -> client.dismissError());
        VBox card = new VBox(14, icon, errorTitle, errorMessage, cont);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("modal-card");
        card.setMaxSize(560, 380);
        errorOverlay.getChildren().add(card);
        errorOverlay.setVisible(false);
    }

    private void buildLostOverlay() {
        lostOverlay.getStyleClass().add("modal-backdrop");
        lostOverlay.setId("lostOverlay");
        Label icon = new Label("✕");
        icon.getStyleClass().add("modal-icon");
        Label title = new Label("Connection Lost");
        title.getStyleClass().add("modal-title");
        lostMessage.getStyleClass().add("modal-text");
        lostMessage.setId("lostLabel");
        lostMessage.setWrapText(true);
        reconnectButton.setId("reconnectButton");
        reconnectButton.getStyleClass().addAll("pill-button", "modal-button");
        reconnectButton.setOnAction(e -> client.reconnect());
        Button back = new Button("Back to connection");
        back.setId("backButton");
        back.getStyleClass().addAll("pill-button", "modal-button");
        back.setOnAction(e -> client.backToConnection());
        HBox buttons = new HBox(14, reconnectButton, back);
        buttons.setAlignment(Pos.CENTER);
        VBox card = new VBox(14, icon, title, lostMessage, buttons);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("modal-card");
        card.setMaxSize(620, 400);
        lostOverlay.getChildren().add(card);
        lostOverlay.setVisible(false);
    }

    private void updateOverlays() {
        boolean lost = client.lostPopupVisible();
        lostOverlay.setVisible(lost);
        if (lost) {
            lostMessage.setText(client.reconnecting() ? "Reconnecting…" : client.connectionMessage());
            reconnectButton.setDisable(client.reconnecting());
        }
        boolean err = !lost && !client.errorMessage().isBlank();
        errorOverlay.setVisible(err);
        if (err) {
            errorTitle.setText(client.errorTitle());
            errorMessage.setText(client.errorMessage());
        }
    }

    /** Turns on the one-time loading intro for the first menu screen (off by default so tests are not delayed). */
    public void enableIntro() {
        introPending = true;
    }

    /** True once, the first time the menu asks, if the intro was enabled. */
    public boolean takeIntro() {
        boolean take = introPending;
        introPending = false;
        return take;
    }

    public javafx.scene.Node headerNode() {
        return header;
    }

    public boolean isReduceMotion() {
        return reduceMotion;
    }

    public boolean isShowHints() {
        return showHints;
    }

    private void refreshCurrent() {
        if (controller != null) {
            controller.refresh();
        }
    }

    // ------------------------------------------------------------------ in-window confirmation

    /** Quit asks first when it would drop a live connection. */
    public void requestQuit() {
        if (client.isOnline()) {
            confirm("Quit the game?", "You will leave the table and close the game.", "Quit", this::quit);
        } else {
            quit();
        }
    }

    public void confirm(String title, String message, String confirmText, Runnable action) {
        confirmTitle.setText(title);
        confirmMessage.setText(message);
        confirmOk.setText(confirmText);
        onConfirm = action;
        page.setDisable(true);
        confirmOverlay.setVisible(true);
        confirmCancel.requestFocus();
    }

    private void closeConfirm(boolean confirmed) {
        confirmOverlay.setVisible(false);
        page.setDisable(false);
        Runnable action = confirmed ? onConfirm : null;
        onConfirm = null;
        if (action != null) {
            action.run();
        }
    }

    private void buildConfirmOverlay() {
        confirmOverlay.setId("confirmOverlay");
        Label icon = new Label("\u26A0");
        icon.getStyleClass().add("modal-icon");
        confirmTitle.getStyleClass().addAll("modal-title", "confirm-title");
        confirmTitle.setWrapText(true);
        confirmTitle.setTextAlignment(TextAlignment.CENTER);
        confirmMessage.getStyleClass().add("modal-text");
        confirmMessage.setWrapText(true);
        confirmCancel.setId("confirmCancelButton");
        confirmOk.setId("confirmOkButton");
        confirmCancel.getStyleClass().addAll("pill-button", "modal-button");
        confirmOk.getStyleClass().addAll("pill-button", "modal-button-secondary");
        confirmCancel.setOnAction(e -> closeConfirm(false));
        confirmOk.setOnAction(e -> closeConfirm(true));
        HBox buttons = new HBox(14, confirmCancel, confirmOk);
        buttons.setAlignment(Pos.CENTER);
        VBox card = new VBox(14, icon, confirmTitle, confirmMessage, buttons);
        card.getStyleClass().add("modal-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(520, Region.USE_PREF_SIZE);
        confirmOverlay.getStyleClass().add("modal-backdrop");
        confirmOverlay.getChildren().add(card);
        confirmOverlay.setVisible(false);
        confirmOverlay.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                closeConfirm(false);
            }
        });
    }
}
