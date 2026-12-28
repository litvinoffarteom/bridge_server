package com.bridge.bridge_server.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;
import com.bridge.bridge_server.exception.DoubleValueException;
import com.bridge.bridge_server.exception.PlayException;
import com.bridge.bridge_server.exception.TrickCountException;

/**
 * Стол игры в бридж: четыре руки, торговля, розыгрыш взяток и подсчёт
 * результата.
 *
 * <p>
 * Порядок мест во всех массивах и индексах: 0 - NORTH, 1 - EAST, 2 - SOUTH, 3 -
 * WEST,
 * ход идёт по часовой стрелке (0 -> 1 -> 2 -> 3 -> 0).
 */
public class BridgeTable {
    private static final Logger log = LoggerFactory.getLogger(BridgeTable.class);

    /**
     * Место за столом. Ordinal совпадает с индексом игрока.
     */
    public enum Seat {
        NORTH, EAST, SOUTH, WEST;

        /** Место следующего игрока по часовой стрелке */
        public Seat next() {
            return values()[(ordinal() + 1) % 4];
        }

        /** Место партнёра (напротив) */
        public Seat partner() {
            return values()[(ordinal() + 2) % 4];
        }

        public boolean isOpponentOf(Seat other) {
            return this.ordinal() % 2 != other.ordinal() % 2;
        }
    }

    /**
     * Фаза игры
     */
    public enum Phase {
        BIDDING, PLAYING, FINISHED
    }

    private final Seat firstBidder;
    private final int vul;
    private final Map<Seat, List<Card>> hands = new EnumMap<>(Seat.class);
    private final Auction auction;

    private Phase phase = Phase.BIDDING;
    private Seat declarer;
    private Contract contract;
    private Seat leader;
    private Seat currentPlayer;
    private Trick currentTrick;
    private final List<Trick> tricks = new ArrayList<>();
    private final List<Card> playedCards = new ArrayList<>();
    private int tricksDeclarer;
    private int tricksDefenders;
    private int result;

    private BridgeTable(Seat firstBidder, int vul, Map<Seat, List<Card>> hands) {
        this.firstBidder = firstBidder;
        this.vul = vul;
        this.hands.putAll(hands);
        this.auction = Auction.Auction_of(firstBidder.ordinal(), vul);
    }

    /**
     * Начать новую раздачу со случайным набором карт
     * 
     * @param firstBidder первый заявку делающий
     * @param vul         уязвимость (0 - никто, 1 - NS, 2 - EW, 3 - все)
     * @return новый стол
     */
    public static BridgeTable newTable(Seat firstBidder, int vul) {
        return newTable(firstBidder, vul, new Random());
    }

    /**
     * Начать новую раздачу со случайным набором карт, используя переданный
     * генератор
     * 
     * @param firstBidder первый заявку делающий
     * @param vul         уязвимость (0 - никто, 1 - NS, 2 - EW, 3 - все)
     * @param random      генератор случайных чисел
     * @return новый стол
     */
    public static BridgeTable newTable(Seat firstBidder, int vul, Random random) {
        if (firstBidder == null)
            throw new IllegalArgumentException("firstBidder must not be null");
        if (vul < 0 || vul > 3)
            throw new IllegalArgumentException("vul must be in [0, 3]");
        if (random == null)
            throw new IllegalArgumentException("random must not be null");

        List<Card> deck = new ArrayList<>(52);
        for (int suit = 0; suit <= 3; suit++)
            for (int cost = 2; cost <= 14; cost++)
                deck.add(Card.Card_of(cost, suit));
        Collections.shuffle(deck, random);

        Map<Seat, List<Card>> hands = new EnumMap<>(Seat.class);
        for (Seat seat : Seat.values()) {
            List<Card> hand = new ArrayList<>(deck.subList(seat.ordinal() * 13, seat.ordinal() * 13 + 13));
            sortBySuit(hand);
            hands.put(seat, hand);
        }
        String str = new StringBuilder().append("\n")
                .append("N: ").append(hands.get(Seat.NORTH)).append("\n")
                .append("E: ").append(hands.get(Seat.EAST)).append("\n")
                .append("S: ").append(hands.get(Seat.SOUTH)).append("\n")
                .append("W: ").append(hands.get(Seat.WEST)).append("\n")
                .toString();

        log.info(str);
        return new BridgeTable(firstBidder, vul, hands);
    }

