package com.bridge.bridge_server.ai.bidding;

import com.bridge.bridge_server.ai.bot.BotContext;
import com.bridge.bridge_server.common.bid.BridgeBid;

/**
 * Стратегия торговли конкретной системы (SAYC или Precision).
 *
 * <p>Реализация обязана возвращать только заявки, допустимые в текущей торговле
 * ({@link com.bridge.bridge_server.common.Auction#canBid}).
 */
public interface BiddingStrategy {

    /** Система, которую реализует стратегия. */
    BiddingSystem system();

    /** Выбрать заявку на основе руки и торговли. */
    BridgeBid chooseBid(BotContext context);
}
