package edu.uic.cs342.server;

import java.util.List;

/**
 * How the networking code reports events to the server's user interface.
 *
 * IMPORTANT: these methods are called from worker threads (the accept thread and the
 * ClientHandler threads), never from the JavaFX Application Thread. Implementations
 * that touch JavaFX controls must wrap that work in Platform.runLater().
 */
public interface ServerEventListener {

    /** Connection, disconnection and game-activity messages. */
    void onLog(String message);

    /** Network or protocol problems. */
    void onError(String message);

    /** The connected-client list changed; the list is a safe copy. */
    void onClientsChanged(List<String> clientDescriptions);

    /** The server started (running = true) or stopped (running = false). */
    void onServerStatus(boolean running, int port);
}
