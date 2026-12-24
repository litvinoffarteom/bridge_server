package com.bridge.bridge_server.game;

/** Ошибка игрового действия: неверный ход, не та очередь, комната не найдена и т.п. */
public class GameException extends RuntimeException {

    public GameException(String message) {
        super(message);
    }
}
