package edu.uic.cs342.client;

/**
 * The client's only view of the network. {@link TcpClient} is the real implementation;
 * tests substitute a fake that feeds in predictable server messages.
 * Neither method may block the caller: all socket work happens on worker threads.
 */
public interface NetworkClient {
    /** Starts connecting in the background. Results arrive through the listener. */
    void connect(String host, int port, NetworkListener listener);

    /** Queues one protocol line (no newline needed). Never blocks the caller. */
    void send(String message);

    /** Closes the connection. After this call the listener is no longer notified. */
    void close();
}
