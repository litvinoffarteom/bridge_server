package com.bridge.bridge_server.common;

import com.bridge.bridge_server.common.bid.*;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Auction — полное покрытие")
class AuctionTest {

    // ===== Хелперы =====
    private static final int C = 0, D = 1, H = 2, S = 3, NT = 4;

    private BridgeBidContract bid(int level, int suit) {
        return new BridgeBidContract(level, suit);
    }
    private BridgePass pass()        { return new BridgePass(); }
    private BridgeDouble dbl()       { return new BridgeDouble(); }
    private BridgeRedouble rdbl()    { return new BridgeRedouble(); }

    // ============================================================
    // 1. Конструктор
    // ============================================================
    @Nested
    @DisplayName("Конструктор")
    class ConstructorTests {
        @Test void firstStored_allPositions() {
            assertEquals(0, Auction.Auction_of(0, 0).getFirst());
            assertEquals(1, Auction.Auction_of(1, 0).getFirst());
            assertEquals(2, Auction.Auction_of(2, 0).getFirst());
            assertEquals(3, Auction.Auction_of(3, 0).getFirst());
        }
    }

    // ============================================================
    // 2. isEnd()
    // ============================================================
    @Nested
    @DisplayName("isEnd()")
    class IsEndTests {

        @Test void empty_false() {
            assertFalse(Auction.Auction_of(0, 0).isEnd());
        }

