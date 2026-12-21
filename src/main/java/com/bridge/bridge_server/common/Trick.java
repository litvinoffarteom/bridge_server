package com.bridge.bridge_server.common;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

public class Trick {
    private final int first;
    private int current;
    private final Card[] cards = new Card[] { null, null, null, null };

    public Trick(int first) {
        this.first = first;
        this.current = first;
    }

    /**
     * Определяет победителя взятки
     * 
     * @param trump козырь
     * @return -1, если ошибка, в ином случае место(0, 1, 2, 3)
     */
    public int getWinner(int trump) {
        if (Arrays.stream(this.cards).anyMatch(Objects::isNull))
            return -1;

        Optional<Integer> trumpIndex = IntStream.range(0, 4)
                .filter(i -> cards[i].getSuit() == trump)
                .boxed()
                .max(Comparator.comparingInt(i -> cards[i].getCost()));

        if (trumpIndex.isPresent())
            return trumpIndex.get();

        int firstSuit = cards[first].getSuit();

        return IntStream.range(0, 4)
                .filter(i -> cards[i].getSuit() == firstSuit)
                .boxed()
                .max(Comparator.comparingInt(i -> cards[i].getCost()))
                .orElse(-1);
    }

    /**
     * Положить карту
     * 
     * @param card карта
     * @return true, если получилось добавить карту, в ином случае first
     */
    public boolean putCard(Card card) {
        if (!Arrays.stream(this.cards).anyMatch(Objects::isNull))
            return false;
        this.cards[this.current] = card;
        this.current = (this.current + 1) % 4;
        return true;
    }

    public int getFirst() {
        return first;
    }

    public int getCurrent() {
        return current;
    }

    public Card[] getCards() {
        return cards;
    }
    public Card getCardByIndex(int index) {
        return cards[index];
    }
}
