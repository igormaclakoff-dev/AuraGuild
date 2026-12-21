package ru.auracode.auraguild.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CardRegistry {
    private final Map<String, Card> cards = new LinkedHashMap<>();
    private final Map<CardRank, List<Card>> byRank = new EnumMap<>(CardRank.class);
    private final Map<CardRank, Double> rankWeights = new EnumMap<>(CardRank.class);

    public void load(FileConfiguration cfg) {
        this.cards.clear();
        this.byRank.clear();
        this.rankWeights.clear();
        double[] defaults = {50.0, 30.0, 15.0, 8.0, 5.0, 3.0, 1.5, 0.7, 0.3, 0.08};
        CardRank[] values = CardRank.values();
        for (int i = 0; i < values.length; i++) {
            this.rankWeights.put(values[i], defaults[i]);
        }
        ConfigurationSection rw = cfg.getConfigurationSection("rank-weights");
        if (rw != null) {
            for (String key : rw.getKeys(false)) {
                CardRank r = CardRank.parse(key);
                double w = rw.getDouble(key, -1);
                if (w >= 0) {
                    this.rankWeights.put(r, w);
                }
            }
        }
        ConfigurationSection sec = cfg.getConfigurationSection("cards");
        if (sec == null) {
            return;
        }
        for (String id : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(id);
            if (c == null) {
                continue;
            }
            CardRank rank = CardRank.parse(c.getString("rank", "F"));
            Card card = new Card(
                    id,
                    c.getString("name", id),
                    rank,
                    c.getInt("attack", 1),
                    c.getInt("defense", 0),
                    c.getInt("luck", 0),
                    c.getString("emblem", "star"),
                    c.getString("description", ""));
            this.cards.put(id, card);
            this.byRank.computeIfAbsent(rank, k -> new ArrayList<>()).add(card);
        }
    }

    public Card get(String id) {
        return id == null ? null : this.cards.get(id.toLowerCase());
    }

    public List<Card> all() {
        return new ArrayList<>(this.cards.values());
    }

    public List<String> ids() {
        return new ArrayList<>(this.cards.keySet());
    }

    public List<Card> byRank(CardRank rank) {
        return this.byRank.getOrDefault(rank, new ArrayList<>());
    }

    public double weight(CardRank rank) {
        return this.rankWeights.getOrDefault(rank, 0.0);
    }

    public Map<CardRank, Double> weights() {
        return this.rankWeights;
    }
}