        @Test void oneBid_false() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass());
            assertFalse(a.isEnd());
        }

        @Test void threePasses_false() throws Exception {
            // 3 паса — ещё не конец, можно торговаться
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertFalse(a.isEnd());
        }

        @Test void fourPassesAtStart_true() throws Exception {
            // "passed out" — 4 паса подряд
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
        }

        @Test void contractThen3Passes_true() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
        }

        @Test void threePassesThenContract_false() throws Exception {
            // 3 паса + заявка — аукцион продолжается
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            a.bid(bid(1, C));
            assertFalse(a.isEnd());
        }

        @Test void twoPassesContract3Passes_true() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass());
            a.bid(bid(1, C));
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
        }

        @Test void contractDouble3Passes_true() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl());
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
        }

        @Test void contractDoubleRedouble3Passes_true() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(rdbl());
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
        }

        @Test void contractDoubleRedouble2Passes_false() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(rdbl());
            a.bid(pass()); a.bid(pass());
            assertFalse(a.isEnd());
        }

        @Test void contractThen2Passes_false() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(pass()); a.bid(pass());
            assertFalse(a.isEnd());
        }
    }

    // ============================================================
    // 3. lastCall() / lastContract() / индексы
    // ============================================================
    @Nested
    @DisplayName("lastCall / lastContract")
    class LastTests {

        @Test void lastCall_empty_null() {
            assertNull(Auction.Auction_of(0, 0).lastCall());
        }

        @Test void lastCall_onlyPasses_null() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertNull(a.lastCall());
        }

        @Test void lastCall_returnsContract() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass());
            BridgeBid last = a.lastCall();
            assertInstanceOf(BridgeBidContract.class, last);
            assertEquals(1, ((BridgeBidContract) last).getLevel());
        }

        @Test void lastCall_returnsDouble() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(pass());
            assertInstanceOf(BridgeDouble.class, a.lastCall());
        }

        @Test void lastCall_returnsRedouble() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(rdbl()); a.bid(pass());
            assertInstanceOf(BridgeRedouble.class, a.lastCall());
        }

        @Test void lastContract_empty_null() {
            assertNull(Auction.Auction_of(0, 0).lastContract());
        }

        @Test void lastContract_onlyPasses_null() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass());
            assertNull(a.lastContract());
        }

        @Test void lastContract_ignoresDoubleAndPass() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(pass());
            BridgeBidContract last = a.lastContract();
            assertNotNull(last);
            assertEquals(1, last.getLevel());
            assertEquals(C, last.getSuit());
        }

        @Test void lastContract_highestWins() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(bid(1, D));
            a.bid(bid(2, H));
            BridgeBidContract last = a.lastContract();
            assertEquals(2, last.getLevel());
            assertEquals(H, last.getSuit());
        }

        @Test void lastCallIndex_empty_minusOne() {
            assertEquals(-1, Auction.Auction_of(0, 0).lastCallIndex());
        }

        @Test void lastCallIndex_onlyPasses_minusOne() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass());
            assertEquals(-1, a.lastCallIndex());
        }

        @Test void lastCallIndex_correct() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass());
            a.bid(bid(1, C));
            a.bid(pass());
            assertEquals(1, a.lastCallIndex());
        }

        @Test void lastCallIndex_doubleIndex() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));   // 0
            a.bid(dbl());       // 1
            a.bid(pass());      // 2
            assertEquals(1, a.lastCallIndex());
        }

        @Test void lastContractIndex_empty_minusOne() {
            assertEquals(-1, Auction.Auction_of(0, 0).lastContractIndex());
        }

        @Test void lastContractIndex_onlyPasses_minusOne() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass());
            assertEquals(-1, a.lastContractIndex());
        }

        @Test void lastContractIndex_skipsDoubleAndPass() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));   // 0
            a.bid(dbl());       // 1
            a.bid(bid(2, H));   // 2
            a.bid(pass());      // 3
            assertEquals(2, a.lastContractIndex());
        }
    }

    // ============================================================
    // 4. bid() — Pass
    // ============================================================
    @Nested
    @DisplayName("bid() — Pass")
    class BidPassTests {

        @Test void passAlwaysValid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            assertDoesNotThrow(() -> a.bid(pass()));
            assertDoesNotThrow(() -> a.bid(pass()));
            assertDoesNotThrow(() -> a.bid(pass()));
        }

        @Test void bidAfterEnded_throwing() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            assertThrows(BiddingEndException.class, () -> a.bid(pass()));
            assertThrows(BiddingEndException.class, () -> a.bid(bid(1, C)));
        }
    }

    // ============================================================
    // 5. bid() — Contract
    // ============================================================
    @Nested
    @DisplayName("bid() — BridgeBidContract")
    class BidContractTests {

        @Test void firstContract_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            assertDoesNotThrow(() -> a.bid(bid(1, C)));
        }

        @Test void higherLevelHigherSuit_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(pass());
            assertDoesNotThrow(() -> a.bid(bid(1, D)));
        }

        @Test void higherLevelLowerSuit_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(2, NT)); a.bid(pass());
            assertDoesNotThrow(() -> a.bid(bid(3, C)));
        }

        @Test void sameLevelHigherSuit_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, H)); a.bid(pass());
            assertDoesNotThrow(() -> a.bid(bid(1, S)));
        }

        @Test void lowerLevel_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(2, H)); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(bid(1, C)));
        }

        @Test void sameContract_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(bid(1, C)));
        }

        @Test void sameLevelLowerSuit_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, D)); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(bid(1, C)));
        }

        @Test void invalidLevelZero_throws() {
            Auction a = Auction.Auction_of(0, 0);
            assertThrows(BiddingException.class, () -> a.bid(bid(0, C)));
        }

        @Test void invalidLevelEight_throws() {
            Auction a = Auction.Auction_of(0, 0);
            assertThrows(BiddingException.class, () -> a.bid(bid(8, C)));
        }

        @Test void sevenNT_isMax_allowed() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(7, S)); a.bid(pass());
            assertDoesNotThrow(() -> a.bid(bid(7, NT)));
        }

        @Test void anythingAfterSevenNT_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(7, NT)); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(bid(7, NT)));
            assertThrows(BiddingException.class, () -> a.bid(bid(7, S)));
        }
    }

    // ============================================================
    // 6. bid() — Double / Redouble
    // ============================================================
    @Nested
    @DisplayName("bid() — Double")
    class BidDoubleTests {

        @Test void doubleWithoutContract_throws() {
            Auction a = Auction.Auction_of(0, 0);
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }

        @Test void doubleAfterPassesWithoutContract_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }

        @Test void doubleByOpponent_valid() throws Exception {
            // first=0(N): 1C(N) → Double(E)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            assertDoesNotThrow(() -> a.bid(dbl()));
        }

        @Test void doubleByPartner_throws() throws Exception {
            // 1C(N), Pass(E), теперь S (партнёр N) пытается контрить
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }

        @Test void doubleAfterPassesByOpponent_valid() throws Exception {
            // 1C(N), Pass(E), Pass(S), теперь W — оппонент N — может контрить
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass());
            a.bid(pass());
            assertDoesNotThrow(() -> a.bid(dbl()));
        }

        @Test void doubleAfterDouble_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }

        @Test void doubleAfterRedouble_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(rdbl());
            a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }

        @Test void doubleAfterHigherContract_valid() throws Exception {
            // 1C(N), Dbl(E), 1D(S) — W может контрить 1D (оппонент S)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(bid(1, D));
            assertDoesNotThrow(() -> a.bid(dbl()));
        }

        @Test void doubleInPassedOutStart_throws() throws Exception {
            // Pass, Pass, Pass — контрить нечего
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(dbl()));
        }
    }

    @Nested
    @DisplayName("bid() — Redouble")
    class BidRedoubleTests {

        @Test void redoubleWithoutDouble_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            assertThrows(BiddingException.class, () -> a.bid(rdbl()));
        }

        @Test void redoubleAfterDoubleByPartner_throws() throws Exception {
            // 1C(N), Dbl(E), Pass(S) — W (партнёр E) не может реконтрить
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(rdbl()));
        }

        @Test void redoubleByOpponentOfDoubler_valid() throws Exception {
            // 1C(N), Dbl(E), теперь S (оппонент E) может реконтрить
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            assertDoesNotThrow(() -> a.bid(rdbl()));
        }

        @Test void redoubleAfterTwoPasses_valid() throws Exception {
            // 1C(N), Dbl(E), Pass(S), Pass(W), теперь N — оппонент E — реконтрит
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(pass());
            a.bid(pass());
            assertDoesNotThrow(() -> a.bid(rdbl()));
        }

        @Test void redoubleAfterRedouble_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(rdbl());
            a.bid(pass());
            assertThrows(BiddingException.class, () -> a.bid(rdbl()));
        }

        @Test void redoubleAfterHigherContract_throws() throws Exception {
            // 1C(N), Dbl(E), 1D(S) — реконтрить нельзя (последняя заявка — контракт)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(bid(1, D));
            assertThrows(BiddingException.class, () -> a.bid(rdbl()));
        }
    }

    // ============================================================
    // 7. getWinnerIndexAndContract()
    // ============================================================
    @Nested
    @DisplayName("getWinnerIndexAndContract()")
    class WinnerTests {

        @Test void typical_firstZero() throws Exception {
            // 1C(N), Pass, Pass, Pass → победитель N (0)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(0, r.first());
            assertNotNull(r.second());
        }

        @Test void typical_firstOne() throws Exception {
            // first=1(E): 1C(E), Pass, Pass, Pass → победитель E (1)
            Auction a = Auction.Auction_of(1, 0);
            a.bid(bid(1, C)); a.bid(pass()); a.bid(pass()); a.bid(pass());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(1, r.first());
        }

        @Test
        void bug_indexExceedsPlayerRange() throws Exception {
            // first=2(S)
            // Pass(S), Pass(W), Pass(N), 1C(E), Pass(S), Pass(W), Pass(N)
            // Победитель должен быть EAST (1) = (2 + 3) % 4
            Auction a = Auction.Auction_of(2, 0);
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(pass());      // N
            a.bid(bid(1, C));   // E — контракт на индексе 3
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(pass());      // N
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(1, r.first(),
                "Индекс победителя должен быть в 0..3 (EAST=1), получено " + r.first());
        }

        @Test
        @DisplayName("БАГ: first=2, контракт на индексе 2 → возвращает 4 вместо 0")
        void bug_indexEqualsFour() throws Exception {
            // first=2(S)
            // Pass(S), Pass(W), 1C(N), Pass(E), Pass(S), Pass(W) — но нужно 3 паса после
            // Добавим: Pass(N) → size=6? Нет: Pass,Pass,1C,Pass,Pass,Pass = size=6
            //   bids[0]=P(S), bids[1]=P(W), bids[2]=1C(N), bids[3]=P(E),
            //   bids[4]=P(S), bids[5]=P(W) — последние 3 паса: E,S,W → isEnd=true
            // Победитель: N = (2 + 2) % 4 = 0
            Auction a = Auction.Auction_of(2, 0);
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(bid(1, C));   // N — контракт на индексе 2
            a.bid(pass());      // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(0, r.first(),
                "Ожидается NORTH (0), получено " + r.first());
        }

        @Test
        @DisplayName("БАГ: first=3, контракт на индексе 2 → возвращает 5 вместо 1")
        void bug_first3_indexFive() throws Exception {
            // first=3(W): P(W), P(N), 1C(E), P(S), P(W), P(N) → isEnd
            // Победитель: (3 + 2) % 4 = 1 (E)
            Auction a = Auction.Auction_of(3, 0);
            a.bid(pass());      // W
            a.bid(pass());      // N
            a.bid(bid(1, C));   // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(pass());      // N
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(1, r.first(),
                "Ожидается EAST (1), получено " + r.first());
        }

        @Test void vulNone() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(pass()); a.bid(pass()); a.bid(pass());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertNotNull(r.second());
        }

        @Test void vulAll() throws Exception {
            Auction a = Auction.Auction_of(0, 3);
            a.bid(bid(1, C)); a.bid(pass()); a.bid(pass()); a.bid(pass());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertNotNull(r.second());
        }

        @Test void doubleDetected() throws Exception {
            // 1C(N), Dbl(E), P(S), P(W), P(N)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl());
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertNotNull(r.second());
            // doubleLevel=1, но проверить без геттеров Contract нельзя
        }

        @Test void redoubleDetected() throws Exception {
            // 1C(N), Dbl(E), Rdbl(S), P(W), P(N), P(E)
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C)); a.bid(dbl()); a.bid(rdbl());
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertNotNull(r.second());
        }

        /**
         * Если все заявки — пасы, lastContract() == null
         */
        @Test
        void allPasses_npe() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass()); a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            assertNull(a.getDeclarerIndexAndContract());
        }

        /**
         * Декларант — игрок, который назвал масть контракта ПЕРВЫМ,
         * а не тот, кто сделал последнюю заявку в этой масти.
         * P(N), P(E), 1S(S), P(W), 2S(N), P(E), P(S), P(W)
         */
        @Test
        void declarer_isPartnerWhoNamedSuitFirst() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(pass());      // N
            a.bid(pass());      // E
            a.bid(bid(1, S));   // S
            a.bid(pass());      // W
            a.bid(bid(2, S));   // N — последний контракт, но пики первым назвал S
            a.bid(pass());      // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(2, r.first(), "Декларант — SOUTH (2)");
        }

        @Test
        void declarer_isPartnerWhoNamedSuitFirst_firstTwo() throws Exception {
            // first=2(S): 1H(S), P(W), 2H(N), P(E), P(S), P(W)
            Auction a = Auction.Auction_of(2, 0);
            a.bid(bid(1, H));   // S
            a.bid(pass());      // W
            a.bid(bid(2, H));   // N
            a.bid(pass());      // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(2, r.first(), "Декларант — SOUTH (2)");
        }

        /**
         * Масть контракта первым назвал противник, поэтому декларантом
         * становится игрок пары-победителя.
         * first=1(E): 1H(E) — противник; P(S); P(W); 2H(N) — побеждает пара N/S;
         * масть H у пары первым назвал N → декларант N (0).
         */
        @Test
        void declarer_skipsOpponentWhoNamedSuitFirst() throws Exception {
            Auction a = Auction.Auction_of(1, 0);
            a.bid(bid(1, H));   // E — контракт противника
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(bid(2, H));   // N
            a.bid(pass());      // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(0, r.first(), "Декларант — NORTH (0)");
        }

        @Test
        void declarer_ntNamedOnce() throws Exception {
            // first=1(E): 1NT(E), P(S), P(W), P(N)
            Auction a = Auction.Auction_of(1, 0);
            a.bid(bid(1, NT));  // E
            a.bid(pass());      // S
            a.bid(pass());      // W
            a.bid(pass());      // N
            assertTrue(a.isEnd());

            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            assertEquals(1, r.first(), "Декларант — EAST (1)");
        }
    }

    // ============================================================
    // 8. Комплексные сценарии
    // ============================================================
    @Nested
    @DisplayName("Комплексные сценарии")
    class ComplexTests {

        @Test
        void fullAuction_bidSequence_preserved() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass());
            a.bid(bid(1, H));
            a.bid(dbl());
            a.bid(bid(2, C));
            a.bid(pass());
            a.bid(pass());
            a.bid(pass());
            assertTrue(a.isEnd());
            BridgeBidContract last = a.lastContract();
            assertEquals(2, last.getLevel());
            assertEquals(C, last.getSuit());
            // последняя значащая заявка — 2C (не double, т.к. после него пасы)
            assertInstanceOf(BridgeBidContract.class, a.lastCall());
        }

        @Test
        void auctionEndsAfter3Passes_postEndBid_throws() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(pass()); a.bid(pass()); a.bid(pass());
            assertTrue(a.isEnd());
            assertThrows(BiddingEndException.class, () -> a.bid(bid(7, NT)));
        }

        @Test
        void doubleDoesNotChangeLastContract() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            assertEquals(1, a.lastContract().getLevel());
            assertEquals(C, a.lastContract().getSuit());
        }

        @Test
        void higherBidAfterDouble_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            assertDoesNotThrow(() -> a.bid(bid(1, H)));
        }

        @Test
        void higherBidAfterRedouble_valid() throws Exception {
            Auction a = Auction.Auction_of(0, 0);
            a.bid(bid(1, C));
            a.bid(dbl());
            a.bid(rdbl());
            a.bid(pass());
            assertDoesNotThrow(() -> a.bid(bid(2, C)));
        }

        @Test
        void first1_fullSequence() throws Exception {
            // first=1(E)
            Auction a = Auction.Auction_of(1, 0);
            a.bid(pass());          // E
            a.bid(bid(1, H));       // S
            a.bid(pass());          // W
            a.bid(pass());          // N
            a.bid(pass());          // E
            assertTrue(a.isEnd());
            assertEquals(1, a.lastContractIndex()); // S на индексе 1
            Pair<Integer, Contract> r = a.getDeclarerIndexAndContract();
            // S = (1 + 1) % 4 = 2
            assertEquals(2, r.first());
        }
    }
}