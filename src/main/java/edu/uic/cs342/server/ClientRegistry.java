package edu.uic.cs342.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SHARED MUTABLE STATE: the collection of connected clients.
 *
 * Accessed by several threads at once:
 *  - the accept thread adds new clients,
 *  - each ClientHandler thread sets its player name and removes itself on disconnect,
 *  - the stop() call (from the JavaFX thread) reads and clears the collection.
 *
 * Thread-safety strategy: every method is synchronized on this registry object, so only
 * one thread can read or change the map at a time. Operations that need several steps
 * (check-then-act), such as "is this name taken? if not, take it", are done inside ONE
 * synchronized method, so no other thread can slip in between the check and the update.
 * Iteration is done on a copy (snapshot()) made while holding the lock, so callers can
 * loop over it safely while other threads keep adding and removing clients.
 *
 * A plain unprotected HashMap would be unsafe: two threads changing it at the same time
 * can lose entries or corrupt its internal structure, and iterating while another thread
 * modifies it throws ConcurrentModificationException.
 */
public class ClientRegistry {

    private final Map<Integer, ClientInfo> clients = new HashMap<>();

    /** Adds a newly connected client. */
    public synchronized void add(ClientInfo client) {
        clients.put(client.getId(), client);
    }

    /** Removes a client; returns it, or null if it was already removed. */
    public synchronized ClientInfo remove(int id) {
        return clients.remove(id);
    }

    /** Looks up a client by id; null if not connected. */
    public synchronized ClientInfo get(int id) {
        return clients.get(id);
    }

    /** Number of currently connected clients. */
    public synchronized int count() {
        return clients.size();
    }

    /**
     * Check-then-act in one atomic step: gives the client this player name only if no
     * other connected client is already using it (case-insensitive).
     *
     * @return true if the name was assigned, false if it is taken or the client is gone
     */
    public synchronized boolean setNameIfAvailable(int id, String name) {
        ClientInfo me = clients.get(id);
        if (me == null) {
            return false;
        }
        for (ClientInfo other : clients.values()) {
            if (other.getId() != id && name.equalsIgnoreCase(other.getPlayerName())) {
                return false;
            }
        }
        me.setPlayerName(name);
        return true;
    }

    /** A copy of all connected clients, safe to iterate without holding the lock. */
    public synchronized List<ClientInfo> snapshot() {
        return new ArrayList<>(clients.values());
    }

    /** Text descriptions for the server's client list, sorted by id. */
    public synchronized List<String> describeAll() {
        List<ClientInfo> list = new ArrayList<>(clients.values());
        list.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        List<String> out = new ArrayList<>(list.size());
        for (ClientInfo c : list) {
            out.add(c.describe());
        }
        return out;
    }

    /** Removes every client and returns the ones that were removed (used when stopping). */
    public synchronized List<ClientInfo> removeAll() {
        List<ClientInfo> all = new ArrayList<>(clients.values());
        clients.clear();
        return all;
    }
}
