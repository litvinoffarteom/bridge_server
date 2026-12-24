package com.bridge.bridge_server.common;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

public class Trick {
    /**
     * Индекс первого ходящего во взятке
     * 0 - NORTH
     * 1 - EAST
     * 2 - SOUTH
     * 3 - WEST
     */
    private final int first;
    /**
     * Индекс текущего ходящего во взятке
     * 0 - NORTH
     * 1 - EAST
     * 2 - SOUTH
     * 3 - WEST
     */
    private int current;
    /**
     * Карты на столе {NORTH, EAST, SOUTH, WEST}
     */
    private final Card[] cards = new Card[] { null, null, null, null };

    private Trick(int first) {
        this.first = first;
        this.current = first;
    }

    /**
     * Создать взятку
     * @param first индекс первого ходящего
     * @return новая взятка
     */
    public static Trick Trick_of(int first){
        if(first < 0 || first > 3) throw new IllegalArgumentException("first must be in [0, 3]");
        return new Trick(first);
    }

    /**
     * Определяет победителя взятки
     * 
     * @param trump козырь
     * @return -1, если ошибка, в ином случае место(0, 1, 2, 3)
     */
    public int getWinner(int trump) {
        // нельзя определять победителя, если кто-то ещё не положил карту(в массиве на этом месте null)
        if (Arrays.stream(this.cards).anyMatch(Objects::isNull))
            return -1;
        // чтобы не создавать словарь или что-то похожее на него,
        // создается поток с 0, 1, 2, 3, который позже фильтруется, чтобы выбрать индексы козырей
        // позже происходит выделение индекса максимального элемента с помощью оставшихся индексов
        Optional<Integer> trumpIndex = IntStream.range(0, 4)
                .filter(i -> cards[i].getSuit() == trump)
                .boxed()
                .max(Comparator.comparingInt(i -> cards[i].getCost()));

        // Optional нужен для этого
        if (trumpIndex.isPresent())
            return trumpIndex.get();

        // масть точно будет, так как null уже проверены в прошлом
        int firstSuit = cards[first].getSuit();
        
        // происходит то же, что с козырями, но масть не козырная, а первая во взятке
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
        // нельзя походить, если все карты уже есть
        if (!Arrays.stream(this.cards).anyMatch(Objects::isNull))
            return false;
        
        this.cards[this.current] = card;
        // простейший способ сделать так: 0 1 2 3 0 1 2 3 ...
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
