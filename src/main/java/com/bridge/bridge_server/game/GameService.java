package com.bridge.bridge_server.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.ai.bot.Bot;
import com.bridge.bridge_server.ai.bot.BotContext;
import com.bridge.bridge_server.ai.bot.BotDifficulty;
import com.bridge.bridge_server.ai.bot.BotFactory;
import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.BridgeTable;
import com.bridge.bridge_server.common.BridgeTable.Phase;
import com.bridge.bridge_server.common.BridgeTable.Seat;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.Contract;
import com.bridge.bridge_server.common.Trick;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;
import com.bridge.bridge_server.exception.PlayException;
import com.bridge.bridge_server.web.GameStateDto;
import com.bridge.bridge_server.web.GameStateDto.Actions;
import com.bridge.bridge_server.web.GameStateDto.AuctionEntry;
import com.bridge.bridge_server.web.GameStateDto.AuctionInfo;
import com.bridge.bridge_server.web.GameStateDto.BidOption;
import com.bridge.bridge_server.web.GameStateDto.DummyInfo;
import com.bridge.bridge_server.web.GameStateDto.HandCard;
import com.bridge.bridge_server.web.GameStateDto.PlayInfo;
import com.bridge.bridge_server.web.GameStateDto.RoomSummary;
import com.bridge.bridge_server.web.GameStateDto.SeatInfo;
import com.bridge.bridge_server.web.GameStateDto.TrickCard;
import com.bridge.bridge_server.web.GameStateDto.TrickInfo;

/**
 * Игровой сервис: хранит столы, выполняет заявки и ходы, двигает ботов.
 *
 * <p>Поддерживает два режима. Одиночная игра ({@link #createSoloGame}) — игрок за SOUTH,
 * остальные места боты. Комната ({@link #createRoom}) — за стол садятся живые игроки,
 * незанятые места при старте заполняются ботами.
 */
@Service
public class GameService {

