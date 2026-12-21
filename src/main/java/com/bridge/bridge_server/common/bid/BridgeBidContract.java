package com.bridge.bridge_server.common.bid;

public class BridgeBidContract extends BridgeBid implements Comparable<BridgeBidContract> {
    private final int level, suit;

    public BridgeBidContract(int level, int suit) {
        this.level = level;
        this.suit = suit;
    }

    @Override
    public int compareTo(BridgeBidContract other) {
        return this.level * 5 + this.suit - other.level * 5 - other.suit;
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
