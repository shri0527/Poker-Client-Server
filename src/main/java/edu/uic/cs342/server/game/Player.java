package edu.uic.cs342.server.game;
import java.util.ArrayList;
public class Player {
    private final String name;
    private ArrayList<Card> hand;
    private int anteBet;
    private int pairPlusBet;
    private int playBet;
    private int totalWinnings;
    private boolean folded;

    public Player(String name) {
        this.name = name;
        this.hand = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public ArrayList<Card> getHand() {
        return hand;
    }

    public void setHand(ArrayList<Card> hand) {
        this.hand = new ArrayList<>(hand);
    }

    public int getAnteBet() {
        return anteBet;
    }

    public void setAnteBet(int anteBet) {
        this.anteBet = anteBet;
    }

    public int getPairPlusBet() {
        return pairPlusBet;
    }

    public void setPairPlusBet(int pairPlusBet) {
        this.pairPlusBet = pairPlusBet;
    }

    public int getPlayBet() {
        return playBet;
    }

    public void setPlayBet(int playBet) {
        this.playBet = playBet;
    }

    public int getTotalWinnings() {
        return totalWinnings;
    }

    public void addWinnings(int amount) {
        this.totalWinnings += amount;
    }

    public boolean hasFolded() {
        return folded;
    }

    public void setFolded(boolean folded) {
        this.folded = folded;
    }

    /** Clears the hand, Play wager, Pair Plus wager, and fold flag for a new round. */
    public void resetForNewRound(boolean keepAnte) {
        hand = new ArrayList<>();
        pairPlusBet = 0;
        playBet = 0;
        folded = false;
        if (!keepAnte) {
            anteBet = 0;
        }
    }

    /** Resets everything, including winnings (for "return to main menu / new game"). */
    public void resetAll() {
        resetForNewRound(false);
        totalWinnings = 0;
    }
}
