# Networked Three Card Poker (CS 342 Project 3)

Authors: Aarna Patel and Shrinidhi Tanthullu

A Java 25 / JavaFX 25 client and server that play Three Card Poker over TCP sockets.
The **server** runs all rules (deck, hands, dealer qualification, payouts, winnings). The **client** only sends
commands and displays what the server reports.

## Build and run

Requirements: JDK 25, Maven 3.9+. Dependencies (JavaFX 25.0.4, JUnit 5, TestFX) are downloaded by Maven.
This is one Maven project containing both applications.

```
# terminal 1: server (press "Start Server" in its window; default port 5555)
mvn clean compile exec:java -Dexec.mainClass=edu.uic.cs342.server.ServerApp

# terminals 2, 3, 4...: one per client
mvn compile exec:java -Dexec.mainClass=edu.uic.cs342.client.ClientApp

# client tests (TestFX opens real windows; do not touch the mouse while they run)
mvn test
```

In IntelliJ, run `edu.uic.cs342.server.ServerLauncher` and `edu.uic.cs342.client.Launcher` instead (they start the
JavaFX applications from the classpath); enable "Allow multiple instances" to open several clients.

## How to play

1. Start the server and press **Start**. Start as many clients as you like (the demo uses three).
2. **Menu screen:** press **Start Game** (or **Rules**, **Quit**). On first launch a short loading intro plays; click or press a key to skip it.
3. **Connection screen:** enter the host (`localhost` on one machine), the server port (default 5555) and a name, then **Connect**.
   Names must be unique among connected players and are compared without regard to case: if `aarna` is connected, `AARNA` is rejected.
   A rejected name or an unreachable server shows the reason in the red bar and keeps you on this screen.
4. **Table screen:** enter an Ante ($5 to $25) and an optional Pair Plus ($5 to $25, blank for none), press **Deal**.
   Your cards appear, with the server's **Best Play** tag beside Play or Fold (the header's **Show hints** box hides it). Press **Play** or **Fold**.
5. **Results screen:** the dealer's cards flip, then it shows your hand, outcome, each wager's payout, the round total and cumulative winnings.
   **Play Again** returns to the table; **Disconnect** leaves the server and returns to the Connection screen.
6. If the dealer does not qualify, your Ante is carried to the next round and the Ante field is locked at that amount.
7. The header also has **Theme** (Classic/Dark), **Reduce motion** (turns off animations), **Rules**, and **Quit** (asks to confirm while connected).

If the connection drops or the server stops, the table shows a "Connection lost" panel with **Reconnect**
(joins again as the same player; a new session starts at $0) and **Back to Connection**.

## Architecture

Client (`edu.uic.cs342.client`), see `docs/client_final.png`:

| Class | Responsibility |
|---|---|
| `ClientApp` (`Launcher`) | JavaFX entry point; creates the `GameClient` and `ScreenNavigator`. |
| `ScreenNavigator` | Owns the scene and header; swaps `menu.fxml`, `connection.fxml`, `game.fxml`, `results.fxml` (and the rules page) when `GameClient.screen()` changes; shows the error, "connection lost" and quit-confirm overlays; themes. |
| `MenuController`, `ConnectionController`, `GameController`, `ResultsController` | FXML controllers. They read `GameClient` and call its actions; no sockets, no game rules. |
| `GameClient` | Client-side session state: connection state, phase, cards, results, winnings, validation, enabled/disabled logic. |
| `NetworkClient` / `NetworkListener` | The seam between UI logic and the network; tests replace the implementation. |
| `TcpClient` | Real sockets on worker threads (reader thread + writer thread). |
| `ServerMessage` | The only place that parses the wire format into typed records. |
| `CardFace`, `UiSupport`, `CardView`, `DotPattern`, `PhaseTracker`, `HeaderBar`, `Animations` | Display helpers: card nodes, suit symbols, money formatting, the Betting/Decision/Reveal/Results tracker, header, animations. |

Server (`edu.uic.cs342.server`), see `docs/server_final.png`: `ServerApp`/`ServerController` (FXML UI), `PokerServer`
(accept thread), `ClientHandler` (one worker thread per client), `ClientRegistry` (shared thread-safe collection),
`Protocol` (message builders), and `game.*` (`GameSession`, `ThreeCardLogic`, `Dealer`, `Deck`, `Card`, `Player`, `RoundResult`).

Protocol: see `PROTOCOL.md` (written by the server author; the client parser `ServerMessage.parse` implements exactly that).
It is the authoritative protocol; the sketch in the Part 1 document differs (see below).

## Concurrency and synchronization design

