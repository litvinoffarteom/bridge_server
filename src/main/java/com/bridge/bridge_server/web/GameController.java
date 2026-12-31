package com.bridge.bridge_server.web;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.ai.bot.BotDifficulty;
import com.bridge.bridge_server.game.GameException;
import com.bridge.bridge_server.game.GameRoom;
import com.bridge.bridge_server.game.GameService;
import com.bridge.bridge_server.game.GameService.RoomJoin;
import com.bridge.bridge_server.web.GameStateDto.RoomSummary;

/**
 * REST API игры в бридж.
 *
 * <p>Одиночная игра: {@code POST /api/games} — сразу выдаёт раздачу.
 * Комната: {@code POST /api/rooms}, затем {@code /join} и {@code /start}.
 * Дальше {@code GET /api/rooms/{id}/state?playerId=...} для состояния и
 * {@code POST .../bid} и {@code .../play} для действий.
 */
@RestController
@RequestMapping("/api")
public class GameController {

    private final GameService service;

    public GameController(GameService service) {
        this.service = service;
    }

    // ===== одиночная игра =====

    @PostMapping("/games")
    public GameCreated createGame(@RequestBody(required = false) PlayerRequest request) {
        RoomJoin join = service.createSoloGame(nameOf(request), difficultyOf(request), systemOf(request));
        GameStateDto state = service.getState(join.room().id(), join.playerId());
        return new GameCreated(join.room().id(), join.playerId(), state);
    }
    // ===== комнаты =====

    @PostMapping("/rooms")
    public Map<String, Object> createRoom(@RequestBody(required = false) PlayerRequest request) {
        BotDifficulty difficulty = difficultyOf(request);
        BiddingSystem system = systemOf(request);
        RoomJoin join = service.createRoom(nameOf(request), difficulty, system);
        return Map.of(
                "roomId", join.room().id(),
                "playerId", join.playerId(),
                "name", join.room().name(),
                "botDifficulty", difficulty.label(),
                "biddingSystem", system.label()); }

    @GetMapping("/rooms")
    public List<RoomSummary> listRooms() {
        return service.listRooms();
    }

    @PostMapping("/rooms/{roomId}/join")
    public Map<String, Object> joinRoom(@PathVariable String roomId,
            @RequestBody(required = false) PlayerRequest request) {
        String playerId = service.joinRoom(roomId, nameOf(request));
        return Map.of("roomId", roomId, "playerId", playerId);
    }

    @PostMapping("/rooms/{roomId}/start")
    public GameStateDto startRoom(@PathVariable String roomId, @RequestBody PlayerRequest request) {
        service.startRoom(roomId, request.playerId());
        return service.getState(roomId, request.playerId());
    }

    @PostMapping("/rooms/{roomId}/leave")
    public Map<String, Object> leaveRoom(@PathVariable String roomId, @RequestBody PlayerRequest request) {
        service.leaveRoom(roomId, request.playerId());
        return Map.of("left", true);
    }

    // ===== игра =====

    @GetMapping("/rooms/{roomId}/state")
    public GameStateDto state(@PathVariable String roomId,
            @RequestParam(required = false) String playerId) {
        return service.getState(roomId, playerId);
    }

    @PostMapping("/rooms/{roomId}/bid")
    public GameStateDto bid(@PathVariable String roomId, @RequestBody BidRequest request) {
        return service.bid(roomId, request.playerId(), request.bid());
    }

    @PostMapping("/rooms/{roomId}/play")
    public GameStateDto play(@PathVariable String roomId, @RequestBody PlayRequest request) {
        return service.play(roomId, request.playerId(), request.cost(), request.suit());
    }

    @PostMapping("/rooms/{roomId}/next")
    public GameStateDto nextDeal(@PathVariable String roomId, @RequestBody PlayerRequest request) {
        return service.nextDeal(roomId, request.playerId());
    }

    @ExceptionHandler(GameException.class)
    public ResponseEntity<Map<String, String>> handleGameException(GameException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", exception.getMessage()));
    }

    private static String nameOf(PlayerRequest request) {
        return request == null ? null : request.name();
    }

    private static BotDifficulty difficultyOf(PlayerRequest request) {
        return request == null ? BotDifficulty.ADVANCED : BotDifficulty.from(request.botDifficulty());
    }

    private static BiddingSystem systemOf(PlayerRequest request) {
        return request == null ? BiddingSystem.PRECISION : BiddingSystem.from(request.biddingSystem());
    }

    /** Имя игрока и настройки ботов */
    public record PlayerRequest(String name, String playerId, String botDifficulty, String biddingSystem) {
    }

    /** Результат создания одиночной игры */
    public record GameCreated(String roomId, String playerId, GameStateDto state) {
    }

    /** Заявка */
    public record BidRequest(String playerId, String bid) {
    }

    /** Ход картой */
    public record PlayRequest(String playerId, int cost, int suit) {
    }
}
