package ru.auracode.auraguild.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.RankDef;
import ru.auracode.auraguild.util.Items;
import ru.auracode.auraguild.util.Text;

import java.util.List;

/**
 * Личная карта авантюриста: одна карта на игрока, хранится в профиле
 * (без инвентаря), открывается в виде меню с уникальной текстурой ранга.
 */
public class GuildGui implements Listener, InventoryHolder {
    public static final int SIZE = 45;
    private final AuraGuild plugin;
    private Inventory inventory;

    public GuildGui(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    public void openCard(Player player) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        CardService cs = this.plugin.getCardService();
        CardRank rank = cs.rank(data);
        RankDef def = cs.def(data);
        CardService.Stats s = cs.stats(data);
        CardRank nextRank = rank.next();
        RankDef nextDef = nextRank == null ? null : this.plugin.getRankRegistry().get(nextRank);
        long need = cs.xpNeeded(data);

        Inventory inv = Bukkit.createInventory(this, SIZE, Text.parse("<#FBBF24>Карта авантюриста"));
        ItemStack filler = Items.simple(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < SIZE; i++) {
            inv.setItem(i, filler);
        }
        // Оставляем свободным поле под крупную 3D-карту (слот 22, масштаб в модели 3.6)
        for (int i = 0; i < SIZE; i++) {
            int row = i / 9;
            int col = i % 9;
            if (row >= 1 && row <= 3 && col >= 2 && col <= 6) {
                inv.setItem(i, null);
            }
        }
        inv.setItem(18, Items.head(player, "<#FBBF24>" + player.getName(), List.of(
                "<#64748B>Владелец карты авантюриста",
                "<#64748B>Ранг: " + rank.display() + " <#64748B>· <#CBD5E1>" + def.title)));
        inv.setItem(22, Items.cardItem(this.plugin, player, data));
        inv.setItem(26, Items.simple(Material.BOOK, "<#FBBF24>Характеристики карты", List.of(
                "<#F87171>⚔ Атака: <#CBD5E1>" + s.attack() + " <#64748B>(+" + String.format("%.2f", cs.bonusAttack(data)) + " к урону)",
                "<#38BDF8>⛨ Защита: <#CBD5E1>" + s.defense() + " <#64748B>(-" + String.format("%.1f", cs.damageReduction(data) * 100.0) + "% урона)",
                "<#4ADE80>☀ Удача: <#CBD5E1>" + s.luck() + " <#64748B>(x" + String.format("%.2f", cs.luckMultiplier(data)) + " к награде)",
                "<#FBBF24>✦ Сила: <#CBD5E1>" + cs.power(data))));
        String nextLine;
        if (nextDef != null) {
            nextLine = "<#CBD5E1>Следующий ранг: " + nextRank.display() + " <#CBD5E1>" + nextDef.title + " <#64748B>(через " + Math.max(0, nextDef.level - data.getCardLevel()) + " ур.)";
        } else {
            nextLine = "<#FBBF24>Высший ранг гильдии достигнут!";
        }
        inv.setItem(36, Items.simple(Material.EXPERIENCE_BOTTLE, "<#FBBF24>Прогресс прокачки", List.of(
                "<#64748B>Уровень карты: <#FBBF24>" + data.getCardLevel(),
                "<#64748B>Опыт: <#38BDF8>" + data.getCardXp() + "/" + need + " <#64748B>" + CardService.bar(cs.progress(data)),
                nextLine,
                "<#64748B>Опыт дают задания гильдии и победы над монстрами.")));
        inv.setItem(40, Items.simple(Material.BARRIER, "<#F87171>Закрыть", List.of("<#64748B>Закрыть карту")));
        this.inventory = inv;
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuildGui)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == 40) {
            player.closeInventory();
            return;
        }
        if (slot == 22) {
            this.plugin.getCardService().describeCard(player);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof GuildGui) {
            event.setCancelled(true);
        }
    }
}
