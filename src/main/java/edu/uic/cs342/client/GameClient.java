package edu.uic.cs342.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The client-side session: connection state, the latest information the server sent, and the
 * player's actions. It never decides a game outcome; it only validates input before sending
 * and stores what the server reports.
 *
 * Threading: all state is confined to the "UI executor" thread (Platform::runLater in the real
 * app, a direct executor in tests). Network callbacks arrive on worker threads and are
 * immediately re-posted to that executor, so no locks are needed and the FXML controllers can
 * read this object freely.
 */
public final class GameClient {

    public enum Connection { DISCONNECTED, CONNECTING, JOINING, ONLINE, LOST }

    public enum Screen { MENU, CONNECTION, GAME, RESULTS }

    public static final int MIN_BET = 5;
    public static final int MAX_BET = 25;
    public static final int MAX_NAME = 20;

    private final NetworkClient network;
    private final Executor ui;
    private final List<ClientListener> listeners = new ArrayList<>();

    // connection
    private Connection connection = Connection.DISCONNECTED;
    private Screen screen = Screen.MENU;
    private String host = "localhost";
    private int port;
    private String playerName = "";
    private int clientId = -1;
    private String connectionMessage = "Not connected.";
    private boolean connectionFailed;   // last attempt/session ended abnormally
    private int generation;             // identifies the current connection; stale callbacks are ignored

    // game (all values come from the server)
    private String phase = "BETTING";
    private int totalWinnings;
    private int carriedAnte;
    private String serverMessage = "";
    private String errorMessage = "";
    private String errorTitle = "Request Rejected";
    private String lastCommand = "";
    private List<String> hand = List.of();
    private Boolean hintPlay;
    private ServerMessage.Result result;
    private int ante;
    private int pairPlus;
    private boolean busy;               // a request is in flight; controls stay disabled until the reply

    public GameClient(NetworkClient network, Executor uiExecutor) {
        this.network = network;
        this.ui = uiExecutor;
    }

    // ------------------------------------------------------------------ listeners

    public void addListener(ClientListener l) {
        listeners.add(l);
    }

    public void removeListener(ClientListener l) {
        listeners.remove(l);
    }

    private void changed() {
        for (ClientListener l : new ArrayList<>(listeners)) {
            l.onChange();
        }
    }

    // ------------------------------------------------------------------ actions (UI thread)

    /** Main menu "Start Game": go to the Connection screen. */
    public void startGame() {
        if (screen == Screen.MENU) {
            screen = Screen.CONNECTION;
            changed();
        }
    }

    /** The player pressed Continue on the error popup. */
    public void dismissError() {
        errorMessage = "";
        changed();
    }

    /** Validates the connection form and starts connecting. Returns true if a connection attempt started. */
    public boolean connect(String hostText, String portText, String nameText) {
        if (connection == Connection.CONNECTING || connection == Connection.JOINING) {
            return false;
        }
        String h = hostText == null ? "" : hostText.trim();
        String n = nameText == null ? "" : nameText.trim();
        String problem = null;
        int p = 0;
        if (h.isEmpty()) {
            problem = "Enter the server host name or IP address.";
        } else {
            try {
                p = Integer.parseInt(portText == null ? "" : portText.trim());
                if (p < 1 || p > 65535) {
                    problem = "Port must be a number from 1 to 65535.";
                }
            } catch (NumberFormatException e) {
                problem = "Port must be a number from 1 to 65535.";
            }
        }
        if (problem == null) {
            if (n.isEmpty()) {
                problem = "Enter a player name.";
            } else if (n.length() > MAX_NAME) {
                problem = "Player name must be at most " + MAX_NAME + " characters.";
            } else if (n.contains("|")) {
                problem = "Player name cannot contain the | character.";
            }
        }
        if (problem != null) {
            connectionFailed = true;
            connectionMessage = problem;
            changed();
            return false;
        }
        host = h;
        port = p;
        playerName = n;
        startConnecting();
        return true;
    }

    /** Reconnects to the last server with the last name (used after a lost connection). */
    public boolean reconnect() {
        if (port == 0 || connection == Connection.CONNECTING || connection == Connection.JOINING) {
            return false;
        }
        resetGame();                // the server starts a brand-new session (winnings restart at $0)
        startConnecting();
        return true;
    }

