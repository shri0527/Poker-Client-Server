package edu.uic.cs342.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

/** JavaFX client entry point. */
public class ClientApp extends Application {

    private GameClient client;

    @Override
    public void start(Stage stage) {
        // The real network client; tests build their own GameClient with a fake NetworkClient.
        client = new GameClient(new TcpClient(), Platform::runLater);
        ScreenNavigator nav = new ScreenNavigator(stage, client);
        nav.enableIntro();
        nav.start();
    }

    @Override
    public void stop() {
        if (client != null && client.isOnline()) {
            client.disconnect();   // sends QUIT so the server removes this player immediately
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
