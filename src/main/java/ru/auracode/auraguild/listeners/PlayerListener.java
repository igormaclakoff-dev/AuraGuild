package ru.auracode.auraguild.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.util.Text;

public class PlayerListener implements Listener {
    private final AuraGuild plugin;

    public PlayerListener(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.plugin.getPlayerDataStore().get(player);
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            this.plugin.getQuestService().sendHud(player);
            if (player.hasPlayedBefore()) {
                return;
            }
            player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            player.sendMessage(Text.parse("<#FBBF24>Гильдия авантюристов <#CBD5E1>приветствует тебя, <#FBBF24>" + player.getName() + "<#CBD5E1>!"));
            player.sendMessage(Text.parse(" <#CBD5E1>Найди <#FBBF24>мастера гильдии<#CBD5E1> и поговори с ним, чтобы получить первое задание."));
            player.sendMessage(Text.parse(" <#CBD5E1>Команды: <#38BDF8>/guild<#CBD5E1>, <#38BDF8>/guild cards<#CBD5E1>, <#38BDF8>/guild draw<#CBD5E1>, <#38BDF8>/guild quests<#CBD5E1>."));
            player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        }, 30L);
        if (this.plugin.getResourcePack().isAuto(player)) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
                if (player.isOnline()) {
                    this.plugin.getResourcePack().send(player);
                }
            }, 40L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getPlayerDataStore().save();
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!this.plugin.getNpcService().isNpc(event.getRightClicked())) {
            return;
        }
        event.setCancelled(true);
        this.plugin.getDialogService().openMain(event.getPlayer());
    }
}
