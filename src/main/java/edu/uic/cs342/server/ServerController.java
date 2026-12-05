package edu.uic.cs342.server;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Controller for the server dashboard. It never does socket work itself:
 * PokerServer runs the networking on worker threads and calls the
 * ServerEventListener methods below, which use Platform.runLater() to update
 * the controls safely on the JavaFX Application Thread.
 */
public class ServerController implements ServerEventListener {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML private TextField portField;
    @FXML private Button startButton;
    @FXML private Button stopButton;
    @FXML private Label statusLabel;
    @FXML private Label clientCountLabel;
    @FXML private ListView<String> clientsList;
    @FXML private TextArea activityArea;

    private PokerServer server;

    @FXML
    private void initialize() {
        stopButton.setDisable(true);
    }

    @FXML
    private void handleStartServer() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            onError("Port must be a whole number.");
            return;
        }
        if (port < 1024 || port > 65535) {
            onError("Port must be between 1024 and 65535.");
            return;
        }
        startButton.setDisable(true);
        portField.setDisable(true);
        statusLabel.setText("Starting...");
        server = new PokerServer(port, this);
        server.start();   // returns immediately; accept() runs on its own thread
    }

    @FXML
    private void handleStopServer() {
        stopButton.setDisable(true);
        statusLabel.setText("Stopping...");
        PokerServer s = server;
        if (s != null) {
            // Closing sockets happens off the JavaFX thread so the window never freezes.
            Thread t = new Thread(s::stop, "poker-stop");
            t.setDaemon(true);
            t.start();
        }
    }

    /** Called when the window closes so no sockets are left open. */
    public void shutdown() {
        if (server != null) {
            server.stop();
        }
    }

    // ---------------- ServerEventListener (called from worker threads) ----------------

    @Override
    public void onLog(String message) {
        log(message);
    }

    @Override
    public void onError(String message) {
        log("ERROR: " + message);
    }

    @Override
    public void onClientsChanged(List<String> clientDescriptions) {
        showClients(clientDescriptions);
    }

    @Override
    public void onServerStatus(boolean running, int port) {
        Platform.runLater(() -> {
            if (running) {
                statusLabel.setText("Running on port " + port);
                startButton.setDisable(true);
                portField.setDisable(true);
                stopButton.setDisable(false);
            } else {
                statusLabel.setText("Stopped");
                startButton.setDisable(false);
                portField.setDisable(false);
                stopButton.setDisable(true);
            }
        });
    }

    /** Call this from any thread when adding a message to the server activity view. */
    public void log(String message) {
        String line = "[" + LocalTime.now().format(TIME) + "] " + message;
        Platform.runLater(() -> activityArea.appendText(line + System.lineSeparator()));
    }

    /** Update the connected-client display from networking threads safely. */
    public void showClients(List<String> clientNames) {
        Platform.runLater(() -> {
            clientsList.getItems().setAll(clientNames);
            clientCountLabel.setText("Connected clients: " + clientNames.size());
        });
    }
}