    private static final String[] RANKS = {"2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A"};
    private static final String[] SUITS = {"C", "D", "H", "S", "NT"};
    private static final String[] VUL_NAMES = {"None", "N-S", "E-W", "All"};
    /** Брошенные столы удаляются через 6 часов бездействия */
    private static final long IDLE_TTL_MS = 6 * 60 * 60 * 1000L;

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final Map<String, Random> randoms = new ConcurrentHashMap<>();
    private final Set<String> scheduledBotTurns = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService botScheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "bridge-bot-turns");
        thread.setDaemon(true);
        return thread;
    });
    private final long botDelayMs;

    /** Синхронный режим для тестов, которым не нужна задержка ботов. */
    public GameService() {
        this(0);
    }

    @Autowired
    public GameService(@Value("${game.bot.delay-ms:900}") long botDelayMs) {
        if (botDelayMs < 0) throw new IllegalArgumentException("botDelayMs must not be negative");
        this.botDelayMs = botDelayMs;
    }

    @PreDestroy
    void shutdownBotScheduler() {
        botScheduler.shutdownNow();
    }

    // ===== создание столов =====

    /** Новая одиночная раздача: игрок за SOUTH, остальные — боты (SAYC, лёгкая сложность) */
    public RoomJoin createSoloGame(String playerName) {
        return createSoloGame(playerName, BotDifficulty.ADVANCED, BiddingSystem.PRECISION);
    }

    /** Новая одиночная раздача с выбором сложности и системы торговли ботов */
    public RoomJoin createSoloGame(String playerName, BotDifficulty difficulty, BiddingSystem system) {
        String id = newId();
        String playerId = newId();
        GameRoom room = new GameRoom(id, "Solo game", playerId);
        room.setSolo(true);
        room.putHuman(Seat.SOUTH, playerId, displayName(playerName));
        room.putBot(Seat.NORTH, difficulty, system);
        room.putBot(Seat.EAST, difficulty, system);
        room.putBot(Seat.WEST, difficulty, system);
        rooms.put(id, room);
        synchronized (room) {
            startDeal(room);
        }
        return new RoomJoin(room, playerId);
    }

    /** Создать комнату; создатель садится на первое свободное место */
    public RoomJoin createRoom(String playerName) {
        return createRoom(playerName, BotDifficulty.ADVANCED, BiddingSystem.PRECISION);
    }

    /** Создать комнату с выбором сложности и системы торговли ботов */
    public RoomJoin createRoom(String playerName, BotDifficulty difficulty, BiddingSystem system) {
        String id = newId();
        String hostId = newId();
        GameRoom room = new GameRoom(id, "Room " + id.substring(0, 4).toUpperCase(), hostId);
        room.putHuman(Seat.NORTH, hostId, displayName(playerName));
        room.setBotDifficulty(difficulty);
        room.setBiddingSystem(system);
        rooms.put(id, room);
        return new RoomJoin(room, hostId);
    }

    /** Результат создания/входа в комнату */
    public record RoomJoin(GameRoom room, String playerId) {
    }

    /** Список открытых комнат для лобби (одиночные игры не показываются) */
    public List<RoomSummary> listRooms() {
        purgeIdleRooms();
        List<RoomSummary> result = new ArrayList<>();
        for (GameRoom room : rooms.values()) {
            synchronized (room) {
                if (room.solo()) continue;
                int humans = room.humans().size();
                int bots = room.bots().size();
                result.add(new RoomSummary(room.id(), room.name(), humans, bots, room.allSeated(),
                        room.table() != null));
            }
        }
        result.sort((a, b) -> a.roomId().compareTo(b.roomId()));
        return result;
    }

    /** Занять свободное место в комнате */
    public String joinRoom(String roomId, String playerName) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            List<Seat> free = room.freeSeats();
            if (free.isEmpty()) throw new GameException("No free seats in this room");
            if (room.table() != null && room.table().getPhase() != Phase.FINISHED)
                throw new GameException("The game has already started");
            String playerId = newId();
            room.putHuman(free.get(0), playerId, displayName(playerName));
            return playerId;
        }
    }

    /** Начать игру в комнате: свободные места занимают боты */
    public void startRoom(String roomId, String playerId) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            if (!room.hostId().equals(playerId)) throw new GameException("Only the host can start the game");
            for (Seat seat : room.freeSeats()) {
                room.putBot(seat, room.botDifficulty(), room.biddingSystem());
            }
            startDeal(room);
        }
    }

    /** Покинуть комнату */
    public void leaveRoom(String roomId, String playerId) {
        GameRoom room = rooms.get(roomId);
        if (room == null) return;
        synchronized (room) {
            room.removeHuman(playerId);
            if (room.humans().isEmpty()) {
                rooms.remove(roomId);
                randoms.remove(roomId);
            }
        }
    }

    // ===== чтение состояния =====

    /** Состояние стола глазами игрока */
    public GameStateDto getState(String roomId, String playerId) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            return buildState(room, playerId);
        }
    }

    /** Место игрока в комнате или null */
    public Seat seatOf(String roomId, String playerId) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            return room.seatOf(playerId);
        }
    }

    // ===== действия =====

    /** Сделать заявку от имени игрока */
    public GameStateDto bid(String roomId, String playerId, String bidLabel) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            BridgeTable table = requireTable(room);
            Seat seat = requireSeat(room, playerId);
            if (table.getPhase() != Phase.BIDDING) throw new GameException("Bidding is over");
            if (table.currentBidder() != seat) throw new GameException("It is not your turn to bid");

            BridgeBid bid = parseBid(bidLabel);
            try {
                table.bid(seat, bid);
            } catch (BiddingEndException | BiddingException e) {
                throw new GameException("Illegal bid: " + e.getMessage());
            }
            room.addLog(seat + " bids " + bid);
            advance(room);
            return buildState(room, playerId);
        }
    }

    /** Сыграть карту от имени игрока (декларант играет и картами болвана) */
    public GameStateDto play(String roomId, String playerId, int cost, int suit) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            BridgeTable table = requireTable(room);
            Seat seat = requireSeat(room, playerId);
            if (table.getPhase() != Phase.PLAYING) throw new GameException("Play phase is not active");

            Seat current = table.getCurrentPlayer();
            if (current == null) throw new GameException("No one is to play");
            Seat declarer = table.getDeclarer();
            boolean controls = seat == current
                    || (declarer != null && seat == declarer && current == declarer.partner()
                            && !room.isHuman(declarer.partner()));
            if (!controls) throw new GameException("It is not your turn to play");

            Card card = Card.Card_of(cost, suit);
            try {
                table.playCard(current, card);
            } catch (PlayException e) {
                throw new GameException("Illegal card: " + e.getMessage());
            }
            room.addLog(current + " plays " + label(card));
            advance(room);
            return buildState(room, playerId);
        }
    }

    /** Раздать следующую сдачу */
    public GameStateDto nextDeal(String roomId, String playerId) {
        GameRoom room = requireRoom(roomId);
        synchronized (room) {
            if (!room.hostId().equals(playerId)) throw new GameException("Only the host can deal the next hand");
            startDeal(room);
            return buildState(room, playerId);
        }
    }

    // ===== внутренняя логика =====

    /** Новая раздача: случайный сдатчик, ротация уязвимости, торговлю открывает сдатчик */
    private void startDeal(GameRoom room) {
        int deal = room.dealNumber();
        Seat dealer = Seat.values()[deal % 4];
        int vul = deal % 4;
        Random random = randoms.computeIfAbsent(room.id(), key -> new Random());
        BridgeTable table = BridgeTable.newTable(dealer, vul, random);
        room.setDealNumber(deal + 1);
        room.setTable(table);
        room.addLog("Deal " + (deal + 1) + ": dealer " + dealer + ", vulnerability " + VUL_NAMES[vul]);
        advance(room);
    }

    /**
     * Довести стол до состояния, требующего действия человека:
     * боты делают заявки и ходы, торговля завершается автоматически.
     */
    private void advance(GameRoom room) {
        advance(room, false);
    }

    private void advance(GameRoom room, boolean executeScheduledBotTurn) {
        BridgeTable table = room.table();
        if (table == null) return;
        Random random = randoms.computeIfAbsent(room.id(), key -> new Random());
        boolean executeNextBotTurn = executeScheduledBotTurn;

        boolean progress = true;
        while (progress) {
            progress = false;

            if (table.getPhase() == Phase.BIDDING && table.isAuctionEnd()) {
                boolean hasContract = table.finishAuction();
                room.addLog(hasContract ? "Auction finished" : "All passed — deal is passed out");
                progress = true;
                continue;
            }

            if (table.getPhase() == Phase.BIDDING) {
                Seat bidder = table.currentBidder();
                if (bidder != null && room.isBot(bidder)) {
                    if (botDelayMs > 0 && !executeNextBotTurn) {
                        scheduleBotTurn(room);
                        return;
                    }
                    executeNextBotTurn = false;
                    Bot bot = botFor(room, bidder);
                    BridgeBid bid = bot.chooseBid(BotContext.forBidding(bidder, table.getHand(bidder),
                            table.getAuction(), random));
                    try {
                        table.bid(bidder, bid);
                    } catch (BiddingEndException | BiddingException e) {
                        break;
                    }
                    room.addLog(bidder + " bids " + bid);
                    progress = true;
                }
                continue;
            }

            if (table.getPhase() == Phase.PLAYING) {
                Seat player = table.getCurrentPlayer();
                if (player != null && controls(room, table, player)) {
                    if (botDelayMs > 0 && !executeNextBotTurn) {
                        scheduleBotTurn(room);
                        return;
                    }
                    executeNextBotTurn = false;
                    Bot bot = botFor(room, player);
                    Card card = bot.chooseCard(BotContext.forPlay(table, player, random));
                    if (card == null) break;
                    try {
                        table.playCard(player, card);
                    } catch (PlayException e) {
                        break;
                    }
                    room.addLog(player + " plays " + label(card));
                    progress = true;
                }
                continue;
            }

            if (table.getPhase() == Phase.FINISHED) {
                room.addLog(table.getResultString());
            }
        }
    }

    private Bot botFor(GameRoom room, Seat seat) {
        Bot bot = room.botAt(seat);
        return bot != null ? bot : BotFactory.create(room.botDifficulty(), room.biddingSystem());
    }

    private boolean scheduleBotTurn(GameRoom room) {
        if (botDelayMs == 0) return false;
        if (!scheduledBotTurns.add(room.id())) return true;

        botScheduler.schedule(() -> {
            synchronized (room) {
                scheduledBotTurns.remove(room.id());
                if (rooms.get(room.id()) == room) advance(room, true);
            }
        }, botDelayMs, TimeUnit.MILLISECONDS);
        return true;
    }

    private int leadSuit(BridgeTable table) {
        Optional<Trick> trick = table.getCurrentTrick();
        if (trick.isEmpty()) return -1;
        Card lead = trick.get().getCardByIndex(trick.get().getFirst());
        return lead == null ? -1 : lead.getSuit();
    }

    /**
     * Управляет ли стол этим местом автоматически.
     *
     * <p>Боты играют сами. Болван же принадлежит декларанту: если декларант — человек,
     * он сам распоряжается картами болвана, даже если место болвана числится за ботом.
     */
    private boolean controls(GameRoom room, BridgeTable table, Seat seat) {
        Seat declarer = table.getDeclarer();
        if (declarer != null && seat == declarer.partner() && room.isHuman(declarer)) return false;
        return room.isBot(seat);
    }

    // ===== сборка состояния =====

    private GameStateDto buildState(GameRoom room, String playerId) {
        BridgeTable table = room.table();
        Seat mySeat = room.seatOf(playerId);
        String mySeatName = mySeat == null ? null : mySeat.name();

        List<SeatInfo> seats = new ArrayList<>();
        List<HandCard> hand = new ArrayList<>();
        int tricksDeclarer = 0;
        int tricksDefenders = 0;
        int tricksPlayed = 0;
        boolean canPlay = false;
        int leadSuit = -1;
        Seat current = null;

        if (table != null) {
            tricksDeclarer = table.getTricksDeclarer();
            tricksDefenders = table.getTricksDefenders();
            tricksPlayed = table.getTricks().size();
            current = table.getCurrentPlayer();
            Seat declarer = table.getDeclarer();
            Seat dummySeat = declarer == null ? null : declarer.partner();
            boolean iControlDummy = declarer != null && mySeat == declarer && current == dummySeat
                    && !room.isHuman(dummySeat);
            if (table.getPhase() == Phase.PLAYING) {
                leadSuit = leadSuit(table);
                canPlay = current == mySeat || iControlDummy;
            }
            for (Seat seat : Seat.values()) {
                boolean human = room.isHuman(seat);
                List<Card> seatHand = table.getHand(seat);
                seats.add(new SeatInfo(
                        seat.name(),
                        room.nameAt(seat),
                        human,
                        room.isBot(seat),
                        seat == mySeat,
                        seat == current,
                        seat == table.getDeclarer(),
                        isDummy(table, seat),
                        seat.ordinal() % 2 == declarerParity(table) ? tricksDeclarer : tricksDefenders,
                        seatHand.size()));
            }
        } else {
            for (Seat seat : Seat.values()) {
                seats.add(new SeatInfo(seat.name(), room.nameAt(seat), room.isHuman(seat), room.isBot(seat),
                        seat == mySeat, false, false, false, 0, 0));
            }
        }

        if (table != null && mySeat != null) {            for (Card card : table.getHand(mySeat)) {
                boolean legal = table.getPhase() == Phase.PLAYING
                        && current == mySeat
                        && isLegalCard(table, mySeat, card, leadSuit);
                hand.add(toHandCard(card, legal));
            }
        }

        DummyInfo dummy = null;
        if (table != null && table.getDeclarer() != null) {
            Seat declarer = table.getDeclarer();
            Seat dummySeat = declarer.partner();
            boolean visible = table.getPhase() == Phase.PLAYING && !table.getPlayedCards().isEmpty();
            if (visible) {
                boolean playable = current == dummySeat && mySeat == declarer;
                List<HandCard> cards = new ArrayList<>();
                for (Card card : table.getHand(dummySeat)) {
                    boolean legal = playable && isLegalCard(table, dummySeat, card, leadSuit);
                    cards.add(toHandCard(card, legal));
                }
                dummy = new DummyInfo(dummySeat.name(), cards);
            }
        }

        AuctionInfo auction = buildAuction(room, table, mySeat, playerId);

        TrickInfo trick = null;
        TrickInfo lastTrick = null;
        if (table != null) {
            trick = buildTrick(table, table.getCurrentTrick().orElse(null), table);
            List<Trick> tricks = table.getTricks();
            if (!tricks.isEmpty()) lastTrick = buildTrick(table, tricks.get(tricks.size() - 1), table);
        }

        PlayInfo play = null;
        if (table != null && table.getContract() != null) {
            Contract contract = table.getContract();
            int trump = table.trumpSuit();
            play = new PlayInfo(
                    contractLabel(contract),
                    table.getDeclarer().name(),
                    trump < 0 ? "NT" : SUITS[trump],
                    tricksDeclarer,
                    tricksDefenders,
                    tricksPlayed,
                    13 - tricksPlayed);
        }

        boolean canStart = table == null && room.hostId().equals(playerId) && room.humans().size() >= 1;
        boolean canNextDeal = table != null && table.getPhase() == Phase.FINISHED && room.hostId().equals(playerId);
        boolean canBid = table != null && table.getPhase() == Phase.BIDDING && table.currentBidder() == mySeat;
        Actions actions = new Actions(canStart, canNextDeal, canBid, canPlay, room.hostId().equals(playerId));

        return new GameStateDto(
                room.id(),
                room.name(),
                room.hostId(),
                room.version(),
                room.dealNumber(),
                table == null ? "LOBBY" : table.getPhase().name(),
                room.botDifficulty().label(),
                room.biddingSystem().label(),
                table == null ? VUL_NAMES[0] : VUL_NAMES[table.getVul()],
                table == null ? null : table.getFirstBidder().name(),
                mySeatName,
                seats,
                hand,
                dummy,
                auction,
                trick,
                lastTrick,
                play,
                table == null ? null : table.getResultString(),
                List.copyOf(room.log()),
                actions);
    }

    private boolean isDummy(BridgeTable table, Seat seat) {
        return table.getDeclarer() != null
                && table.getPhase() != Phase.BIDDING
                && table.getPhase() != Phase.FINISHED
                && seat == table.getDeclarer().partner();
    }

    private int declarerParity(BridgeTable table) {
        return table.getDeclarer() == null ? 0 : table.getDeclarer().ordinal() % 2;
    }

    private boolean isLegalCard(BridgeTable table, Seat seat, Card card, int leadSuit) {
        if (leadSuit < 0) return true;
        if (card.getSuit() == leadSuit) return true;
        for (Card inHand : table.getHand(seat)) {
            if (inHand.getSuit() == leadSuit) return false;
        }
        return true;
    }

    private AuctionInfo buildAuction(GameRoom room, BridgeTable table, Seat mySeat, String playerId) {
        List<AuctionEntry> entries = new ArrayList<>();
        List<BidOption> options = new ArrayList<>();
        int currentIndex = -1;

        if (table == null) return new AuctionInfo(entries, currentIndex, options);

        Auction auction = table.getAuction();
        List<BridgeBid> bids = auction.getBids();
        Seat dealer = table.getFirstBidder();
        for (int i = 0; i < bids.size(); i++) {
            BridgeBid bid = bids.get(i);
            Seat seat = Seat.values()[(dealer.ordinal() + i) % 4];
            entries.add(new AuctionEntry(i, seat.name(), bidLabel(bid), bidType(bid)));
        }
        if (table.getPhase() == Phase.BIDDING) {
            currentIndex = bids.size();
        }

        if (table.getPhase() == Phase.BIDDING && table.currentBidder() == mySeat && mySeat != null) {
            BridgeBidContract lastContract = auction.lastContract();
            for (int level = 1; level <= 7; level++) {
                for (int suit = 0; suit <= 4; suit++) {
                    BridgeBidContract candidate = new BridgeBidContract(level, suit);
                    boolean legal = auction.canBid(candidate);
                    options.add(new BidOption(candidate.toString(), "contract", level, suit, legal));
                }
            }
            options.add(new BidOption("Pass", "pass", null, null, auction.canBid(new BridgePass())));
            options.add(new BidOption("Dbl", "double", null, null, auction.canBid(new BridgeDouble())));
            options.add(new BidOption("Rdbl", "redouble", null, null, auction.canBid(new BridgeRedouble())));
        }
        return new AuctionInfo(entries, currentIndex, options);
    }

    private TrickInfo buildTrick(BridgeTable table, Trick trick, BridgeTable forWinner) {
        if (trick == null) return null;
        int winner = forWinner == null ? -1 : trick.getWinner(table.trumpSuit());
        List<TrickCard> cards = new ArrayList<>();
        Seat leader = Seat.values()[trick.getFirst()];
        for (Seat seat : Seat.values()) {
            Card card = trick.getCardByIndex(seat.ordinal());
            if (card == null) continue;
            cards.add(new TrickCard(seat.name(), toHandCard(card, false), seat.ordinal() == winner));
        }
        String winnerName = winner < 0 ? null : Seat.values()[winner].name();
        return new TrickInfo(leader.name(), winnerName, cards);
    }

    private HandCard toHandCard(Card card, boolean legal) {
        return new HandCard(card.getCost(), card.getSuit(), RANKS[card.getCost() - 2], label(card), legal);
    }

    private static String label(Card card) {
        return RANKS[card.getCost() - 2] + SUITS[card.getSuit()];
    }

    private static String bidLabel(BridgeBid bid) {
        return switch (bid) {
            case BridgePass ignored -> "Pass";
            case BridgeDouble ignored -> "X";
            case BridgeRedouble ignored -> "XX";
            case BridgeBidContract contract -> contract.toString();
        };
    }

    private static String bidType(BridgeBid bid) {
        return switch (bid) {
            case BridgePass ignored -> "pass";
            case BridgeDouble ignored -> "double";
            case BridgeRedouble ignored -> "redouble";
            case BridgeBidContract ignored -> "contract";
        };
    }

    private static String contractLabel(Contract contract) {
        String status = switch (contract.getDoubleStatus()) {
            case 1 -> " X";
            case 2 -> " XX";
            default -> "";
        };
        return contract.getLevel() + SUITS[contract.getSuit()] + status;
    }

    private BridgeBid parseBid(String label) {
        if (label == null) throw new GameException("Bid is required");
        String value = label.trim();
        if (value.equalsIgnoreCase("pass") || value.equalsIgnoreCase("p")) return new BridgePass();
        if (value.equalsIgnoreCase("x") || value.equalsIgnoreCase("dbl")) return new BridgeDouble();
        if (value.equalsIgnoreCase("xx") || value.equalsIgnoreCase("rdbl")) return new BridgeRedouble();

        if (value.length() < 2) throw new GameException("Unknown bid: " + label);
        char levelChar = value.charAt(0);
        if (levelChar < '1' || levelChar > '7') throw new GameException("Unknown bid: " + label);
        int level = levelChar - '0';
        String suitPart = value.substring(1).toUpperCase();
        int suit = switch (suitPart) {
            case "C", "CLUBS", "♣" -> 0;
            case "D", "DIAMONDS", "♦" -> 1;
            case "H", "HEARTS", "♥" -> 2;
            case "S", "SPADES", "♠" -> 3;
            case "NT", "N", "NOTRUMP", "NO-TRUMP" -> 4;
            default -> -1;
        };
        if (suit < 0) throw new GameException("Unknown bid: " + label);
        return new BridgeBidContract(level, suit);
    }

    // ===== поиск и проверки =====

    /** Убрать давно брошенные столы, чтобы список комнат и память не росли бесконечно */
    private void purgeIdleRooms() {
        long now = System.currentTimeMillis();
        for (GameRoom room : rooms.values()) {
            synchronized (room) {
                if (now - room.lastTouched() > IDLE_TTL_MS) {
                    rooms.remove(room.id());
                    randoms.remove(room.id());
                }
            }
        }
    }

    private GameRoom requireRoom(String roomId) {
        GameRoom room = roomId == null ? null : rooms.get(roomId);
        if (room == null) throw new GameException("Room not found");
        return room;
    }

    private BridgeTable requireTable(GameRoom room) {
        if (room.table() == null) throw new GameException("The game has not started yet");
        return room.table();
    }

    private Seat requireSeat(GameRoom room, String playerId) {
        Seat seat = room.seatOf(playerId);
        if (seat == null) throw new GameException("You are not seated at this table");
        return seat;
    }

    private static String displayName(String playerName) {
        if (playerName == null || playerName.isBlank()) return "Player";
        String trimmed = playerName.trim();
        return trimmed.length() > 20 ? trimmed.substring(0, 20) : trimmed;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
