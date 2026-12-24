package com.bridge.bridge_server.common.bid;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BridgeBid — типы заявок")
class BridgeBidTest {

    @Test
    void typePredicates() {
        assertTrue(new BridgePass().isPass());
        assertTrue(new BridgeDouble().isDouble());
        assertTrue(new BridgeRedouble().isRedouble());
        assertTrue(new BridgeBidContract(1, 0).isContract());

        assertFalse(new BridgePass().isDouble());
        assertFalse(new BridgeDouble().isPass());
        assertFalse(new BridgeBidContract(1, 0).isPass());
    }

    @Test
    void equalBidsAreEqual() {
        assertEquals(new BridgePass(), new BridgePass());
        assertEquals(new BridgeDouble(), new BridgeDouble());
        assertEquals(new BridgeRedouble(), new BridgeRedouble());
        assertEquals(new BridgeBidContract(3, 4), new BridgeBidContract(3, 4));
        assertNotEquals(new BridgeBidContract(3, 4), new BridgeBidContract(3, 3));
    }

    @Test
    void toStringIsHumanReadable() {
        assertEquals("Pass", new BridgePass().toString());
        assertEquals("X", new BridgeDouble().toString());
        assertEquals("XX", new BridgeRedouble().toString());
        assertEquals("1C", new BridgeBidContract(1, 0).toString());
        assertEquals("3NT", new BridgeBidContract(3, 4).toString());
    }

    @Test
    void contractValidity() {
        assertTrue(new BridgeBidContract(1, 0).isValid());
        assertTrue(new BridgeBidContract(7, 4).isValid());
        assertFalse(new BridgeBidContract(0, 0).isValid());
        assertFalse(new BridgeBidContract(8, 0).isValid());
        assertFalse(new BridgeBidContract(1, 5).isValid());
    }
}
