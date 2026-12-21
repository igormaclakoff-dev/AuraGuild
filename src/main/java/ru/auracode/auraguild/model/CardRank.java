package ru.auracode.auraguild.model;

public enum CardRank {
    F("F", "#9CA3AF", 1),
    E("E", "#4ADE80", 2),
    D("D", "#38BDF8", 3),
    C("C", "#3B82F6", 4),
    B("B", "#A78BFA", 5),
    A("A", "#FBBF24", 6),
    S("S", "#FB923C", 7),
    SS("SS", "#F87171", 8),
    SSS("SSS", "#F472B6", 9),
    SSS_PLUS("SSS+", "#FDE047", 10);

    private final String label;
    private final String color;
    private final int tier;

    CardRank(String label, String color, int tier) {
        this.label = label;
        this.color = color;
        this.tier = tier;
    }

    public String label() {
        return this.label;
    }

    public String color() {
        return this.color;
    }

    public int tier() {
        return this.tier;
    }

    public String display() {
        return "<" + this.color + ">" + this.label + "</" + this.color + ">";
    }

    public boolean atLeast(CardRank other) {
        return other != null && this.tier >= other.tier;
    }

    public static CardRank parse(String raw) {
        if (raw == null) {
            return F;
        }
        String s = raw.trim().toUpperCase().replace("_PLUS", "+").replace("PLUS", "+").replace(" ", "");
        for (CardRank r : values()) {
            if (r.label.equals(s) || r.name().equals(s)) {
                return r;
            }
        }
        return F;
    }
}
