package edu.uic.cs342.client;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TestFX tests of the three client screens. A {@link FakeNetworkClient} replaces the socket,
 * so every "server message" is scripted and the tests never depend on a live server or timing.
 */
class ClientUiTest extends ApplicationTest {

    private FakeNetworkClient net;

    @Override
    public void start(Stage stage) {
        net = new FakeNetworkClient();
        GameClient client = new GameClient(net, Platform::runLater);
        new ScreenNavigator(stage, client).start();
    }

    // ----------------------------------------------------------------- helpers

    private <T extends Node> T node(String id, Class<T> type) {
        return lookup(id).queryAs(type);
    }

    private boolean exists(String id) {
        return lookup(id).tryQuery().isPresent();
    }

    private void typeInto(String id, String text) {
        clickOn(id);
        interact(() -> node(id, TextInputControl.class).clear());
        write(text);
    }

    private void serverSays(String line) {
        net.serverSays(line);
        WaitForAsyncUtilsShim.waitForFx();
    }

    private void openConnection() {
        clickOn("#startButton");
    }

    private void joinAs(String name) {
        openConnection();
        typeInto("#playerNameField", name);
        clickOn("#connectButton");
        serverSays("WELCOME|101");
        serverSays("STATE|BETTING|0|0|Welcome, " + name + "! Place your Ante ($5-$25) and optional Pair Plus.");
    }

    private void dealCards() {
        typeInto("#anteField", "10");
        typeInto("#pairPlusField", "5");
        clickOn("#betButton");
        serverSays("CARDS|QH,10S,2C");
        serverSays("HINT|PLAY");
        serverSays("STATE|DECISION|0|0|Cards dealt. Choose Play or Fold.");
    }

    // ----------------------------------------------------------------- connection screen controls and input

    @Test
    void connectionScreenShowsHostPortNameAndConnectButton() {
        openConnection();
        assertTrue(exists("#hostField") && exists("#portField") && exists("#playerNameField"));
        assertEquals("localhost", node("#hostField", TextInputControl.class).getText());
        assertFalse(node("#connectButton", Button.class).isDisabled());
        assertEquals("Status: Not connected", node("#statusLabel", Label.class).getText());
    }

    @Test
    void emptyPlayerNameShowsErrorAndDoesNotConnect() {
        openConnection();
        clickOn("#connectButton");
        Label error = node("#errorLabel", Label.class);
        assertTrue(error.isVisible());
        assertEquals("Enter a player name.", error.getText());
        assertEquals(0, net.connectCalls);
    }

    @Test
    void invalidPortShowsErrorAndDoesNotConnect() {
        openConnection();
        typeInto("#portField", "abc");
        typeInto("#playerNameField", "Alex");
        clickOn("#connectButton");
        assertTrue(node("#errorLabel", Label.class).getText().contains("Port must be a number"));
        assertEquals(0, net.connectCalls);
    }

    // ----------------------------------------------------------------- navigation

    @Test
    void joiningTheServerMovesToTheGameScreen() {
        joinAs("Alex");
        assertTrue(exists("#betButton"));
        assertFalse(exists("#hostField"));
        assertEquals("Alex", node("#playerLabel", Label.class).getText());
        assertTrue(node("#statusPill", Label.class).getText().contains("Connected"));
    }

    @Test
    void finishedRoundMovesToResultsAndNewRoundReturnsToTheTable() {
        joinAs("Alex");
        dealCards();
        clickOn("#foldButton");
        serverSays("RESULT|6D,9C,4S|High Card|High Card|false|FOLD|-10|0|-5|-15|-15|You folded and lost $15.");
        serverSays("STATE|RESULTS|-15|0|You folded and lost $15.");
        assertTrue(exists("#newRoundButton"));
        assertEquals("-$15", node("#winningsLabel", Label.class).getText());
        assertEquals("-$15", node("#netLabel", Label.class).getText());
        assertEquals(3, node("#dealerCards", Pane.class).getChildren().size());

        clickOn("#newRoundButton");
        assertEquals("NEW_ROUND", net.sent.get(net.sent.size() - 1));
        serverSays("STATE|BETTING|-15|0|Place your Ante.");
        assertTrue(exists("#betButton"));
    }

