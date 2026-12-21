package ru.auracode.auraguild.model;

public enum CardRank {
    F("F", "#9CA3AF", 1, "f"),
    E("E", "#4ADE80", 2, "e"),
    D("D", "#38BDF8", 3, "d"),
    C("C", "#3B82F6", 4, "c"),
    B("B", "#A78BFA", 5, "b"),
    A("A", "#FBBF24", 6, "a"),
    S("S", "#FB923C", 7, "s"),
    SS("SS", "#F87171", 8, "ss"),
    SSS("SSS", "#F472B6", 9, "sss"),
    SSS_PLUS("SSS+", "#FDE047", 10, "sss_plus");

    private final String label;
    private final String color;
    private final int tier;
    private final String id;

    CardRank(String label, String color, int tier, String id) {
        this.label = label;
        this.color = color;
        this.tier = tier;
        this.id = id;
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

    public String id() {
        return this.id;
    }

    public String display() {
        return "<" + this.color + ">" + this.label + "</" + this.color + ">";
    }

    public CardRank next() {
        CardRank[] values = values();
        int idx = this.ordinal();
        return idx + 1 < values.length ? values[idx + 1] : null;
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
            if (r.label.equals(s) || r.name().equals(s) || r.id.toUpperCase().equals(s)) {
                return r;
            }
        }
        return F;
    }
}
