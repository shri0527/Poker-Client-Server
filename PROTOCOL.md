# Three Card Poker — Communication Protocol

## Format
- Text over a TCP socket, UTF-8.
- **One message per line**: every message ends with a newline (`\n`). This is the message boundary.
- Fields inside a message are separated by `|`. The first field is the message type.
- The server is authoritative: it deals, evaluates hands, decides outcomes and calculates all money.
  The client only sends requests and displays what the server sends back.
- Each client only ever receives its **own** cards and game state.

### Card format
A card is its rank followed by its suit letter: `2`–`10`, `J`, `Q`, `K`, `A` + `C` `D` `H` `S`.
Examples: `QH` (Queen of Hearts), `10S`, `AC`. A hand is three cards separated by commas: `QH,10S,2C`.
(This matches the Project 2 card image names, e.g. `QH.png`.)

## Client → Server

| Message | Meaning | Allowed when |
|---|---|---|
| `JOIN|name` | Join with a player name (1–20 characters, must not already be in use) | Once, right after connecting |
| `BET|ante|pairPlus` | Place bets and deal. Ante $5–$25. Pair Plus `0` (no bet) or $5–$25. If an Ante carried over, `ante` must equal it | Phase `BETTING` |
| `PLAY` | Place the Play wager (equal to the Ante) and settle the round | Phase `DECISION` |
| `FOLD` | Fold: lose the Ante and Pair Plus | Phase `DECISION` |
| `NEW_ROUND` | Start another round | Phase `RESULTS` |
| `QUIT` | Disconnect | Any time |

## Server → Client

| Message | Meaning |
|---|---|
| `WELCOME|clientId` | JOIN accepted. Example: `WELCOME|101` |
| `STATE|phase|totalWinnings|carriedAnte|message` | Current state. `phase` is `BETTING`, `DECISION` or `RESULTS`. `carriedAnte` is the Ante carried from last round (`0` if none; lock the Ante field when it is > 0). `message` is text to show the player |
| `CARDS|c1,c2,c3` | The player's own three cards (sent after a valid BET) |
| `HINT|PLAY` or `HINT|FOLD` | Server's "best play" tip (Queen-6-4 or better = PLAY). Calculated by the server |
| `RESULT|dealerCards|dealerHand|playerHand|dealerQualified|outcome|antePay|playPay|pairPlusPay|roundNet|totalWinnings|summary` | Round result (see below) |
| `ERROR|reason` | The request was invalid or not allowed right now. The connection stays open |
| `GOODBYE` | Reply to `QUIT`; the server then closes the connection |
| `SHUTDOWN|reason` | The server is stopping; the connection will close |

### RESULT fields
| Field | Example | Meaning |
|---|---|---|
| dealerCards | `QH,AC,4C` | Dealer's three cards |
| dealerHand | `High Card` | Dealer's hand name |
| playerHand | `Pair` | Player's hand name |
| dealerQualified | `true` | Dealer had Queen-high or better |
| outcome | `WIN` | `WIN`, `LOSE`, `PUSH` (tie), `FOLD`, or `DEALER_NOT_QUALIFIED` |
| antePay | `10` | Net result of the Ante (negative = lost, 0 = returned/carried) |
| playPay | `10` | Net result of the Play wager |
| pairPlusPay | `5` | Net result of Pair Plus (0 if no bet) |
| roundNet | `25` | Total won/lost this round |
| totalWinnings | `25` | Cumulative winnings after this round |
| summary | `You beat the dealer with a Pair. Pair Plus won $5.` | Sentence to show the player |

Hand names: `Straight Flush`, `Three of a Kind`, `Straight`, `Flush`, `Pair`, `High Card`.

## Typical conversation
```
C: JOIN|Alex
S: WELCOME|101
S: STATE|BETTING|0|0|Welcome, Alex! Place your Ante ($5-$25) and optional Pair Plus.
C: BET|10|5
S: CARDS|4H,JD,4S
S: HINT|PLAY
S: STATE|DECISION|0|0|Cards dealt. Choose Play or Fold.
C: PLAY
S: RESULT|QH,AC,4C|High Card|Pair|true|WIN|10|10|5|25|25|You beat the dealer with a Pair. Pair Plus won $5.
S: STATE|RESULTS|25|0|You beat the dealer with a Pair. Pair Plus won $5.
C: NEW_ROUND
S: STATE|BETTING|25|0|New round. Place your Ante ($5-$25) and optional Pair Plus.
C: QUIT
S: GOODBYE
```

## Errors
- Messages that are malformed, unknown, or sent in the wrong phase get `ERROR|reason`.
  The server never crashes or disconnects the client because of a bad message.
  Examples: `ERROR|Ante must be between $5 and $25.`, `ERROR|You can't play right now (current phase: RESULTS).`
- If the connection drops (the server stops or the network fails), the client's read returns
  end-of-stream or throws an exception: show "Connection lost" and return to the Connection screen.
- Text fields never contain `|` or newlines (the server replaces them).

## Testing the server without the client
Start the server, then in a terminal: `telnet localhost 5555` (Windows) or `nc localhost 5555`
(Mac/Linux), and type messages such as `JOIN|Alex`, `BET|10|5`, `PLAY`.
