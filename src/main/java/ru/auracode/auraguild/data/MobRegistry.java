package ru.auracode.auraguild.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.MobDef;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MobRegistry {
    private final Map<String, MobDef> mobs = new LinkedHashMap<>();

    public void load(FileConfiguration cfg) {
        this.mobs.clear();
        ConfigurationSection root = cfg.getConfigurationSection("mobs");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            MobDef m = new MobDef();
            m.id = id;
            m.name = s.getString("name", id);
            m.base = s.getString("base", "ZOMBIE").toUpperCase();
            m.sprite = s.getString("sprite", id);
            m.scale = s.getDouble("scale", 1.0);
            m.health = s.getDouble("health", 20.0);
            m.damage = s.getDouble("damage", 4.0);
            m.speed = s.getDouble("speed", 0.26);
            m.xp = s.getInt("xp", 5);
            List<Integer> coins = s.getIntegerList("coins");
            if (coins.size() >= 2) {
                m.coinMin = coins.get(0);
                m.coinMax = Math.max(coins.get(0), coins.get(1));
            }
            m.level = s.getInt("level", 1);
            m.boss = s.getBoolean("boss", false);
            ConfigurationSection bb = s.getConfigurationSection("bossbar");
            if (bb != null) {
                m.bossbarTitle = bb.getString("title", m.name);
                m.bossbarColor = bb.getString("color", "RED");
            } else {
                m.bossbarTitle = m.name;
            }
            for (Map<?, ?> map : s.getMapList("abilities")) {
                MobDef.Ability a = new MobDef.Ability();
                a.type = map.get("type") == null ? "" : String.valueOf(map.get("type")).toUpperCase();
                a.every = num(map.get("every"), 10);
                a.mob = map.get("mob") == null ? "" : String.valueOf(map.get("mob"));
                a.amount = num(map.get("amount"), 1);
                a.radius = dbl(map.get("radius"), 4.0);
                a.damage = dbl(map.get("damage"), 5.0);
                if (map.get("heal") != null) {
                    a.heal = dbl(map.get("heal"), 10.0);
                } else {
                    a.heal = dbl(map.get("amount"), 10.0);
                }
                m.abilities.add(a);
            }
            for (Map<?, ?> map : s.getMapList("card-drops")) {
                MobDef.CardDrop d = new MobDef.CardDrop();
                d.rank = CardRank.parse(map.get("rank") == null ? "F" : String.valueOf(map.get("rank")));
                d.chance = dbl(map.get("chance"), 0.05);
                m.cardDrops.add(d);
            }
            this.mobs.put(id, m);
        }
    }

    private static int num(Object o, int def) {
        return o instanceof Number n ? n.intValue() : def;
    }

    private static double dbl(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    public MobDef get(String id) {
        return id == null ? null : this.mobs.get(id.toLowerCase());
    }

    public List<MobDef> all() {
        return new ArrayList<>(this.mobs.values());
    }

    public List<String> ids() {
        return new ArrayList<>(this.mobs.keySet());
    }

    public List<MobDef> normal() {
        List<MobDef> list = new ArrayList<>();
        for (MobDef m : this.mobs.values()) {
            if (!m.boss) {
                list.add(m);
            }
        }
        return list;
    }

    public List<MobDef> bosses() {
        List<MobDef> list = new ArrayList<>();
        for (MobDef m : this.mobs.values()) {
            if (m.boss) {
                list.add(m);
            }
        }
        return list;
    }
}
