package com.bridge.bridge_server.ai.bot;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;

/**
 * Единый интерфейс всех ботов.
 *
 * <p>Бот получает только информацию, доступную за столом: свою руку, торговлю,
 * контракт, текущую взятку и сыгранные карты. Руки других игроков боту не передаются.
 * Выбор заявки и карты всегда происходит через {@link BotContext}, поэтому бот не может
 * нарушить правила торговли или правило масти.
 */
public interface Bot {

    /** Уровень сложности бота. */
    BotDifficulty difficulty();

    /** Выбранная система торговли. */
    BiddingSystem biddingSystem();

    /** Выбрать заявку в текущей торговле. Результат всегда допустим для {@code context.auction()}. */
    BridgeBid chooseBid(BotContext context);

    /** Выбрать карту для хода. Результат всегда легален для текущей взятки. */
    Card chooseCard(BotContext context);
}
