package edu.uic.cs342.server.game;
import java.util.ArrayList;
public class Dealer {
    public static final int HAND_SIZE = 3;
    public static final int RESHUFFLE_THRESHOLD = 34;

    private final Deck theDeck;
    private ArrayList<Card> dealersHand;

    public Dealer() {
        this(new Deck());
    }

    /** Lets tests supply a deck (e.g. one built with a seeded Random). */
    public Dealer(Deck deck) {
        this.theDeck = deck;
        this.dealersHand = new ArrayList<>();
    }

    /** Deals and returns a new three-card hand from the deck. */
    public ArrayList<Card> dealHand() {
        if (theDeck.size() <= RESHUFFLE_THRESHOLD) {
            theDeck.newDeck();
        }
        ArrayList<Card> hand = new ArrayList<>(HAND_SIZE);
        for (int i = 0; i < HAND_SIZE; i++) {
            hand.add(theDeck.draw());
        }
        return hand;
    }

    /** Deals the dealer's own hand and stores it. */
    public ArrayList<Card> dealDealerHand() {
        dealersHand = dealHand();
        return dealersHand;
    }

    public ArrayList<Card> getDealersHand() {
        return dealersHand;
    }

    /** Mainly for tests that need a specific dealer hand. */
    public void setDealersHand(ArrayList<Card> hand) {
        this.dealersHand = new ArrayList<>(hand);
    }

    public Deck getDeck() {
        return theDeck;
    }

    public int cardsRemaining() {
        return theDeck.size();
    }
}
