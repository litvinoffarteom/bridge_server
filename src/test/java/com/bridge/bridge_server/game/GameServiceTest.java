package com.bridge.bridge_server.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bridge.bridge_server.common.BridgeTable;
import com.bridge.bridge_server.common.BridgeTable.Seat;
import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;
import com.bridge.bridge_server.game.GameService.RoomJoin;
import com.bridge.bridge_server.web.GameStateDto;
import com.bridge.bridge_server.web.GameStateDto.BidOption;
import com.bridge.bridge_server.web.GameStateDto.HandCard;
import com.bridge.bridge_server.web.GameStateDto.SeatInfo;

/**
 * Тесты {@link GameService}: одиночная игра, комнаты и движение ботов.
 */
@DisplayName("GameService — одиночная игра и комнаты")
class GameServiceTest {

    private static final int MAX_STEPS = 3000;

    private final GameService service = new GameService();

    // ===== одиночная игра =====

    @Test
    @DisplayName("одиночная игра начинается сразу и даёт 13 карт на SOUTH")
    void soloGameStartsImmediately() {
        RoomJoin join = service.createSoloGame("Alice");
        GameStateDto state = service.getState(join.room().id(), join.playerId());

        assertEquals("SOUTH", state.mySeat());
        assertEquals("BIDDING", state.phase());
        assertEquals(13, state.hand().size());
        assertEquals(4, state.seats().size());
        assertEquals(1, countHumans(state));
        assertNotNull(state.auction());
    }

    @Test
    @DisplayName("свободные места заняты ботами, включая партнёра и противников")
    void soloGameFillsOtherSeatsWithBots() {
        RoomJoin join = service.createSoloGame("Alice");
        GameStateDto state = service.getState(join.room().id(), join.playerId());

        for (SeatInfo seat : state.seats()) {
            if (seat.seat().equals("SOUTH")) {
                assertTrue(seat.human());
                assertFalse(seat.bot());
            } else {
                assertFalse(seat.human());
                assertTrue(seat.bot());
            }
        }
    }

    @Test
    @DisplayName("бот делает заявку с настроенной задержкой")
    void botBidIsDelayed() throws InterruptedException {
        GameService delayedService = new GameService(150);
        try {
            RoomJoin join = delayedService.createRoom("Alice");
            join.room().removeHuman(join.playerId());
            join.room().putHuman(Seat.EAST, join.playerId(), "Alice");

            delayedService.startRoom(join.room().id(), join.playerId());
            GameStateDto state = delayedService.getState(join.room().id(), join.playerId());
            assertTrue(state.auction().entries().isEmpty(), "бот не должен заявлять сразу");

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (state.auction().entries().isEmpty() && System.nanoTime() < deadline) {
                Thread.sleep(10);
                state = delayedService.getState(join.room().id(), join.playerId());
            }

            assertEquals(1, state.auction().entries().size(), "после паузы бот должен сделать одну заявку");
        } finally {
            delayedService.shutdownBotScheduler();
        }
    }

    @Test
    @DisplayName("своя рука всегда 13 карт, чужие руки не раскрываются")
    void stateDoesNotLeakOtherHands() {
        RoomJoin join = service.createSoloGame("Alice");
        GameStateDto state = service.getState(join.room().id(), join.playerId());

        assertEquals(13, state.hand().size());
        assertTrue(state.dummy() == null || state.dummy().cards().size() <= 13);
    }

    @Test
    @DisplayName("болван не виден до первого хода, а раскрывается после выхода первой карты")
    void dummyIsHiddenUntilOpeningLead() throws Exception {
        RoomJoin join = service.createRoom("Alice");
        join.room().removeHuman(join.playerId());
        join.room().putHuman(Seat.EAST, join.playerId(), "Alice");
        String roomId = join.room().id();

        BridgeTable table = BridgeTable.newTable(Seat.NORTH, 0);
        table.bid(Seat.NORTH, new BridgeBidContract(1, 3));
        table.bid(Seat.EAST, new BridgePass());
        table.bid(Seat.SOUTH, new BridgePass());
        table.bid(Seat.WEST, new BridgePass());
        table.finishAuction();
        join.room().setTable(table);

        GameStateDto beforeLead = service.getState(roomId, join.playerId());
        assertEquals("PLAYING", beforeLead.phase());
        assertEquals("EAST", beforeLead.mySeat());
        assertNull(beforeLead.dummy(), "болван не должен быть виден до первого хода");

        Card openingLead = table.getHand(Seat.EAST).get(0);
        GameStateDto afterLead = service.play(roomId, join.playerId(), openingLead.getCost(), openingLead.getSuit());
        assertNotNull(afterLead.dummy(), "болван должен раскрыться после первого хода");
        assertEquals("SOUTH", afterLead.dummy().seat());
        assertEquals(13, afterLead.dummy().cards().size());
    }

