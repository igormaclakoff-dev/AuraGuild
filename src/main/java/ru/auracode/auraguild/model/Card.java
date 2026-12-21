package ru.auracode.auraguild.model;

public final class Card {
    private final String id;
    private final String name;
    private final CardRank rank;
    private final int attack;
    private final int defense;
    private final int luck;
    private final String emblem;
    private final String description;

    public Card(String id, String name, CardRank rank, int attack, int defense, int luck, String emblem, String description) {
        this.id = id;
        this.name = name;
        this.rank = rank;
        this.attack = attack;
        this.defense = defense;
        this.luck = luck;
        this.emblem = emblem;
        this.description = description;
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public CardRank getRank() {
        return this.rank;
    }

    public int getAttack() {
        return this.attack;
    }

    public int getDefense() {
        return this.defense;
    }

    public int getLuck() {
        return this.luck;
    }

    public String getEmblem() {
        return this.emblem;
    }

    public String getDescription() {
        return this.description;
    }

    public int getPower() {
        return this.attack + this.defense + this.luck;
    }
}
