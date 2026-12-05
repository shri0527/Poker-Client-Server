package edu.uic.cs342.server.game;

import java.util.ArrayList;

/**
 * One player's game against their own dealer. This is the one-player, server-side
 * version of the Project 2 GameService.
 *
 * Thread safety: each connected client gets its own GameSession, and only that
 * client's ClientHandler thread ever calls it. Sessions share nothing (each has its
 * own Player, Dealer and Deck), so players can never interfere with each other and
 * no locking is needed here.
 *
 * Round flow:
 *   BETTING   placeBets(ante, pairPlus)  -> deals cards, moves to DECISION
 *   DECISION  play() or fold()           -> settles the round, moves to RESULTS
 *   RESULTS   newRound()                 -> back to BETTING
 *
 * Calling an action in the wrong phase throws IllegalStateException; the
 * ClientHandler turns that into an ERROR message for the client.
 */
public class GameSession {

    public static final int MIN_BET = 5;
    public static final int MAX_BET = 25;

    private final Player player;
    private final Dealer dealer;
    private GamePhase phase;
    private boolean anteCarried;
    private RoundResult lastResult;

    public GameSession(String playerName) {
        this(playerName, new Dealer());
    }

    /** Lets tests supply a Dealer with a known deck. */
    public GameSession(String playerName, Dealer dealer) {
        this.player = new Player(playerName);
        this.dealer = dealer;
        this.phase = GamePhase.BETTING;
    }

    // ------------------------------------------------------------------ BETTING

    /**
     * Validates and places the wagers, then deals three cards to the player and the dealer.
     *
     * @param ante     required, $5-$25 (must equal the carried Ante if one carried over)
     * @param pairPlus 0 for no bet, otherwise $5-$25
     * @return null if accepted, otherwise a message explaining what is wrong
     */
    public String placeBets(int ante, int pairPlus) {
        requirePhase(GamePhase.BETTING, "place bets");

        if (anteCarried && ante != player.getAnteBet()) {
            return "Your $" + player.getAnteBet() + " Ante carried over from last round and can't be changed.";
        }
        if (ante < MIN_BET || ante > MAX_BET) {
            return "Ante must be between $" + MIN_BET + " and $" + MAX_BET + ".";
        }
        if (pairPlus != 0 && (pairPlus < MIN_BET || pairPlus > MAX_BET)) {
            return "Pair Plus must be $0 (no bet) or between $" + MIN_BET + " and $" + MAX_BET + ".";
        }

        player.setAnteBet(ante);
        player.setPairPlusBet(pairPlus);
        player.setHand(dealer.dealHand());
        dealer.dealDealerHand();
        phase = GamePhase.DECISION;
        return null;
    }

    // ----------------------------------------------------------------- DECISION

    /** Server-side "best play" tip (Queen-6-4 or better). Only valid during DECISION. */
    public boolean isBestPlay() {
        requirePhase(GamePhase.DECISION, "get a hint");
        return ThreeCardLogic.isBestPlay(player.getHand());
    }

    /** Player places a Play wager equal to the Ante; the round is settled. */
    public RoundResult play() {
        requirePhase(GamePhase.DECISION, "play");
        player.setPlayBet(player.getAnteBet());
        return settle();
    }

    /** Player folds and forfeits the Ante and Pair Plus; the round is settled. */
    public RoundResult fold() {
        requirePhase(GamePhase.DECISION, "fold");
        player.setFolded(true);
        return settle();
    }

    // ------------------------------------------------------------------ RESULTS

    /** Starts the next round. A carried Ante stays on the table. */
    public void newRound() {
        requirePhase(GamePhase.RESULTS, "start a new round");
        player.resetForNewRound(anteCarried);
        dealer.setDealersHand(new ArrayList<>());
        lastResult = null;
        phase = GamePhase.BETTING;
    }

    /**
     * Rules (same as Project 2):
     * - Fold: lose Ante and Pair Plus.
     * - Pair Plus (not folded): paid by evalPPWinnings, otherwise lost. Independent of the dealer.
     * - Dealer doesn't qualify: Play returned, Ante carried to next round.
     * - Dealer qualifies: win = Ante and Play each pay 1:1; lose = both lost; tie = both returned.
     */
    private RoundResult settle() {
        ArrayList<Card> dealerHand = dealer.getDealersHand();
        ArrayList<Card> playerHand = player.getHand();
        boolean qualified = ThreeCardLogic.dealerQualifies(dealerHand);
        String dealerName = ThreeCardLogic.handName(ThreeCardLogic.evalHand(dealerHand));
        String playerName = ThreeCardLogic.handName(ThreeCardLogic.evalHand(playerHand));

        int ante = player.getAnteBet();
        int play = player.getPlayBet();
        int pp = player.getPairPlusBet();

        int antePay;
        int playPay;
        int ppPay;
        boolean carry = false;
        Outcome outcome;
        String summary;

        if (player.hasFolded()) {
            outcome = Outcome.FOLD;
            antePay = -ante;
            playPay = 0;
            ppPay = -pp;
            summary = "You folded and lost $" + (ante + pp) + ".";
        } else {
            int ppWin = ThreeCardLogic.evalPPWinnings(playerHand, pp);
            ppPay = ppWin > 0 ? ppWin : -pp;

            if (!qualified) {
                outcome = Outcome.DEALER_NOT_QUALIFIED;
                antePay = 0;
                playPay = 0;
                carry = true;
                summary = "Dealer did not qualify. Your Play wager is returned and your $"
                        + ante + " Ante carries over.";
            } else {
                int cmp = ThreeCardLogic.compareHands(dealerHand, playerHand);
                if (cmp == ThreeCardLogic.PLAYER_WINS) {
                    outcome = Outcome.WIN;
                    antePay = ante;
                    playPay = play;
                    summary = "You beat the dealer with a " + playerName + ".";
                } else if (cmp == ThreeCardLogic.DEALER_WINS) {
                    outcome = Outcome.LOSE;
                    antePay = -ante;
                    playPay = -play;
                    summary = "The dealer's " + dealerName + " beat your " + playerName + ".";
                } else {
                    outcome = Outcome.PUSH;
                    antePay = 0;
                    playPay = 0;
                    summary = "You tied the dealer. Ante and Play are returned.";
                }
            }
            if (pp > 0) {
                summary += ppPay > 0 ? " Pair Plus won $" + ppPay + "." : " Pair Plus lost $" + pp + ".";
            }
        }

        anteCarried = carry;
        int roundNet = antePay + playPay + ppPay;
        player.addWinnings(roundNet);

        lastResult = new RoundResult(dealerHand, dealerName, qualified, playerHand, playerName,
                outcome, antePay, playPay, ppPay, roundNet, player.getTotalWinnings(), carry, summary);
        phase = GamePhase.RESULTS;
        return lastResult;
    }

    // -------------------------------------------------------------- read-only

    public GamePhase getPhase() {
        return phase;
    }

    public Player getPlayer() {
        return player;
    }

    public int getTotalWinnings() {
        return player.getTotalWinnings();
    }

    /** Amount of Ante carried over from last round, or 0 if none. */
    public int getCarriedAnte() {
        return anteCarried ? player.getAnteBet() : 0;
    }

    public RoundResult getLastResult() {
        return lastResult;
    }

    private void requirePhase(GamePhase expected, String action) {
        if (phase != expected) {
            throw new IllegalStateException("You can't " + action + " right now (current phase: " + phase + ").");
        }
    }
}