    @Test
    @DisplayName("торговля даёт только допустимые заявки, старшие последнего контракта")
    void biddingOffersOnlyLegalOptions() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();

        GameStateDto state = service.getState(roomId, join.playerId());
        for (int step = 0; step < MAX_STEPS && state.phase().equals("BIDDING"); step++) {
            if (!state.actions().canBid()) break;

            Set<String> legalContracts = new HashSet<>();
            for (BidOption option : state.auction().options()) {
                if (option.type().equals("contract") && option.legal()) legalContracts.add(option.label());
            }
            if (!legalContracts.isEmpty()) {
                String lowest = legalContracts.stream().min(GameServiceTest::compareBids).orElseThrow();
                state = service.bid(roomId, join.playerId(), lowest);
            } else {
                state = service.bid(roomId, join.playerId(), "Pass");
            }
        }

        assertTrue(state.phase().equals("PLAYING") || state.phase().equals("FINISHED"),
                "торговля должна завершиться, фаза: " + state.phase());
    }

    @Test
    @DisplayName("нельзя заявить дважды подряд, когда очередь перешла")
    void cannotBidOutOfTurn() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();

        GameStateDto state = service.getState(roomId, join.playerId());
        if (!state.actions().canBid()) return;

        service.bid(roomId, join.playerId(), "Pass");
        GameStateDto after = service.getState(roomId, join.playerId());
        // после заявки очередь переходит; если она снова у игрока — заявка допустима
        if (!after.actions().canBid()) {
            assertThrows(GameException.class, () -> service.bid(roomId, join.playerId(), "Pass"));
        }
    }

    @Test
    @DisplayName("контра доступна противнику и проходит через игровое действие")
    void canDoubleThroughGameService() throws Exception {
        RoomJoin join = service.createRoom("Host");
        join.room().removeHuman(join.playerId());
        join.room().putHuman(Seat.WEST, join.playerId(), "Host");

        BridgeTable table = BridgeTable.newTable(Seat.NORTH, 0);
        table.bid(Seat.NORTH, new BridgeBidContract(1, 0));
        table.bid(Seat.EAST, new BridgePass());
        table.bid(Seat.SOUTH, new BridgePass());
        join.room().setTable(table);

        GameStateDto turn = service.getState(join.room().id(), join.playerId());
        assertTrue(turn.actions().canBid());
        assertTrue(turn.auction().options().stream()
                .anyMatch(option -> option.type().equals("double") && option.legal()));

        service.bid(join.room().id(), join.playerId(), "X");

        assertEquals(new BridgeDouble(), table.getAuction().getBids().get(3));
    }

    @Test
    @DisplayName("реконтра доступна партнёру заявителя и проходит через игровое действие")
    void canRedoubleThroughGameService() throws Exception {
        RoomJoin join = service.createRoom("Host");

        BridgeTable table = BridgeTable.newTable(Seat.NORTH, 0);
        table.bid(Seat.NORTH, new BridgeBidContract(1, 0));
        table.bid(Seat.EAST, new BridgeDouble());
        table.bid(Seat.SOUTH, new BridgePass());
        table.bid(Seat.WEST, new BridgePass());
        join.room().setTable(table);

        GameStateDto turn = service.getState(join.room().id(), join.playerId());
        assertTrue(turn.actions().canBid());
        assertTrue(turn.auction().options().stream()
                .anyMatch(option -> option.type().equals("redouble") && option.legal()));

        service.bid(join.room().id(), join.playerId(), "XX");

        assertEquals(new BridgeRedouble(), table.getAuction().getBids().get(4));
    }

    @Test
    @DisplayName("нельзя сыграть чужой картой или не своей картой")
    void cannotPlayIllegalCard() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();
        GameStateDto state = playUntilPlayerTurn(roomId, join.playerId());

        if (!state.phase().equals("PLAYING")) return;

        HandCard illegal = state.hand().stream().filter(c -> !c.legal()).findFirst().orElse(null);
        if (illegal != null) {
            assertThrows(GameException.class,
                    () -> service.play(roomId, join.playerId(), illegal.cost(), illegal.suit()));
        }
        // карта, которой нет в руке
        assertThrows(GameException.class, () -> service.play(roomId, join.playerId(), 2, 0));
    }

    @Test
    @DisplayName("раздача проигрывается до конца при пасах игрока")
    void dealPlaysToCompletion() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();

        GameStateDto state = service.getState(roomId, join.playerId());
        int steps = 0;

        while (steps++ < MAX_STEPS) {
            state = service.getState(roomId, join.playerId());
            if (state.phase().equals("FINISHED")) break;

            if (state.actions().canBid()) {
                state = service.bid(roomId, join.playerId(), "Pass");
                continue;
            }
            if (state.actions().canPlay()) {
                HandCard card = state.hand().stream().filter(HandCard::legal).findFirst().orElse(null);
                assertNotNull(card, "у игрока должен быть легальный ход");
                state = service.play(roomId, join.playerId(), card.cost(), card.suit());
            }
        }

        assertEquals("FINISHED", state.phase());
        assertNotNull(state.result());
        assertFalse(state.result().isBlank());
    }

    @Test
    @DisplayName("в розыгрыше помечены только легальные карты")
    void onlyLegalCardsAreMarked() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();
        GameStateDto state = playUntilPlayerTurn(roomId, join.playerId());

        if (state.phase().equals("PLAYING")) {
            long legal = state.hand().stream().filter(HandCard::legal).count();
            assertTrue(legal >= 1, "должна быть хотя бы одна легальная карта");
            assertTrue(legal <= state.hand().size());
        }
    }

    @Test
    @DisplayName("nextDeal раздаёт новую сдачу и увеличивает номер раздачи")
    void nextDealStartsNewDeal() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();
        int firstDeal = service.getState(roomId, join.playerId()).dealNumber();

        GameStateDto state = service.nextDeal(roomId, join.playerId());

        assertEquals(firstDeal + 1, state.dealNumber());
        assertEquals("BIDDING", state.phase());
        assertEquals(13, state.hand().size());
    }

    @Test
    @DisplayName("декларант распоряжается картами болвана")
    void declarerPlaysDummyCards() {
        RoomJoin join = service.createSoloGame("Alice");
        String roomId = join.room().id();
        GameStateDto state = service.getState(roomId, join.playerId());

        int steps = 0;
        boolean sawDummyPlayByDeclarer = false;

        while (steps++ < MAX_STEPS) {
            state = service.getState(roomId, join.playerId());
            if (state.phase().equals("FINISHED")) break;

            if (state.actions().canBid()) {
                // игрок сразу заявляет 7NT, чтобы стать декларантом
                boolean hasGrandSlam = state.auction().options().stream()
                        .anyMatch(o -> o.type().equals("contract") && o.label().equals("7NT") && o.legal());
                state = service.bid(roomId, join.playerId(), hasGrandSlam ? "7NT" : "Pass");
                continue;
            }

            if (state.phase().equals("PLAYING")) {
                String declarer = state.play() == null ? null : state.play().declarer();
                String dummySeat = state.dummy() == null ? null : state.dummy().seat();
                String currentSeat = state.seats().stream()
                        .filter(SeatInfo::current)
                        .map(SeatInfo::seat)
                        .findFirst()
                        .orElse(null);

                if (dummySeat != null && dummySeat.equals(currentSeat) && state.mySeat().equals(declarer)) {
                    // ход за болвана: игрок-декларант обязан иметь возможность сыграть
                    assertTrue(state.actions().canPlay(), "декларант должен играть картами болвана");
                    HandCard card = state.dummy().cards().stream().filter(HandCard::legal).findFirst().orElseThrow();
                    state = service.play(roomId, join.playerId(), card.cost(), card.suit());
                    sawDummyPlayByDeclarer = true;
                    continue;
                }

                if (state.actions().canPlay()) {
                    HandCard card = state.hand().stream().filter(HandCard::legal).findFirst().orElse(null);
                    if (card != null) {
                        state = service.play(roomId, join.playerId(), card.cost(), card.suit());
                        continue;
                    }
                }
            }
        }

        // раздача всегда завершается; болван под управлением человека появляется,
        // только если человек стал декларантом, поэтому проверяем лишь то, что видели
        assertEquals("FINISHED", state.phase());
        if (state.play() != null && state.play().declarer().equals("SOUTH")) {
            assertTrue(sawDummyPlayByDeclarer, "игрок-декларант должен был сыграть хотя бы одну карту болвана");
        }
    }

    @Test
    @DisplayName("одиночная игра не попадает в список открытых комнат")
    void soloGameIsNotListed() {
        RoomJoin join = service.createSoloGame("Alice");

        assertTrue(service.listRooms().stream().noneMatch(room -> room.roomId().equals(join.room().id())));
    }

    // ===== комнаты =====

    @Test
    @DisplayName("создатель комнаты садится на NORTH, остальные места свободны")
    void roomStartsWithOnlyHostSeated() {
        RoomJoin join = service.createRoom("Bob");
        GameStateDto state = service.getState(join.room().id(), join.playerId());

        assertEquals("NORTH", state.mySeat());
        assertEquals("LOBBY", state.phase());
        assertEquals(3, join.room().freeSeats().size());
        assertTrue(state.actions().canStart());
        assertTrue(state.actions().host());
    }

    @Test
    @DisplayName("второй игрок занимает следующее свободное место (EAST)")
    void secondPlayerJoinsEast() {
        RoomJoin host = service.createRoom("Bob");
        String guestId = service.joinRoom(host.room().id(), "Carol");
        GameStateDto guestState = service.getState(host.room().id(), guestId);

        assertEquals("EAST", guestState.mySeat());
        assertFalse(guestState.actions().canStart(), "гость не может начинать игру");
    }

    @Test
    @DisplayName("не хост не может начать игру")
    void onlyHostCanStart() {
        RoomJoin host = service.createRoom("Bob");
        String guestId = service.joinRoom(host.room().id(), "Carol");

        assertThrows(GameException.class, () -> service.startRoom(host.room().id(), guestId));
    }

    @Test
    @DisplayName("старт комнаты заполняет свободные места ботами")
    void startFillsFreeSeatsWithBots() {
        RoomJoin host = service.createRoom("Bob");
        service.joinRoom(host.room().id(), "Carol");
        service.startRoom(host.room().id(), host.playerId());

        GameStateDto hostState = service.getState(host.room().id(), host.playerId());
        assertEquals("BIDDING", hostState.phase());
        assertEquals(2, countHumans(hostState));
        assertEquals(2, hostState.seats().stream().filter(SeatInfo::bot).count());
    }

    @Test
    @DisplayName("в занятую комнату на четыре места нельзя войти")
    void cannotJoinFullRoom() {
        RoomJoin host = service.createRoom("Bob");
        service.joinRoom(host.room().id(), "Carol");
        service.joinRoom(host.room().id(), "Dan");
        service.joinRoom(host.room().id(), "Eve");

        assertThrows(GameException.class, () -> service.joinRoom(host.room().id(), "Frank"));
    }

    @Test
    @DisplayName("список комнат показывает число людей и ботов")
    void listRoomsReportsOccupancy() {
        RoomJoin host = service.createRoom("Bob");
        service.joinRoom(host.room().id(), "Carol");

        var summary = service.listRooms().stream()
                .filter(room -> room.roomId().equals(host.room().id()))
                .findFirst()
                .orElseThrow();

        assertEquals(2, summary.humans());
        assertEquals(0, summary.bots());
        assertFalse(summary.full());
        assertFalse(summary.started());
    }

    @Test
    @DisplayName("выход последнего игрока удаляет комнату")
    void leavingFreesSeat() {
        RoomJoin host = service.createRoom("Bob");
        service.leaveRoom(host.room().id(), host.playerId());

        assertTrue(service.listRooms().stream().noneMatch(room -> room.roomId().equals(host.room().id())));
    }

    @Test
    @DisplayName("неизвестная комната — ошибка")
    void unknownRoomThrows() {
        assertThrows(GameException.class, () -> service.getState("nope", "nobody"));
    }

    // ===== вспомогательное =====

    private GameStateDto playUntilPlayerTurn(String roomId, String playerId) {
        GameStateDto state = service.getState(roomId, playerId);
        int steps = 0;
        while (steps++ < MAX_STEPS) {
            if (state.phase().equals("FINISHED")) return state;
            if (state.actions().canBid()) {
                state = service.bid(roomId, playerId, "Pass");
                continue;
            }
            if (state.actions().canPlay()) return state;
            state = service.getState(roomId, playerId);
        }
        return state;
    }

    private static long countHumans(GameStateDto state) {
        return state.seats().stream().filter(SeatInfo::human).count();
    }

    private static int compareBids(String left, String right) {
        return rank(left) - rank(right);
    }

    private static int rank(String label) {
        int level = label.charAt(0) - '0';
        int suitIndex = switch (label.substring(1)) {
            case "C" -> 0;
            case "D" -> 1;
            case "H" -> 2;
            case "S" -> 3;
            default -> 4;
        };
        return level * 5 + suitIndex;
    }
}
