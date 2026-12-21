package ru.auracode.auraguild.listeners;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.projectiles.ProjectileSource;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.PlayerData;

public class CombatListener implements Listener {
    private final AuraGuild plugin;

    public CombatListener(AuraGuild plugin) {
        this.plugin = plugin;
    }

    private Player resolvePlayer(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player p) {
                return p;
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        Player attacker = this.resolvePlayer(event.getDamager());
        if (attacker != null && this.plugin.getMobService().isCustom(victim)) {
            PlayerData data = this.plugin.getPlayerDataStore().get(attacker);
            double bonus = this.plugin.getCardService().bonusAttack(data);
            if (bonus > 0) {
                event.setDamage(event.getDamage() + bonus);
            }
            return;
        }
        if (victim instanceof Player player && this.plugin.getMobService().isCustom(event.getDamager())) {
            PlayerData data = this.plugin.getPlayerDataStore().get(player);
            double reduction = this.plugin.getCardService().damageReduction(data);
            if (reduction > 0) {
                event.setDamage(event.getDamage() * (1.0 - reduction));
            }
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!this.plugin.getMobService().isCustom(entity)) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        Player killer = entity.getKiller();
        if (killer == null && event.getDamageSource() != null && event.getDamageSource().getCausingEntity() instanceof Player p) {
            killer = p;
        }
        MobDef def = this.plugin.getMobService().defOf(entity);
        this.plugin.getMobService().handleDeath(entity, killer);
        if (def != null && def.boss && killer != null) {
            Bukkit.getLogger().info("[AuraGuild] Босс " + def.id + " побеждён игроком " + killer.getName());
        }
    }
}
