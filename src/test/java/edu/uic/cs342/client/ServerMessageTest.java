package edu.uic.cs342.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerMessageTest {

    @Test
    void parsesWelcomeAndState() {
        assertEquals(new ServerMessage.Welcome(101), ServerMessage.parse("WELCOME|101"));
        assertEquals(new ServerMessage.State("DECISION", -5, 10, "Cards dealt."),
                ServerMessage.parse("STATE|DECISION|-5|10|Cards dealt."));
    }

    @Test
    void parsesCardsAndHint() {
        assertEquals(new ServerMessage.Cards(java.util.List.of("QH", "10S", "2C")), ServerMessage.parse("CARDS|QH,10S,2C"));
        assertEquals(new ServerMessage.Hint(true), ServerMessage.parse("HINT|PLAY"));
        assertEquals(new ServerMessage.Hint(false), ServerMessage.parse("HINT|FOLD"));
    }

    @Test
    void parsesResult() {
        ServerMessage m = ServerMessage.parse("RESULT|6D,9C,4S|High Card|Pair|true|WIN|10|10|5|25|20|You won.");
        ServerMessage.Result r = assertInstanceOf(ServerMessage.Result.class, m);
        assertEquals(3, r.dealerCards().size());
        assertEquals("Pair", r.playerHandName());
        assertTrue(r.dealerQualified());
        assertEquals("WIN", r.outcome());
        assertEquals(25, r.roundNet());
        assertEquals(20, r.totalWinnings());
        assertEquals("You won.", r.summary());
    }

    @Test
    void parsesErrorGoodbyeShutdown() {
        assertEquals(new ServerMessage.Rejected("Bad bet"), ServerMessage.parse("ERROR|Bad bet"));
        assertEquals(new ServerMessage.Goodbye(), ServerMessage.parse("GOODBYE"));
        assertEquals(new ServerMessage.Shutdown("Server is shutting down."), ServerMessage.parse("SHUTDOWN|Server is shutting down."));
    }

    @Test
    void malformedMessagesBecomeUnknownAndNeverThrow() {
        assertInstanceOf(ServerMessage.Unknown.class, ServerMessage.parse("STATE|DECISION|abc|0|x"));
        assertInstanceOf(ServerMessage.Unknown.class, ServerMessage.parse("RESULT|too|short"));
        assertInstanceOf(ServerMessage.Unknown.class, ServerMessage.parse("NONSENSE"));
        assertInstanceOf(ServerMessage.Unknown.class, ServerMessage.parse(""));
        assertInstanceOf(ServerMessage.Unknown.class, ServerMessage.parse(null));
    }

    @Test
    void cardFaceDescribesCodes() {
        CardFace f = CardFace.of("10S");
        assertEquals("10", f.rank());
        assertEquals("10 of Spades", f.spoken());
        assertTrue(CardFace.of("QH").isRed());
    }
}
