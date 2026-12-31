package com.bridge.bridge_server.ai.bot;

import java.util.List;
import java.util.Random;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;

/**
 * Продвинутый бот (высокая сложность): владеет системами SAYC и Precision
 * и не допускает ошибок ни в торговле, ни в розыгрыше.
 *
 * <p>Каждое решение детерминировано при фиксированном генераторе случайных чисел:
 * случайный выбор используется только среди равноценных ходов, но не для ошибок.
 */
public final class AdvancedBot extends AbstractBot {

    public AdvancedBot() {
        this(BiddingSystem.PRECISION);
    }

    public AdvancedBot(BiddingSystem biddingSystem) {
        super(BotDifficulty.ADVANCED, biddingSystem, 0.0);
    }

    /** Выбрать заявку в указанной системе торговли. */
    public static BridgeBid chooseBid(BiddingSystem system, Auction auction, Random random) {
        return new AdvancedBot(system).chooseBid(BotContext.forBidding(null, List.of(), auction, random));
    }

    /** Выбрать карту для хода. */
    public static Card chooseCard(List<Card> hand, int leadSuit, Random random) {
        return new AdvancedBot().chooseCard(BotContext.forPlay(null, hand, null, null, null, -1,
                com.bridge.bridge_server.common.Trick.Trick_of(0), List.of(), List.of(), random));
    }
}
