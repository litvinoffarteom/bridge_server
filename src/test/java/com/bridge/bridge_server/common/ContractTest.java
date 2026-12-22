package com.bridge.bridge_server.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class ContractTest {
    // EXACT

    @Test
    public void testExactPartscoreUndoubledNotVul() throws Exception {
        assertEquals(70, new Contract(1, 1, 0, false).processCost(7));
        assertEquals(90, new Contract(2, 0, 0, false).processCost(8));
        assertEquals(110, new Contract(3, 1, 0, false).processCost(9));
        assertEquals(130, new Contract(4, 0, 0, false).processCost(10));
    }

    @Test
    public void testExactPartscoreUndoubledVul() throws Exception {
        assertEquals(70, new Contract(1, 1, 0, true).processCost(7));
        assertEquals(90, new Contract(2, 0, 0, true).processCost(8));
        assertEquals(110, new Contract(3, 1, 0, true).processCost(9));
        assertEquals(130, new Contract(4, 0, 0, true).processCost(10));
    }

    @Test
    public void testExactGameUndoubledNotVul() throws Exception {
        assertEquals(400, new Contract(3, 4, 0, false).processCost(9));
        assertEquals(420, new Contract(4, 2, 0, false).processCost(10));
        assertEquals(430, new Contract(4, 4, 0, false).processCost(10));
        assertEquals(400, new Contract(5, 1, 0, false).processCost(11));
    }

    @Test
    public void testExactGameUndoubledVul() throws Exception {
        assertEquals(600, new Contract(3, 4, 0, true).processCost(9));
        assertEquals(620, new Contract(4, 2, 0, true).processCost(10));
        assertEquals(630, new Contract(4, 4, 0, true).processCost(10));
        assertEquals(600, new Contract(5, 1, 0, true).processCost(11));
    }

    // OVERTRICKS

    @Test
    public void testOvertricksPartscoreUndoubledNotVul() throws Exception {
        assertEquals(90, new Contract(1, 1, 0, false).processCost(8));
        assertEquals(110, new Contract(2, 0, 0, false).processCost(9));
        assertEquals(130, new Contract(3, 1, 0, false).processCost(10));
        assertEquals(150, new Contract(4, 0, 0, false).processCost(11));
    }

    @Test
    public void testOvertricksPartscoreUndoubledVul() throws Exception {
        assertEquals(90, new Contract(1, 1, 0, true).processCost(8));
        assertEquals(110, new Contract(2, 0, 0, true).processCost(9));
        assertEquals(130, new Contract(3, 1, 0, true).processCost(10));
        assertEquals(150, new Contract(4, 0, 0, true).processCost(11));
    }

    @Test
    public void testOvertricksGameUndoubledNotVul() throws Exception {
        assertEquals(430, new Contract(3, 4, 0, false).processCost(10));
        assertEquals(480, new Contract(4, 2, 0, false).processCost(12));
        assertEquals(490, new Contract(4, 4, 0, false).processCost(12));
        assertEquals(420, new Contract(5, 1, 0, false).processCost(12));
    }

    @Test
    public void testOvertricksGameUndoubledVul() throws Exception {
        assertEquals(630, new Contract(3, 4, 0, true).processCost(10));
        assertEquals(680, new Contract(4, 2, 0, true).processCost(12));
        assertEquals(690, new Contract(4, 4, 0, true).processCost(12));
        assertEquals(620, new Contract(5, 1, 0, true).processCost(12));
    }
    
    // UNDERTRICKS

    @Test
    public void testUndertricksUndoubledNotVul() throws Exception {
        assertEquals(-50, new Contract(1, 1, 0, false).processCost(6));
        assertEquals(-150, new Contract(2, 1, 0, false).processCost(5));
        assertEquals(-650, new Contract(7, 1, 0, false).processCost(0));
    }

    @Test
    public void testUndertricksUndoubledVul() throws Exception {
        assertEquals(-100, new Contract(1, 1, 0, true).processCost(6));
        assertEquals(-300, new Contract(2, 1, 0, true).processCost(5));
        assertEquals(-1300, new Contract(7, 1, 0, true).processCost(0));
    }

    @Test
    public void testUndertricksDoubledNotVul() throws Exception {
        assertEquals(-100, new Contract(1, 1, 1, false).processCost(6));
        assertEquals(-500, new Contract(2, 1, 1, false).processCost(5));
        assertEquals(-3500, new Contract(7, 1, 1, false).processCost(0));
    }

    @Test
    public void testUndertricksDoubledVul() throws Exception {
        assertEquals(-200, new Contract(1, 1, 1, true).processCost(6));
        assertEquals(-800, new Contract(2, 1, 1, true).processCost(5));
        assertEquals(-3800, new Contract(7, 1, 1, true).processCost(0));
    }

    @Test
    public void testUndertricksRedoubledNotVul() throws Exception {
        assertEquals(-200, new Contract(1, 1, 2, false).processCost(6));
        assertEquals(-1000, new Contract(2, 1, 2, false).processCost(5));
        assertEquals(-7000, new Contract(7, 1, 2, false).processCost(0));
    }

    @Test
    public void testUndertricksRedoubledVul() throws Exception {
        assertEquals(-400, new Contract(1, 1, 2, true).processCost(6));
        assertEquals(-1600, new Contract(2, 1, 2, true).processCost(5));
        assertEquals(-7600, new Contract(7, 1, 2, true).processCost(0));
    }
}
