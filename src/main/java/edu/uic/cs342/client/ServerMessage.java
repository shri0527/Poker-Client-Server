package edu.uic.cs342.client;

import java.util.ArrayList;
import java.util.List;

/**
 * A parsed server message. {@link #parse} is the only place that knows the wire format
 * (see PROTOCOL.md); everything else works with these typed records. It never throws:
 * anything it cannot understand becomes {@link Unknown}.
 */
public sealed interface ServerMessage {

    record Welcome(int clientId) implements ServerMessage { }

    /** phase is BETTING, DECISION or RESULTS. */
    record State(String phase, int totalWinnings, int carriedAnte, String message) implements ServerMessage { }

    record Cards(List<String> cards) implements ServerMessage { }

    record Hint(boolean play) implements ServerMessage { }

    record Result(List<String> dealerCards, String dealerHandName, String playerHandName,
                  boolean dealerQualified, String outcome, int antePay, int playPay,
                  int pairPlusPay, int roundNet, int totalWinnings, String summary) implements ServerMessage { }

    record Rejected(String reason) implements ServerMessage { }

    record Goodbye() implements ServerMessage { }

    record Shutdown(String reason) implements ServerMessage { }

    record Unknown(String raw) implements ServerMessage { }

    static ServerMessage parse(String line) {
        if (line == null) {
            return new Unknown("");
        }
        String raw = line.trim();
        try {
            // -1 keeps empty trailing fields; the free-text field is always last.
            String[] p = raw.split("\\|", -1);
            switch (p[0]) {
                case "WELCOME":
                    return new Welcome(Integer.parseInt(p[1].trim()));
                case "STATE":
                    return new State(p[1], Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim()),
                            joinFrom(p, 4));
                case "CARDS":
                    return new Cards(cardList(p[1]));
                case "HINT":
                    return new Hint("PLAY".equalsIgnoreCase(p[1].trim()));
                case "RESULT":
                    if (p.length < 12) {
                        return new Unknown(raw);
                    }
                    return new Result(cardList(p[1]), p[2], p[3], Boolean.parseBoolean(p[4].trim()), p[5],
                            Integer.parseInt(p[6].trim()), Integer.parseInt(p[7].trim()),
                            Integer.parseInt(p[8].trim()), Integer.parseInt(p[9].trim()),
                            Integer.parseInt(p[10].trim()), joinFrom(p, 11));
                case "ERROR":
                    return new Rejected(p.length > 1 ? joinFrom(p, 1) : "The server rejected the request.");
                case "GOODBYE":
                    return new Goodbye();
                case "SHUTDOWN":
                    return new Shutdown(p.length > 1 ? joinFrom(p, 1) : "The server is shutting down.");
                default:
                    return new Unknown(raw);
            }
        } catch (RuntimeException e) {     // NumberFormatException, missing fields
            return new Unknown(raw);
        }
    }

    private static String joinFrom(String[] p, int from) {
        return from >= p.length ? "" : String.join("|", java.util.Arrays.copyOfRange(p, from, p.length));
    }

    private static List<String> cardList(String field) {
        List<String> out = new ArrayList<>();
        for (String c : field.split(",")) {
            if (!c.isBlank()) {
                out.add(c.trim());
            }
        }
        return out;
    }
}