    /**
     * Начать раздачу с заранее заданными руками (по 13 карт на каждое место)
     * 
     * @param firstBidder первый заявку делающий
     * @param vul         уязвимость (0 - никто, 1 - NS, 2 - EW, 3 - все)
     * @param north       карты NORTH
     * @param east        карты EAST
     * @param south       карты SOUTH
     * @param west        карты WEST
     * @return новый стол
     */
    public static BridgeTable withHands(Seat firstBidder, int vul,
            List<Card> north, List<Card> east, List<Card> south, List<Card> west) {
        if (firstBidder == null)
            throw new IllegalArgumentException("firstBidder must not be null");
        if (vul < 0 || vul > 3)
            throw new IllegalArgumentException("vul must be in [0, 3]");

        Map<Seat, List<Card>> hands = new EnumMap<>(Seat.class);
        hands.put(Seat.NORTH, copyHand(north));
        hands.put(Seat.EAST, copyHand(east));
        hands.put(Seat.SOUTH, copyHand(south));
        hands.put(Seat.WEST, copyHand(west));
        return new BridgeTable(firstBidder, vul, hands);
    }

    private static List<Card> copyHand(List<Card> hand) {
        if (hand == null)
            throw new IllegalArgumentException("hand must not be null");
        if (hand.size() != 13)
            throw new IllegalArgumentException("hand must contain exactly 13 cards");
        List<Card> copy = new ArrayList<>(hand);
        sortBySuit(copy);
        return copy;
    }

    /** Сортировка руки по мастям (C, D, H, S), внутри масти по достоинству */
    private static void sortBySuit(List<Card> hand) {
        hand.sort((a, b) -> a.getSuit() != b.getSuit()
                ? Integer.compare(a.getSuit(), b.getSuit())
                : Integer.compare(a.getCost(), b.getCost()));
    }

    /**
     * Сделать заявку в торговле
     * 
     * @param seat место заявляющего
     * @param bid  заявка
     * @throws BiddingEndException торговля уже закончилась
     * @throws BiddingException    заявка недопустима или не очередь
     */
    public void bid(Seat seat, BridgeBid bid) throws BiddingEndException, BiddingException {
        if (phase != Phase.BIDDING)
            throw new BiddingEndException();
        if (seat != currentBidder())
            throw new BiddingException();
        auction.bid(bid);
    }

    /**
     * Место, чья очередь заявлять
     * 
     * @return место или null, если торговля закончилась
     */
    public Seat currentBidder() {
        if (phase != Phase.BIDDING || auction.isEnd())
            return null;
        return Seat.values()[(firstBidder.ordinal() + auction.getBids().size()) % 4];
    }

    /**
     * Проверка, закончилась ли торговля
     */
    public boolean isAuctionEnd() {
        return auction.isEnd();
    }

    /**
     * Завершить торговлю: определить контракт и декларанта и перейти к розыгрышу.
     * Если все заявки — пасы, раздача завершается без контракта.
     * 
     * @return true - есть контракт, false - все пасы
     */
    public boolean finishAuction() {
        if (phase != Phase.BIDDING)
            throw new IllegalStateException("auction is already finished");
        if (!auction.isEnd())
            throw new IllegalStateException("auction is not finished");

        Pair<Integer, Contract> result = auction.getDeclarerIndexAndContract();
        if (result == null) {
            phase = Phase.FINISHED;
            return false;
        }

        this.declarer = Seat.values()[result.first()];
        this.contract = result.second();
        // первый ход делает игрок слева от декларанта
        this.leader = declarer.next();
        this.currentPlayer = leader;
        this.currentTrick = Trick.Trick_of(leader.ordinal());
        this.phase = Phase.PLAYING;
        return true;
    }

    /**
     * Положить карту от текущего игрока
     * 
     * @param card карта
     * @throws PlayException карта не из руки, не тот ход или нарушено правило масти
     */
    public void playCard(Card card) throws PlayException {
        playCard(currentPlayer, card);
    }

