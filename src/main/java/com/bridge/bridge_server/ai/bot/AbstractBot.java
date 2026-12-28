package com.bridge.bridge_server.ai.bot;

import java.util.Objects;

import com.bridge.bridge_server.ai.bidding.BiddingStrategy;
import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;

/**
 * Общая основа ботов: хранит сложность и выбранную систему торговли,
 * гарантирует легальность каждой заявки и каждого хода.
 */
abstract class AbstractBot implements Bot {

    private final BotDifficulty difficulty;
    private final BiddingSystem biddingSystem;
    private final BiddingStrategy strategy;
    private final double errorRate;

    AbstractBot(BotDifficulty difficulty, BiddingSystem biddingSystem, double errorRate) {
        this.difficulty = Objects.requireNonNull(difficulty, "difficulty");
        this.biddingSystem = Objects.requireNonNull(biddingSystem, "biddingSystem");
        this.strategy = biddingSystem.strategy();
        this.errorRate = errorRate;
    }

    @Override
    public final BotDifficulty difficulty() {
        return difficulty;
    }

    @Override
    public final BiddingSystem biddingSystem() {
        return biddingSystem;
    }

    /** Вероятность случайной ошибки (только для простого бота). */
    final double errorRate() {
        return errorRate;
    }

    @Override
    public final BridgeBid chooseBid(BotContext context) {
        Objects.requireNonNull(context, "context");
        BridgeBid bid = errorRate > 0 && context.random().nextDouble() < errorRate
                ? randomLegalBid(context)
                : strategy.chooseBid(context);
        return legalBidOrFallback(context, bid);
    }

    @Override
    public final Card chooseCard(BotContext context) {
        Objects.requireNonNull(context, "context");
        return CardPlay.chooseCard(context, errorRate);
    }

    private BridgeBid randomLegalBid(BotContext context) {
        var legal = context.legalBids();
        return legal.isEmpty() ? new com.bridge.bridge_server.common.bid.BridgePass()
                : legal.get(context.random().nextInt(legal.size()));
    }

    private BridgeBid legalBidOrFallback(BotContext context, BridgeBid bid) {
        if (bid != null && context.auction().canBid(bid)) return bid;
        return randomLegalBid(context);
    }
}
