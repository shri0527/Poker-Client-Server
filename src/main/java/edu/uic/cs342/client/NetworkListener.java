package edu.uic.cs342.client;

/**
 * Callbacks from a {@link NetworkClient}. They are invoked on a NETWORK WORKER THREAD,
 * never on the JavaFX Application Thread, so implementations must hand the work to the UI
 * thread before touching any shared or UI state ({@link GameClient} does this).
 */
public interface NetworkListener {
    /** The socket connected successfully. */
    void onConnected();

    /** One complete line (without the newline) arrived from the server. */
    void onMessage(String line);

    /** The connection could not be made, was lost, or was closed by the server. */
    void onDisconnected(String reason);
}
