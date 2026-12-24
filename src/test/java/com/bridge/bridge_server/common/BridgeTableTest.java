package com.bridge.bridge_server.common;

import static com.bridge.bridge_server.common.BridgeTable.Seat.EAST;
import static com.bridge.bridge_server.common.BridgeTable.Seat.NORTH;
import static com.bridge.bridge_server.common.BridgeTable.Seat.SOUTH;
import static com.bridge.bridge_server.common.BridgeTable.Seat.WEST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.bridge.bridge_server.common.BridgeTable.Phase;
import com.bridge.bridge_server.common.BridgeTable.Seat;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;
import com.bridge.bridge_server.exception.PlayException;

/**
 * Тесты {@link BridgeTable}: раздача, торговля, розыгрыш и подсчёт результата.
 */
@DisplayName("BridgeTable — раздача, торговля и розыгрыш")
class BridgeTableTest {

    // ===== Хелперы =====

    private static final List<String> RANKS =
            List.of("2", "3", "4", "5", "6", "7", "8", "9", "T", "J", "Q", "K", "A");

    /** Все 52 карты, ключ — короткое обозначение вида "AS" */
    private static final Map<String, Card> DECK = buildDeck();

    private static Map<String, Card> buildDeck() {
        Map<String, Card> deck = new LinkedHashMap<>();
        for (String suit : List.of("C", "D", "H", "S")) {
            int suitIndex = "CDHS".indexOf(suit);
            for (int i = 0; i < RANKS.size(); i++)
                deck.put(RANKS.get(i) + suit, Card.Card_of(i + 2, suitIndex));
        }
        return deck;
    }

    private static Card card(String code) {
        Card card = DECK.get(code);
        assertNotNull(card, "неизвестная карта: " + code);
        return card;
    }

    private static List<Card> cards(List<String> codes) {
        List<Card> result = new ArrayList<>(codes.size());
        for (String code : codes) result.add(card(code));
        return result;
    }

    /** Обозначения карт одной масти с индексами достоинств [from, to) по возрастанию */
    private static List<String> ranks(String suit, int from, int to) {
        List<String> result = new ArrayList<>();
        for (String rank : RANKS.subList(from, to)) result.add(rank + suit);
        return result;
    }

    private static BridgeTable table(Seat firstBidder, int vul,
            List<String> north, List<String> east, List<String> south, List<String> west) {
        return BridgeTable.withHands(firstBidder, vul,
                cards(north), cards(east), cards(south), cards(west));
    }

    /** NORTH держит все пики, SOUTH — все трефы, остальные карты поделены между EAST и WEST */
    private static BridgeTable spadeClubsDeal(Seat firstBidder, int vul) {
        List<String> east = new ArrayList<>(ranks("D", 0, 7));
        east.addAll(ranks("H", 0, 6));
        List<String> west = new ArrayList<>(ranks("D", 7, 13));
        west.addAll(ranks("H", 6, 13));
        return table(firstBidder, vul, ranks("S", 0, 13), east, ranks("C", 0, 13), west);
    }

    /**
     * Корректная раздача, в которой NORTH (объявленный) забирает все 13 взяток в NT:
     * у NORTH старшие карты каждой масти, у остальных — младшие.
     */
    private static BridgeTable topCardsDeal(Seat firstBidder, int vul) {
        return table(firstBidder, vul,
                List.of("AS", "KS", "QS", "JS", "AH", "KH", "QH", "JH",
                        "AD", "KD", "QD", "JD", "AC"),
                List.of("2C", "3C", "4C", "5C", "2D", "3D", "4D",
                        "2H", "3H", "4H", "2S", "3S", "4S"),
                List.of("6C", "7C", "8C", "9C", "5D", "6D", "7D",
                        "5H", "6H", "7H", "5S", "6S", "7S"),
                List.of("TC", "JC", "QC", "KC", "8D", "9D", "TD",
                        "8H", "9H", "TH", "8S", "9S", "TS"));
    }

    private static void bid(BridgeTable table, BridgeBid bid) throws BiddingEndException, BiddingException {
        table.bid(table.currentBidder(), bid);
    }

    private static void bidContract(BridgeTable table, int level, int suit)
            throws BiddingEndException, BiddingException {
        bid(table, new BridgeBidContract(level, suit));
    }

    /** Пасовать до конца торговли */
    private static void passOut(BridgeTable table) throws BiddingEndException, BiddingException {
        while (!table.isAuctionEnd()) bid(table, new BridgePass());
    }

