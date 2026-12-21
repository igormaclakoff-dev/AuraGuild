package ru.auracode.auraguild.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.util.Text;

public class PlayerListener implements Listener {
    private final AuraGuild plugin;

    public PlayerListener(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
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
            player.sendMessage(Text.parse(" <#CBD5E1>Тебе выдана личная <#FBBF24>карта авантюриста ранга F<#CBD5E1>. Выполняй задания мастера гильдии и побеждай монстров — карта будет расти, а ранг повышаться."));
            player.sendMessage(Text.parse(" <#CBD5E1>Команды: <#38BDF8>/guild<#CBD5E1>, <#38BDF8>/guild card<#CBD5E1>, <#38BDF8>/guild quests<#CBD5E1>, <#38BDF8>/guild stats<#CBD5E1>."));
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
        this.plugin.getDialogService().close(event.getPlayer());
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

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking() && this.plugin.getDialogService().isOpen(event.getPlayer())) {
            this.plugin.getDialogService().advance(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (this.plugin.getDialogService().isOpen(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getDialogService().advance(event.getPlayer());
        }
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        if (!this.plugin.getDialogService().isOpen(event.getPlayer())) {
            return;
        }
        if (this.plugin.getDialogService().isChoosing(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getDialogService().choose(event.getPlayer(), event.getNewSlot());
        }
    }
}
