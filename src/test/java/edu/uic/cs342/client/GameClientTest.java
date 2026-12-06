package edu.uic.cs342.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Client state logic, driven by scripted server messages (no sockets, no JavaFX, no timing). */
class GameClientTest {
    private FakeNetworkClient net;
    private GameClient client;

    @BeforeEach
    void setUp() {
        net = new FakeNetworkClient();
        client = new GameClient(net, Runnable::run);   // run "UI thread" work immediately
    }

    private void join() {
        assertTrue(client.connect("localhost", "5555", "Alex"));
        net.serverSays("WELCOME|101");
        net.serverSays("STATE|BETTING|0|0|Welcome, Alex!");
    }

    @Test
    void connectValidatesInputBeforeOpeningASocket() {
        assertFalse(client.connect("", "5555", "Alex"));
        assertFalse(client.connect("localhost", "abc", "Alex"));
        assertFalse(client.connect("localhost", "70000", "Alex"));
        assertFalse(client.connect("localhost", "5555", " "));
        assertFalse(client.connect("localhost", "5555", "A".repeat(21)));
        assertEquals(0, net.connectCalls);
        assertTrue(client.connectionFailed());
    }

    @Test
    void joinSendsJoinAndGoesOnlineOnFirstState() {
        join();
        assertEquals("JOIN|Alex", net.sent.get(0));
        assertTrue(client.isOnline());
        assertEquals(GameClient.Screen.GAME, client.screen());
        assertEquals(101, client.clientId());
        assertTrue(client.canBet());
        assertFalse(client.canDecide());
    }

    @Test
    void rejectedJoinReturnsToConnectionScreenWithReason() {
        client.connect("localhost", "5555", "Alex");
        net.serverSays("ERROR|The name \"Alex\" is already in use. Choose another.");
        assertEquals(GameClient.Screen.CONNECTION, client.screen());
        assertTrue(client.connectionFailed());
        assertTrue(client.connectionMessage().contains("already in use"));
        assertTrue(net.closed);
    }

    @Test
    void invalidWagersAreCaughtLocally() {
        join();
        assertFalse(client.placeBet("4", ""));
        assertFalse(client.placeBet("26", ""));
        assertFalse(client.placeBet("", ""));
        assertFalse(client.placeBet("abc", ""));
        assertFalse(client.placeBet("10", "3"));
        assertFalse(client.placeBet("10", "30"));
        assertEquals(1, net.sent.size());              // only JOIN
        assertFalse(client.errorMessage().isEmpty());
        assertTrue(client.placeBet("10", ""));          // blank Pair Plus is allowed
        assertEquals("BET|10|0", net.sent.get(1));
    }

    @Test
    void controlsStayDisabledWhileARequestIsInFlight() {
        join();
        client.placeBet("10", "5");
        assertFalse(client.canBet());                   // waiting for the server
        net.serverSays("CARDS|QH,10S,2C");
        net.serverSays("HINT|PLAY");
        net.serverSays("STATE|DECISION|0|0|Cards dealt. Choose Play or Fold.");
        assertTrue(client.canDecide());
        assertFalse(client.canBet());
        assertEquals(3, client.hand().size());
        assertEquals(Boolean.TRUE, client.hintPlay());
        client.play();
        assertFalse(client.canDecide());
        assertEquals("PLAY", net.sent.get(net.sent.size() - 1));
    }

    @Test
    void resultMovesToResultsScreenAndNewRoundBack() {
        join();
        client.placeBet("10", "5");
        net.serverSays("CARDS|QH,10S,2C");
        net.serverSays("STATE|DECISION|0|0|go");
        client.fold();
        net.serverSays("RESULT|6D,9C,4S|High Card|High Card|false|FOLD|-10|0|-5|-15|-15|You folded.");
        net.serverSays("STATE|RESULTS|-15|0|You folded.");
        assertEquals(GameClient.Screen.RESULTS, client.screen());
        assertNotNull(client.result());
        assertEquals(-15, client.totalWinnings());
        assertTrue(client.canNewRound());
        client.newRound();
        net.serverSays("STATE|BETTING|-15|0|Place your Ante.");
        assertEquals(GameClient.Screen.GAME, client.screen());
        assertTrue(client.hand().isEmpty());
        assertTrue(client.canBet());
    }

