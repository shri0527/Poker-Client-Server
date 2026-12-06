package edu.uic.cs342.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A stand-in for {@link TcpClient} used by the tests. It opens no sockets and has no timing:
 * the test decides exactly which server message arrives and when.
 */
class FakeNetworkClient implements NetworkClient {
    final List<String> sent = new CopyOnWriteArrayList<>();
    volatile NetworkListener listener;
    volatile int connectCalls;
    volatile boolean closed;
    volatile String failConnectWith;      // when set, connect() fails with this reason

    @Override
    public void connect(String host, int port, NetworkListener l) {
        connectCalls++;
        closed = false;
        listener = l;
        if (failConnectWith != null) {
            l.onDisconnected(failConnectWith);
        } else {
            l.onConnected();
        }
    }

    @Override
    public void send(String message) {
        sent.add(message);
    }

    @Override
    public void close() {
        closed = true;
    }

    /** Pretend the server sent this line. */
    void serverSays(String line) {
        listener.onMessage(line);
    }

    /** Pretend the connection dropped. */
    void drop(String reason) {
        listener.onDisconnected(reason);
    }
}