**1. Why are worker threads necessary in both applications?**
`accept()`, `connect()`, `readLine()` and socket writes can block for an unbounded time. The JavaFX Application Thread
draws the UI and handles input, so blocking it freezes the window. The server needs one worker thread per client because a
read on one client's socket must not stop the others, and an accept thread so the server window and existing games keep working.
The client needs worker threads so connecting to an unreachable host or waiting for a reply never freezes the window.

**2. How does the client prevent networking from blocking JavaFX?**
`TcpClient` does `connect()` and the blocking read loop on a `tcp-reader` thread, and sends on a single-thread `tcp-writer`
executor, so `send()` only queues. Controllers call `GameClient`, which calls `NetworkClient.send()` (non-blocking). Network
callbacks arrive on worker threads and `GameClient` immediately re-posts them to the UI executor (`Platform::runLater`),
so all client state is read and written on the FX thread only, and no locks are needed. A per-connection `generation` number
drops late messages from an old connection. Controllers never touch sockets.

**3. How does the server manage multiple simultaneous clients?**
`PokerServer` has a daemon accept thread. Each accepted socket gets a `ClientHandler` running on its own thread, which reads
that client's lines and replies. Each handler owns its own `GameSession` (its own deck, dealer and player), so players never share
game state.

**4. Which server objects contain shared mutable state?**
`ClientRegistry` (the connected-client collection, plus each `ClientInfo`'s name), `PokerServer`'s `running`/`serverSocket` flags and
client-id counter, and each `ClientHandler`'s output stream (written by its own thread and by the stop thread when sending `SHUTDOWN`).
`GameSession` and the model classes are confined to one handler thread.

**5. What thread-safety strategy was used for the client registry?**
Synchronized methods: every public method of `ClientRegistry` is `synchronized`, so each operation holds one lock for the whole
check-then-act (for example `setNameIfAvailable` tests for a duplicate name and assigns it atomically). Iteration uses `snapshot()`/`describeAll()`,
which copy the data while holding the lock, so callers never iterate the live collection. The id counter is an `AtomicInteger`; `ClientHandler.send` is `synchronized`.

**6. Why would an unprotected `HashMap` be unsafe?**
Two handler threads could add or remove at the same time, corrupting the table (lost entries, or an infinite loop in older JDKs),
and the UI thread iterating while a handler removes a client throws `ConcurrentModificationException`. A check-then-act such as
"name free? then add" could let two clients both get the same name. The UI could also read a half-updated state.

**7. How are unexpected client disconnections handled?**
Server: a read that returns `null` or throws `IOException` ends that handler's loop; its `finally` block removes the client from the
registry, closes the socket, logs the event, and notifies the UI (the connected list updates). Other clients are unaffected.
Client: `TcpClient` reports `onDisconnected(reason)`. `GameClient` moves to `LOST`, keeps the screen, disables all game actions, and the screen shows
"Connection lost: ..." with Reconnect and Back to Connection. A server `SHUTDOWN|reason` is handled the same way with the server's reason.
A failed connection attempt returns to the Connection screen with the reason.

**8. How were the TestFX tests designed to avoid dependence on unpredictable network behavior?**
The tests never open a socket. `GameClient` depends on the `NetworkClient` interface, and tests give it `FakeNetworkClient`, which records what the
client sends and delivers scripted server lines (`serverSays("STATE|DECISION|...")`) at exactly the moment the test chooses. UI updates go through
`Platform.runLater`, and tests wait with `waitForFxEvents()`, so there are no sleeps or timeouts. Separate plain JUnit tests (`GameClientTest`, `ServerMessageTest`) cover the logic without JavaFX.

## Tests

* `ClientUiTest` (TestFX, 21 tests): menu and connection screen controls and input, navigation between screens, betting controls and
  enabled/disabled states, server messages / results / connection-error feedback, Show hints, rules, and the quit confirmation.
  Uses `FakeNetworkClient`, never a real socket.
* `GameClientTest` (15 tests), `ServerMessageTest` (6 tests) (JUnit 5): client state machine and parser.

Run all 42 with `mvn test` (the TestFX tests take about 80 seconds).

## Design notes and differences from Part 1

* The final protocol (`PROTOCOL.md`) differs from the Part 1 sketch in the `STATE` and `RESULT` fields.
* Client classes are `GameClient` (state) + `ScreenNavigator` + four controllers, instead of the Part 1 `ClientGameState`/`UiExecutor` names; the idea is the same.
* The server uses synchronized methods in `ClientRegistry` (not a private lock object) and reports invalid actions with `IllegalStateException` messages.
* A reconnect is a new session: the server starts the player at $0.
* The default port is 5555 (the Part 1 wireframes show 3000 as an example value).
* The Reveal step is animated on the client when the results arrive; the server sends the whole result at once.