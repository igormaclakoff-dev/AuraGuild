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
    private CardRank rank = CardRank.F;
    private int cardLevel = 1;
    private long cardXp;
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

    public CardRank getRank() {
        return this.rank == null ? CardRank.F : this.rank;
    }

    public void setRank(CardRank rank) {
        this.rank = rank == null ? CardRank.F : rank;
    }

    public int getCardLevel() {
        return Math.max(1, this.cardLevel);
    }

    public void setCardLevel(int cardLevel) {
        this.cardLevel = Math.max(1, cardLevel);
    }

    public long getCardXp() {
        return Math.max(0, this.cardXp);
    }

    public void setCardXp(long cardXp) {
        this.cardXp = Math.max(0, cardXp);
    }

    public void addCardXp(long amount) {
        this.cardXp = Math.max(0, this.cardXp + amount);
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
