# Bridge

A complete web application for playing contract bridge. Open the page, enter a name,
and start playing — no sign-up, no setup.

## Features

- **Solo play** — you sit South, three simple bots fill the other seats.
- **Rooms** — open a room, share the 12-character room id, and play with friends.
  Seats left empty when the host starts are filled by bots.
- Full **auction** (contracts, double, redouble, pass) with the standard bidding rules.
- Full **play** — follow-suit enforcement, trump handling, trick winner detection.
- The **declarer plays dummy's cards** (and dummy is revealed after the opening lead).
- Standard **scoring** for made and defeated contracts, doubled and vulnerable.
- Live table: auction grid, trick area, dummy hand, tricks per side, and a table log.

## Requirements

- Java 25
- Maven 3.9+

## Run

```bash
mvn spring-boot:run
```

or build and run the jar:

```bash
mvn package
java -jar target/bridge_server-0.0.1-SNAPSHOT.jar
```

Then open <http://localhost:8080>.

## How to play

1. Enter a name in the lobby.
2. Press **Start a solo deal** for an immediate game, or **Create a room** to invite others.
   In a room, the host presses **Start game**; free seats become bots.
3. Bid using the auction buttons (only legal bids are enabled), or **Pass**.
4. When the play starts, click a highlighted card to play it. Your turn is marked in the
   hand header, and when you are the declarer the dummy's cards are clickable too.
5. After the deal finishes, the host presses **Next deal**.

## API

The UI is backed by a small REST API (all JSON):

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/games` | Start a solo deal (returns `roomId`, `playerId`, `state`) |
| `POST` | `/api/rooms` | Create a room (returns `roomId`, `playerId`) |
| `GET` | `/api/rooms` | List open rooms |
| `POST` | `/api/rooms/{id}/join` | Take a free seat |
| `POST` | `/api/rooms/{id}/start` | Host starts the game, free seats become bots |
| `GET` | `/api/rooms/{id}/state?playerId=` | Current table state |
| `POST` | `/api/rooms/{id}/bid` | `{ "playerId": "...", "bid": "1S" \| "Pass" \| "X" \| "XX" }` |
| `POST` | `/api/rooms/{id}/play` | `{ "playerId": "...", "cost": 14, "suit": 3 }` |
| `POST` | `/api/rooms/{id}/next` | Host deals the next hand |
| `POST` | `/api/rooms/{id}/leave` | Leave the room |

`cost` is `2..14` (14 = ace) and `suit` is `0..3` for clubs, diamonds, hearts, spades.

## Project layout

```
src/main/java/com/bridge/bridge_server/
  common/      Bridge rules: cards, tricks, auction, contracts, scoring
  ai/          SimpleBot: legal random bidding and card play
  game/        GameRoom and GameService: rooms, deals, bot advancement
  web/         REST controller and the state DTO
src/main/resources/static/
  index.html, styles.css, app.js   The browser client
```

## Tests

```bash
mvn test
```

Covers the bridge rules (`common`), the bot's legality guarantees (`ai`), the game
service including rooms and the declarer-plays-dummy rule (`game`), and the REST API
(`web`).
