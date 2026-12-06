package edu.uic.cs342.client;

/** Display helper for a card code such as "QH", "10S", "AC" (rank label + suit letter). Pure display, no rules. */
public record CardFace(String rank, char suit) {

    public static CardFace of(String code) {
        String c = code.trim();
        if (c.length() < 2) {
            return new CardFace("?", '?');
        }
        return new CardFace(c.substring(0, c.length() - 1), Character.toUpperCase(c.charAt(c.length() - 1)));
    }

    public String symbol() {
        return switch (suit) {
            case 'C' -> "♣";
            case 'D' -> "♦";
            case 'H' -> "♥";
            case 'S' -> "♠";
            default -> "?";
        };
    }

    public boolean isRed() {
        return suit == 'D' || suit == 'H';
    }

    /** Spoken form for accessibility, e.g. "Queen of Hearts". */
    public String spoken() {
        String r = switch (rank) {
            case "J" -> "Jack";
            case "Q" -> "Queen";
            case "K" -> "King";
            case "A" -> "Ace";
            default -> rank;
        };
        String s = switch (suit) {
            case 'C' -> "Clubs";
            case 'D' -> "Diamonds";
            case 'H' -> "Hearts";
            case 'S' -> "Spades";
            default -> "?";
        };
        return r + " of " + s;
    }
}
