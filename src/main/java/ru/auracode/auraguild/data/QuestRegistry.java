package ru.auracode.auraguild.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.QuestDef;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class QuestRegistry {
    private final Map<String, QuestDef> quests = new LinkedHashMap<>();

    public void load(FileConfiguration cfg) {
        this.quests.clear();
        ConfigurationSection root = cfg.getConfigurationSection("quests");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            QuestDef q = new QuestDef();
            q.id = id;
            q.type = s.getString("type", "STORY").toUpperCase();
            q.order = s.getInt("order", 0);
            q.title = s.getString("title", id);
            q.description = s.getString("description", "");
            q.requires = s.getString("requires", "");
            q.cooldownSeconds = s.getLong("cooldown-seconds", 0);
            for (Map<?, ?> map : s.getMapList("objectives")) {
                String typeRaw = map.get("type") == null ? "KILL_MOB" : String.valueOf(map.get("type"));
                QuestDef.ObjectiveType type;
                try {
                    type = QuestDef.ObjectiveType.valueOf(typeRaw.toUpperCase());
                } catch (Exception e) {
                    type = QuestDef.ObjectiveType.KILL_MOB;
                }
                String target = map.get("target") == null ? "" : String.valueOf(map.get("target"));
                int amount = map.get("amount") instanceof Number n ? n.intValue() : 1;
                q.objectives.add(new QuestDef.Objective(type, target, amount));
            }
            ConfigurationSection rw = s.getConfigurationSection("rewards");
            if (rw != null) {
                q.coins = rw.getLong("coins", 0);
                q.xp = rw.getInt("xp", 0);
                for (Map<?, ?> map : rw.getMapList("cards")) {
                    q.cardRewards.add(CardRank.parse(map.get("rank") == null ? "F" : String.valueOf(map.get("rank"))));
                }
                q.guaranteedCards.addAll(rw.getStringList("guaranteed-cards"));
            }
            ConfigurationSection d = s.getConfigurationSection("dialog");
            if (d != null) {
                q.offer = d.getString("offer", "");
                q.progress = d.getString("progress", "");
                q.complete = d.getString("complete", "");
            }
            this.quests.put(id, q);
        }
    }

    public QuestDef get(String id) {
        return id == null ? null : this.quests.get(id);
    }

    public List<QuestDef> all() {
        return new ArrayList<>(this.quests.values());
    }

    public List<String> ids() {
        return new ArrayList<>(this.quests.keySet());
    }

    public List<QuestDef> byType(String type) {
        List<QuestDef> list = new ArrayList<>();
        for (QuestDef q : this.quests.values()) {
            if (q.type.equalsIgnoreCase(type)) {
                list.add(q);
            }
        }
        if ("STORY".equalsIgnoreCase(type)) {
            list.sort(Comparator.comparingInt(a -> a.order));
        }
        return list;
    }

    public List<QuestDef> story() {
        return this.byType("STORY");
    }

    public List<QuestDef> daily() {
        return this.byType("DAILY");
    }

    public List<QuestDef> bounty() {
        return this.byType("BOUNTY");
    }
}
