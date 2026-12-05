package edu.uic.cs342.server;

import edu.uic.cs342.server.game.Card;
import edu.uic.cs342.server.game.GamePhase;
import edu.uic.cs342.server.game.RoundResult;

import java.util.List;
import java.util.StringJoiner;

/**
 * Builds the text messages the server sends. See PROTOCOL.md for the full format.
 * Every message is one line; fields are separated by '|'.
 */
public final class Protocol {

    public static final String SEP = "|";
    /** Regex for splitting on the separator. */
    public static final String SPLIT = "\\|";

    // Client -> server commands
    public static final String JOIN = "JOIN";
    public static final String BET = "BET";
    public static final String PLAY = "PLAY";
    public static final String FOLD = "FOLD";
    public static final String NEW_ROUND = "NEW_ROUND";
    public static final String QUIT = "QUIT";

    private Protocol() {
    }

    public static String welcome(int clientId) {
        return "WELCOME" + SEP + clientId;
    }

    public static String state(GamePhase phase, int totalWinnings, int carriedAnte, String message) {
        return "STATE" + SEP + phase + SEP + totalWinnings + SEP + carriedAnte + SEP + clean(message);
    }

    public static String cards(List<Card> hand) {
        return "CARDS" + SEP + cardList(hand);
    }

    public static String hint(boolean play) {
        return "HINT" + SEP + (play ? "PLAY" : "FOLD");
    }

    public static String result(RoundResult r) {
        return "RESULT"
                + SEP + cardList(r.dealerHand())
                + SEP + r.dealerHandName()
                + SEP + r.playerHandName()
                + SEP + r.dealerQualified()
                + SEP + r.outcome()
                + SEP + r.antePay()
                + SEP + r.playPay()
                + SEP + r.pairPlusPay()
                + SEP + r.roundNet()
                + SEP + r.totalWinnings()
                + SEP + clean(r.summary());
    }

    public static String error(String reason) {
        return "ERROR" + SEP + clean(reason);
    }

    public static String goodbye() {
        return "GOODBYE";
    }

    public static String shutdown(String reason) {
        return "SHUTDOWN" + SEP + clean(reason);
    }

    /** Card code = rank label + suit letter, e.g. "QH", "10S", "AC". */
    public static String cardCode(Card c) {
        return c.getRankLabel() + c.getSuit();
    }

    /** Comma-separated card codes, e.g. "QH,10S,2C". */
    public static String cardList(List<Card> hand) {
        StringJoiner j = new StringJoiner(",");
        for (Card c : hand) {
            j.add(cardCode(c));
        }
        return j.toString();
    }

    /** Removes characters that would break the message format. */
    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("|", "/").replace("\r", " ").replace("\n", " ");
    }
}
