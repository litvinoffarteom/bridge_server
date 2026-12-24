package com.bridge.bridge_server.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class ContractTest {
    // EXACT

    @Test
    public void testExactPartscoreUndoubledNotVul() throws Exception {
        assertEquals(70, Contract.Contract_of(1, 1, 0, false).processCost(7));
        assertEquals(90, Contract.Contract_of(2, 0, 0, false).processCost(8));
        assertEquals(110, Contract.Contract_of(3, 1, 0, false).processCost(9));
        assertEquals(130, Contract.Contract_of(4, 0, 0, false).processCost(10));
    }

    @Test
    public void testExactPartscoreUndoubledVul() throws Exception {
        assertEquals(70, Contract.Contract_of(1, 1, 0, true).processCost(7));
        assertEquals(90, Contract.Contract_of(2, 0, 0, true).processCost(8));
        assertEquals(110, Contract.Contract_of(3, 1, 0, true).processCost(9));
        assertEquals(130, Contract.Contract_of(4, 0, 0, true).processCost(10));
    }

    @Test
    public void testExactGameUndoubledNotVul() throws Exception {
        assertEquals(400, Contract.Contract_of(3, 4, 0, false).processCost(9));
        assertEquals(420, Contract.Contract_of(4, 2, 0, false).processCost(10));
        assertEquals(430, Contract.Contract_of(4, 4, 0, false).processCost(10));
        assertEquals(400, Contract.Contract_of(5, 1, 0, false).processCost(11));
    }

    @Test
    public void testExactGameUndoubledVul() throws Exception {
        assertEquals(600, Contract.Contract_of(3, 4, 0, true).processCost(9));
        assertEquals(620, Contract.Contract_of(4, 2, 0, true).processCost(10));
        assertEquals(630, Contract.Contract_of(4, 4, 0, true).processCost(10));
        assertEquals(600, Contract.Contract_of(5, 1, 0, true).processCost(11));
    }

    // OVERTRICKS

    @Test
    public void testOvertricksPartscoreUndoubledNotVul() throws Exception {
        assertEquals(90, Contract.Contract_of(1, 1, 0, false).processCost(8));
        assertEquals(110, Contract.Contract_of(2, 0, 0, false).processCost(9));
        assertEquals(130, Contract.Contract_of(3, 1, 0, false).processCost(10));
        assertEquals(150, Contract.Contract_of(4, 0, 0, false).processCost(11));
    }

    @Test
    public void testOvertricksPartscoreUndoubledVul() throws Exception {
        assertEquals(90, Contract.Contract_of(1, 1, 0, true).processCost(8));
        assertEquals(110, Contract.Contract_of(2, 0, 0, true).processCost(9));
        assertEquals(130, Contract.Contract_of(3, 1, 0, true).processCost(10));
        assertEquals(150, Contract.Contract_of(4, 0, 0, true).processCost(11));
    }

    @Test
    public void testOvertricksGameUndoubledNotVul() throws Exception {
        assertEquals(430, Contract.Contract_of(3, 4, 0, false).processCost(10));
        assertEquals(480, Contract.Contract_of(4, 2, 0, false).processCost(12));
        assertEquals(490, Contract.Contract_of(4, 4, 0, false).processCost(12));
        assertEquals(420, Contract.Contract_of(5, 1, 0, false).processCost(12));
    }

    @Test
    public void testOvertricksGameUndoubledVul() throws Exception {
        assertEquals(630, Contract.Contract_of(3, 4, 0, true).processCost(10));
        assertEquals(680, Contract.Contract_of(4, 2, 0, true).processCost(12));
        assertEquals(690, Contract.Contract_of(4, 4, 0, true).processCost(12));
        assertEquals(620, Contract.Contract_of(5, 1, 0, true).processCost(12));
    }

    // UNDERTRICKS

    @Test
    public void testUndertricksUndoubledNotVul() throws Exception {
        assertEquals(-50, Contract.Contract_of(1, 1, 0, false).processCost(6));
        assertEquals(-150, Contract.Contract_of(2, 1, 0, false).processCost(5));
        assertEquals(-650, Contract.Contract_of(7, 1, 0, false).processCost(0));
    }

    @Test
    public void testUndertricksUndoubledVul() throws Exception {
        assertEquals(-100, Contract.Contract_of(1, 1, 0, true).processCost(6));
        assertEquals(-300, Contract.Contract_of(2, 1, 0, true).processCost(5));
        assertEquals(-1300, Contract.Contract_of(7, 1, 0, true).processCost(0));
    }

    @Test
    public void testUndertricksDoubledNotVul() throws Exception {
        assertEquals(-100, Contract.Contract_of(1, 1, 1, false).processCost(6));
        assertEquals(-500, Contract.Contract_of(2, 1, 1, false).processCost(5));
        assertEquals(-3500, Contract.Contract_of(7, 1, 1, false).processCost(0));
    }

    @Test
    public void testUndertricksDoubledVul() throws Exception {
        assertEquals(-200, Contract.Contract_of(1, 1, 1, true).processCost(6));
        assertEquals(-800, Contract.Contract_of(2, 1, 1, true).processCost(5));
        assertEquals(-3800, Contract.Contract_of(7, 1, 1, true).processCost(0));
    }

    @Test
    public void testUndertricksRedoubledNotVul() throws Exception {
        assertEquals(-200, Contract.Contract_of(1, 1, 2, false).processCost(6));
        assertEquals(-1000, Contract.Contract_of(2, 1, 2, false).processCost(5));
        assertEquals(-7000, Contract.Contract_of(7, 1, 2, false).processCost(0));
    }

    @Test
    public void testUndertricksRedoubledVul() throws Exception {
        assertEquals(-400, Contract.Contract_of(1, 1, 2, true).processCost(6));
        assertEquals(-1600, Contract.Contract_of(2, 1, 2, true).processCost(5));
        assertEquals(-7600, Contract.Contract_of(7, 1, 2, true).processCost(0));
    }

    // ===== ПОДСАД: БРЕЙКПОИНТЫ ШТРАФОВ =====

    @Test
    public void testUndertrickPenaltyBreakpointsDoubledNotVul() throws Exception {
        // 1 уровень: 7 взяток нужно, processCost(6) = -1, processCost(5) = -2 и т.д.
        assertEquals(-100, Contract.Contract_of(1, 0, 1, false).processCost(6)); // -1
        assertEquals(-300, Contract.Contract_of(1, 0, 1, false).processCost(5)); // -2
        assertEquals(-500, Contract.Contract_of(1, 0, 1, false).processCost(4)); // -3
        assertEquals(-800, Contract.Contract_of(1, 0, 1, false).processCost(3)); // -4
    }

    @Test
    public void testUndertrickPenaltyBreakpointsDoubledVul() throws Exception {
        assertEquals(-200, Contract.Contract_of(1, 0, 1, true).processCost(6));  // -1
        assertEquals(-500, Contract.Contract_of(1, 0, 1, true).processCost(5));  // -2
        assertEquals(-800, Contract.Contract_of(1, 0, 1, true).processCost(4));  // -3
        assertEquals(-1100, Contract.Contract_of(1, 0, 1, true).processCost(3)); // -4
    }

    @Test
    public void testUndertrickPenaltyBreakpointsRedoubledNotVul() throws Exception {
        assertEquals(-200, Contract.Contract_of(1, 0, 2, false).processCost(6));  // -1
        assertEquals(-600, Contract.Contract_of(1, 0, 2, false).processCost(5));  // -2
        assertEquals(-1000, Contract.Contract_of(1, 0, 2, false).processCost(4)); // -3
        assertEquals(-1600, Contract.Contract_of(1, 0, 2, false).processCost(3)); // -4
    }

    @Test
    public void testUndertrickPenaltyBreakpointsRedoubledVul() throws Exception {
        assertEquals(-400, Contract.Contract_of(1, 0, 2, true).processCost(6));  // -1
        assertEquals(-1000, Contract.Contract_of(1, 0, 2, true).processCost(5)); // -2
        assertEquals(-1600, Contract.Contract_of(1, 0, 2, true).processCost(4)); // -3
        assertEquals(-2200, Contract.Contract_of(1, 0, 2, true).processCost(3)); // -4
    }

    // ===== СДЕЛАННЫЕ КОНТРАКТЫ С КОНТРОЙ/РЕКОНТРОЙ =====

    @Test
    public void testMadeDoubledPartscoreAndGame() throws Exception {
        // 1 минор с контрой, ровно: 40 contract + 50 insult + 50 partscore = 140
        assertEquals(140, Contract.Contract_of(1, 0, 1, false).processCost(7));
        assertEquals(140, Contract.Contract_of(1, 0, 1, true).processCost(7));

        // 1 мажор с контрой, ровно: 60 + 50 + 50 = 160
        assertEquals(160, Contract.Contract_of(1, 2, 1, false).processCost(7));
        assertEquals(160, Contract.Contract_of(1, 2, 1, true).processCost(7));

        // 1NT с контрой, ровно: 80 + 50 + 50 = 180
        assertEquals(180, Contract.Contract_of(1, 4, 1, false).processCost(7));
        assertEquals(180, Contract.Contract_of(1, 4, 1, true).processCost(7));

        // 2 мажор с контрой, ровно: 120 game + 50 insult + 300/500 game bonus
        assertEquals(470, Contract.Contract_of(2, 2, 1, false).processCost(8));
        assertEquals(670, Contract.Contract_of(2, 2, 1, true).processCost(8));

        // 3NT с контрой, ровно: 200 + 50 + 300/500
        assertEquals(550, Contract.Contract_of(3, 4, 1, false).processCost(9));
        assertEquals(750, Contract.Contract_of(3, 4, 1, true).processCost(9));
    }

    @Test
    public void testMadeRedoubledPartscoreAndGame() throws Exception {
        // 1 минор с реконтрой, ровно: 80 + 100 + 50 = 230
        assertEquals(230, Contract.Contract_of(1, 0, 2, false).processCost(7));
        assertEquals(230, Contract.Contract_of(1, 0, 2, true).processCost(7));

        // 1 мажор с реконтрой, ровно: 120 game + 100 insult + 300/500
        assertEquals(520, Contract.Contract_of(1, 2, 2, false).processCost(7));
        assertEquals(720, Contract.Contract_of(1, 2, 2, true).processCost(7));

        // 1NT с реконтрой, ровно: 160 game + 100 + 300/500
        assertEquals(560, Contract.Contract_of(1, 4, 2, false).processCost(7));
        assertEquals(760, Contract.Contract_of(1, 4, 2, true).processCost(7));

        // 2 мажор с реконтрой, ровно: 240 + 100 + 300/500
        assertEquals(640, Contract.Contract_of(2, 2, 2, false).processCost(8));
        assertEquals(840, Contract.Contract_of(2, 2, 2, true).processCost(8));

        // 3NT с реконтрой, ровно: 400 + 100 + 300/500
        assertEquals(800, Contract.Contract_of(3, 4, 2, false).processCost(9));
        assertEquals(1000, Contract.Contract_of(3, 4, 2, true).processCost(9));
    }

    @Test
    public void testMadeDoubledAndRedoubledWithOvertricks() throws Exception {
        // 2 мажор с контрой + 1 овертрик: 470/670 + 100/200
        assertEquals(570, Contract.Contract_of(2, 2, 1, false).processCost(9));
        assertEquals(870, Contract.Contract_of(2, 2, 1, true).processCost(9));

        // 2 мажор с реконтрой + 1 овертрик: 640/840 + 200/400
        assertEquals(840, Contract.Contract_of(2, 2, 2, false).processCost(9));
        assertEquals(1240, Contract.Contract_of(2, 2, 2, true).processCost(9));

        // 3NT с контрой + 1 овертрик: 550/750 + 100/200
        assertEquals(650, Contract.Contract_of(3, 4, 1, false).processCost(10));
        assertEquals(950, Contract.Contract_of(3, 4, 1, true).processCost(10));

        // 3NT с реконтрой + 1 овертрик: 800/1000 + 200/400
        assertEquals(1000, Contract.Contract_of(3, 4, 2, false).processCost(10));
        assertEquals(1400, Contract.Contract_of(3, 4, 2, true).processCost(10));
    }

    // ===== МАЛЫЙ ШЛЕМ (6 УРОВЕНЬ), РОВНО 12 ВЗЯТОК =====

    @Test
    public void testSmallSlamExactMinorUndoubled() throws Exception {
        // 6 минор: 120 contract + 300/500 game + 500/750 slam
        assertEquals(920, Contract.Contract_of(6, 0, 0, false).processCost(12));
        assertEquals(1370, Contract.Contract_of(6, 0, 0, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactMinorDoubled() throws Exception {
        // 240 contract + 50 insult + 300/500 game + 500/750 slam
        assertEquals(1090, Contract.Contract_of(6, 0, 1, false).processCost(12));
        assertEquals(1540, Contract.Contract_of(6, 0, 1, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactMinorRedoubled() throws Exception {
        // 480 contract + 100 insult + 300/500 game + 500/750 slam
        assertEquals(1380, Contract.Contract_of(6, 0, 2, false).processCost(12));
        assertEquals(1830, Contract.Contract_of(6, 0, 2, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactMajorUndoubled() throws Exception {
        // 6 мажор: 180 contract + 300/500 game + 500/750 slam
        assertEquals(980, Contract.Contract_of(6, 2, 0, false).processCost(12));
        assertEquals(1430, Contract.Contract_of(6, 2, 0, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactMajorDoubled() throws Exception {
        // 360 contract + 50 insult + 300/500 game + 500/750 slam
        assertEquals(1210, Contract.Contract_of(6, 2, 1, false).processCost(12));
        assertEquals(1660, Contract.Contract_of(6, 2, 1, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactMajorRedoubled() throws Exception {
        // 720 contract + 100 insult + 300/500 game + 500/750 slam
        assertEquals(1620, Contract.Contract_of(6, 2, 2, false).processCost(12));
        assertEquals(2070, Contract.Contract_of(6, 2, 2, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactNtUndoubled() throws Exception {
        // 6NT: 190 contract + 300/500 game + 500/750 slam
        assertEquals(990, Contract.Contract_of(6, 4, 0, false).processCost(12));
        assertEquals(1440, Contract.Contract_of(6, 4, 0, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactNtDoubled() throws Exception {
        // 380 contract + 50 insult + 300/500 game + 500/750 slam
        assertEquals(1230, Contract.Contract_of(6, 4, 1, false).processCost(12));
        assertEquals(1680, Contract.Contract_of(6, 4, 1, true).processCost(12));
    }

    @Test
    public void testSmallSlamExactNtRedoubled() throws Exception {
        // 760 contract + 100 insult + 300/500 game + 500/750 slam
        assertEquals(1660, Contract.Contract_of(6, 4, 2, false).processCost(12));
        assertEquals(2110, Contract.Contract_of(6, 4, 2, true).processCost(12));
    }

    // ===== МАЛЫЙ ШЛЕМ С ОВЕРТРИКОМ (6 УРОВЕНЬ, 13 ВЗЯТОК) =====
    // Это НЕ большой шлем: бонус большого шлема не даётся, только овертрик.

    @Test
    public void testSmallSlamOvertrickUndoubled() throws Exception {
        // 6 минор + 1: 920/1370 + 20
        assertEquals(940, Contract.Contract_of(6, 0, 0, false).processCost(13));
        assertEquals(1390, Contract.Contract_of(6, 0, 0, true).processCost(13));

        // 6 мажор + 1: 980/1430 + 30
        assertEquals(1010, Contract.Contract_of(6, 2, 0, false).processCost(13));
        assertEquals(1460, Contract.Contract_of(6, 2, 0, true).processCost(13));

        // 6NT + 1: 990/1440 + 30
        assertEquals(1020, Contract.Contract_of(6, 4, 0, false).processCost(13));
        assertEquals(1470, Contract.Contract_of(6, 4, 0, true).processCost(13));
    }

    @Test
    public void testSmallSlamOvertrickDoubled() throws Exception {
        // Овертрик с контрой: 100 non-vul / 200 vul
        assertEquals(1190, Contract.Contract_of(6, 0, 1, false).processCost(13));
        assertEquals(1740, Contract.Contract_of(6, 0, 1, true).processCost(13));

        assertEquals(1310, Contract.Contract_of(6, 2, 1, false).processCost(13));
        assertEquals(1860, Contract.Contract_of(6, 2, 1, true).processCost(13));

        assertEquals(1330, Contract.Contract_of(6, 4, 1, false).processCost(13));
        assertEquals(1880, Contract.Contract_of(6, 4, 1, true).processCost(13));
    }

    @Test
    public void testSmallSlamOvertrickRedoubled() throws Exception {
        // Овертрик с реконтрой: 200 non-vul / 400 vul
        assertEquals(1580, Contract.Contract_of(6, 0, 2, false).processCost(13));
        assertEquals(2230, Contract.Contract_of(6, 0, 2, true).processCost(13));

        assertEquals(1820, Contract.Contract_of(6, 2, 2, false).processCost(13));
        assertEquals(2470, Contract.Contract_of(6, 2, 2, true).processCost(13));

        assertEquals(1860, Contract.Contract_of(6, 4, 2, false).processCost(13));
        assertEquals(2510, Contract.Contract_of(6, 4, 2, true).processCost(13));
    }

    // ===== БОЛЬШОЙ ШЛЕМ (7 УРОВЕНЬ), РОВНО 13 ВЗЯТОК =====

    @Test
    public void testGrandSlamExactMinorUndoubled() throws Exception {
        // 7 минор: 140 contract + 300/500 game + 1000/1500 grand slam
        assertEquals(1440, Contract.Contract_of(7, 0, 0, false).processCost(13));
        assertEquals(2140, Contract.Contract_of(7, 0, 0, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactMinorDoubled() throws Exception {
        // 280 contract + 50 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(1630, Contract.Contract_of(7, 0, 1, false).processCost(13));
        assertEquals(2330, Contract.Contract_of(7, 0, 1, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactMinorRedoubled() throws Exception {
        // 560 contract + 100 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(1960, Contract.Contract_of(7, 0, 2, false).processCost(13));
        assertEquals(2660, Contract.Contract_of(7, 0, 2, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactMajorUndoubled() throws Exception {
        // 7 мажор: 210 contract + 300/500 game + 1000/1500 grand slam
        assertEquals(1510, Contract.Contract_of(7, 2, 0, false).processCost(13));
        assertEquals(2210, Contract.Contract_of(7, 2, 0, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactMajorDoubled() throws Exception {
        // 420 contract + 50 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(1770, Contract.Contract_of(7, 2, 1, false).processCost(13));
        assertEquals(2470, Contract.Contract_of(7, 2, 1, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactMajorRedoubled() throws Exception {
        // 840 contract + 100 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(2240, Contract.Contract_of(7, 2, 2, false).processCost(13));
        assertEquals(2940, Contract.Contract_of(7, 2, 2, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactNtUndoubled() throws Exception {
        // 7NT: 220 contract + 300/500 game + 1000/1500 grand slam
        assertEquals(1520, Contract.Contract_of(7, 4, 0, false).processCost(13));
        assertEquals(2220, Contract.Contract_of(7, 4, 0, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactNtDoubled() throws Exception {
        // 440 contract + 50 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(1790, Contract.Contract_of(7, 4, 1, false).processCost(13));
        assertEquals(2490, Contract.Contract_of(7, 4, 1, true).processCost(13));
    }

    @Test
    public void testGrandSlamExactNtRedoubled() throws Exception {
        // 880 contract + 100 insult + 300/500 game + 1000/1500 grand slam
        assertEquals(2280, Contract.Contract_of(7, 4, 2, false).processCost(13));
        assertEquals(2980, Contract.Contract_of(7, 4, 2, true).processCost(13));
    }
}