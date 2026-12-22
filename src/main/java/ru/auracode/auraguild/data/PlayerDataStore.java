package ru.auracode.auraguild.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataStore {
    private final AuraGuild plugin;
    private final File file;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerDataStore(AuraGuild plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        // Кэш онлайн-игроков не очищаем: reload не должен затирать живой прогресс.
        if (!this.file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
        ConfigurationSection root = yaml.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (Exception e) {
                continue;
            }
            PlayerData data = new PlayerData(uuid, s.getString("name", "Player"));
            data.setCoins(s.getLong("coins", this.plugin.getConfig().getLong("guild.start-coins", 250)));
            data.setRank(CardRank.parse(s.getString("card.rank", "F")));
            data.setCardLevel(s.getInt("card.level", 1));
            data.setCardXp(s.getLong("card.xp", 0));
            ConfigurationSection active = s.getConfigurationSection("active");
            if (active != null) {
                for (String questId : active.getKeys(false)) {
                    ConfigurationSection qs = active.getConfigurationSection(questId);
                    PlayerData.QuestProgress progress = new PlayerData.QuestProgress(qs.getLong("started", System.currentTimeMillis()));
                    ConfigurationSection ps = qs.getConfigurationSection("progress");
                    if (ps != null) {
                        for (String idx : ps.getKeys(false)) {
                            try {
                                progress.progress.put(Integer.parseInt(idx), ps.getInt(idx));
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                    data.getActive().put(questId, progress);
                }
            }
            ConfigurationSection completed = s.getConfigurationSection("completed");
            if (completed != null) {
                for (String questId : completed.getKeys(false)) {
                    data.getCompleted().put(questId, completed.getLong(questId));
                }
            }
            data.setTracked(s.getString("tracked", null));
            this.cache.putIfAbsent(uuid, data);
        }
    }

    public PlayerData get(Player player) {
        PlayerData data = this.cache.get(player.getUniqueId());
        if (data == null) {
            data = new PlayerData(player.getUniqueId(), player.getName());
            data.setCoins(this.plugin.getConfig().getLong("guild.start-coins", 250));
            this.cache.put(player.getUniqueId(), data);
        }
        data.setName(player.getName());
        return data;
    }

    public PlayerData get(UUID uuid) {
        return this.cache.get(uuid);
    }

    public PlayerData getOrCreate(UUID uuid, String name) {
        return this.cache.computeIfAbsent(uuid, id -> {
            PlayerData data = new PlayerData(id, name == null ? "Player" : name);
            data.setCoins(this.plugin.getConfig().getLong("guild.start-coins", 250));
            return data;
        });
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (PlayerData data : this.cache.values()) {
            String base = "players." + data.getUuid() + ".";
            yaml.set(base + "name", data.getName());
            yaml.set(base + "coins", data.getCoins());
            yaml.set(base + "card.rank", data.getRank().label());
            yaml.set(base + "card.level", data.getCardLevel());
            yaml.set(base + "card.xp", data.getCardXp());
            for (Map.Entry<String, PlayerData.QuestProgress> e : data.getActive().entrySet()) {
                String qp = base + "active." + e.getKey() + ".";
                yaml.set(qp + "started", e.getValue().startedAt);
                for (Map.Entry<Integer, Integer> pe : e.getValue().progress.entrySet()) {
                    yaml.set(qp + "progress." + pe.getKey(), pe.getValue());
                }
            }
            for (Map.Entry<String, Long> e : data.getCompleted().entrySet()) {
                yaml.set(base + "completed." + e.getKey(), e.getValue());
            }
            if (data.getTracked() != null) {
                yaml.set(base + "tracked", data.getTracked());
            }
        }
        try {
            File parent = this.file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            File tmp = new File(parent, this.file.getName() + ".tmp");
            yaml.save(tmp);
            try {
                Files.move(tmp.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            this.plugin.getLogger().warning("Не удалось сохранить players.yml: " + e.getMessage());
        }
    }
}
