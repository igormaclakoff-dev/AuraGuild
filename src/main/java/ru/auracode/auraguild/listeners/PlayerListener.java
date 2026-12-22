package ru.auracode.auraguild.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.util.Items;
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
        Items.syncCardItem(this.plugin, player, data);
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
            player.sendMessage(Text.parse(" <#CBD5E1>Тебе выдана личная <#FBBF24>карта авантюриста ранга F<#CBD5E1>. Нажми по ней ПКМ, чтобы открыть карту, выполняй задания мастера гильдии и побеждай монстров — карта будет расти, а ранг повышаться."));
            player.sendMessage(Text.parse(" <#CBD5E1>Команды: <#38BDF8>/guild<#CBD5E1>, <#38BDF8>/guild card<#CBD5E1>, <#38BDF8>/guild quests<#CBD5E1>, <#38BDF8>/guild stats<#CBD5E1>."));
            player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        }, 30L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getCardScreen().close(event.getPlayer());
        this.plugin.getDialogService().close(event.getPlayer());
        this.plugin.getPlayerDataStore().save();
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!this.plugin.getNpcService().isNpc(event.getRightClicked())) {
            return;
        }
        event.setCancelled(true);
        this.plugin.getCardScreen().close(event.getPlayer());
        this.plugin.getDialogService().openMain(event.getPlayer());
    }

    @EventHandler
    public void onInteractItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!Items.isCardItem(this.plugin, event.getItem())) {
            return;
        }
        event.setCancelled(true);
        this.plugin.getCardScreen().open(event.getPlayer());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (this.plugin.getCardScreen().isOpen(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getCardScreen().close(event.getPlayer());
            return;
        }
        if (Items.isCardItem(this.plugin, event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            this.plugin.getCardScreen().close(player);
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }
        if (this.plugin.getCardScreen().isOpen(event.getPlayer())) {
            this.plugin.getCardScreen().close(event.getPlayer());
            return;
        }
        if (this.plugin.getDialogService().isOpen(event.getPlayer())) {
            this.plugin.getDialogService().advance(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (this.plugin.getCardScreen().isOpen(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getCardScreen().close(event.getPlayer());
            return;
        }
        if (this.plugin.getDialogService().isOpen(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getDialogService().advance(event.getPlayer());
        }
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        if (this.plugin.getCardScreen().isOpen(event.getPlayer())) {
            return;
        }
        if (!this.plugin.getDialogService().isOpen(event.getPlayer())) {
            return;
        }
        if (this.plugin.getDialogService().isChoosing(event.getPlayer())) {
            event.setCancelled(true);
            this.plugin.getDialogService().choose(event.getPlayer(), event.getNewSlot());
        }
    }
}