    @Test
    void carriedAnteMustBeReused() {
        join();
        net.serverSays("STATE|BETTING|0|10|Your Ante is carried.");
        assertFalse(client.placeBet("15", ""));
        assertTrue(client.errorMessage().contains("locked at $10"));
        assertTrue(client.placeBet("10", ""));
    }

    @Test
    void serverErrorIsShownAndControlsRecover() {
        join();
        client.placeBet("10", "5");
        net.serverSays("ERROR|Something the server did not like");
        assertEquals("Something the server did not like", client.errorMessage());
        assertTrue(client.canBet());
    }

    @Test
    void lostConnectionAndShutdownBothDisableGameplay() {
        join();
        net.drop("Connection lost (reset).");
        assertEquals(GameClient.Connection.LOST, client.connection());
        assertFalse(client.canBet());
        assertTrue(client.reconnect());
        assertEquals(2, net.connectCalls);
        assertEquals("JOIN|Alex", net.sent.get(net.sent.size() - 1));
        net.serverSays("WELCOME|102");
        net.serverSays("STATE|BETTING|0|0|Welcome back");
        assertTrue(client.isOnline());
        net.serverSays("SHUTDOWN|Server is shutting down.");
        assertEquals(GameClient.Connection.LOST, client.connection());
        assertTrue(client.connectionMessage().contains("shutting down"));
    }

    @Test
    void leavingSendsQuitAndReturnsToConnectionScreen() {
        join();
        client.disconnect();
        assertTrue(net.sent.contains("QUIT"));
        assertTrue(net.closed);
        assertEquals(GameClient.Screen.CONNECTION, client.screen());
        assertFalse(client.isOnline());
    }

    @Test
    void staleMessagesFromAnOldConnectionAreIgnored() {
        join();
        NetworkListener old = net.listener;
        client.disconnect();
        old.onMessage("STATE|DECISION|99|0|late");
        assertEquals(0, client.totalWinnings());
        assertEquals(GameClient.Screen.CONNECTION, client.screen());
    }

    @Test
    void failedConnectionShowsReasonOnConnectionScreen() {
        net.failConnectWith = "Could not connect to localhost:5555 (Connection refused).";
        assertTrue(client.connect("localhost", "5555", "Alex"));
        assertEquals(GameClient.Screen.CONNECTION, client.screen());
        assertTrue(client.connectionFailed());
        assertTrue(client.connectionMessage().contains("Connection refused"));
        assertTrue(client.canConnect());
    }

    @Test
    void startsOnTheMenuAndStartGameGoesToConnection() {
        assertEquals(GameClient.Screen.MENU, client.screen());
        client.startGame();
        assertEquals(GameClient.Screen.CONNECTION, client.screen());
    }

    @Test
    void invalidWagerPopupCanBeDismissed() {
        join();
        assertFalse(client.placeBet("3", ""));
        assertEquals("Invalid Wager", client.errorTitle());
        client.dismissError();
        assertTrue(client.errorMessage().isEmpty());
    }

    @Test
    void lostPopupShowsWhileLostOrReconnectingOnTheTable() {
        join();
        assertFalse(client.lostPopupVisible());
        net.drop("gone");
        assertTrue(client.lostPopupVisible());
        client.reconnect();
        assertTrue(client.lostPopupVisible());
        assertTrue(client.reconnecting());
        net.serverSays("WELCOME|102");
        net.serverSays("STATE|BETTING|0|0|hi");
        assertFalse(client.lostPopupVisible());
    }
}
