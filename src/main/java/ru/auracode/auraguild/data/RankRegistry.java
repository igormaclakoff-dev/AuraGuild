package ru.auracode.auraguild.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.RankDef;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class RankRegistry {
    private final Map<CardRank, RankDef> ranks = new EnumMap<>(CardRank.class);
    private long baseXp = 50;
    private long stepXp = 20;
    private double xpMultiplier = 2.0;
    private double perLevelAttack = 2.0;
    private double perLevelDefense = 1.0;
    private double perLevelLuck = 0.5;

    public void load(FileConfiguration cfg) {
        this.ranks.clear();
        ConfigurationSection card = cfg.getConfigurationSection("card");
        if (card != null) {
            this.baseXp = card.getLong("base-xp", 50);
            this.stepXp = card.getLong("step-xp", 20);
            this.xpMultiplier = card.getDouble("xp-multiplier", 2.0);
            ConfigurationSection pl = card.getConfigurationSection("per-level");
            if (pl != null) {
                this.perLevelAttack = pl.getDouble("attack", 2.0);
                this.perLevelDefense = pl.getDouble("defense", 1.0);
                this.perLevelLuck = pl.getDouble("luck", 0.5);
            }
        }
        int[] defaultLevels = {1, 3, 5, 8, 12, 17, 23, 30, 38, 48};
        CardRank[] values = CardRank.values();
        for (CardRank rank : values) {
            RankDef def = new RankDef();
            def.rank = rank;
            def.title = rank.label();
            def.level = defaultLevels[rank.ordinal()];
            def.attack = Math.max(1, rank.tier() * rank.tier() * 3);
            def.defense = Math.max(1, rank.tier() * rank.tier() * 2);
            def.luck = rank.tier() * 3;
            def.emblem = "star";
            def.description = "";
            this.ranks.put(rank, def);
        }
        ConfigurationSection sec = cfg.getConfigurationSection("ranks");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                CardRank rank = CardRank.parse(key);
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (rank == null || s == null) {
                    continue;
                }
                RankDef def = this.ranks.get(rank);
                def.title = s.getString("title", def.title);
                def.description = s.getString("description", def.description);
                def.emblem = s.getString("emblem", def.emblem);
                def.level = Math.max(1, s.getInt("level", def.level));
                def.attack = s.getInt("attack", def.attack);
                def.defense = s.getInt("defense", def.defense);
                def.luck = s.getInt("luck", def.luck);
            }
        }
    }

    public RankDef get(CardRank rank) {
        return this.ranks.get(rank == null ? CardRank.F : rank);
    }

    public List<RankDef> all() {
        List<RankDef> list = new ArrayList<>(this.ranks.values());
        list.sort(Comparator.comparingInt((RankDef d) -> d.level).thenComparingInt(d -> d.rank.tier()));
        return list;
    }

    public CardRank rankForLevel(int level) {
        CardRank result = CardRank.F;
        for (RankDef def : this.all()) {
            if (level >= def.level) {
                result = def.rank;
            }
        }
        return result;
    }

    public RankDef next(CardRank rank) {
        CardRank next = rank == null ? null : rank.next();
        return next == null ? null : this.ranks.get(next);
    }

    public long getBaseXp() {
        return this.baseXp;
    }

    public long getStepXp() {
        return this.stepXp;
    }

    public double getXpMultiplier() {
        return this.xpMultiplier;
    }

    public double getPerLevelAttack() {
        return this.perLevelAttack;
    }

    public double getPerLevelDefense() {
        return this.perLevelDefense;
    }

    public double getPerLevelLuck() {
        return this.perLevelLuck;
    }
}