    private void startConnecting() {
        generation++;
        connection = Connection.CONNECTING;
        connectionFailed = false;
        connectionMessage = "Connecting to " + host + ":" + port + "…";
        errorMessage = "";
        busy = true;
        changed();
        final int gen = generation;
        network.connect(host, port, new NetworkListener() {
            @Override public void onConnected() { ui.execute(() -> connected(gen)); }
            @Override public void onMessage(String line) { ui.execute(() -> handle(gen, line)); }
            @Override public void onDisconnected(String reason) { ui.execute(() -> disconnected(gen, reason)); }
        });
    }

    /** Validates the wagers locally (error prevention only), then sends BET. Returns true if sent. */
    public boolean placeBet(String anteText, String pairPlusText) {
        if (!canBet()) {
            return false;
        }
        Integer a = parseWager(anteText);
        String problem = null;
        int pp = 0;
        if (a == null || a < MIN_BET || a > MAX_BET) {
            problem = "Ante must be a whole number from $" + MIN_BET + " to $" + MAX_BET + ".";
        } else if (carriedAnte > 0 && a != carriedAnte) {
            problem = "Your Ante is locked at $" + carriedAnte + " (carried over because the dealer did not qualify).";
        } else if (pairPlusText != null && !pairPlusText.trim().isEmpty()) {
            Integer q = parseWager(pairPlusText);
            if (q == null || (q != 0 && (q < MIN_BET || q > MAX_BET))) {
                problem = "Pair Plus must be blank, or a whole number from $" + MIN_BET + " to $" + MAX_BET + ".";
            } else {
                pp = q;
            }
        }
        if (problem != null) {
            errorMessage = problem;
            errorTitle = "Invalid Wager";
            changed();
            return false;
        }
        lastCommand = "BET";
        ante = a;
        pairPlus = pp;
        errorMessage = "";
        busy = true;
        network.send("BET|" + a + "|" + pp);
        changed();
        return true;
    }

    private static Integer parseWager(String text) {
        String t = text == null ? "" : text.trim();
        if (!t.matches("\\d{1,6}")) {
            return null;
        }
        return Integer.parseInt(t);
    }

    public boolean play() { return decide("PLAY"); }

    public boolean fold() { return decide("FOLD"); }

    private boolean decide(String command) {
        if (!canDecide()) {
            return false;
        }
        errorMessage = "";
        lastCommand = command;
        busy = true;
        network.send(command);
        changed();
        return true;
    }

    public boolean newRound() {
        if (!canNewRound()) {
            return false;
        }
        errorMessage = "";
        lastCommand = "NEW_ROUND";
        busy = true;
        network.send("NEW_ROUND");
        changed();
        return true;
    }

    /** Leaves the table: tells the server, closes the socket and returns to the Connection screen. */
    public void disconnect() {
        if (connection == Connection.ONLINE) {
            network.send("QUIT");
        }
        generation++;               // ignore anything still in flight from this connection
        network.close();
        resetGame();
        connection = Connection.DISCONNECTED;
        screen = Screen.CONNECTION;
        connectionFailed = false;
        connectionMessage = "Disconnected. You can connect again.";
        changed();
    }

    /** From a lost-connection panel: go back to the Connection screen without reconnecting. */
    public void backToConnection() {
        generation++;
        network.close();
        resetGame();
        connection = Connection.DISCONNECTED;
        screen = Screen.CONNECTION;
        connectionMessage = "Not connected.";
        connectionFailed = false;
        changed();
    }

    // ------------------------------------------------------------------ network events (UI thread)

    private void connected(int gen) {
        if (gen != generation) {
            return;
        }
        connection = Connection.JOINING;
        connectionMessage = "Connected. Joining as " + playerName + "…";
        network.send("JOIN|" + playerName);
        changed();
    }

    private void disconnected(int gen, String reason) {
        if (gen != generation) {
            return;
        }
        boolean wasJoining = connection == Connection.CONNECTING || connection == Connection.JOINING;
        busy = false;
        connectionFailed = true;
        connectionMessage = reason;
        if (wasJoining) {
            connection = Connection.DISCONNECTED;
            screen = Screen.CONNECTION;
        } else if (connection == Connection.ONLINE) {
            connection = Connection.LOST;
            errorMessage = "";
        }
        changed();
    }

