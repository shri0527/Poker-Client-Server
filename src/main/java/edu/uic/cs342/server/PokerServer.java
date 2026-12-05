package edu.uic.cs342.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The TCP server. Kept independent of JavaFX: it reports everything through
 * ServerEventListener, so it could run without any user interface.
 *
 * Threads:
 *  - start() returns immediately; the ServerSocket is opened and accept() runs on a
 *    separate "accept" worker thread, so the JavaFX Application Thread never blocks.
 *  - Every accepted client gets its own ClientHandler thread.
 *
 * Shared state touched by several threads:
 *  - registry (ClientRegistry): synchronized internally,
 *  - running / serverSocket: volatile, so stop() on one thread is seen by the accept thread,
 *  - nextClientId: AtomicInteger, so ids are never handed out twice.
 */
public class PokerServer {

    private static final int FIRST_CLIENT_ID = 101;

    private final int port;
    private final ClientRegistry registry;
    private final ServerEventListener listener;
    private final AtomicInteger nextClientId = new AtomicInteger(FIRST_CLIENT_ID);

    private volatile boolean running;
    private volatile ServerSocket serverSocket;
    private Thread acceptThread;

    public PokerServer(int port, ServerEventListener listener) {
        this(port, new ClientRegistry(), listener);
    }

    public PokerServer(int port, ClientRegistry registry, ServerEventListener listener) {
        this.port = port;
        this.registry = registry;
        this.listener = listener;
    }

    /** Starts listening on a background thread. Safe to call from the JavaFX thread. */
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        acceptThread = new Thread(this::acceptLoop, "poker-accept-" + port);
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    /** Runs on the accept thread. */
    private void acceptLoop() {
        try (ServerSocket ss = new ServerSocket(port)) {
            serverSocket = ss;
            listener.onServerStatus(true, port);
            listener.onLog("Server listening on port " + port + ".");

            while (running) {
                Socket socket = ss.accept();          // blocks until a client connects
                int id = nextClientId.getAndIncrement();
                ClientHandler handler = new ClientHandler(id, socket, registry, listener);
                String address = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
                registry.add(new ClientInfo(id, address, handler));

                listener.onLog("Client #" + id + " connected from " + address + ".");
                listener.onClientsChanged(registry.describeAll());

                Thread worker = new Thread(handler, "poker-client-" + id);
                worker.setDaemon(true);
                worker.start();
            }
        } catch (SocketException e) {
            // Expected when stop() closes the ServerSocket while accept() is waiting.
            if (running) {
                listener.onError("Server socket error: " + e.getMessage());
            }
        } catch (IOException e) {
            listener.onError("Could not listen on port " + port + ": " + e.getMessage());
        } finally {
            running = false;
            serverSocket = null;
            listener.onServerStatus(false, port);
        }
    }

    /** Stops accepting, tells every client the server is shutting down, and closes them. */
    public synchronized void stop() {
        if (!running && serverSocket == null) {
            return;
        }
        running = false;
        ServerSocket ss = serverSocket;
        if (ss != null) {
            try {
                ss.close();                           // unblocks accept()
            } catch (IOException e) {
                listener.onError("Error closing server socket: " + e.getMessage());
            }
        }
        for (ClientInfo c : registry.removeAll()) {
            c.getHandler().shutdown("Server is shutting down.");
        }
        listener.onClientsChanged(registry.describeAll());
        listener.onLog("Server stopped. All clients disconnected.");
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        return port;
    }

    public ClientRegistry getRegistry() {
        return registry;
    }
}
