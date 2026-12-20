package com.bridge.bridge_server.common.bid;

public class BidContract extends Bid implements Comparable<BidContract> {
    private final int level, suit;

    public BidContract(int level, int suit) {
        this.level = level;
        this.suit = suit;
    }

    @Override
    public int compareTo(BidContract other) {
        return this.level * 5 + this.suit - this.level * 5 - this.suit;
    }

    public Boolean isValid() {
        return this.level >= 0
                && this.level <= 4
                && this.suit >= 0
                && this.suit <= 3;
    }

    public int getLevel() {
        return level;
    }
    public int getSuit() {
        return suit;
    }
}