    private void handle(int gen, String line) {
        if (gen != generation) {
            return;
        }
        ServerMessage m = ServerMessage.parse(line);
        if (m instanceof ServerMessage.Welcome w) {
            clientId = w.clientId();
        } else if (m instanceof ServerMessage.State s) {
            onState(s);
        } else if (m instanceof ServerMessage.Cards c) {
            hand = Collections.unmodifiableList(new ArrayList<>(c.cards()));
            hintPlay = null;
        } else if (m instanceof ServerMessage.Hint h) {
            hintPlay = h.play();
        } else if (m instanceof ServerMessage.Result r) {
            result = r;
            totalWinnings = r.totalWinnings();
        } else if (m instanceof ServerMessage.Rejected e) {
            onRejected(e.reason());
        } else if (m instanceof ServerMessage.Shutdown s) {
            connection = Connection.LOST;
            connectionFailed = true;
            connectionMessage = s.reason();
            busy = false;
            generation++;
            network.close();
        } else if (m instanceof ServerMessage.Goodbye) {
            busy = false;
        } else {
            return;     // Unknown: ignore silently, never crash on a malformed line
        }
        changed();
    }

    private void onState(ServerMessage.State s) {
        phase = s.phase();
        totalWinnings = s.totalWinnings();
        carriedAnte = s.carriedAnte();
        serverMessage = s.message();
        errorMessage = "";
        busy = false;
        if (connection == Connection.JOINING) {
            connection = Connection.ONLINE;
            connectionFailed = false;
            connectionMessage = "Connected as " + playerName + " (id " + clientId + ")";
        }
        switch (phase) {
            case "BETTING" -> {
                hand = List.of();
                hintPlay = null;
                result = null;
                ante = 0;
                pairPlus = 0;
                screen = Screen.GAME;
            }
            case "DECISION" -> screen = Screen.GAME;
            case "RESULTS" -> screen = result != null ? Screen.RESULTS : Screen.GAME;
            default -> { }
        }
    }

    private void onRejected(String reason) {
        busy = false;
        if (connection == Connection.JOINING) {
            // e.g. name already in use: back to the Connection screen with the server's reason
            generation++;
            network.close();
            connection = Connection.DISCONNECTED;
            screen = Screen.CONNECTION;
            connectionFailed = true;
            connectionMessage = reason;
        } else {
            errorMessage = reason;
            errorTitle = "BET".equals(lastCommand) ? "Invalid Wager" : "Request Rejected";
        }
    }

    private void resetGame() {
        phase = "BETTING";
        totalWinnings = 0;
        carriedAnte = 0;
        serverMessage = "";
        errorMessage = "";
        hand = List.of();
        hintPlay = null;
        result = null;
        ante = 0;
        pairPlus = 0;
        busy = false;
        clientId = -1;
    }

    // ------------------------------------------------------------------ queries for the UI

    public boolean isOnline() { return connection == Connection.ONLINE; }
    public boolean canBet() { return isOnline() && !busy && phase.equals("BETTING"); }
    public boolean canDecide() { return isOnline() && !busy && phase.equals("DECISION"); }
    public boolean canNewRound() { return isOnline() && !busy && phase.equals("RESULTS") && result != null; }
    public boolean canConnect() { return connection != Connection.CONNECTING && connection != Connection.JOINING; }

    public Connection connection() { return connection; }
    public Screen screen() { return screen; }
    public String host() { return host; }
    public int port() { return port; }
    public String playerName() { return playerName; }
    public int clientId() { return clientId; }
    public String connectionMessage() { return connectionMessage; }
    public boolean connectionFailed() { return connectionFailed; }
    public String phase() { return phase; }
    public int totalWinnings() { return totalWinnings; }
    public int carriedAnte() { return carriedAnte; }
    public String serverMessage() { return serverMessage; }
    public String errorMessage() { return errorMessage; }
    public List<String> hand() { return hand; }
    public Boolean hintPlay() { return hintPlay; }
    public ServerMessage.Result result() { return result; }
    public int ante() { return ante; }
    public int pairPlus() { return pairPlus; }
    public boolean busy() { return busy; }
    public String errorTitle() { return errorTitle; }

    /** True while the "Connection lost" popup should cover the table (lost, or trying to reconnect). */
    public boolean lostPopupVisible() {
        boolean onTable = screen == Screen.GAME || screen == Screen.RESULTS;
        return connection == Connection.LOST
                || onTable && (connection == Connection.CONNECTING || connection == Connection.JOINING);
    }

    public boolean reconnecting() {
        return connection == Connection.CONNECTING || connection == Connection.JOINING;
    }
}
