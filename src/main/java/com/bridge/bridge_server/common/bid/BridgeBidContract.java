package com.bridge.bridge_server.common.bid;

public record BridgeBidContract(int level, int suit)
        implements BridgeBid, Comparable<BridgeBidContract> {

    private static final String[] SUIT_NAMES = {"C", "D", "H", "S", "NT"};

    @Override
    public int compareTo(BridgeBidContract other) {
        return this.level * 5 + this.suit - other.level * 5 - other.suit;
    }

    public boolean isValid() {
        return this.level >= 1
                && this.level <= 7
                && this.suit >= 0
                && this.suit <= 4;
    }

    public int getLevel() {
        return level;
    }

    public int getSuit() {
        return suit;
    }

    @Override
    public String toString() {
        String suitName = this.suit >= 0 && this.suit < SUIT_NAMES.length
                ? SUIT_NAMES[this.suit]
                : "?" + this.suit;
        return this.level + suitName;
    }
}
