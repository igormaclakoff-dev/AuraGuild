package ru.auracode.auraguild.model;

import java.util.ArrayList;
import java.util.List;

public final class QuestDef {
    public enum ObjectiveType {
        KILL_MOB, KILL_BOSS, KILL_ANY, OWN_CARD, DRAW_CARD
    }

    public static final class Objective {
        public final ObjectiveType type;
        public final String target;
        public final int amount;

        public Objective(ObjectiveType type, String target, int amount) {
            this.type = type;
            this.target = target == null ? "" : target;
            this.amount = Math.max(1, amount);
        }
    }

    public String id;
    public String type = "STORY";
    public int order;
    public String title = "";
    public String description = "";
    public String requires = "";
    public long coins;
    public int xp;
    public long cooldownSeconds;
    public List<Objective> objectives = new ArrayList<>();
    public List<CardRank> cardRewards = new ArrayList<>();
    public List<String> guaranteedCards = new ArrayList<>();
    public String offer = "";
    public String progress = "";
    public String complete = "";

    public boolean isStory() {
        return "STORY".equalsIgnoreCase(this.type);
    }

    public boolean isDaily() {
        return "DAILY".equalsIgnoreCase(this.type);
    }

    public boolean isBounty() {
        return "BOUNTY".equalsIgnoreCase(this.type);
    }
}
