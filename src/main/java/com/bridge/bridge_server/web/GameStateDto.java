package com.bridge.bridge_server.web;

import java.util.List;
import java.util.Map;

/**
 * Состояние стола, которое отдаётся клиенту.
 *
 * <p>Один и тот же набор полей используется и для лобби (когда раздача ещё не начата),
 * и для самой игры.
 */
public record GameStateDto(
        String roomId,
        String roomName,
        String hostId,
        long version,
        int dealNumber,
        String phase,
        String botDifficulty,
        String biddingSystem,
        String vulnerability,
        String dealer,
        String mySeat,
        List<SeatInfo> seats,
        List<HandCard> hand,
        DummyInfo dummy,
        AuctionInfo auction,
        TrickInfo trick,
        TrickInfo lastTrick,
        PlayInfo play,
        String result,
        List<String> log,
        Actions actions) {

    /** Краткая информация о месте за столом */
    public record SeatInfo(
            String seat,
            String name,
            boolean human,
            boolean bot,
            boolean me,
            boolean current,
            boolean declarer,
            boolean dummy,
            int tricks,
            int cardsLeft) {
    }

    /** Карта в руке игрока. legal — можно ли сыграть её прямо сейчас */
    public record HandCard(int cost, int suit, String rank, String label, boolean legal) {
    }

    /** Открытая рука болвана */
    public record DummyInfo(String seat, List<HandCard> cards) {
    }

    /** Торговля */
    public record AuctionInfo(List<AuctionEntry> entries, int currentIndex, List<BidOption> options) {
    }

    /** Одна заявка в торговле */
    public record AuctionEntry(int index, String seat, String label, String type) {
    }

    /** Кнопка торговли: допустимая или нет */
    public record BidOption(String label, String type, Integer level, Integer suit, boolean legal) {
    }

    /** Взятка */
    public record TrickInfo(String leader, String winner, List<TrickCard> cards) {
    }

    /** Карта во взятке */
    public record TrickCard(String seat, HandCard card, boolean winner) {
    }

    /** Ход розыгрыша */
    public record PlayInfo(
            String contract,
            String declarer,
            String trump,
            int declarerTricks,
            int defenderTricks,
            int tricksPlayed,
            int tricksRemaining) {
    }

    /** Что игрок может сделать сейчас */
    public record Actions(boolean canStart, boolean canNextDeal, boolean canBid, boolean canPlay, boolean host) {
    }

    /** Информация о комнате для лобби */
    public record RoomSummary(String roomId, String name, int humans, int bots, boolean full, boolean started) {
    }

    /** Свободные места в комнате */
    public record RoomView(String roomId, String name, String hostId, List<SeatInfo> seats, Map<String, Integer> seatsOccupied) {
    }
}
