package com.bridge.bridge_server.ai.bidding;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.bridge.bridge_server.ai.bot.BotContext;
import com.bridge.bridge_server.common.Auction;
import com.bridge.bridge_server.common.BridgeTable.Seat;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;

class SaycBiddingTest {

    private final SaycBidding bidding = new SaycBidding();

    @Test
    void opensBalanced15HcpHandInNoTrumpWithoutAllStoppers() {
        Auction auction = Auction.Auction_of(Seat.NORTH.ordinal(), 0);

        BridgeBid bid = choose(Seat.NORTH, hand(
                new int[] {14, 13, 2, 3},
                new int[] {14, 12, 2},
                new int[] {12, 2, 3},
                new int[] {2, 3, 4}), auction);

        assertEquals(new BridgeBidContract(1, 4), bid);
    }

    @Test
    void opensBalanced25To27HcpHandInThreeNoTrump() {
        Auction auction = Auction.Auction_of(Seat.NORTH.ordinal(), 0);

        BridgeBid bid = choose(Seat.NORTH, hand(
                new int[] {14, 13, 12, 11},
                new int[] {14, 13, 12},
                new int[] {14, 13, 2},
                new int[] {2, 3, 4}), auction);

        assertEquals(new BridgeBidContract(3, 4), bid);
    }

    @Test
    void respondsWithOneLevelMajorAfterMinorOpening() throws BiddingEndException, BiddingException {
        Auction auction = Auction.Auction_of(Seat.SOUTH.ordinal(), 0);
        auction.bid(new BridgeBidContract(1, 0));
        auction.bid(new BridgePass());

        BridgeBid bid = choose(Seat.NORTH, fourSpadeSixPointHand(), auction);

        assertEquals(new BridgeBidContract(1, 3), bid);
    }

    @Test
    void openerRebidsEvenWhenResponderPassedEarlier() throws BiddingEndException, BiddingException {
        Auction auction = Auction.Auction_of(Seat.NORTH.ordinal(), 0);
        auction.bid(new BridgePass());
        auction.bid(new BridgePass());
        auction.bid(new BridgeBidContract(1, 0));
        auction.bid(new BridgePass());
        auction.bid(new BridgeBidContract(1, 3));
        auction.bid(new BridgePass());

        BridgeBid bid = choose(Seat.SOUTH, hand(
                new int[] {2, 3, 4, 13},
                new int[] {2, 3},
                new int[] {2, 3, 4},
                new int[] {14, 13, 12, 11}), auction);

        assertEquals(new BridgeBidContract(2, 3), bid);
    }

    private BridgeBid choose(Seat seat, List<Card> hand, Auction auction) {
        return bidding.chooseBid(BotContext.forBidding(seat, hand, auction, new Random(1)));
    }

    private static List<Card> fourSpadeSixPointHand() {
        return hand(
                new int[] {2, 3, 4},
                new int[] {2, 3, 4},
                new int[] {2, 3, 4},
                new int[] {14, 12, 10, 9});
    }

    private static List<Card> hand(int[] clubs, int[] diamonds, int[] hearts, int[] spades) {
        int[][] ranksBySuit = {clubs, diamonds, hearts, spades};
        List<Card> cards = new ArrayList<>();
        for (int suit = 0; suit < ranksBySuit.length; suit++) {
            for (int rank : ranksBySuit[suit]) cards.add(Card.Card_of(rank, suit));
        }
        return cards;
    }
}
