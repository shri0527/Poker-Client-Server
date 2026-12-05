package edu.uic.cs342.server.game;

/** How a single player's Ante/Play wagers ended for the round. */
public enum Outcome {
    /** Player beat a qualifying dealer: Ante and Play each pay 1:1. */
    WIN,
    /** Qualifying dealer beat the player: Ante and Play are lost. */
    LOSE,
    /** Exact tie with a qualifying dealer: Ante and Play are returned. */
    PUSH,
    /** Player folded: Ante and Pair Plus are lost. */
    FOLD,
    /** Dealer did not qualify: Play returned, Ante carried to the next round. */
    DEALER_NOT_QUALIFIED
}