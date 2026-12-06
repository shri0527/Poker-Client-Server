package edu.uic.cs342.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Real TCP implementation of {@link NetworkClient}. It has no JavaFX dependency.
 *
 * Threads: one "reader" thread per connection does connect() and then the blocking read loop;
 * one single-thread "writer" executor sends queued messages, so {@link #send} returns
 * immediately even when the network is slow. Callers (the FX thread) never touch the socket.
 */
public class TcpClient implements NetworkClient {

    private static final int CONNECT_TIMEOUT_MS = 4000;

    /** Everything belonging to one connection attempt; a new one is created per connect(). */
    private static final class Connection {
        final Socket socket = new Socket();
        final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "tcp-writer");
            t.setDaemon(true);
            return t;
        });
        volatile PrintWriter out;
        volatile boolean closedByUs;
    }

    private Connection current;   // guarded by this

    @Override
    public void connect(String host, int port, NetworkListener listener) {
        Connection c = new Connection();
        synchronized (this) {
            closeCurrent();
            current = c;
        }
        Thread reader = new Thread(() -> run(c, host, port, listener), "tcp-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void run(Connection c, String host, int port, NetworkListener listener) {
        String reason = "The server closed the connection.";
        try {
            c.socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            c.out = new PrintWriter(new OutputStreamWriter(c.socket.getOutputStream(), StandardCharsets.UTF_8), true);
            if (c.closedByUs) {
                return;
            }
            listener.onConnected();
            BufferedReader in = new BufferedReader(new InputStreamReader(c.socket.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while (!c.closedByUs && (line = in.readLine()) != null) {
                listener.onMessage(line);
            }
        } catch (IOException e) {
            reason = c.out == null
                    ? "Could not connect to " + host + ":" + port + " (" + describe(e) + ")."
                    : "Connection lost (" + describe(e) + ").";
        } finally {
            boolean ours = c.closedByUs;
            closeQuietly(c);
            if (!ours) {
                listener.onDisconnected(reason);
            }
        }
    }

    @Override
    public void send(String message) {
        Connection c;
        synchronized (this) {
            c = current;
        }
        if (c == null || c.closedByUs) {
            return;
        }
        try {
            c.writer.execute(() -> {
                PrintWriter out = c.out;
                if (out != null) {
                    out.println(message);   // PrintWriter(autoflush) flushes on println
                    if (out.checkError()) {
                        closeQuietly(c);    // makes the reader thread notice and report the loss
                    }
                }
            });
        } catch (RuntimeException rejected) {
            // writer already shut down: connection is gone, the reader reports it
        }
    }

    @Override
    public synchronized void close() {
        closeCurrent();
    }

    private void closeCurrent() {
        if (current != null) {
            Connection c = current;
            current = null;
            c.closedByUs = true;
            c.writer.shutdown();            // lets a queued QUIT message finish sending first
            Thread closer = new Thread(() -> {
                try {
                    c.writer.awaitTermination(500, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                closeQuietly(c);
            }, "tcp-closer");
            closer.setDaemon(true);
            closer.start();
        }
    }

    private static void closeQuietly(Connection c) {
        c.writer.shutdown();
        try {
            c.socket.close();
        } catch (IOException ignored) {
            // nothing useful to do
        }
    }

    private static String describe(IOException e) {
        String m = e.getMessage();
        return (m == null || m.isBlank()) ? e.getClass().getSimpleName() : m;
    }
}
