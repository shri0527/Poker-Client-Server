package edu.uic.cs342.client;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/** Results screen: the server-reported outcome of a round. Nothing here is computed locally. */
public class ResultsController implements ScreenController {
    private final GameClient client;
    private final ScreenNavigator nav;
    private ServerMessage.Result revealed;

    @FXML private PhaseTracker tracker;
    @FXML private HBox dealerCards;
    @FXML private Label dealerTitle;
    @FXML private Button newRoundButton;
    @FXML private Button leaveButton;
    @FXML private Label playerLabel;
    @FXML private Label outcomeLabel;
    @FXML private Label playerHandLabel;
    @FXML private HBox playerCards;
    @FXML private Label anteResult;
    @FXML private Label playResult;
    @FXML private Label pairPlusResult;
    @FXML private Label netLabel;
    @FXML private Label winningsLabel;
    @FXML private Label summaryLabel;

    public ResultsController(GameClient client, ScreenNavigator nav) {
        this.client = client;
        this.nav = nav;
    }

    @FXML private void initialize() { refresh(); }
    @FXML private void handleNewRound() { client.newRound(); }
    @FXML private void handleLeave() { client.disconnect(); }

    @Override
    public void refresh() {
        playerLabel.setText(client.playerName());
        winningsLabel.setText(UiSupport.signed(client.totalWinnings()));
        ServerMessage.Result r = client.result();
        if (r != null) {
            UiSupport.fillFaces(playerCards, client.hand(), true);
            dealerTitle.setText("Dealer's Hand: " + r.dealerHandName()
                    + (r.dealerQualified() ? "" : " (does not qualify)"));
            playerHandLabel.setText(r.playerHandName());
            setOutcome(r.outcome());
            anteResult.setText(UiSupport.signed(r.antePay()));
            playResult.setText(UiSupport.signed(r.playPay()));
            pairPlusResult.setText(client.pairPlus() == 0 && r.pairPlusPay() == 0 ? "no bet" : UiSupport.signed(r.pairPlusPay()));
            netLabel.setText(UiSupport.signed(r.roundNet()));
            summaryLabel.setText("Server: " + r.summary());
            if (r != revealed) {
                revealed = r;
                reveal(r);
            }
        }
        newRoundButton.setDisable(!client.canNewRound());
        leaveButton.setDisable(client.reconnecting());
    }

    /** The server sends the dealer's hand with the result; flip the cards over one by one to show it. */
    private void reveal(ServerMessage.Result r) {
        UiSupport.fillBacks(dealerCards, 3, true);
        tracker.setStep(2);
        outcomeLabel.setOpacity(0);
        boolean reduce = nav.isReduceMotion();
        Animations.play(Animations.flipReveal(UiSupport.views(dealerCards), r.dealerCards(), () -> {
            tracker.setStep(3);
            Animations.play(Animations.revealResult(outcomeLabel, netLabel), reduce);
        }), reduce);
    }

    private void setOutcome(String outcome) {
        outcomeLabel.getStyleClass().removeAll("badge-win", "badge-loss", "badge-neutral");
        switch (outcome) {
            case "WIN" -> { outcomeLabel.setText("✔ Win"); outcomeLabel.getStyleClass().add("badge-win"); }
            case "LOSE" -> { outcomeLabel.setText("✘ Loss"); outcomeLabel.getStyleClass().add("badge-loss"); }
            case "FOLD" -> { outcomeLabel.setText("✘ Folded"); outcomeLabel.getStyleClass().add("badge-loss"); }
            case "PUSH" -> { outcomeLabel.setText("≈ Push"); outcomeLabel.getStyleClass().add("badge-neutral"); }
            case "DEALER_NOT_QUALIFIED" -> {
                outcomeLabel.setText("Dealer didn't qualify");
                outcomeLabel.getStyleClass().add("badge-neutral");
            }
            default -> { outcomeLabel.setText(outcome); outcomeLabel.getStyleClass().add("badge-neutral"); }
        }
    }
}
