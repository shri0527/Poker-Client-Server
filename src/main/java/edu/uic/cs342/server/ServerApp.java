package edu.uic.cs342.server;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ServerApp extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        var url = ServerApp.class.getResource("/edu/uic/cs342/server/server.fxml");
        FXMLLoader loader = new FXMLLoader(url);
        Parent root = loader.load();
        ServerController controller = loader.getController();
        var scene = new Scene(root, 760, 520);
        scene.getStylesheets().add(
            ServerApp.class.getResource("/edu/uic/cs342/server/server.css").toExternalForm()
        );
        stage.setTitle("CS 342 — Three Card Poker Server");
        stage.setScene(scene);
        // Close the server socket and all client connections when the window closes.
        stage.setOnCloseRequest(e -> controller.shutdown());
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
