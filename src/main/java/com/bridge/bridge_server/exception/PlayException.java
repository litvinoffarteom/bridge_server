package com.bridge.bridge_server.exception;

/**
 * Ошибка розыгрыша: не тот ход, карты нет в руке, нарушение правила масти и т.п.
 */
public class PlayException extends Exception {
    public PlayException(String message) {
        super(message);
    }
}