    /** Наименьшая допустимая карта текущего игрока */
    private static void playLowestLegal(BridgeTable table) throws PlayException {
        Seat seat = table.getCurrentPlayer();
        List<Card> hand = table.getHand(seat);
        Card chosen = null;
        Trick trick = table.getCurrentTrick().orElse(null);
        if (trick != null && trick.getCardByIndex(trick.getFirst()) != null) {
            int leadSuit = trick.getCardByIndex(trick.getFirst()).getSuit();
            chosen = hand.stream().filter(c -> c.getSuit() == leadSuit).findFirst().orElse(null);
        }
        // getHand возвращает руку, отсортированную по масти и достоинству
        table.playCard(seat, chosen != null ? chosen : hand.get(0));
    }

    private static void playOut(BridgeTable table) throws PlayException {
        while (table.getPhase() == Phase.PLAYING) playLowestLegal(table);
    }

    // ===== Тесты =====

    @Nested
    @DisplayName("Seat")
    class SeatTests {

        @Test
        @DisplayName("next() идёт по часовой стрелке")
        void nextGoesClockwise() {
            assertEquals(EAST, NORTH.next());
            assertEquals(SOUTH, EAST.next());
            assertEquals(WEST, SOUTH.next());
            assertEquals(NORTH, WEST.next());
        }

        @Test
        @DisplayName("partner() возвращает место напротив")
        void partnerIsOppositeSeat() {
            assertEquals(SOUTH, NORTH.partner());
            assertEquals(WEST, EAST.partner());
            assertEquals(NORTH, SOUTH.partner());
            assertEquals(EAST, WEST.partner());
        }

        @Test
        @DisplayName("isOpponentOf() различает пары")
        void opponentsAreTheOtherPair() {
            assertTrue(NORTH.isOpponentOf(EAST));
            assertTrue(EAST.isOpponentOf(NORTH));
            assertTrue(NORTH.isOpponentOf(WEST));
            assertTrue(SOUTH.isOpponentOf(EAST));

            assertFalse(NORTH.isOpponentOf(SOUTH));
            assertFalse(EAST.isOpponentOf(WEST));
            assertFalse(NORTH.isOpponentOf(NORTH));
        }
    }

    @Nested
    @DisplayName("newTable()")
    class NewTableTests {

        @Test
        @DisplayName("начинает раздачу в фазе торговли")
        void startsInBiddingPhase() {
            BridgeTable table = BridgeTable.newTable(EAST, 2, new Random(1));

            assertEquals(EAST, table.getFirstBidder());
            assertEquals(2, table.getVul());
            assertEquals(Phase.BIDDING, table.getPhase());
            assertEquals(EAST, table.currentBidder());
            assertEquals(EAST.ordinal(), table.getAuction().getFirst());
            assertEquals(2, table.getAuction().getVul());

            assertNull(table.getDeclarer());
            assertNull(table.getContract());
            assertNull(table.getCurrentPlayer());
            assertTrue(table.getCurrentTrick().isEmpty());
            assertTrue(table.getTricks().isEmpty());
            assertTrue(table.getPlayedCards().isEmpty());
            assertEquals(0, table.getTricksDeclarer());
            assertEquals(0, table.getTricksDefenders());
            assertEquals(0, table.getResult());
            assertFalse(table.isAuctionEnd());
        }

        @Test
        @DisplayName("раздаёт по 13 различных карт, отсортированных по масти и достоинству")
        void dealsThirteenDistinctSortedCards() {
            BridgeTable table = BridgeTable.newTable(NORTH, 0, new Random(7));
            Set<String> seen = new HashSet<>();

            for (Seat seat : Seat.values()) {
                List<Card> hand = table.getHand(seat);
                assertEquals(13, hand.size());
                for (Card c : hand) assertTrue(seen.add(c.getCost() + "-" + c.getSuit()));
                for (int i = 1; i < hand.size(); i++) {
                    Card previous = hand.get(i - 1);
                    Card current = hand.get(i);
                    assertTrue(previous.getSuit() < current.getSuit()
                            || (previous.getSuit() == current.getSuit()
                                    && previous.getCost() < current.getCost()));
                }
            }
            assertEquals(52, seen.size());
        }

