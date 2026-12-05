package edu.uic.cs342.server.game;

import java.util.List;

/**
 * Everything the server reports about one finished round for one player.
 * Money values are net amounts: positive = won, negative = lost, 0 = returned/carried.
 *
 * @param dealerHand      the dealer's three cards
 * @param dealerHandName  e.g. "Pair"
 * @param dealerQualified true if the dealer had Queen-high or better
 * @param playerHand      the player's three cards
 * @param playerHandName  e.g. "Straight"
 * @param outcome         how the Ante/Play wagers ended
 * @param antePay         net result of the Ante
 * @param playPay         net result of the Play wager
 * @param pairPlusPay     net result of the Pair Plus wager (0 if no bet)
 * @param roundNet        antePay + playPay + pairPlusPay
 * @param totalWinnings   cumulative winnings after this round
 * @param anteCarried     true if the Ante stays on the table for the next round
 * @param summary         one plain-English sentence for the client to display
 */
public record RoundResult(
        List<Card> dealerHand,
        String dealerHandName,
        boolean dealerQualified,
        List<Card> playerHand,
        String playerHandName,
        Outcome outcome,
        int antePay,
        int playPay,
        int pairPlusPay,
        int roundNet,
        int totalWinnings,
        boolean anteCarried,
        String summary) {

    public RoundResult {
        dealerHand = List.copyOf(dealerHand);
        playerHand = List.copyOf(playerHand);
    }
}
