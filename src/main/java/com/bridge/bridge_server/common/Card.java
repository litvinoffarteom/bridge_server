package com.bridge.bridge_server.common;
/**
 * Card
 */
public class Card {
    private final int cost, suit;
    
    public Card(int cost, int suit){
        this.cost = cost;
        this.suit = suit;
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