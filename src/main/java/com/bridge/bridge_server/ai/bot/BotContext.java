package com.bridge.bridge_server.ai.bot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.BridgeTable;
import com.bridge.bridge_server.common.BridgeTable.Seat;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.Contract;
import com.bridge.bridge_server.common.Trick;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;

/**
 * Информация о раздаче, доступная боту в момент принятия решения.
 *
 * <p>Содержит только руку бота, торговлю, контракт и publicly видимые карты/взятки.
 * {@link #random()} позволяет боту делать случайный выбор среди равноценных ходов.
 */
public final class BotContext {

    private final Seat seat;
    private final List<Card> hand;
    private final Auction auction;
    private final Contract contract;
    private final Seat declarer;
    private final int trump;
    private final Trick currentTrick;
    private final List<Trick> tricks;
    private final List<Card> playedCards;
    private final Random random;

    private BotContext(Seat seat, List<Card> hand, Auction auction, Contract contract, Seat declarer,
            int trump, Trick currentTrick, List<Trick> tricks, List<Card> playedCards, Random random) {
        this.seat = seat;
        this.hand = List.copyOf(hand);
        this.auction = auction;
        this.contract = contract;
        this.declarer = declarer;
        this.trump = trump;
        this.currentTrick = currentTrick;
        this.tricks = List.copyOf(tricks);
        this.playedCards = List.copyOf(playedCards);
        this.random = random;
    }

    /** Контекст для торговли: контракт и взятки ещё неизвестны. */
    public static BotContext forBidding(Seat seat, List<Card> hand, Auction auction, Random random) {
        return new BotContext(seat, hand, auction, null, null, -1, null, List.of(), List.of(), random);
    }

    /** Контекст для розыгрыша из текущего состояния стола. */
    public static BotContext forPlay(BridgeTable table, Seat seat, Random random) {
        return new BotContext(seat, table.getHand(seat), table.getAuction(), table.getContract(),
                table.getDeclarer(), table.trumpSuit(), table.getCurrentTrick().orElse(null),
                table.getTricks(), table.getPlayedCards(), random);
    }

    /** Контекст для розыгрыша из явных параметров (удобно для тестов). */
    public static BotContext forPlay(Seat seat, List<Card> hand, Auction auction, Contract contract,
            Seat declarer, int trump, Trick currentTrick, List<Trick> tricks,
            List<Card> playedCards, Random random) {
        return new BotContext(seat, hand, auction, contract, declarer, trump, currentTrick,
                tricks, playedCards, random);
    }

    public Seat seat() {
        return seat;
    }

    /** Рука бота (копия). */
    public List<Card> hand() {
        return hand;
    }

    public Auction auction() {
        return auction;
    }

    public Contract contract() {
        return contract;
    }

    public Seat declarer() {
        return declarer;
    }

    /** Козырь контракта (0-3) или -1 для бескозырки. */
    public int trump() {
        return trump;
    }

    /** Текущая незавершённая взятка или null, если бот ходит первым. */
    public Trick currentTrick() {
        return currentTrick;
    }

    /** Завершённые взятки. */
    public List<Trick> tricks() {
        return tricks;
    }

    /** Все сыгранные карты в порядке выхода. */
    public List<Card> playedCards() {
        return playedCards;
    }

    public Random random() {
        return random;
    }

    /** Масть первого хода в текущей взятке или -1, если ход первый. */
    public int leadSuit() {
        if (currentTrick == null) return -1;
        Card lead = currentTrick.getCardByIndex(currentTrick.getFirst());
        return lead == null ? -1 : lead.getSuit();
    }

    /** Карты, разрешённые правилом масти в текущей взятке. */
    public List<Card> legalCards() {
        if (hand.isEmpty()) return List.of();
        int lead = leadSuit();
        if (lead < 0) return new ArrayList<>(hand);
        List<Card> legal = new ArrayList<>();
        for (Card card : hand) {
            if (card.getSuit() == lead) legal.add(card);
        }
        return legal.isEmpty() ? new ArrayList<>(hand) : legal;
    }

    /** Все допустимые сейчас заявки в порядке возрастания контракта. */
    public List<BridgeBid> legalBids() {
        List<BridgeBid> legal = new ArrayList<>();
        if (auction == null || auction.isEnd()) return legal;
        for (int level = 1; level <= 7; level++) {
            for (int suit = 0; suit <= 4; suit++) {
                BridgeBidContract candidate = new BridgeBidContract(level, suit);
                if (auction.canBid(candidate)) legal.add(candidate);
            }
        }
        if (auction.canBid(new BridgePass())) legal.add(new BridgePass());
        if (auction.canBid(new BridgeDouble())) legal.add(new BridgeDouble());
        if (auction.canBid(new BridgeRedouble())) legal.add(new BridgeRedouble());
        return legal;
    }

    /** Индекс места в торговле (0 = NORTH, 1 = EAST, 2 = SOUTH, 3 = WEST). */
    public int seatIndex() {
        return seat == null ? -1 : seat.ordinal();
    }

    /** Индекс места, чья очередь заявлять, или -1 если торговля закончилась. */
    public int bidderIndex() {
        if (auction == null || auction.isEnd()) return -1;
        return (auction.getFirst() + auction.getBids().size()) % 4;
    }
}
