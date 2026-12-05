package edu.uic.cs342.server.game;
import java.util.Objects;

public class Card {
    public static final char[] SUITS = {'C', 'D', 'H', 'S'};
    public static final int MIN_VALUE = 2;
    public static final int MAX_VALUE = 14;

    private final char suit;
    private final int value;

    public Card(char suit, int value) {
        char s = Character.toUpperCase(suit);
        if (s != 'C' && s != 'D' && s != 'H' && s != 'S') {
            throw new IllegalArgumentException("Invalid suit: " + suit);
        }
        if (value < MIN_VALUE || value > MAX_VALUE) {
            throw new IllegalArgumentException("Card value must be 2-14, got " + value);
        }
        this.suit = s;
        this.value = value;
    }

    public char getSuit() {
        return suit;
    }

    public int getValue() {
        return value;
    }

    /** Short rank label: "2".."10", "J", "Q", "K", "A". */
    public String getRankLabel() {
        return switch (value) {
            case 11 -> "J";
            case 12 -> "Q";
            case 13 -> "K";
            case 14 -> "A";
            default -> String.valueOf(value);
        };
    }

    /** Full suit name, e.g. "Hearts". Useful for accessible labels. */
    public String getSuitName() {
        return switch (suit) {
            case 'C' -> "Clubs";
            case 'D' -> "Diamonds";
            case 'H' -> "Hearts";
            default -> "Spades";
        };
    }

    /**
     * Suggested image file name for the front end, e.g. "QH.png" or "10S.png".
     * The front end can use this or ignore it.
     */
    public String getImageName() {
        return getRankLabel() + suit + ".png";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card other)) return false;
        return suit == other.suit && value == other.value;
    }

    @Override
    public int hashCode() {
        return Objects.hash(suit, value);
    }

    /** e.g. "Q of Hearts". */
    @Override
    public String toString() {
        return getRankLabel() + " of " + getSuitName();
    }
}