    @Test
    void leavingTheTableReturnsToTheConnectionScreen() {
        joinAs("Alex");
        dealCards();
        clickOn("#foldButton");
        serverSays("RESULT|6D,9C,4S|High Card|High Card|false|FOLD|-10|0|-5|-15|-15|You folded and lost $15.");
        serverSays("STATE|RESULTS|-15|0|You folded and lost $15.");
        clickOn("#leaveButton");
        assertTrue(net.sent.contains("QUIT"));
        assertTrue(net.closed);
        assertTrue(exists("#connectButton"));
    }

    // ----------------------------------------------------------------- betting controls and enabled / disabled states

    @Test
    void whileBettingOnlyTheWagerControlsAreEnabled() {
        joinAs("Alex");
        assertFalse(node("#anteField", TextInputControl.class).isDisabled());
        assertFalse(node("#betButton", Button.class).isDisabled());
        assertTrue(node("#playButton", Button.class).isDisabled());
        assertTrue(node("#foldButton", Button.class).isDisabled());
    }

    @Test
    void invalidAnteShowsAnErrorAndSendsNothing() {
        joinAs("Alex");
        typeInto("#anteField", "3");
        clickOn("#betButton");
        assertTrue(node("#errorOverlay", Pane.class).isVisible());
        assertEquals("Invalid Wager", node("#errorTitle", Label.class).getText());
        assertTrue(node("#errorMessage", Label.class).getText().contains("$5 to $25"));
        assertEquals(1, net.sent.size());   // only the JOIN
        clickOn("#errorContinueButton");
        assertFalse(node("#errorOverlay", Pane.class).isVisible());
    }

    @Test
    void validBetIsSentAndControlsWaitForTheServer() {
        joinAs("Alex");
        typeInto("#anteField", "10");
        typeInto("#pairPlusField", "5");
        clickOn("#betButton");
        assertEquals("BET|10|5", net.sent.get(net.sent.size() - 1));
        assertTrue(node("#betButton", Button.class).isDisabled());   // waiting for the reply
    }

    @Test
    void afterTheDealPlayAndFoldAreEnabledAndWagersAreLocked() {
        joinAs("Alex");
        dealCards();
        assertFalse(node("#playButton", Button.class).isDisabled());
        assertFalse(node("#foldButton", Button.class).isDisabled());
        assertTrue(node("#betButton", Button.class).isDisabled());
        assertTrue(node("#anteField", TextInputControl.class).isDisabled());
        assertEquals("Current wagers: Ante $10, Pair Plus $5", node("#wagersLabel", Label.class).getText());
        clickOn("#playButton");
        assertEquals("PLAY", net.sent.get(net.sent.size() - 1));
        assertTrue(node("#playButton", Button.class).isDisabled());
    }

    @Test
    void carriedAnteIsLockedToTheCarriedAmount() {
        joinAs("Alex");
        serverSays("STATE|BETTING|0|15|Dealer did not qualify last round; your $15 Ante carries over.");
        TextInputControl ante = node("#anteField", TextInputControl.class);
        assertEquals("15", ante.getText());
        assertTrue(ante.isDisabled());
    }

    // ----------------------------------------------------------------- server messages, results and connection errors

    @Test
    void dealtCardsAndServerFeedbackAreDisplayed() {
        joinAs("Alex");
        dealCards();
        assertEquals(3, node("#playerCards", Pane.class).getChildren().size());
        assertTrue(node("#feedbackLabel", Label.class).getText().contains("Choose Play or Fold"));
        assertTrue(node("#playTag", Label.class).isVisible());
        assertFalse(node("#foldTag", Label.class).isVisible());
    }