        @Test
        @DisplayName("один и тот же генератор даёт одну и ту же раздачу")
        void sameSeedDealsSameHands() {
            BridgeTable first = BridgeTable.newTable(NORTH, 0, new Random(42));
            BridgeTable second = BridgeTable.newTable(NORTH, 0, new Random(42));

            for (Seat seat : Seat.values()) {
                List<Card> a = first.getHand(seat);
                List<Card> b = second.getHand(seat);
                assertEquals(a.size(), b.size());
                for (int i = 0; i < a.size(); i++) {
                    assertEquals(a.get(i).getSuit(), b.get(i).getSuit());
                    assertEquals(a.get(i).getCost(), b.get(i).getCost());
                }
            }
        }

        @Test
        @DisplayName("вариант без генератора тоже раздаёт полную колоду")
        void withoutRandomDealsFullDeck() {
            BridgeTable table = BridgeTable.newTable(WEST, 3);

            assertEquals(WEST, table.getFirstBidder());
            assertEquals(3, table.getVul());
            for (Seat seat : Seat.values()) assertEquals(13, table.getHand(seat).size());
        }

        @Test
        @DisplayName("отклоняет неверные аргументы")
        void rejectsInvalidArguments() {
            assertThrows(IllegalArgumentException.class, () -> BridgeTable.newTable(null, 0));
            assertThrows(IllegalArgumentException.class, () -> BridgeTable.newTable(NORTH, -1));
            assertThrows(IllegalArgumentException.class, () -> BridgeTable.newTable(NORTH, 4));
            assertThrows(IllegalArgumentException.class, () -> BridgeTable.newTable(NORTH, 0, null));
        }
    }

    @Nested
    @DisplayName("withHands()")
    class WithHandsTests {

        @Test
        @DisplayName("сортирует руки и хранит копии")
        void copiesAndSortsHands() {
            List<Card> north = new ArrayList<>(cards(ranks("S", 0, 13)));
            Collections.reverse(north);

            BridgeTable table = BridgeTable.withHands(NORTH, 0, north,
                    cards(ranks("C", 0, 13)), cards(ranks("D", 0, 13)), cards(ranks("H", 0, 13)));
            north.clear();

            List<Card> hand = table.getHand(NORTH);
            assertEquals(13, hand.size());
            assertEquals(2, hand.get(0).getCost());
            assertEquals(14, hand.get(12).getCost());

            hand.clear();
            assertEquals(13, table.getHand(NORTH).size());
        }

        @Test
        @DisplayName("отклоняет неверные аргументы")
        void rejectsInvalidArguments() {
            List<Card> full = cards(ranks("S", 0, 13));
            List<Card> tooShort = cards(ranks("S", 0, 12));

            assertThrows(IllegalArgumentException.class,
                    () -> BridgeTable.withHands(null, 0, full, full, full, full));
            assertThrows(IllegalArgumentException.class,
                    () -> BridgeTable.withHands(NORTH, 5, full, full, full, full));
            assertThrows(IllegalArgumentException.class,
                    () -> BridgeTable.withHands(NORTH, 0, null, full, full, full));
            assertThrows(IllegalArgumentException.class,
                    () -> BridgeTable.withHands(NORTH, 0, tooShort, full, full, full));
        }

        @Test
        @DisplayName("getSuitLength() считает карты масти")
        void suitLengthCountsCardsOfSuit() {
            BridgeTable table = spadeClubsDeal(NORTH, 0);

            assertEquals(13, table.getSuitLength(NORTH, 3));
            assertEquals(0, table.getSuitLength(NORTH, 0));
            assertEquals(13, table.getSuitLength(SOUTH, 0));
            assertEquals(7, table.getSuitLength(EAST, 1));
            assertEquals(6, table.getSuitLength(EAST, 2));
            assertEquals(0, table.getSuitLength(WEST, 0));
        }
    }

    @Nested
    @DisplayName("Торговля")
    class BiddingTests {

        @Test
        @DisplayName("currentBidder() идёт по кругу и обнуляется в конце торговли")
        void currentBidderFollowsBidOrder() throws Exception {
            BridgeTable table = spadeClubsDeal(SOUTH, 0);

            assertEquals(SOUTH, table.currentBidder());
            bid(table, new BridgePass());
            assertEquals(WEST, table.currentBidder());
            bid(table, new BridgePass());
            assertEquals(NORTH, table.currentBidder());
            bid(table, new BridgePass());
            assertEquals(EAST, table.currentBidder());
            bid(table, new BridgePass());

            assertTrue(table.isAuctionEnd());
            assertNull(table.currentBidder());
        }

