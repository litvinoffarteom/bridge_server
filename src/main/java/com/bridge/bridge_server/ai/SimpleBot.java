package com.bridge.bridge_server.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgePass;

/**
 * Простой бот: делает случайную допустимую заявку и ходит случайной легальной картой.
 *
 * <p>Бот никогда не нарушает правила: заявка выбирается только из допустимых
 * ({@link Auction#canBid}), а карта — из тех, что разрешены правилом масти.
 */
public final class SimpleBot {

    private SimpleBot() {
    }

    /**
     * Выбрать заявку для торговли: бот часто пасует и называет невысокий контракт.
     *
     * <p>Заявка всегда допустима: контракт выбирается только из тех, что разрешены
     * текущей торговлей ({@link Auction#canBid}).
     *
     * @param auction текущая торговля
     * @param random генератор случайных чисел
     * @return допустимая заявка
     */
    public static BridgeBid chooseBid(Auction auction, Random random) {
        List<BridgeBidContract> legal = new ArrayList<>();
        for (int level = 1; level <= 7; level++) {
            for (int suit = 0; suit <= 4; suit++) {
                BridgeBidContract candidate = new BridgeBidContract(level, suit);
                if (auction.canBid(candidate)) legal.add(candidate);
            }
        }
        if (legal.isEmpty()) return new BridgePass();

        // бот охотно пасует, чтобы торговля заканчивалась на невысоком контракте
        double passChance = auction.getBids().isEmpty() ? 0.45 : 0.75;
        if (random.nextDouble() < passChance) return new BridgePass();

        // legal построен по возрастанию, поэтому первый элемент — самый младший контракт
        int minLevel = legal.get(0).getLevel();
        List<BridgeBidContract> preferred = new ArrayList<>();
        for (BridgeBidContract candidate : legal) {
            if (candidate.getLevel() <= minLevel + 1) preferred.add(candidate);
        }
        return preferred.get(random.nextInt(preferred.size()));
    }

    /**
     * Выбрать карту для хода
     * @param hand карты ходящего
     * @param leadSuit масть первого хода во взятке или -1, если ход первый
     * @param random генератор случайных чисел
     * @return допустимая карта или null, если рука пуста
     */
    public static Card chooseCard(List<Card> hand, int leadSuit, Random random) {
        if (hand.isEmpty()) return null;

        List<Card> legal = new ArrayList<>();
        if (leadSuit < 0) {
            legal.addAll(hand);
        } else {
            for (Card card : hand) {
                if (card.getSuit() == leadSuit) legal.add(card);
            }
            if (legal.isEmpty()) legal.addAll(hand);
        }
        return legal.get(random.nextInt(legal.size()));
    }
}