    @Test
    void serverErrorIsShownAsAMessageAndTheTableStaysUsable() {
        joinAs("Alex");
        serverSays("ERROR|You can only do that during the Betting phase.");
        assertTrue(node("#errorOverlay", Pane.class).isVisible());
        assertEquals("You can only do that during the Betting phase.", node("#errorMessage", Label.class).getText());
        clickOn("#errorContinueButton");
        assertFalse(node("#betButton", Button.class).isDisabled());
    }

    @Test
    void duplicateNameIsReportedOnTheConnectionScreen() {
        openConnection();
        typeInto("#playerNameField", "Alex");
        clickOn("#connectButton");
        serverSays("ERROR|The name \"Alex\" is already in use. Choose another.");
        assertTrue(exists("#connectButton"));
        assertTrue(node("#errorLabel", Label.class).getText().contains("already in use"));
        assertFalse(node("#connectButton", Button.class).isDisabled());
    }

    @Test
    void unreachableServerShowsAConnectionErrorAndAllowsRetry() {
        net.failConnectWith = "Could not connect to localhost:5555 (Connection refused).";
        openConnection();
        typeInto("#playerNameField", "Alex");
        clickOn("#connectButton");
        assertTrue(node("#errorLabel", Label.class).getText().contains("Connection refused"));
        assertFalse(node("#connectButton", Button.class).isDisabled());
    }

    @Test
    void lostConnectionShowsPanelDisablesPlayAndCanReconnect() {
        joinAs("Alex");
        dealCards();
        net.drop("Connection lost (Connection reset).");
        WaitForAsyncUtilsShim.waitForFx();
        assertTrue(node("#lostOverlay", Pane.class).isVisible());
        assertTrue(node("#lostLabel", Label.class).getText().contains("Connection lost"));
        assertTrue(node("#playButton", Button.class).isDisabled());
        assertTrue(node("#statusPill", Label.class).getText().contains("Disconnected"));

        clickOn("#reconnectButton");
        assertEquals(2, net.connectCalls);
        assertEquals("JOIN|Alex", net.sent.get(net.sent.size() - 1));
        serverSays("WELCOME|102");
        serverSays("STATE|BETTING|0|0|Welcome back, Alex!");
        assertFalse(node("#lostOverlay", Pane.class).isVisible());
        assertFalse(node("#betButton", Button.class).isDisabled());
    }

    @Test
    void serverShutdownShowsTheServersReason() {
        joinAs("Alex");
        serverSays("SHUTDOWN|Server is shutting down.");
        assertTrue(node("#lostOverlay", Pane.class).isVisible());
        assertTrue(node("#lostLabel", Label.class).getText().contains("Server is shutting down."));
        assertNotNull(node("#backButton", Button.class));
        clickOn("#backButton");
        assertTrue(exists("#connectButton"));
    }

    @Test
    void menuStartsOnTheMenuAndStartGameOpensTheConnectionScreen() {
        assertTrue(exists("#startButton"));
        assertFalse(exists("#hostField"));
        clickOn("#startButton");
        assertTrue(exists("#hostField"));
    }

    @Test
    void rulesOpenFromTheMenuAndBackReturnsToWhereYouWere() {
        clickOn("#menuRulesButton");
        assertTrue(exists("#rulesPage"));
        clickOn("#rulesBackButton");
        assertTrue(exists("#startButton"));
    }

    @Test
    void showHintsCheckboxControlsTheBestPlayTag() {
        joinAs("Alex");
        dealCards();
        assertTrue(node("#playTag", Label.class).isVisible());
        clickOn("#hintsBox");
        assertFalse(node("#playTag", Label.class).isVisible());
        clickOn("#hintsBox");
        assertTrue(node("#playTag", Label.class).isVisible());
    }

    @Test
    void quitAsksForConfirmationWhileConnectedAndCancelKeepsTheTable() {
        joinAs("Alex");
        clickOn("#quitButton");
        assertTrue(node("#confirmOverlay", Pane.class).isVisible());
        clickOn("#confirmCancelButton");
        assertFalse(node("#confirmOverlay", Pane.class).isVisible());
        assertTrue(exists("#betButton"));
        assertTrue(node("#statusPill", Label.class).getText().contains("Connected"));
    }
}
