package ru.auracode.auraguild.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerData {
    public static final class QuestProgress {
        public long startedAt;
        public final Map<Integer, Integer> progress = new LinkedHashMap<>();

        public QuestProgress() {
            this.startedAt = System.currentTimeMillis();
        }

        public QuestProgress(long startedAt) {
            this.startedAt = startedAt;
        }
    }

    private final UUID uuid;
    private String name;
    private long coins;
    private int guildXp;
    private final Map<String, Integer> cards = new LinkedHashMap<>();
    private final Map<String, QuestProgress> active = new LinkedHashMap<>();
    private final Map<String, Long> completed = new LinkedHashMap<>();
    private String tracked;

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID getUuid() {
        return this.uuid;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public long getCoins() {
        return this.coins;
    }

    public void setCoins(long coins) {
        this.coins = Math.max(0, coins);
    }

    public void addCoins(long amount) {
        this.coins = Math.max(0, this.coins + amount);
    }

    public int getGuildXp() {
        return this.guildXp;
    }

    public void setGuildXp(int guildXp) {
        this.guildXp = Math.max(0, guildXp);
    }

    public void addGuildXp(int xp) {
        this.guildXp = Math.max(0, this.guildXp + xp);
    }

    public Map<String, Integer> getCards() {
        return this.cards;
    }

    public Map<String, QuestProgress> getActive() {
        return this.active;
    }

    public Map<String, Long> getCompleted() {
        return this.completed;
    }

    public String getTracked() {
        return this.tracked;
    }

    public void setTracked(String tracked) {
        this.tracked = tracked;
    }
}
