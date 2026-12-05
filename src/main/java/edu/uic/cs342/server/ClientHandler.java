package edu.uic.cs342.server;

import edu.uic.cs342.server.game.GamePhase;
import edu.uic.cs342.server.game.GameSession;
import edu.uic.cs342.server.game.RoundResult;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One connected client. Each ClientHandler runs on its own worker thread
 * (started by PokerServer), so a slow or idle client never blocks anyone else.
 *
 * It reads newline-delimited messages, applies them to this client's own GameSession,
 * and sends replies. Only this thread touches the GameSession, so players never share
 * game state. When the connection ends (QUIT, the client closes, a network error, or the
 * server stops) the client is removed from the shared ClientRegistry.
 */
public class ClientHandler implements Runnable {

    private static final int MAX_NAME_LENGTH = 20;

    private final int clientId;
    private final Socket socket;
    private final ClientRegistry registry;
    private final ServerEventListener listener;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private PrintWriter out;
    private GameSession session;     // null until JOIN succeeds
    private String playerName;       // null until JOIN succeeds

    public ClientHandler(int clientId, Socket socket, ClientRegistry registry, ServerEventListener listener) {
        this.clientId = clientId;
        this.socket = socket;
        this.registry = registry;
        this.listener = listener;
    }

    public int getClientId() {
        return clientId;
    }

    @Override
    public void run() {
        String reason = "disconnected";
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String line;
            while (!closed.get() && (line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (!handleMessage(line)) {
                    reason = "quit";
                    break;
                }
            }
        } catch (IOException e) {
            if (!closed.get()) {
                reason = "connection lost (" + e.getMessage() + ")";
            }
        } finally {
            cleanup(reason);
        }
    }

    /**
     * Handles one message. Never throws: any bad input becomes an ERROR reply,
     * so one malformed message can't crash this client's thread or the server.
     *
     * @return false if the client asked to QUIT
     */
    private boolean handleMessage(String line) {
        String[] parts = line.split(Protocol.SPLIT, -1);
        String command = parts[0].trim().toUpperCase();
        try {
            if (command.equals(Protocol.QUIT)) {
                send(Protocol.goodbye());
                return false;
            }
            if (command.equals(Protocol.JOIN)) {
                handleJoin(parts);
                return true;
            }
            if (session == null) {
                send(Protocol.error("Join the game with your player name first."));
                return true;
            }
            switch (command) {
                case Protocol.BET -> handleBet(parts);
                case Protocol.PLAY -> sendResult(session.play());
                case Protocol.FOLD -> sendResult(session.fold());
                case Protocol.NEW_ROUND -> handleNewRound();
                default -> {
                    send(Protocol.error("Unknown command: " + command));
                    listener.onError("Client #" + clientId + " sent unknown command: " + line);
                }
            }
        } catch (IllegalStateException e) {
            // Action not allowed in the current phase (e.g. PLAY before BET).
            send(Protocol.error(e.getMessage()));
            listener.onError("Client #" + clientId + " rejected action: " + e.getMessage());
        } catch (RuntimeException e) {
            send(Protocol.error("Could not process message: " + line));
            listener.onError("Client #" + clientId + " malformed message \"" + line + "\": " + e);
        }
        return true;
    }

    private void handleJoin(String[] parts) {
        if (session != null) {
            send(Protocol.error("You have already joined as " + playerName + "."));
            return;
        }
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            send(Protocol.error("A player name is required."));
            return;
        }
        String name = parts[1].trim();
        if (name.length() > MAX_NAME_LENGTH) {
            send(Protocol.error("Player name must be at most " + MAX_NAME_LENGTH + " characters."));
            return;
        }
        if (!registry.setNameIfAvailable(clientId, name)) {
            send(Protocol.error("The name \"" + name + "\" is already in use. Choose another."));
            return;
        }
        playerName = name;
        session = new GameSession(name);
        send(Protocol.welcome(clientId));
        sendState("Welcome, " + name + "! Place your Ante ($5-$25) and optional Pair Plus.");
        listener.onLog("Client #" + clientId + " joined as " + name + ".");
        listener.onClientsChanged(registry.describeAll());
    }

    private void handleBet(String[] parts) {
        if (parts.length != 3) {
            send(Protocol.error("A bet needs an Ante and a Pair Plus amount (use 0 for no Pair Plus)."));
            return;
        }
        int ante;
        int pairPlus;
        try {
            ante = Integer.parseInt(parts[1].trim());
            pairPlus = Integer.parseInt(parts[2].trim());
        } catch (NumberFormatException e) {
            send(Protocol.error("Bets must be whole numbers."));
            return;
        }
        String problem = session.placeBets(ante, pairPlus);
        if (problem != null) {
            send(Protocol.error(problem));
            return;
        }
        // Only this player's own cards are ever sent to this client.
        send(Protocol.cards(session.getPlayer().getHand()));
        send(Protocol.hint(session.isBestPlay()));
        sendState("Cards dealt. Choose Play or Fold.");
        listener.onLog(playerName + " bet Ante $" + ante + ", Pair Plus $" + pairPlus + ".");
    }

    private void sendResult(RoundResult r) {
        send(Protocol.result(r));
        sendState(r.summary());
        listener.onLog(playerName + ": " + r.outcome() + " (" + signed(r.roundNet()) + "), total "
                + signed(r.totalWinnings()) + ". " + r.summary());
    }

    private void handleNewRound() {
        session.newRound();
        int carried = session.getCarriedAnte();
        sendState(carried > 0
                ? "New round. Your $" + carried + " Ante carried over. Choose your Pair Plus."
                : "New round. Place your Ante ($5-$25) and optional Pair Plus.");
        listener.onLog(playerName + " started a new round.");
    }

    private void sendState(String message) {
        GamePhase phase = session.getPhase();
        send(Protocol.state(phase, session.getTotalWinnings(), session.getCarriedAnte(), message));
    }

    /**
     * Sends one message to this client. synchronized because the server's stop()
     * (another thread) may send SHUTDOWN while this handler is also sending.
     */
    public synchronized void send(String message) {
        if (out != null && !closed.get()) {
            out.println(message);
        }
    }

    /** Called by PokerServer.stop(): tells the client why, then closes the connection. */
    public void shutdown(String reason) {
        send(Protocol.shutdown(reason));
        closeSocket();
    }

    private void closeSocket() {
        if (closed.compareAndSet(false, true)) {
            try {
                socket.close();   // also unblocks readLine() in run()
            } catch (IOException ignored) {
                // already closed
            }
        }
    }

    /** Runs exactly once per client, on this handler's thread, when the connection ends. */
    private void cleanup(String reason) {
        closeSocket();
        ClientInfo removed = registry.remove(clientId);
        if (removed != null) {   // null means stop() already removed everyone
            String who = playerName == null ? "Client #" + clientId : playerName + " (#" + clientId + ")";
            listener.onLog(who + " " + reason + ".");
            listener.onClientsChanged(registry.describeAll());
        }
    }

    private static String signed(int amount) {
        return (amount >= 0 ? "+$" : "-$") + Math.abs(amount);
    }
}
