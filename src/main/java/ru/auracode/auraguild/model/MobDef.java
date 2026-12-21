package ru.auracode.auraguild.model;

import java.util.ArrayList;
import java.util.List;

public final class MobDef {
    public static final class Ability {
        public String type = "";
        public int every = 10;
        public String mob = "";
        public int amount = 1;
        public double radius = 4.0;
        public double damage = 5.0;
        public double heal = 10.0;
    }

    public static final class CardDrop {
        public CardRank rank = CardRank.F;
        public double chance = 0.05;
    }

    public String id;
    public String name;
    public String base = "ZOMBIE";
    public String sprite;
    public double scale = 1.0;
    public double health = 20.0;
    public double damage = 4.0;
    public double speed = 0.26;
    public int xp = 5;
    public int coinMin = 1;
    public int coinMax = 5;
    public int level = 1;
    public boolean boss;
    public String bossbarTitle = "";
    public String bossbarColor = "RED";
    public List<Ability> abilities = new ArrayList<>();
    public List<CardDrop> cardDrops = new ArrayList<>();

    public String displaySprite() {
        return this.sprite == null || this.sprite.isBlank() ? this.id : this.sprite;
    }
}
