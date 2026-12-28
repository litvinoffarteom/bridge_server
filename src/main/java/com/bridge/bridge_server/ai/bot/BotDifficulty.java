package com.bridge.bridge_server.ai.bot;

/**
 * Уровень сложности бота.
 */
public enum BotDifficulty {
    /** Лёгкий бот ({@link SimpleBot}): может допускать незначительные ошибки в торговле. */
    SIMPLE("Simple", "Easy"),
    /** Сложный бот ({@link AdvancedBot}): не допускает ошибок в торговле и розыгрыше. */
    ADVANCED("Advanced", "High");

    private final String label;
    private final String description;

    BotDifficulty(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public static BotDifficulty from(String value) {
        if (value == null || value.isBlank()) return SIMPLE;
        for (BotDifficulty difficulty : values()) {
            if (difficulty.name().equalsIgnoreCase(value.trim())
                    || difficulty.label.equalsIgnoreCase(value.trim())) {
                return difficulty;
            }
        }
        throw new IllegalArgumentException("Unknown bot difficulty: " + value);
    }
}
