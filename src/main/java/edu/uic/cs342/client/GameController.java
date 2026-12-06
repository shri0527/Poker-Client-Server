package edu.uic.cs342.client;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

/** Table screen: betting, the player's cards, Play / Fold, winnings and server feedback. */
public class GameController implements ScreenController {
    private final GameClient client;
    private final ScreenNavigator nav;
    private java.util.List<String> shownHand;

    @FXML private PhaseTracker tracker;
    @FXML private HBox dealerCards;
    @FXML private HBox playerCards;
    @FXML private Label winningsLabel;
    @FXML private Label playerWinningsLabel;
    @FXML private Label playerLabel;
    @FXML private Label phaseLabel;
    @FXML private TextField anteField;
    @FXML private TextField pairPlusField;
    @FXML private Button betButton;
    @FXML private Label wagersLabel;
    @FXML private Button playButton;
    @FXML private Button foldButton;
    @FXML private Label playTag;
    @FXML private Label foldTag;
    @FXML private Label feedbackLabel;

    public GameController(GameClient client, ScreenNavigator nav) {
        this.client = client;
        this.nav = nav;
    }

    @FXML
    private void initialize() {
        anteField.setOnAction(e -> pairPlusField.requestFocus());
        pairPlusField.setOnAction(e -> handleBet());
        refresh();
    }

    @FXML private void handleBet() { client.placeBet(anteField.getText(), pairPlusField.getText()); }
    @FXML private void handlePlay() { client.play(); }
    @FXML private void handleFold() { client.fold(); }

    @Override
    public void refresh() {
        tracker.setStep(PhaseTracker.stepFor(client.phase()));
        winningsLabel.setText(UiSupport.signed(client.totalWinnings()));
        playerWinningsLabel.setText("Winnings: " + UiSupport.signed(client.totalWinnings()));
        playerLabel.setText(client.playerName());
        phaseLabel.setText(switch (client.phase()) {
            case "DECISION" -> "Your cards are dealt. Play or Fold?";
            case "RESULTS" -> "Round finished";
            default -> "Place your Ante and an optional Pair Plus";
        });

        if (dealerCards.getChildren().isEmpty()) {
            UiSupport.fillBacks(dealerCards, 3, true);   // the dealer's cards stay hidden until the result
        }
        showHand();

        // The server's HINT is shown as a "Best Play" tag next to Play or Fold.
        Boolean hint = client.hintPlay();
        boolean deciding = nav.isShowHints() && client.phase().equals("DECISION") && hint != null && client.isOnline();
        show(playTag, deciding && hint);
        show(foldTag, deciding && !hint);

        // The Ante is locked to the carried amount when the server is carrying one.
        boolean betting = client.canBet();
        if (client.carriedAnte() > 0) {
            anteField.setText(String.valueOf(client.carriedAnte()));
        }
        anteField.setDisable(!betting || client.carriedAnte() > 0);
        pairPlusField.setDisable(!betting);
        betButton.setDisable(!betting);
        playButton.setDisable(!client.canDecide());
        foldButton.setDisable(!client.canDecide());

        wagersLabel.setText(client.ante() == 0 ? "Current wagers: none yet"
                : "Current wagers: Ante $" + client.ante()
                + (client.pairPlus() > 0 ? ", Pair Plus $" + client.pairPlus() : ", no Pair Plus"));
        feedbackLabel.setText("Server: " + client.serverMessage());
    }

    /** Rebuilds the player's cards only when the hand changes, and slides new cards in from the dealer. */
    private void showHand() {
        java.util.List<String> hand = client.hand();
        if (hand.equals(shownHand) && !playerCards.getChildren().isEmpty()) {
            return;
        }
        shownHand = new java.util.ArrayList<>(hand);
        if (hand.isEmpty()) {
            UiSupport.fillBacks(playerCards, 3, true);
            return;
        }
        UiSupport.fillFaces(playerCards, hand, true);
        if (playerCards.getScene() != null) {
            Animations.play(Animations.dealCards(UiSupport.views(playerCards), dealerCards, () -> { }),
                    nav.isReduceMotion());
        }
    }

    private static void show(Label l, boolean visible) {
        l.setVisible(visible);
        l.setManaged(visible);
    }
}
