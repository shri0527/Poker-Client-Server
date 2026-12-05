package edu.uic.cs342.server.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure game-rule and payout calculations. No JavaFX, no state, so it can be
 * unit-tested directly.
 *
 * Return-value conventions (from the original project):
 *
 * evalHand:   0 = High Card, 1 = Straight Flush, 2 = Three of a Kind,
 *             3 = Straight, 4 = Flush, 5 = Pair
 *
 * evalPPWinnings: amount won on the Pair Plus bet (bet x payout odds),
 *             or 0 if the hand is lower than a Pair.
 *
 * compareHands: 0 = tie / neither hand won, 1 = dealer wins, 2 = player wins
 *
 * Design decision: A-2-3 counts as a straight (the lowest one, ranked as 3-high),
 * which matches standard casino Three Card Poker. Q-K-A is the highest straight.
 */

public class ThreeCardLogic {
    public static final int HIGH_CARD = 0;
    public static final int STRAIGHT_FLUSH = 1;
    public static final int THREE_OF_A_KIND = 2;
    public static final int STRAIGHT = 3;
    public static final int FLUSH = 4;
    public static final int PAIR = 5;

    public static final int TIE = 0;
    public static final int DEALER_WINS = 1;
    public static final int PLAYER_WINS = 2;

    /** Dealer needs at least Queen-high to qualify. */
    public static final int DEALER_QUALIFY_VALUE = 12;

    private ThreeCardLogic() {
        // static utility class
    }

    /** Classifies a three-card hand using the codes above. */
    public static int evalHand(ArrayList<Card> hand) {
        validate(hand);
        List<Integer> v = sortedValuesDescending(hand);
        boolean flush = isFlush(hand);
        boolean straight = isStraight(v);
        boolean trips = v.get(0).equals(v.get(1)) && v.get(1).equals(v.get(2));
        boolean pair = !trips && (v.get(0).equals(v.get(1)) || v.get(1).equals(v.get(2)));

        if (straight && flush) return STRAIGHT_FLUSH;
        if (trips) return THREE_OF_A_KIND;
        if (straight) return STRAIGHT;
        if (flush) return FLUSH;
        if (pair) return PAIR;
        return HIGH_CARD;
    }

    /**
     * Pair Plus winnings for the given bet. Paid only on Pair or better,
     * regardless of the dealer's hand. Returns 0 for a High Card hand or a bet of 0.
     */
    public static int evalPPWinnings(ArrayList<Card> hand, int bet) {
        if (bet <= 0) {
            return 0;
        }
        return switch (evalHand(hand)) {
            case STRAIGHT_FLUSH -> bet * 40;
            case THREE_OF_A_KIND -> bet * 30;
            case STRAIGHT -> bet * 6;
            case FLUSH -> bet * 3;
            case PAIR -> bet;
            default -> 0;
        };
    }

    /**
     * Compares dealer and player hands.
     * Higher category wins; within the same category, ties are broken card by card
     * (for pairs: the pair value first, then the kicker). Suits never break ties.
     */
    public static int compareHands(ArrayList<Card> dealer, ArrayList<Card> player) {
        int dealerStrength = categoryStrength(evalHand(dealer));
        int playerStrength = categoryStrength(evalHand(player));
        if (dealerStrength != playerStrength) {
            return dealerStrength > playerStrength ? DEALER_WINS : PLAYER_WINS;
        }

        int[] d = tieBreakValues(dealer);
        int[] p = tieBreakValues(player);
        for (int i = 0; i < d.length; i++) {
            if (d[i] != p[i]) {
                return d[i] > p[i] ? DEALER_WINS : PLAYER_WINS;
            }
        }
        return TIE;
    }

    // ---------- Extra helpers (not required, but useful to the GameService and UI) ----------

    /** True if the dealer's hand is Queen-high or better. */
    public static boolean dealerQualifies(ArrayList<Card> dealerHand) {
        if (evalHand(dealerHand) != HIGH_CARD) {
            return true;
        }
        return sortedValuesDescending(dealerHand).get(0) >= DEALER_QUALIFY_VALUE;
    }

    /**
     * Basic strategy hint: Play with Queen-6-4 or better, otherwise Fold.
     * Any hand that is a Pair or better is always a Play. High-card hands are compared card by card
     * against Q-6-4. Based only on the player's own hand, since the dealer's cards are hidden.
     */
    public static boolean isBestPlay(ArrayList<Card> hand) {
        if (evalHand(hand) != HIGH_CARD) {
            return true;
        }
        int[] values = tieBreakValues(hand);          // high to low, e.g. [12, 6, 4]
        int[] threshold = {12, 6, 4};                 // Queen-6-4
        for (int i = 0; i < threshold.length; i++) {
            if (values[i] != threshold[i]) {
                return values[i] > threshold[i];
            }
        }
        return true;                                  // exactly Queen-6-4
    }

    /** Human-readable name for an evalHand code, e.g. "Straight Flush". */
    public static String handName(int handCode) {
        return switch (handCode) {
            case STRAIGHT_FLUSH -> "Straight Flush";
            case THREE_OF_A_KIND -> "Three of a Kind";
            case STRAIGHT -> "Straight";
            case FLUSH -> "Flush";
            case PAIR -> "Pair";
            case HIGH_CARD -> "High Card";
            default -> throw new IllegalArgumentException("Unknown hand code: " + handCode);
        };
    }

    // ---------- Private helpers ----------

    private static void validate(ArrayList<Card> hand) {
        if (hand == null || hand.size() != 3) {
            throw new IllegalArgumentException("A hand must contain exactly 3 cards");
        }
    }

    /** Maps evalHand codes to a strength where bigger is better. */
    private static int categoryStrength(int handCode) {
        return switch (handCode) {
            case STRAIGHT_FLUSH -> 5;
            case THREE_OF_A_KIND -> 4;
            case STRAIGHT -> 3;
            case FLUSH -> 2;
            case PAIR -> 1;
            default -> 0;
        };
    }

    private static List<Integer> sortedValuesDescending(ArrayList<Card> hand) {
        List<Integer> values = new ArrayList<>(3);
        for (Card c : hand) {
            values.add(c.getValue());
        }
        values.sort(Collections.reverseOrder());
        return values;
    }

    private static boolean isFlush(ArrayList<Card> hand) {
        char s = hand.get(0).getSuit();
        return hand.get(1).getSuit() == s && hand.get(2).getSuit() == s;
    }

    /** Expects values sorted high to low. */
    private static boolean isStraight(List<Integer> v) {
        boolean consecutive = v.get(0) - v.get(1) == 1 && v.get(1) - v.get(2) == 1;
        boolean aceLow = v.get(0) == 14 && v.get(1) == 3 && v.get(2) == 2;
        return consecutive || aceLow;
    }

    /**
     * Values to compare, most important first, for two hands in the same category.
     * Pair: [pair, pair, kicker]. Straights: A-2-3 is treated as [3, 2, 1].
     * Everything else: cards high to low.
     */
    private static int[] tieBreakValues(ArrayList<Card> hand) {
        List<Integer> v = sortedValuesDescending(hand);
        int code = evalHand(hand);

        if (code == PAIR) {
            int pairValue = v.get(1);                       // middle card is always part of the pair
            int kicker = v.get(0).equals(pairValue) ? v.get(2) : v.get(0);
            return new int[]{pairValue, pairValue, kicker};
        }
        if ((code == STRAIGHT || code == STRAIGHT_FLUSH) && v.get(0) == 14 && v.get(1) == 3) {
            return new int[]{3, 2, 1};
        }
        return new int[]{v.get(0), v.get(1), v.get(2)};
    }
}
