package com.bridge.bridge_server.ai.bot;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;

/**
 * Фабрика ботов: создаёт бота заданного класса и системы торговли через единый интерфейс {@link Bot}.
 */
public final class BotFactory {

    private BotFactory() {
    }

    public static Bot create(BotDifficulty difficulty, BiddingSystem system) {
        return switch (difficulty) {
            case SIMPLE -> new SimpleBot(system);
            case ADVANCED -> new AdvancedBot(system);
        };
    }

    public static Bot create(String difficulty, String system) {
        return create(BotDifficulty.from(difficulty), BiddingSystem.from(system));
    }
}
