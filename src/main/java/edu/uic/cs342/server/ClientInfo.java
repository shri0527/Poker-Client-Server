package edu.uic.cs342.server;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Information about one connected client, stored in the ClientRegistry.
 * The player name is only changed through ClientRegistry.setNameIfAvailable(),
 * which holds the registry lock; it is volatile so other threads always see the
 * latest value.
 */
public class ClientInfo {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int id;
    private final String address;
    private final LocalTime connectedAt;
    private final ClientHandler handler;
    private volatile String playerName;

    public ClientInfo(int id, String address, ClientHandler handler) {
        this.id = id;
        this.address = address;
        this.handler = handler;
        this.connectedAt = LocalTime.now();
    }

    public int getId() {
        return id;
    }

    public String getAddress() {
        return address;
    }

    public LocalTime getConnectedAt() {
        return connectedAt;
    }

    public ClientHandler getHandler() {
        return handler;
    }

    /** null until the client sends JOIN. */
    public String getPlayerName() {
        return playerName;
    }

    /** Package-private: only ClientRegistry should call this (while holding its lock). */
    void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    /** Text shown in the server's connected-client list. */
    public String describe() {
        String name = playerName == null ? "(joining...)" : playerName;
        return "#" + id + "  " + name + "  " + address + "  since " + connectedAt.format(TIME);
    }
}
