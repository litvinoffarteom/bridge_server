package com.bridge.bridge_server.ai.hand;

import java.util.List;

import com.bridge.bridge_server.common.Card;

/**
 * Оценка руки для торговли: старшие очки (HCP), распределение, длина мастей и stoppers.
 *
 * <p>Используется обеими системами (SAYC и Precision) и обоими уровнями сложности.
 */
public final class HandEvaluation {

    private final List<Card> cards;
    private final int hcp;
    private final int[] length = new int[4];
    private final int[] topHonors = new int[4];
    private final int[] suitHcp = new int[4];
    private final int honorCount;

    private HandEvaluation(List<Card> hand) {
        this.cards = List.copyOf(hand);
        int totalHcp = 0;
        int honors = 0;
        for (Card card : cards) {
            int suit = card.getSuit();
            int cost = card.getCost();
            length[suit]++;
            if (cost >= 11) {
                int points = cost - 10;
                suitHcp[suit] += points;
                totalHcp += points;
                honors++;
            }
            if (cost == 14) topHonors[suit]++;
            else if (cost == 13 && length[suit] >= 2) topHonors[suit]++;
            else if (cost == 12 && length[suit] >= 3) topHonors[suit]++;
        }
        this.hcp = totalHcp;
        this.honorCount = honors;
    }

    public static HandEvaluation of(List<Card> hand) {
        return new HandEvaluation(hand);
    }

    /** Старшие очки: A=4, K=3, Q=2, J=1. */
    public int hcp() {
        return hcp;
    }

    /** Длина масти (0=C, 1=D, 2=H, 3=S; 4 = бескозырка, всегда 0). */
    public int length(int suit) {
        return suit >= 0 && suit < 4 ? length[suit] : 0;
    }

    /** Старшие очки в масти. */
    public int suitHcp(int suit) {
        return suit >= 0 && suit < 4 ? suitHcp[suit] : 0;
    }

    /** Количество тузов, королей и дам. */
    public int honorCount() {
        return honorCount;
    }

    /** Количество фигур (A, K, Q, J) в масти — «топ-4 фигуры». */
    public int highHonors(int suit) {
        if (suit < 0 || suit >= 4) return 0;
        int count = 0;
        for (Card card : cardsOfSuit(suit)) {
            if (card.getCost() >= 11) count++;
        }
        return count;
    }

    /** Контроли: туз = 2, король = 1. */
    public int controls() {
        int count = 0;
        for (Card card : cards) {
            if (card.getCost() == 14) count += 2;
            else if (card.getCost() == 13) count += 1;
        }
        return count;
    }

    /** Есть ли в масти надёжная остановка для бескозырки (A, KQ, QJx, KJx). */
    public boolean hasStopper(int suit) {
        if (topHonors[suit] > 0) return true;
        boolean hasQueen = false;
        boolean hasJack = false;
        for (Card card : cardsOfSuit(suit)) {
            if (card.getCost() == 12) hasQueen = true;
            if (card.getCost() == 11) hasJack = true;
        }
        return hasQueen && hasJack && length[suit] >= 3;
    }

    /** Есть ли остановки во всех четырёх мастях. */
    public boolean hasAllStoppers() {
        for (int suit = 0; suit < 4; suit++) {
            if (!hasStopper(suit)) return false;
        }
        return true;
    }

    /** Самая длинная масть (при равенстве — старшая: S > H > D > C). */
    public int longestSuit() {
        int best = 0;
        for (int suit = 1; suit < 4; suit++) {
            if (length[suit] > length[best]) best = suit;
        }
        return best;
    }

    /** Вторая по длине масть (не совпадает с {@link #longestSuit()}). */
    public int secondLongestSuit() {
        int longest = longestSuit();
        int best = -1;
        for (int suit = 0; suit < 4; suit++) {
            if (suit == longest) continue;
            if (best < 0 || length[suit] > length[best]
                    || (length[suit] == length[best] && suit > best)) {
                best = suit;
            }
        }
        return best;
    }

    /** Длина двух самых длинных мастей. */
    public int twoLongestLength() {
        int longest = longestSuit();
        int second = secondLongestSuit();
        return length[longest] + (second >= 0 ? length[second] : 0);
    }

    /** Количество мастей длиной не менее {@code minLength}. */
    public int suitsOfAtLeast(int minLength) {
        int count = 0;
        for (int suit = 0; suit < 4; suit++) {
            if (length[suit] >= minLength) count++;
        }
        return count;
    }

    /** Количество синглетонов и ренонов (короткостей). */
    public int shortnessCount() {
        int count = 0;
        for (int suit = 0; suit < 4; suit++) {
            if (length[suit] <= 1) count++;
        }
        return count;
    }

    /** Есть ли хотя бы один синглетон. */
    public boolean hasSingleton() {
        for (int suit = 0; suit < 4; suit++) {
            if (length[suit] == 1) return true;
        }
        return false;
    }

    /** Есть ли ренон (пустая масть). */
    public boolean hasVoid() {
        for (int suit = 0; suit < 4; suit++) {
            if (length[suit] == 0) return true;
        }
        return false;
    }

    /** Очки распределения для оценки контракта с козырем. */
    public int distributionPoints() {
        int points = 0;
        for (int suit = 0; suit < 4; suit++) {
            points += switch (length[suit]) {
                case 0 -> 3;
                case 1 -> 2;
                case 2 -> 1;
                default -> 0;
            };
        }
        return points;
    }

    /** Приближённое число взяток на руке при указанном козыре (-1 = бескозырка). */
    public int estimatedTricks(int trump) {
        int tricks = 0;
        for (int suit = 0; suit < 4; suit++) {
            int len = length[suit];
            if (len == 0) continue;
            int suitTricks = 0;
            int highest = 0;
            for (Card card : cardsOfSuit(suit)) {
                highest = Math.max(highest, card.getCost());
            }
            if (highest == 14) suitTricks++;
            if (len >= 2 && contains(suit, 13)) suitTricks++;
            if (len >= 3 && contains(suit, 12)) suitTricks++;
            if (len >= 4 && contains(suit, 11)) suitTricks++;
            if (trump >= 0 && suit == trump) {
                suitTricks += Math.max(0, len - 3);
                if (contains(suit, 10) && len >= 3) suitTricks++;
            } else {
                suitTricks += Math.max(0, len - 4);
            }
            tricks += suitTricks;
        }
        return tricks;
    }

    private boolean contains(int suit, int cost) {
        for (Card card : cardsOfSuit(suit)) {
            if (card.getCost() == cost) return true;
        }
        return false;
    }

    private List<Card> cardsOfSuit(int suit) {
        return cards.stream().filter(c -> c.getSuit() == suit).toList();
    }
}
