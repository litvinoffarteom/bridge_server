package com.bridge.bridge_server.common;

import static java.lang.Integer.max;

import com.bridge.bridge_server.exception.DoubleValueException;
import com.bridge.bridge_server.exception.TrickCountException;

public class Contract {
    /**
     * Уровень контракта (1-7)
     */
    private final int level;
    /**
     * 0 - Clubs, 1 - Diamonds, 2 - Hearts, 3 - Spades, 4 - No Trump
     */
    private final int suit; 
    /**
     * 0 - не doubled, 1 - doubled, 2 - redoubled
     */
    private final int doubleStatus;
    /**
     * 0 - не уязвим, 1 - уязвим
     */
    private final Boolean vul;

    /**
     * Конструктор контракта
     * @param level уровень контракта
     * @param suit масть контракта
     * @param doubleStatus статус контры
     * @param vul уязвимость
     */
    private Contract(int level, int suit, int doubleStatus, Boolean vul) {
        this.level = level;
        this.suit = suit;
        this.doubleStatus = doubleStatus;
        this.vul = vul;
    }


    /**
     * Создать контракт
     * @param level уровень контракта
     * @param suit масть контракта
     * @param doubleStatus статус контры
     * @param vul уязвимость
     * @return новый контракт
     */
    public static Contract Contract_of(int level, int suit, int doubleStatus, Boolean vul) {
        if(level < 1 || level > 7) throw new IllegalArgumentException("level must be in [1, 7]");
        if(suit < 0 || suit > 4) throw new IllegalArgumentException("suit must be in [0, 4]");
        if(doubleStatus < 0 || doubleStatus > 2) throw new IllegalArgumentException("doubleStatus must be in [0, 2]");
        return new Contract(level, suit, doubleStatus, vul);
    }

    /**
     * Посчитать стоимость контракта
     * 
     * @param tricks количество взятых взяток
     * @return итоговая стоимость после игры
     * @throws DoubleValueException значение контры не равно 0, 1, 2
     * @throws TrickCountException  неправильное количество взяток
     */
    public int processCost(int tricks) throws TrickCountException, DoubleValueException {
        if (this.doubleStatus != 0 && this.doubleStatus != 1 && this.doubleStatus != 2)
            throw new DoubleValueException();
        if (tricks > 13 || tricks < 0)
            throw new TrickCountException();

        // undertricks

        if (tricks < 6 + this.level) {
            int undertricks = 6 + this.level - tricks;
            if (this.vul) {
                return switch (this.doubleStatus) {
                    case 0 -> -100 * undertricks;
                    case 1 -> -(200 + 300 * (undertricks - 1));
                    default -> -(400 + 600 * (undertricks - 1));
                };
            } else {
                return switch (this.doubleStatus) {
                    case 0 -> -50 * undertricks;
                    case 1 ->
                        -(100
                                + 200 * (undertricks - 1)
                                + 100 * max(0, undertricks - 3));
                    default ->
                        -(200
                                + 400 * (undertricks - 1)
                                + 200 * max(0, undertricks - 3));
                };
            }
        }

        // exact

        int cost_of_suit = switch (this.suit) {
            case 0, 1 -> 20;
            default -> 30;
        };

        int cost = cost_of_suit * this.level + (this.suit == 4 ? 10 : 0);

        if (this.doubleStatus == 1)
            cost *= 2;
        if (this.doubleStatus == 2)
            cost *= 4;

        if (this.level == 6)
            cost += (this.vul ? 750 : 500);
        else if (this.level == 7)
            cost += (this.vul ? 1500 : 1000);
        
        if (cost >= 100)
            cost += (this.vul ? 500 : 300);
        else
            cost += 50;

        if (this.doubleStatus == 1)
            cost += 50;
        if (this.doubleStatus == 2)
            cost += 100;

        // overtricks

        if (tricks > 6 + this.level)
            cost += (this.doubleStatus == 0 ? cost_of_suit : this.doubleStatus * (this.vul ? 200 : 100))
                    * (tricks - 6 - this.level);
        return cost;

    }

    public int getLevel() {
        return level;
    }

    public int getSuit() {
        return suit;
    }

    public int getDoubleStatus() {
        return doubleStatus;
    }

    public Boolean getVul() {
        return vul;
    }
}
