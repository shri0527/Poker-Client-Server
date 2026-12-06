package edu.uic.cs342.client;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Connection screen: host, port and name, plus connection status and error feedback. */
public class ConnectionController implements ScreenController {
    private static final String HINT = "Enter the server address and your name, then press Connect.";

    private final GameClient client;

    @FXML private TextField hostField;
    @FXML private TextField portField;
    @FXML private TextField playerNameField;
    @FXML private Button connectButton;
    @FXML private Label statusLabel;
    @FXML private Label errorLabel;

    public ConnectionController(GameClient client) {
        this.client = client;
    }

    @FXML
    private void initialize() {
        if (!client.host().isBlank() && client.port() != 0) {
            hostField.setText(client.host());
            portField.setText(String.valueOf(client.port()));
        }
        playerNameField.setText(client.playerName());
        refresh();
    }

    @FXML
    private void handleConnect() {
        // Validates and starts a background connection; nothing here blocks the FX thread.
        client.connect(hostField.getText(), portField.getText(), playerNameField.getText());
    }

    @Override
    public void refresh() {
        boolean idle = client.canConnect();
        connectButton.setDisable(!idle);
        hostField.setDisable(!idle);
        portField.setDisable(!idle);
        playerNameField.setDisable(!idle);
        connectButton.setText(idle ? "Connect" : "Connecting…");

        boolean failed = client.connectionFailed();
        statusLabel.setText("Status: " + (idle ? "Not connected" : "Connecting…"));
        if (failed) {
            UiSupport.setBar(errorLabel, client.connectionMessage(), true);
        } else if (!idle) {
            UiSupport.setBar(errorLabel, client.connectionMessage(), false);
        } else {
            UiSupport.setBar(errorLabel, HINT, false);
        }
        String m = client.connectionMessage().toLowerCase();
        mark(hostField, failed && (m.contains("host") || m.contains("could not connect")));
        mark(portField, failed && (m.contains("port") || m.contains("could not connect")));
        mark(playerNameField, failed && m.contains("name"));
    }

    private static void mark(TextField f, boolean error) {
        f.getStyleClass().remove("field-error");
        if (error) {
            f.getStyleClass().add("field-error");
        }
    }
}
