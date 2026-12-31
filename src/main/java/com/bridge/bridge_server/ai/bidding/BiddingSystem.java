package com.bridge.bridge_server.ai.bidding;

/**
 * Система торговли, доступная каждому боту.
 */
public enum BiddingSystem {
    /** Standard American Yellow Card: 1NT 15-17, 2C 22+, натуральные открытия 1-го уровня. */
    SAYC("SAYC", "Standard American Yellow Card"),
    /** Precision Club: 1C 16+ искусственная и форсирующая, 1NT 13-15, 1D 11-15. */
    PRECISION("Precision", "Precision Club");

    private final String label;
    private final String description;

    BiddingSystem(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** Создать реализацию системы торговли. */
    public BiddingStrategy strategy() {
        return switch (this) {
            case SAYC -> new SaycBidding();
            case PRECISION -> new PrecisionBidding();
        };
    }

    public static BiddingSystem from(String value) {
        if (value == null || value.isBlank()) return PRECISION; // Default system
        for (BiddingSystem system : values()) {
            if (system.name().equalsIgnoreCase(value.trim())
                    || system.label.equalsIgnoreCase(value.trim())) {
                return system;
            }
        }
        throw new IllegalArgumentException("Unknown bidding system: " + value);
    }
}
