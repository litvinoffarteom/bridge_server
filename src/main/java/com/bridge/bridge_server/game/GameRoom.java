package com.bridge.bridge_server.game;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.bridge.bridge_server.ai.bidding.BiddingSystem;
import com.bridge.bridge_server.ai.bot.Bot;
import com.bridge.bridge_server.ai.bot.BotDifficulty;
import com.bridge.bridge_server.ai.bot.BotFactory;
import com.bridge.bridge_server.common.BridgeTable;
import com.bridge.bridge_server.common.BridgeTable.Seat;

/**
 * Комната (стол) игры: кто сидит за местами, текущая раздача, журнал и версия состояния.
 *
 * <p>Комната не синхронизирует себя сама — все изменения выполняются под блокировкой
 * комнаты в {@link GameService}.
 */
public final class GameRoom {

    private final String id;
    private final String name;
    private final String hostId;

    /** Место -> идентификатор игрока-человека */
    private final Map<Seat, String> humans = new EnumMap<>(Seat.class);
    /** Места, занятые ботом */
    private final Set<Seat> bots = EnumSet.noneOf(Seat.class);
    /** Бот за каждым местом (сложность и система торговли) */
    private final Map<Seat, Bot> botInstances = new EnumMap<>(Seat.class);
    private BotDifficulty botDifficulty = BotDifficulty.ADVANCED;
    private BiddingSystem biddingSystem = BiddingSystem.PRECISION;
    /** Идентификатор игрока -> отображаемое имя */
    private final Map<String, String> names = new HashMap<>();

    private BridgeTable table;
    private int dealNumber;
    private boolean solo;
    private final List<String> log = new ArrayList<>();
    private long version;
    private long lastTouched = System.currentTimeMillis();

    public GameRoom(String id, String name, String hostId) {
        this.id = id;
        this.name = name;
        this.hostId = hostId;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String hostId() {
        return hostId;
    }

    /** Занято ли место человеком */
    public boolean isHuman(Seat seat) {
        return humans.containsKey(seat);
    }

    /** Занято ли место ботом */
    public boolean isBot(Seat seat) {
        return bots.contains(seat);
    }

    /** Свободно ли место */
    public boolean isFree(Seat seat) {
        return !humans.containsKey(seat) && !bots.contains(seat);
    }

    /** Идентификатор игрока на месте или null */
    public String humanAt(Seat seat) {
        return humans.get(seat);
    }

    /** Имя игрока на месте (или имя бота с указанием сложности и системы) */
    public String nameAt(Seat seat) {
        Bot bot = botInstances.get(seat);
        if (bot != null) {
            return bot.difficulty().label() + " Bot " + seat.name().charAt(0)
                    + seat.name().substring(1).toLowerCase() + " (" + bot.biddingSystem().label() + ")";
        }
        String playerId = humans.get(seat);
        if (playerId == null) return null;
        return names.getOrDefault(playerId, "Player");
    }

    /** Бот на указанном месте или null */
    public Bot botAt(Seat seat) {
        return botInstances.get(seat);
    }

    /** Сложность ботов в комнате */
    public BotDifficulty botDifficulty() {
        return botDifficulty;
    }

    public void setBotDifficulty(BotDifficulty botDifficulty) {
        this.botDifficulty = botDifficulty;
    }

    /** Система торговли ботов в комнате */
    public BiddingSystem biddingSystem() {
        return biddingSystem;
    }

    public void setBiddingSystem(BiddingSystem biddingSystem) {
        this.biddingSystem = biddingSystem;
    }

    /** Место игрока или null, если он не сидит за этим столом */
    public Seat seatOf(String playerId) {
        if (playerId == null) return null;
        for (Map.Entry<Seat, String> entry : humans.entrySet()) {
            if (entry.getValue().equals(playerId)) return entry.getKey();
        }
        return null;
    }

    /** Свободные места по часовой стрелке, начиная с NORTH */
    public List<Seat> freeSeats() {
        List<Seat> free = new ArrayList<>();
        for (Seat seat : Seat.values()) {
            if (isFree(seat)) free.add(seat);
        }
        return free;
    }

    /** Заняты ли все четыре места (человеком или ботом) */
    public boolean allSeated() {
        return freeSeats().isEmpty();
    }

    /** Все места, занятые людьми */
    public Map<Seat, String> humans() {
        return new EnumMap<>(humans);
    }

    /** Все места, занятые ботами */
    public Set<Seat> bots() {
        return bots.isEmpty() ? EnumSet.noneOf(Seat.class) : EnumSet.copyOf(bots);
    }

    public void putHuman(Seat seat, String playerId, String displayName) {
        humans.put(seat, playerId);
        names.put(playerId, displayName);
        bots.remove(seat);
        touch();
    }

    public void putBot(Seat seat) {
        putBot(seat, BotDifficulty.ADVANCED, BiddingSystem.PRECISION);
    }

    public void putBot(Seat seat, BotDifficulty difficulty, BiddingSystem system) {
        bots.add(seat);
        this.botDifficulty = difficulty;
        this.biddingSystem = system;
        botInstances.put(seat, BotFactory.create(difficulty, system));
        String playerId = humans.remove(seat);
        if (playerId != null) names.remove(playerId);
        touch();
    }

    /** Убрать игрока со стола (освободить место) */
    public void removeHuman(String playerId) {
        Seat seat = seatOf(playerId);
        if (seat != null) humans.remove(seat);
        names.remove(playerId);
        touch();
    }

    public BridgeTable table() {
        return table;
    }

    public void setTable(BridgeTable table) {
        this.table = table;
        touch();
    }

    public int dealNumber() {
        return dealNumber;
    }

    public void setDealNumber(int dealNumber) {
        this.dealNumber = dealNumber;
        touch();
    }

    public List<String> log() {
        return log;
    }

    public void addLog(String message) {
        log.add(message);
    }

    public long version() {
        return version;
    }

    /** Одиночная игра: не показывается в списке открытых комнат */
    public boolean solo() {
        return solo;
    }

    public void setSolo(boolean solo) {
        this.solo = solo;
    }

    public void touch() {
        version++;
        lastTouched = System.currentTimeMillis();
    }

    public long lastTouched() {
        return lastTouched;
    }
}