    /**
     * Положить карту от конкретного игрока
     * 
     * @param seat место
     * @param card карта
     * @throws PlayException карта не из руки, не тот ход или нарушено правило масти
     */
    public void playCard(Seat seat, Card card) throws PlayException {
        if (phase != Phase.PLAYING)
            throw new PlayException("play phase is not active");
        if (seat == null || seat != currentPlayer)
            throw new PlayException("not this seat's turn");
        if (card == null)
            throw new PlayException("card must not be null");

        List<Card> hand = hands.get(seat);
        int cardIndex = indexOfSameCard(hand, card);
        if (cardIndex < 0)
            throw new PlayException("card is not in hand");

        // правило масти не действует на первый ход во взятке
        boolean leadsTrick = currentTrick.getCardByIndex(currentTrick.getFirst()) == null;
        if (!leadsTrick) {
            int leadSuit = currentTrick.getCardByIndex(currentTrick.getFirst()).getSuit();
            boolean hasLeadSuit = hand.stream().anyMatch(c -> c.getSuit() == leadSuit);
            if (hasLeadSuit && card.getSuit() != leadSuit)
                throw new PlayException("must follow the lead suit");
        }

        Card played = hand.remove(cardIndex);
        currentTrick.putCard(played);
        playedCards.add(played);

        if (isTrickComplete()) {
            int winner = currentTrick.getWinner(trumpSuit());
            tricks.add(currentTrick);
            if (Seat.values()[winner].ordinal() % 2 == declarer.ordinal() % 2)
                tricksDeclarer++;
            else
                tricksDefenders++;

            if (tricks.size() == 13) {
                finishPlay();
            } else {
                leader = Seat.values()[winner];
                currentPlayer = leader;
                currentTrick = Trick.Trick_of(leader.ordinal());
            }
        } else {
            currentPlayer = seat.next();
        }
    }

    private boolean isTrickComplete() {
        for (int i = 0; i < 4; i++)
            if (currentTrick.getCardByIndex(i) == null)
                return false;
        return true;
    }

    /**
     * Card не переопределяет equals, поэтому карта ищется по достоинству и масти
     */
    private static int indexOfSameCard(List<Card> hand, Card card) {
        for (int i = 0; i < hand.size(); i++) {
            Card c = hand.get(i);
            if (c.getCost() == card.getCost() && c.getSuit() == card.getSuit())
                return i;
        }
        return -1;
    }

    private void finishPlay() {
        phase = Phase.FINISHED;
        try {
            result = contract.processCost(tricksDeclarer);
        } catch (TrickCountException | DoubleValueException e) {
            // контракт всегда корректен, сюда попасть нельзя
            throw new IllegalStateException("contract cannot be scored", e);
        }
    }

    /**
     * Козырь контракта (0-3) или -1, если контракт без козыря
     */
    public int trumpSuit() {
        if (contract == null || contract.getSuit() == 4)
            return -1;
        return contract.getSuit();
    }

    /**
     * Итоговый результат в очках (со стороны декларанта)
     * 
     * @return очки или 0, если раздача не завершена
     */
    public int getResult() {
        return phase == Phase.FINISHED ? result : 0;
    }

    /** Строка результата, например "Contract: 4S by NORTH (vul) - 620" */
    public String getResultString() {
        if (phase != Phase.FINISHED)
            return "Game in progress (" + phase + ")";
        if (contract == null)
            return "All passed";
        String vulMark = Boolean.TRUE.equals(contract.getVul()) ? "vul" : "non-vul";
        String status = switch (contract.getDoubleStatus()) {
            case 1 -> " X";
            case 2 -> " XX";
            default -> "";
        };
        return "Contract: " + contract.getLevel() + suitName(contract.getSuit()) + status
                + " by " + declarer + " (" + vulMark + ") - " + result;
    }

    /** Карты руки указанного места (копия) */
    public List<Card> getHand(Seat seat) {
        return new ArrayList<>(hands.get(seat));
    }

    /** Длина масти в руке */
    public long getSuitLength(Seat seat, int suit) {
        return hands.get(seat).stream().filter(c -> c.getSuit() == suit).count();
    }

    /** Взятые взятки парой декларанта */
    public int getTricksDeclarer() {
        return tricksDeclarer;
    }

    /** Взятые взятки парой защитников */
    public int getTricksDefenders() {
        return tricksDefenders;
    }

    /** Взятки, уже разыгранные полностью */
    public List<Trick> getTricks() {
        return List.copyOf(tricks);
    }

    /** Взятка, которая разыгрывается сейчас */
    public Optional<Trick> getCurrentTrick() {
        return Optional.ofNullable(currentTrick);
    }

    /** Все сыгранные карты в порядке выхода */
    public List<Card> getPlayedCards() {
        return List.copyOf(playedCards);
    }

    public Seat getFirstBidder() {
        return firstBidder;
    }

    public int getVul() {
        return vul;
    }

    public Auction getAuction() {
        return auction;
    }

    public Phase getPhase() {
        return phase;
    }

    public Seat getDeclarer() {
        return declarer;
    }

    public Contract getContract() {
        return contract;
    }

    public Seat getCurrentPlayer() {
        return currentPlayer;
    }

    private static String suitName(int suit) {
        return switch (suit) {
            case 0 -> "C";
            case 1 -> "D";
            case 2 -> "H";
            case 3 -> "S";
            case 4 -> "NT";
            default -> "?";
        };
    }
}
