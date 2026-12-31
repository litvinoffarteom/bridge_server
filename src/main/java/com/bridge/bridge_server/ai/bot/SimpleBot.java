package com.bridge.bridge_server.ai.bot;

import java.util.List;
import java.util.Random;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;

/**
 * Простой бот (лёгкая сложность): владеет системами SAYC и Precision, но иногда
 * допускает незначительные ошибки в торговле и выборе карты.
 *
 * <p>Ошибки не нарушают правила игры: заявка всегда берётся из допустимых
 * ({@link Auction#canBid}), карта — из разрешённых правилом масти.
 */
public final class SimpleBot extends AbstractBot {

    /** Вероятность случайной ошибки за одно решение. */
    public static final double ERROR_RATE = 0.12;

    public SimpleBot() {
        this(BiddingSystem.PRECISION);
    }

    public SimpleBot(BiddingSystem biddingSystem) {
        super(BotDifficulty.SIMPLE, biddingSystem, ERROR_RATE);
    }

    /**
     * Выбрать заявку по старой сигнатуре (использует PRECISION).
     *
     * @param auction текущая торговля
     * @param random генератор случайных чисел
     * @return допустимая заявка
     */
    public static BridgeBid chooseBid(Auction auction, Random random) {
        return chooseBid(BiddingSystem.PRECISION, auction, random);
    }

    /** Выбрать заявку в указанной системе торговли. */
    public static BridgeBid chooseBid(BiddingSystem system, Auction auction, Random random) {
        return new SimpleBot(system).chooseBid(BotContext.forBidding(null, List.of(), auction, random));
    }

    /**
     * Выбрать карту для хода по старой сигнатуре.
     *
     * @param hand карты ходящего
     * @param leadSuit масть первого хода во взятке или -1, если ход первый
     * @param random генератор случайных чисел
     * @return допустимая карта или null, если рука пуста
     */
    public static Card chooseCard(List<Card> hand, int leadSuit, Random random) {
        return chooseCard(BiddingSystem.PRECISION, hand, leadSuit, random);
    }

    /** Выбрать карту в указанной системе (розыгрыш одинаков для обеих систем). */
    public static Card chooseCard(BiddingSystem system, List<Card> hand, int leadSuit, Random random) {
        return new SimpleBot(system).chooseCard(BotContext.forPlay(null, hand, null, null, null, -1,
                trickOf(leadSuit), List.of(), List.of(), random));
    }

    private static com.bridge.bridge_server.common.Trick trickOf(int leadSuit) {
        if (leadSuit < 0) return null;
        com.bridge.bridge_server.common.Trick trick = com.bridge.bridge_server.common.Trick.Trick_of(0);
        trick.putCard(Card.Card_of(2, leadSuit));
        return trick;
    }
}
