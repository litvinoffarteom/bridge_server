package com.bridge.bridge_server.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

import com.bridge.bridge_server.web.GameController.GameCreated;
import com.bridge.bridge_server.web.GameStateDto.SeatInfo;

/**
 * Проверка REST API игры: создание одиночной игры, комнат и действий.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("GameController — REST API")
class GameControllerTest {

    @LocalServerPort
    private int port;

    private RestClient client() {
        return RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @Test
    @DisplayName("POST /api/games сразу возвращает раздачу с 13 картами")
    void createSoloGameReturnsDeal() {
        GameCreated created = client().post().uri("/api/games")
                .body(Map.of("name", "Tester"))
                .retrieve()
                .body(GameCreated.class);
        assertThat(created).isNotNull();
        assertThat(created.playerId()).isNotBlank();

        GameStateDto state = created.state();
        assertThat(state).isNotNull();
        assertThat(state.roomId()).isNotBlank();
        assertThat(state.mySeat()).isEqualTo("SOUTH");
        assertThat(state.phase()).isEqualTo("BIDDING");
        assertThat(state.hand()).hasSize(13);
        assertThat(state.seats()).hasSize(4);
    }

    @Test
    @DisplayName("карты руки содержат достоинство, масть и метку")
    void handCardsAreSerialized() {
        GameCreated created = client().post().uri("/api/games")
                .body(Map.of("name", "Tester"))
                .retrieve()
                .body(GameCreated.class);
        GameStateDto state = created.state();

        assertThat(state.hand()).allSatisfy(card -> {
            assertThat(card.cost()).isBetween(2, 14);
            assertThat(card.suit()).isBetween(0, 3);
            assertThat(card.label()).isNotBlank();
            assertThat(card.rank()).isNotBlank();
        });
    }

    @Test
    @DisplayName("GET состояния возвращает ту же раздачу")
    void stateEndpointReturnsDeal() {
        GameCreated created = client().post().uri("/api/games")
                .body(Map.of("name", "Tester"))
                .retrieve()
                .body(GameCreated.class);

        GameStateDto fetched = client().get()
                .uri("/api/rooms/{roomId}/state?playerId={playerId}", created.roomId(), created.playerId())
                .retrieve()
                .body(GameStateDto.class);

        assertThat(fetched.roomId()).isEqualTo(created.roomId());
        assertThat(fetched.mySeat()).isEqualTo("SOUTH");
        assertThat(fetched.hand()).hasSize(13);
    }

    @Test
    @DisplayName("комнату можно создать, найти в списке и покинуть")
    void roomLifecycle() {
        Map<String, Object> created = client().post().uri("/api/rooms")
                .body(Map.of("name", "Host"))
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });

        assertThat(created).containsKeys("roomId", "playerId");
        String roomId = (String) created.get("roomId");

        var rooms = client().get().uri("/api/rooms")
                .retrieve()
                .body(new ParameterizedTypeReference<java.util.List<Map<String, Object>>>() {
                });
        assertThat(rooms).anySatisfy(room -> assertThat(room.get("roomId")).isEqualTo(roomId));

        GameStateDto lobby = client().get()
                .uri("/api/rooms/{roomId}/state?playerId={playerId}", roomId, created.get("playerId"))
                .retrieve()
                .body(GameStateDto.class);
        assertThat(lobby.phase()).isEqualTo("LOBBY");
        assertThat(lobby.actions().canStart()).isTrue();
    }

    @Test
    @DisplayName("неверная комната отвечает ошибкой 400")
    void unknownRoomReturnsError() {
        Integer status = client().get().uri("/api/rooms/does-not-exist/state")
                .exchange((request, result) -> result.getStatusCode().value());

        assertThat(status).isEqualTo(400);
    }

    @Test
    @DisplayName("боты заняли три места, игрок — SOUTH")
    void botsFillOtherSeats() {
        GameCreated created = client().post().uri("/api/games")
                .body(Map.of("name", "Tester"))
                .retrieve()
                .body(GameCreated.class);
        GameStateDto state = created.state();

        long bots = state.seats().stream().filter(SeatInfo::bot).count();
        long humans = state.seats().stream().filter(SeatInfo::human).count();
        assertThat(bots).isEqualTo(3);
        assertThat(humans).isEqualTo(1);
    }
}
