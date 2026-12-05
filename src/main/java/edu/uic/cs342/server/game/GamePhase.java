package edu.uic.cs342.server.game;

/**
 * Stages of one player's round on the server.
 * BETTING -> DECISION -> RESULTS -> (NEW_ROUND) BETTING
 */
public enum GamePhase {
    /** Waiting for the player's Ante (required) and Pair Plus (optional). */
    BETTING,
    /** Cards are dealt; the player must Play or Fold. Dealer cards stay hidden. */
    DECISION,
    /** Round is settled; results have been sent. Waiting for NEW_ROUND. */
    RESULTS
}
