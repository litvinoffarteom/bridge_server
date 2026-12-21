package com.bridge.bridge_server.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;
import com.bridge.bridge_server.exception.BiddingException;

@SpringBootTest
public class AuctionTest {
    @Test
    public void testIsEnd() throws Exception {
        Auction a = new Auction();
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(true, a.isEnd());

        a = new Auction();
        assertEquals(false, a.isEnd());
        a.bid(new BridgeBidContract(1, 1));
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(true, a.isEnd());

        a = new Auction();
        assertEquals(false, a.isEnd());
        a.bid(new BridgeBidContract(1, 1));
        assertEquals(false, a.isEnd());
        a.bid(new BridgeDouble());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(false, a.isEnd());
        a.bid(new BridgePass());
        assertEquals(true, a.isEnd());
    }

    @Test
    public void testBid() throws Exception {
        Auction a = new Auction();

        assertThrows(BiddingException.class, () -> a.bid(new BridgeDouble()));
        a.bid(new BridgeBidContract(1, 1));
        a.bid(new BridgeDouble());
        a.bid(new BridgeRedouble());
        assertThrows(BiddingException.class, () -> a.bid(new BridgeDouble()));
        a.bid(new BridgeBidContract(2, 1));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(2, 0)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(2, 1)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(1, 0)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(1, 1)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(1, 2)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(1, 3)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(1, 4)));
        a.bid(new BridgeBidContract(2, 3));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(7, 5)));
        assertThrows(BiddingException.class, () -> a.bid(new BridgeBidContract(8, 1)));
    }
}
