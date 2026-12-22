package ru.auracode.auraguild.mob;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class MobService {
    private static final class Active {
        final UUID uuid;
        final MobDef def;
        int ticks;
        UUID display;
        BossBar bar;
        org.bukkit.World world;
        double lastX;
        double lastY;
        double lastZ;

        Active(UUID uuid, MobDef def) {
            this.uuid = uuid;
            this.def = def;
        }
    }

    private final AuraGuild plugin;
    private final NamespacedKey mobKey;
    private final Map<UUID, Active> active = new ConcurrentHashMap<>();
    private BukkitTask ticker;
    private BukkitTask spawner;

    public MobService(AuraGuild plugin) {
        this.plugin = plugin;
        this.mobKey = new NamespacedKey(plugin, "mob_id");
    }

    public void start() {
        this.restoreLoaded();
        this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
        int interval = Math.max(5, this.plugin.getConfig().getInt("spawning.interval-seconds", 25));
        this.spawner = Bukkit.getScheduler().runTaskTimer(this.plugin, this::autoSpawn, interval * 20L, interval * 20L);
    }

    private void restoreLoaded() {
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (LivingEntity le : new ArrayList<>(world.getLivingEntities())) {
                if (this.active.containsKey(le.getUniqueId()) || !this.isCustom(le)) {
                    continue;
                }
                MobDef def = this.defOf(le);
                if (def == null) {
                    continue;
                }
                for (Entity passenger : new ArrayList<>(le.getPassengers())) {
                    if (passenger instanceof ItemDisplay) {
                        passenger.remove();
                    }
                }
                this.setup(def, le);
            }
        }
    }

    public void shutdown() {
        if (this.ticker != null) {
            this.ticker.cancel();
            this.ticker = null;
        }
        if (this.spawner != null) {
            this.spawner.cancel();
            this.spawner = null;
        }
        for (Active a : new ArrayList<>(this.active.values())) {
            Entity e = Bukkit.getEntity(a.uuid);
            if (a.bar != null) {
                a.bar.removeAll();
            }
            if (a.display != null) {
                Entity d = Bukkit.getEntity(a.display);
                if (d != null) {
                    d.remove();
                }
            }
            if (e != null) {
                e.remove();
            }
        }
        this.active.clear();
    }

    public NamespacedKey getMobKey() {
        return this.mobKey;
    }

    public String mobIdOf(Entity entity) {
        if (entity == null) {
            return null;
        }
        return entity.getPersistentDataContainer().get(this.mobKey, PersistentDataType.STRING);
    }

    public boolean isCustom(Entity entity) {
        return this.mobIdOf(entity) != null;
    }

    public MobDef defOf(Entity entity) {
        String id = this.mobIdOf(entity);
        return id == null ? null : this.plugin.getMobRegistry().get(id);
    }

    public LivingEntity spawn(MobDef def, Location loc) {
        if (def == null || loc.getWorld() == null) {
            return null;
        }
        EntityType type;
        try {
            type = EntityType.valueOf(def.base);
        } catch (Exception e) {
            type = EntityType.ZOMBIE;
        }
        if (!type.isSpawnable() || !type.isAlive()) {
            type = EntityType.ZOMBIE;
        }
        LivingEntity entity = (LivingEntity) loc.getWorld().spawnEntity(loc, type);
        this.setup(def, entity);
        return entity;
    }

    public void setup(MobDef def, LivingEntity entity) {
        entity.getPersistentDataContainer().set(this.mobKey, PersistentDataType.STRING, def.id);
        entity.customName(Text.parse(def.name + " <#64748B>Ур. " + def.level));
        entity.setCustomNameVisible(true);
        entity.setPersistent(true);
        entity.setRemoveWhenFarAway(false);

        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(Math.max(1.0, def.health));
        }
        entity.setHealth(Math.max(1.0, Math.min(def.health, this.maxHealth(entity))));
        AttributeInstance damage = entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (damage != null) {
            damage.setBaseValue(Math.max(0.5, def.damage));
        }
        AttributeInstance speed = entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(Math.max(0.05, def.speed));
        }
        AttributeInstance scale = entity.getAttribute(Attribute.SCALE);
        if (scale != null) {
            scale.setBaseValue(Math.max(0.4, Math.min(4.0, def.scale)));
        }
        if (entity instanceof Zombie z) {
            z.setShouldBurnInDay(false);
        }
        if (entity instanceof AbstractSkeleton sk) {
            sk.setShouldBurnInDay(false);
        }
        if (entity instanceof Phantom ph) {
            ph.setShouldBurnInDay(false);
        }
        if (entity.getEquipment() != null) {
            entity.getEquipment().clear();
        }
        entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));

        Active active = new Active(entity.getUniqueId(), def);
        active.world = entity.getWorld();
        active.lastX = entity.getLocation().getX();
        active.lastY = entity.getLocation().getY();
        active.lastZ = entity.getLocation().getZ();
        ItemDisplay display = this.spawnSprite(entity, def);
        if (display != null) {
            active.display = display.getUniqueId();
        }
        if (def.boss) {
            BarColor color;
            try {
                color = BarColor.valueOf(def.bossbarColor == null ? "RED" : def.bossbarColor.toUpperCase());
            } catch (Exception e) {
                color = BarColor.RED;
            }
            String title = def.bossbarTitle == null || def.bossbarTitle.isBlank() ? def.name : def.bossbarTitle;
            active.bar = Bukkit.createBossBar(legacy(title), color, BarStyle.SEGMENTED_10);
            active.bar.setProgress(1.0);
        }
        this.active.put(entity.getUniqueId(), active);
    }

    private double maxHealth(LivingEntity entity) {
        AttributeInstance inst = entity.getAttribute(Attribute.MAX_HEALTH);
        return inst == null ? 20.0 : inst.getValue();
    }

    private ItemDisplay spawnSprite(LivingEntity entity, MobDef def) {
        try {
            String model = "mob_" + def.displaySprite();
            ItemStack stack = new ItemStack(org.bukkit.Material.PAPER);
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.setItemModel(new NamespacedKey(this.plugin, model));
                meta.setHideTooltip(true);
                stack.setItemMeta(meta);
            }
            Location loc = entity.getLocation();
            ItemDisplay display = loc.getWorld().spawn(loc, ItemDisplay.class, d -> {
                d.setItemStack(stack);
                d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                float s = displayScale(def);
                d.setRotation(loc.getYaw(), 0f);
                d.setTransformation(new Transformation(new Vector3f(0f, 0.5f * s, 0f), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
                d.setViewRange(1.3f);
                d.setPersistent(true);
                d.setInvulnerable(true);
            });
            entity.addPassenger(display);
            return display;
        } catch (Throwable t) {
            this.plugin.getLogger().warning("Не удалось создать спрайт моба " + def.id + ": " + t.getMessage());
            return null;
        }
    }

    private static float displayScale(MobDef def) {
        return (float) Math.max(1.0, Math.min(4.2, def.scale * 1.45));
    }

    private void updateDisplay(Active a, LivingEntity entity) {
        if (a.display == null) {
            return;
        }
        Entity raw = Bukkit.getEntity(a.display);
        if (!(raw instanceof ItemDisplay display)) {
            return;
        }
        float s = displayScale(a.def);
        boolean moving = entity.getVelocity().lengthSquared() > 0.0004;
        double bob = moving ? Math.sin(a.ticks * 0.55) * 0.045 : Math.sin(a.ticks * 0.14) * 0.02;
        float ty = (float) (0.5 * s + bob * s);
        display.setRotation(entity.getYaw(), 0f);
        display.setTransformation(new Transformation(new Vector3f(0f, ty, 0f), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
    }

    private static String legacy(String mini) {
        try {
            return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(Text.parse(mini));
        } catch (Throwable t) {
            return mini;
        }
    }

    private void tick() {
        for (Active a : new ArrayList<>(this.active.values())) {
            Entity raw = Bukkit.getEntity(a.uuid);
            if (raw == null) {
                if (a.world == null || a.world.isChunkLoaded((int) Math.floor(a.lastX) >> 4, (int) Math.floor(a.lastZ) >> 4)) {
                    this.cleanup(a, false);
                }
                continue;
            }
            if (!(raw instanceof LivingEntity entity) || !entity.isValid() || entity.isDead()) {
                this.cleanup(a, false);
                continue;
            }
            a.world = entity.getWorld();
            a.lastX = entity.getLocation().getX();
            a.lastY = entity.getLocation().getY();
            a.lastZ = entity.getLocation().getZ();
            a.ticks++;
            this.updateDisplay(a, entity);
            if (a.bar != null) {
                double max = this.maxHealth(entity);
                double progress = max <= 0 ? 0 : Math.max(0.0, Math.min(1.0, entity.getHealth() / max));
                a.bar.setProgress(progress);
                this.updateBarViewers(a, entity);
            }
            if (a.def.abilities.isEmpty()) {
                continue;
            }
            Player target = this.nearestPlayer(entity, 24.0);
            for (MobDef.Ability ab : a.def.abilities) {
                int every = Math.max(1, ab.every);
                if (a.ticks % every != 0) {
                    continue;
                }
                try {
                    this.runAbility(entity, a, ab, target);
                } catch (Throwable t) {
                    this.plugin.getLogger().warning("Способность " + ab.type + " у моба " + a.def.id + " упала: " + t.getMessage());
                }
            }
        }
    }

    private void updateBarViewers(Active a, LivingEntity entity) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean near = p.getWorld().equals(entity.getWorld()) && p.getLocation().distanceSquared(entity.getLocation()) <= 50 * 50;
            if (near && !a.bar.getPlayers().contains(p)) {
                a.bar.addPlayer(p);
            } else if (!near && a.bar.getPlayers().contains(p)) {
                a.bar.removePlayer(p);
            }
        }
    }

    private void runAbility(LivingEntity entity, Active a, MobDef.Ability ab, Player target) {
        String type = ab.type == null ? "" : ab.type.toUpperCase();
        switch (type) {
            case "HEAL": {
                double max = this.maxHealth(entity);
                entity.setHealth(Math.min(max, entity.getHealth() + Math.max(1.0, ab.heal)));
                entity.getWorld().spawnParticle(Particle.HEART, entity.getLocation().add(0, 1.5, 0), 6, 0.4, 0.4, 0.4, 0.01);
                break;
            }
            case "SLAM": {
                double radius = Math.max(1.0, ab.radius);
                double dmg = Math.max(0.5, ab.damage);
                boolean hit = false;
                for (Player p : entity.getWorld().getPlayers()) {
                    if (!p.isDead() && p.getLocation().distanceSquared(entity.getLocation()) <= radius * radius && entity.hasLineOfSight(p)) {
                        p.damage(dmg, entity);
                        hit = true;
                    }
                }
                if (hit || target != null) {
                    entity.getWorld().spawnParticle(Particle.EXPLOSION, entity.getLocation(), 1, 0.2, 0.2, 0.2, 0);
                    entity.getWorld().spawnParticle(Particle.CRIT, entity.getLocation().add(0, 0.5, 0), 12, radius * 0.4, 0.3, radius * 0.4, 0.05);
                }
                break;
            }
            case "TELEPORT": {
                if (target != null) {
                    double ang = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
                    double dist = 3.0 + ThreadLocalRandom.current().nextDouble() * 3.0;
                    Location to = target.getLocation().clone().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
                    int bx = to.getBlockX();
                    int bz = to.getBlockZ();
                    int by = entity.getWorld().getHighestBlockYAt(bx, bz) + 1;
                    Location dest = new Location(entity.getWorld(), bx + 0.5, by, bz + 0.5, entity.getLocation().getYaw(), 0f);
                    if (dest.getBlock().isLiquid() || dest.clone().add(0, 1, 0).getBlock().isLiquid()
                            || !dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
                        break;
                    }
                    entity.getWorld().spawnParticle(Particle.PORTAL, entity.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.1);
                    entity.teleport(dest);
                    entity.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.1);
                }
                break;
            }
            case "FIREBALL": {
                if (target != null) {
                    Vector dir = target.getEyeLocation().toVector().subtract(entity.getEyeLocation().toVector());
                    if (dir.lengthSquared() > 0.01) {
                        dir.normalize().multiply(0.65);
                        entity.getWorld().spawn(entity.getEyeLocation(), SmallFireball.class, fb -> {
                            fb.setShooter(entity);
                            fb.setDirection(dir);
                            fb.setIsIncendiary(false);
                        });
                    }
                }
                break;
            }
            case "SUMMON": {
                if (a.ticks / Math.max(1, ab.every) % 3 != 0) {
                    break;
                }
                MobDef minion = this.plugin.getMobRegistry().get(ab.mob);
                if (minion == null) {
                    break;
                }
                int amount = Math.max(1, Math.min(6, ab.amount));
                int nearby = 0;
                for (Entity e : entity.getNearbyEntities(16, 8, 16)) {
                    if (this.isCustom(e)) {
                        nearby++;
                    }
                }
                if (nearby >= 12) {
                    break;
                }
                for (int i = 0; i < amount; i++) {
                    double ang = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
                    double dist = 1.5 + ThreadLocalRandom.current().nextDouble() * 2.5;
                    Location loc = entity.getLocation().clone().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
                    loc.setY(entity.getWorld().getHighestBlockYAt(loc.getBlockX(), loc.getBlockZ()) + 1.0);
                    if (Math.abs(loc.getY() - entity.getLocation().getY()) > 3.0) {
                        loc.setY(entity.getLocation().getY());
                    }
                    this.spawn(minion, loc);
                    entity.getWorld().spawnParticle(Particle.SMOKE, loc.clone().add(0, 0.5, 0), 12, 0.3, 0.3, 0.3, 0.02);
                }
                break;
            }
            default:
                break;
        }
    }

    private Player nearestPlayer(LivingEntity entity, double range) {
        Player best = null;
        double bestSq = range * range;
        for (Player p : entity.getWorld().getPlayers()) {
            if (p.isDead() || !p.isValid()) {
                continue;
            }
            double d = p.getLocation().distanceSquared(entity.getLocation());
            if (d <= bestSq) {
                bestSq = d;
                best = p;
            }
        }
        return best;
    }

    public void handleDeath(LivingEntity entity, Player killer) {
        Active a = this.active.remove(entity.getUniqueId());
        for (Entity passenger : new ArrayList<>(entity.getPassengers())) {
            if (passenger instanceof ItemDisplay) {
                passenger.remove();
            }
        }
        MobDef def = a != null ? a.def : this.defOf(entity);
        if (a != null) {
            this.cleanup(a, true);
        }
        if (def == null) {
            return;
        }
        if (killer != null) {
            PlayerData data = this.plugin.getPlayerDataStore().get(killer);
            boolean boss = def.boss;
            this.plugin.getQuestService().progressKill(killer, def.id, boss);
            double luck = this.plugin.getCardService().luckMultiplier(data);
            int coins = ThreadLocalRandom.current().nextInt(Math.max(0, def.coinMin), Math.max(def.coinMin, def.coinMax) + 1);
            coins = (int) Math.round(coins * luck);
            if (coins > 0) {
                data.addCoins(coins);
            }
            killer.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Побеждён " + def.name + " <#64748B>· <#FBBF24>+" + coins + " монет <#64748B>· <#38BDF8>+" + def.xp + " опыта карты"));
            if (def.xp > 0) {
                this.plugin.getCardService().addXp(killer, def.xp);
            }
            if (boss) {
                Bukkit.broadcast(Text.parse("<#F87171>☠ <#CBD5E1>Босс " + def.name + " <#CBD5E1>пал от руки <#FBBF24>" + killer.getName() + "<#CBD5E1>!"));
            }
            this.plugin.getPlayerDataStore().save();
        }
    }

    public void cleanup(Active a, boolean skipEntity) {
        if (a.bar != null) {
            a.bar.removeAll();
            a.bar = null;
        }
        if (a.display != null) {
            Entity d = Bukkit.getEntity(a.display);
            if (d != null) {
                d.remove();
            }
            a.display = null;
        }
        if (!skipEntity) {
            Entity e = Bukkit.getEntity(a.uuid);
            if (e != null) {
                e.remove();
            }
        }
    }

    public void killAll() {
        int n = 0;
        for (Active a : new ArrayList<>(this.active.values())) {
            Entity e = Bukkit.getEntity(a.uuid);
            this.cleanup(a, false);
            if (e != null) {
                n++;
            }
        }
        this.active.clear();
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            for (LivingEntity le : new ArrayList<>(w.getLivingEntities())) {
                if (this.isCustom(le) && !le.isDead()) {
                    le.remove();
                    n++;
                }
            }
        }
        this.plugin.getLogger().info("Удалено кастомных мобов: " + n);
    }

    public int activeCount() {
        return this.active.size();
    }

    private void autoSpawn() {
        if (!this.plugin.getConfig().getBoolean("spawning.enabled", true)) {
            return;
        }
        List<MobDef> normal = this.plugin.getMobRegistry().normal();
        if (normal.isEmpty()) {
            return;
        }
        List<String> worlds = this.plugin.getConfig().getStringList("spawning.worlds");
        int maxPerPlayer = this.plugin.getConfig().getInt("spawning.max-per-player", 4);
        double radius = this.plugin.getConfig().getDouble("spawning.radius", 40);
        double minD = this.plugin.getConfig().getDouble("spawning.min-distance", 12);
        double maxD = this.plugin.getConfig().getDouble("spawning.max-distance", 28);
        double chance = this.plugin.getConfig().getDouble("spawning.chance", 0.6);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!worlds.isEmpty() && !worlds.contains(p.getWorld().getName())) {
                continue;
            }
            int nearby = 0;
            for (Entity e : p.getNearbyEntities(radius, radius / 2, radius)) {
                if (this.isCustom(e)) {
                    nearby++;
                }
            }
            if (nearby >= maxPerPlayer) {
                continue;
            }
            if (ThreadLocalRandom.current().nextDouble() > chance) {
                continue;
            }
            double ang = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
            double dist = minD + ThreadLocalRandom.current().nextDouble() * Math.max(1.0, maxD - minD);
            Location loc = p.getLocation().clone().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
            loc.setY(loc.getWorld().getHighestBlockYAt(loc.getBlockX(), loc.getBlockZ()) + 1.0);
            if (!loc.getBlock().isPassable() && !loc.clone().add(0, 1, 0).getBlock().isPassable()) {
                continue;
            }
            MobDef def = normal.get(ThreadLocalRandom.current().nextInt(normal.size()));
            this.spawn(def, loc);
        }
    }
}
