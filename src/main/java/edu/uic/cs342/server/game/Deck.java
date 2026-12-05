package edu.uic.cs342.server.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/**
 * A standard 52-card deck. Extends ArrayList<Card> like the original project,
 * so the deck itself is the list of remaining cards.
 */
public class Deck extends ArrayList<Card> {

    private static final long serialVersionUID = 1L;

    public static final int FULL_DECK_SIZE = 52;

    private final Random random;

    /** Creates a full, shuffled deck. */
    public Deck() {
        this(new Random());
    }

    /** Creates a full, shuffled deck using the given Random (handy for repeatable tests). */
    public Deck(Random random) {
        this.random = random;
        newDeck();
    }

    /** Clears the deck, refills it with all 52 cards, and shuffles. */
    public void newDeck() {
        clear();
        for (char suit : Card.SUITS) {
            for (int value = Card.MIN_VALUE; value <= Card.MAX_VALUE; value++) {
                add(new Card(suit, value));
            }
        }
        shuffle();
    }

    /** Same as newDeck(); named to match the write-up's "resetting". */
    public void reset() {
        newDeck();
    }

    /** Shuffles the cards currently in the deck. */
    public void shuffle() {
        Collections.shuffle(this, random);
    }

    /** Removes and returns the top card. */
    public Card draw() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot draw from an empty deck");
        }
        return remove(size() - 1);
    }
}