package com.bridge.bridge_server.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bridge.bridge_server.ai.bot.SimpleBot;
import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;

/**
 * Тесты {@link SimpleBot}: бот всегда делает допустимые заявки и легальные ходы.
 */
@DisplayName("SimpleBot — допустимые заявки и легальные ходы")
class SimpleBotTest {

    @Test
    @DisplayName("chooseBid всегда возвращает заявку, допустимую в текущей торговле")
    void chooseBidIsAlwaysLegal() throws BiddingEndException, BiddingException {
        Random random = new Random(7);
        for (int game = 0; game < 200; game++) {
            Auction auction = Auction.Auction_of(random.nextInt(4), random.nextInt(4));
            for (int step = 0; step < 60 && !auction.isEnd(); step++) {
                BridgeBid bid = SimpleBot.chooseBid(auction, random);
                assertNotNull(bid);
                assertTrue(auction.canBid(bid), "бот предложил недопустимую заявку: " + bid);
                auction.bid(bid);
            }
        }
    }

    @Test
    @DisplayName("chooseCard соблюдает правило масти")
    void chooseCardFollowsSuit() {
        Random random = new Random(11);
        for (int test = 0; test < 500; test++) {
            List<Card> hand = randomHand(random);
            int leadSuit = random.nextInt(4);
            Card card = SimpleBot.chooseCard(hand, leadSuit, random);

            assertNotNull(card);
            assertTrue(contains(hand, card));

            boolean hasLeadSuit = hand.stream().anyMatch(c -> c.getSuit() == leadSuit);
            if (hasLeadSuit) {
                assertEquals(leadSuit, card.getSuit(), "бот обязан ходить в масть");
            }
        }
    }

    @Test
    @DisplayName("на первый ход бот может выложить любую карту руки")
    void chooseCardFreeWhenLeading() {
        Random random = new Random(3);
        List<Card> hand = randomHand(random);

        Card card = SimpleBot.chooseCard(hand, -1, random);

        assertNotNull(card);
        assertTrue(contains(hand, card));
    }

    @Test
    @DisplayName("на пустой руке ход невозможен")
    void chooseCardOnEmptyHand() {
        assertNull(SimpleBot.chooseCard(List.of(), 0, new Random(1)));
    }

    private static List<Card> randomHand(Random random) {
        List<Card> deck = new ArrayList<>();
        for (int suit = 0; suit <= 3; suit++)
            for (int cost = 2; cost <= 14; cost++) deck.add(Card.Card_of(cost, suit));
        Collections.shuffle(deck, random);
        return new ArrayList<>(deck.subList(0, 1 + random.nextInt(13)));
    }

    private static boolean contains(List<Card> hand, Card card) {
        return hand.stream().anyMatch(c -> c.getCost() == card.getCost() && c.getSuit() == card.getSuit());
    }
}
