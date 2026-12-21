package ru.auracode.auraguild.npc;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.util.Text;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * NPC «Мастер гильдии»: житель-кукла с ИИ выключенным, неуязвимый, с голограммой.
 * Позиция сохраняется в npc.yml, клик по NPC открывает диалог.
 */
public class NpcService {
    private final AuraGuild plugin;
    private final NamespacedKey npcKey;
    private final File file;
    private java.util.UUID npcUuid;
    private java.util.UUID hologramUuid;

    public NpcService(AuraGuild plugin) {
        this.plugin = plugin;
        this.npcKey = new NamespacedKey(plugin, "npc_master");
        this.file = new File(plugin.getDataFolder(), "npc.yml");
    }

    public NamespacedKey getNpcKey() {
        return this.npcKey;
    }

    public boolean isNpc(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(this.npcKey, PersistentDataType.BYTE);
    }

    public void load() {
        this.despawn();
        if (!this.file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
        World world = org.bukkit.Bukkit.getWorld(yaml.getString("world", ""));
        if (world == null) {
            return;
        }
        Location loc = new Location(world,
                yaml.getDouble("x"), yaml.getDouble("y"), yaml.getDouble("z"),
                (float) yaml.getDouble("yaw"), (float) yaml.getDouble("pitch"));
        this.spawnAt(loc, false);
    }

    public void spawnAt(Location loc, boolean save) {
        if (loc == null || loc.getWorld() == null) {
            return;
        }
        this.despawn();
        World world = loc.getWorld();
        String name = this.plugin.getConfig().getString("npc.name", "<#FBBF24>Мастер гильдии");
        Villager villager = world.spawn(loc, Villager.class, v -> {
            v.customName(Text.parse(name));
            v.setCustomNameVisible(true);
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setCollidable(false);
            v.setProfession(Villager.Profession.LIBRARIAN);
            v.setVillagerLevel(5);
            v.setVillagerExperience(100);
            v.getPersistentDataContainer().set(this.npcKey, PersistentDataType.BYTE, (byte) 1);
            double scale = this.plugin.getConfig().getDouble("npc.scale", 1.15);
            org.bukkit.attribute.AttributeInstance attr = v.getAttribute(org.bukkit.attribute.Attribute.SCALE);
            if (attr != null) {
                attr.setBaseValue(scale);
            }
        });
        this.npcUuid = villager.getUniqueId();

        boolean holo = this.plugin.getConfig().getBoolean("npc.hologram.enabled", true);
        List<String> lines = this.plugin.getConfig().getStringList("npc.hologram.text");
        if (holo && !lines.isEmpty()) {
            Location hloc = loc.clone().add(0, 2.35, 0);
            TextDisplay display = world.spawn(hloc, TextDisplay.class, d -> {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < lines.size(); i++) {
                    if (i > 0) {
                        sb.append('\n');
                    }
                    sb.append(lines.get(i));
                }
                d.text(Text.parse(sb.toString()));
                d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                d.setPersistent(true);
                d.setInvulnerable(true);
                d.setDefaultBackground(false);
                d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(true);
                d.setSeeThrough(true);
                d.setLineWidth(400);
                d.getPersistentDataContainer().set(this.npcKey, PersistentDataType.BYTE, (byte) 2);
            });
            this.hologramUuid = display.getUniqueId();
        }
        if (save) {
            this.save(loc);
        }
    }

    private void save(Location loc) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("world", loc.getWorld().getName());
        yaml.set("x", loc.getX());
        yaml.set("y", loc.getY());
        yaml.set("z", loc.getZ());
        yaml.set("yaw", (double) loc.getYaw());
        yaml.set("pitch", (double) loc.getPitch());
        try {
            File parent = this.file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(this.file);
        } catch (IOException e) {
            this.plugin.getLogger().warning("Не удалось сохранить npc.yml: " + e.getMessage());
        }
    }

    public void despawn() {
        if (this.npcUuid != null) {
            Entity e = org.bukkit.Bukkit.getEntity(this.npcUuid);
            if (e != null) {
                e.remove();
            }
            this.npcUuid = null;
        }
        if (this.hologramUuid != null) {
            Entity e = org.bukkit.Bukkit.getEntity(this.hologramUuid);
            if (e != null) {
                e.remove();
            }
            this.hologramUuid = null;
        }
    }

    public Entity getNpc() {
        return this.npcUuid == null ? null : org.bukkit.Bukkit.getEntity(this.npcUuid);
    }
}
