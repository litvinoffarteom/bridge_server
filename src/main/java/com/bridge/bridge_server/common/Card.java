package com.bridge.bridge_server.common;
/**
 * Card
 */
public class Card {
    private final int cost, suit;
    
    private Card(int cost, int suit){
        this.cost = cost;
        this.suit = suit;
    }
    public static Card Card_of(int cost, int suit){
        if(cost < 2 || cost > 14) throw new IllegalArgumentException("cost must be in [2, 14]");
        if(suit < 0 || suit > 3) throw new IllegalArgumentException("suit must be in [0, 3]");
        return new Card(cost, suit);
    }
    @Override
    public String toString(){
        return String.valueOf(this.cost) + switch(this.suit){
            case 0 -> "C";
            case 1 -> "D";
            case 2 -> "H";
            case 3 -> "S";
            default -> "?";
        };
    }
    public int getCost() {
        return cost;
    }
    public int getSuit() {
        return suit;
    }
}