        @Test
        @DisplayName("заявка не в свою очередь отклоняется")
        void bidOutOfTurnRejected() {
            BridgeTable table = spadeClubsDeal(NORTH, 0);

            assertThrows(BiddingException.class, () -> table.bid(EAST, new BridgePass()));
        }

        @Test
        @DisplayName("недопустимая заявка отклоняется")
        void invalidBidRejected() {
            BridgeTable table = spadeClubsDeal(NORTH, 0);

            assertThrows(BiddingException.class, () -> table.bid(NORTH, new BridgeDouble()));
            assertThrows(BiddingException.class, () -> table.bid(NORTH, new BridgeRedouble()));
        }

        @Test
        @DisplayName("после конца торговли заявок больше нет")
        void bidAfterAuctionEndThrows() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            passOut(table);

            // очередь заявок пуста, поэтому заявка отклоняется как недопустимая
            assertThrows(BiddingException.class, () -> table.bid(NORTH, new BridgePass()));
        }

        @Test
        @DisplayName("заявка в фазе розыгрыша даёт BiddingEndException")
        void bidAfterFinishAuctionThrows() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            assertTrue(table.finishAuction());

            assertThrows(BiddingEndException.class, () -> table.bid(NORTH, new BridgePass()));
        }

        @Test
        @DisplayName("finishAuction() требует законченной торговли")
        void finishAuctionRequiresFinishedAuction() {
            BridgeTable table = spadeClubsDeal(NORTH, 0);

            assertThrows(IllegalStateException.class, table::finishAuction);
        }

        @Test
        @DisplayName("повторный finishAuction() запрещён")
        void finishAuctionTwiceThrows() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            passOut(table);
            table.finishAuction();

            assertThrows(IllegalStateException.class, table::finishAuction);
        }

        @Test
        @DisplayName("все пасы — раздача без контракта")
        void allPassEndsDealWithoutContract() throws Exception {
            BridgeTable table = spadeClubsDeal(WEST, 3);
            passOut(table);

            assertFalse(table.finishAuction());
            assertEquals(Phase.FINISHED, table.getPhase());
            assertNull(table.getContract());
            assertNull(table.getDeclarer());
            assertNull(table.getCurrentPlayer());
            assertEquals(0, table.getResult());
            assertEquals("All passed", table.getResultString());
        }

        @Test
        @DisplayName("finishAuction() определяет декларанта, контракт и первого ходящего")
        void finishAuctionFindsDeclarerAndLeader() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 1);

            bid(table, new BridgePass());       // NORTH
            bidContract(table, 1, 2);           // EAST 1H
            bid(table, new BridgePass());       // SOUTH
            bid(table, new BridgePass());       // WEST
            bid(table, new BridgePass());       // NORTH

            assertTrue(table.isAuctionEnd());
            assertTrue(table.finishAuction());

            assertEquals(Phase.PLAYING, table.getPhase());
            assertEquals(EAST, table.getDeclarer());
            assertEquals(SOUTH, table.getCurrentPlayer()); // первый ход слева от декларанта
            assertEquals(1, table.getContract().getLevel());
            assertEquals(2, table.getContract().getSuit());
            assertEquals(2, table.trumpSuit());
            assertFalse(table.getContract().getVul());     // EW не в зоне при vul=1
            assertTrue(table.getCurrentTrick().isPresent());
            assertEquals(SOUTH.ordinal(), table.getCurrentTrick().orElseThrow().getFirst());
        }

        @Test
        @DisplayName("контра и реконтра попадают в контракт")
        void doubleAndRedoubleAreRecorded() throws Exception {
            BridgeTable doubled = spadeClubsDeal(NORTH, 0);
            bidContract(doubled, 7, 3);
            bid(doubled, new BridgeDouble());
            passOut(doubled);
            doubled.finishAuction();
            assertEquals(1, doubled.getContract().getDoubleStatus());

            BridgeTable redoubled = spadeClubsDeal(NORTH, 0);
            bidContract(redoubled, 7, 3);
            bid(redoubled, new BridgeDouble());
            bid(redoubled, new BridgeRedouble());
            passOut(redoubled);
            redoubled.finishAuction();
            assertEquals(2, redoubled.getContract().getDoubleStatus());
        }

        @Test
        @DisplayName("trumpSuit() равен -1 для контракта без козыря")
        void trumpSuitIsMinusOneForNotrump() throws Exception {
            BridgeTable table = topCardsDeal(NORTH, 0);
            bidContract(table, 3, 4);
            passOut(table);
            table.finishAuction();

            assertEquals(-1, table.trumpSuit());
        }
    }

    @Nested
    @DisplayName("Розыгрыш")
    class PlayTests {

        @Test
        @DisplayName("ход разрешён только в фазе розыгрыша")
        void playCardRequiresPlayingPhase() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            assertThrows(PlayException.class, () -> table.playCard(EAST, card("2D")));

            passOut(table);
            table.finishAuction();
            assertThrows(PlayException.class, () -> table.playCard(NORTH, card("2S")));
        }

        @Test
        @DisplayName("ход отклоняется для чужого места, null и карты не из руки")
        void playCardRejectsWrongSeatAndCard() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();

            assertThrows(PlayException.class, () -> table.playCard(null, card("2D")));
            assertThrows(PlayException.class, () -> table.playCard(WEST, card("9D")));
            assertThrows(PlayException.class, () -> table.playCard(EAST, null));
            assertThrows(PlayException.class, () -> table.playCard(EAST, card("AS")));
        }

        @Test
        @DisplayName("нужно ходить в масть, козырь бьёт заход, победитель заходит следующим")
        void mustFollowSuitAndWinnerLeadsNext() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();

            assertEquals(EAST, table.getCurrentPlayer());
            table.playCard(EAST, card("2D"));
            assertEquals(SOUTH, table.getCurrentPlayer());

            table.playCard(SOUTH, card("2C")); // SOUTH пуст в бубнах — можно любую
            assertEquals(WEST, table.getCurrentPlayer());

            // у WEST есть бубны, поэтому трефа недопустима
            assertThrows(PlayException.class, () -> table.playCard(WEST, card("AH")));
            table.playCard(WEST, card("9D"));

            assertEquals(NORTH, table.getCurrentPlayer());
            table.playCard(NORTH, card("2S")); // козырь бьёт бубну

            assertEquals(NORTH, table.getCurrentPlayer()); // взятку взял NORTH, он и заходит
            assertEquals(1, table.getTricksDeclarer());
            assertEquals(0, table.getTricksDefenders());
            assertEquals(1, table.getTricks().size());
            assertEquals(4, table.getPlayedCards().size());
            assertEquals(NORTH.ordinal(), table.getCurrentTrick().orElseThrow().getFirst());
            assertNull(table.getCurrentTrick().orElseThrow().getCardByIndex(NORTH.ordinal()));
        }

        @Test
        @DisplayName("текущая взятка заполняется по мере хода")
        void currentTrickTracksPlay() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();

            Trick trick = table.getCurrentTrick().orElseThrow();
            assertEquals(EAST.ordinal(), trick.getFirst());
            assertNull(trick.getCardByIndex(EAST.ordinal()));

            table.playCard(EAST, card("2D"));

            trick = table.getCurrentTrick().orElseThrow();
            assertEquals(2, trick.getCardByIndex(EAST.ordinal()).getCost());
            assertEquals(1, trick.getCardByIndex(EAST.ordinal()).getSuit());
            assertEquals(SOUTH, table.getCurrentPlayer());
        }

        @Test
        @DisplayName("взятки и сыгранные карты доступны только для чтения")
        void tricksAndPlayedCardsAreUnmodifiable() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();
            table.playCard(EAST, card("2D"));

            assertThrows(UnsupportedOperationException.class, () -> table.getTricks().add(null));
            assertThrows(UnsupportedOperationException.class, () -> table.getPlayedCards().add(null));
        }

        @Test
        @DisplayName("фаза PLAYING до последней взятки")
        void phaseStaysPlayingUntilLastTrick() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();

            for (int i = 0; i < 51; i++) {
                playLowestLegal(table);
                assertEquals(Phase.PLAYING, table.getPhase());
            }
            playLowestLegal(table);
            assertEquals(Phase.FINISHED, table.getPhase());
            assertEquals(13, table.getTricks().size());
            assertEquals(52, table.getPlayedCards().size());
        }
    }

    @Nested
    @DisplayName("Полная раздача и результат")
    class ScoredDealTests {

        @Test
        @DisplayName("7S у NORTH: 13 взяток и 1510 очков")
        void declarerTakesAllTricksInSpades() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            bidContract(table, 7, 3);
            passOut(table);
            assertTrue(table.finishAuction());

            assertEquals(NORTH, table.getDeclarer());
            assertEquals(EAST, table.getCurrentPlayer());
            assertEquals(3, table.trumpSuit());

            playOut(table);

            assertEquals(Phase.FINISHED, table.getPhase());
            assertEquals(13, table.getTricksDeclarer());
            assertEquals(0, table.getTricksDefenders());
            assertEquals(1510, table.getResult());
            assertEquals("Contract: 7S by NORTH (non-vul) - 1510", table.getResultString());
        }

        @Test
        @DisplayName("1C у SOUTH с шестью лишними взятками: 190 очков")
        void partScoreWithOvertricksIsScored() throws Exception {
            BridgeTable table = spadeClubsDeal(SOUTH, 0);
            bidContract(table, 1, 0);
            passOut(table);
            assertTrue(table.finishAuction());

            assertEquals(SOUTH, table.getDeclarer());
            assertEquals(WEST, table.getCurrentPlayer());
            assertEquals(0, table.trumpSuit());

            playOut(table);

            assertEquals(13, table.getTricksDeclarer());
            assertEquals(190, table.getResult());
            assertEquals("Contract: 1C by SOUTH (non-vul) - 190", table.getResultString());
        }

        @Test
        @DisplayName("3NT у NORTH без зоны: 520 очков")
        void notrumpContractIsScored() throws Exception {
            BridgeTable table = topCardsDeal(NORTH, 0);
            bidContract(table, 3, 4);
            passOut(table);
            assertTrue(table.finishAuction());

            assertEquals(NORTH, table.getDeclarer());
            assertEquals(-1, table.trumpSuit());

            playOut(table);

            assertEquals(13, table.getTricksDeclarer());
            assertEquals(520, table.getResult());
            assertEquals("Contract: 3NT by NORTH (non-vul) - 520", table.getResultString());
        }

        @Test
        @DisplayName("3NT у NORTH в зоне: 720 очков")
        void vulnerableNotrumpContractIsScored() throws Exception {
            BridgeTable table = topCardsDeal(NORTH, 1);
            bidContract(table, 3, 4);
            passOut(table);
            table.finishAuction();

            assertTrue(table.getContract().getVul());
            playOut(table);

            assertEquals(13, table.getTricksDeclarer());
            assertEquals(720, table.getResult());
            assertEquals("Contract: 3NT by NORTH (vul) - 720", table.getResultString());
        }

        @Test
        @DisplayName("контра и реконтра удваивают стоимость")
        void doubledAndRedoubledContractsAreScored() throws Exception {
            BridgeTable doubled = spadeClubsDeal(NORTH, 0);
            bidContract(doubled, 7, 3);
            bid(doubled, new BridgeDouble());
            passOut(doubled);
            doubled.finishAuction();
            playOut(doubled);
            assertEquals(1770, doubled.getResult());
            assertEquals("Contract: 7S X by NORTH (non-vul) - 1770", doubled.getResultString());

            BridgeTable redoubled = spadeClubsDeal(NORTH, 0);
            bidContract(redoubled, 7, 3);
            bid(redoubled, new BridgeDouble());
            bid(redoubled, new BridgeRedouble());
            passOut(redoubled);
            redoubled.finishAuction();
            playOut(redoubled);
            assertEquals(2240, redoubled.getResult());
            assertEquals("Contract: 7S XX by NORTH (non-vul) - 2240", redoubled.getResultString());
        }

        @Test
        @DisplayName("защитники берут все взятки: 7NT без взяток даёт -650")
        void defendersTakeAllTricksInNotrump() throws Exception {
            BridgeTable table = spadeClubsDeal(EAST, 0);
            bidContract(table, 7, 4);
            passOut(table);
            table.finishAuction();

            assertEquals(EAST, table.getDeclarer());
            assertEquals(SOUTH, table.getCurrentPlayer());

            playOut(table);

            assertEquals(0, table.getTricksDeclarer());
            assertEquals(13, table.getTricksDefenders());
            assertEquals(-650, table.getResult());
            assertEquals("Contract: 7NT by EAST (non-vul) - -650", table.getResultString());
        }

        @Test
        @DisplayName("в процессе игры результат равен нулю")
        void resultIsZeroWhilePlaying() throws Exception {
            BridgeTable table = spadeClubsDeal(NORTH, 0);
            assertEquals("Game in progress (BIDDING)", table.getResultString());

            bidContract(table, 7, 3);
            passOut(table);
            table.finishAuction();
            assertEquals("Game in progress (PLAYING)", table.getResultString());

            table.playCard(EAST, card("2D"));
            assertEquals(0, table.getResult());
            assertEquals("Game in progress (PLAYING)", table.getResultString());
        }
    }
}
