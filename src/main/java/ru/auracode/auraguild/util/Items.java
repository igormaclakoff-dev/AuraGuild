package ru.auracode.auraguild.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.RankDef;

import java.util.ArrayList;
import java.util.List;

public final class Items {
    private Items() {
    }

    public static ItemStack cardItem(AuraGuild plugin, Player player, PlayerData data) {
        CardRank rank = plugin.getCardService().rank(data);
        RankDef def = plugin.getCardService().def(data);
        CardService.Stats s = plugin.getCardService().stats(data);
        CardRank nextRank = rank.next();
        RankDef nextDef = nextRank == null ? null : plugin.getRankRegistry().get(nextRank);
        long need = plugin.getCardService().xpNeeded(data);

        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setItemModel(new NamespacedKey(plugin, "card_" + rank.id()));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "card_item"), PersistentDataType.BYTE, (byte) 1);
            meta.displayName(Text.parse(rank.display() + " <#CBD5E1>Карта авантюриста"));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.parse("<#64748B>Владелец: <#FBBF24>" + player.getName()));
            lore.add(Text.parse("<#64748B>Ранг: " + rank.display() + " <#64748B>· <#CBD5E1>" + def.title));
            lore.add(Text.parse("<#64748B>Уровень карты: <#FBBF24>" + data.getCardLevel()));
            lore.add(Text.parse("<#64748B>Опыт: <#38BDF8>" + data.getCardXp() + "/" + need + " <#64748B>" + CardService.bar(plugin.getCardService().progress(data))));
            lore.add(Component.empty());
            lore.add(Text.parse("<#F87171>⚔ Атака: <#CBD5E1>" + s.attack()));
            lore.add(Text.parse("<#38BDF8>⛨ Защита: <#CBD5E1>" + s.defense()));
            lore.add(Text.parse("<#4ADE80>☀ Удача: <#CBD5E1>" + s.luck()));
            lore.add(Text.parse("<#FBBF24>✦ Сила: <#CBD5E1>" + plugin.getCardService().power(data)));
            lore.add(Component.empty());
            lore.add(Text.parse("<#64748B>" + def.description));
            lore.add(Component.empty());
            if (nextDef != null) {
                int diff = Math.max(0, nextDef.level - data.getCardLevel());
                lore.add(Text.parse("<#CBD5E1>Следующий ранг: " + nextRank.display() + " <#CBD5E1>" + nextDef.title + " <#64748B>(через " + diff + " ур.)"));
            } else {
                lore.add(Text.parse("<#FBBF24>Высший ранг гильдии достигнут!"));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isCardItem(AuraGuild plugin, ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(new NamespacedKey(plugin, "card_item"), PersistentDataType.BYTE);
    }

    /**
     * Выдаёт/обновляет физическую карту-документ в инвентаре игрока:
     * лишние копии удаляются, модель ранга синхронизируется.
     */
    public static void syncCardItem(AuraGuild plugin, Player player, PlayerData data) {
        if (player == null || data == null) {
            return;
        }
        ItemStack fresh = cardItem(plugin, player, data);
        PlayerInventory inv = player.getInventory();
        int kept = -1;
        for (int i = 0; i < 36; i++) {
            if (!isCardItem(plugin, inv.getItem(i))) {
                continue;
            }
            if (kept == -1) {
                kept = i;
                inv.setItem(i, fresh);
            } else {
                inv.setItem(i, null);
            }
        }
        if (kept == -1) {
            int empty = -1;
            for (int i = 0; i < 36; i++) {
                if (inv.getItem(i) == null) {
                    empty = i;
                    break;
                }
            }
            if (empty >= 0) {
                inv.setItem(empty, fresh);
            } else {
                player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>В инвентаре нет места для карты авантюриста — освободи слот."));
            }
        }
    }

    public static ItemStack head(Player player, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
            skull.displayName(Text.parse(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> lore = new ArrayList<>();
                for (String line : loreLines) {
                    lore.add(Text.parse(line));
                }
                skull.lore(lore);
            }
            item.setItemMeta(skull);
        }
        return item;
    }

    public static ItemStack icon(AuraGuild plugin, String model, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (model != null && !model.isBlank()) {
                meta.setItemModel(new NamespacedKey(plugin, model));
            }
            meta.displayName(Text.parse(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> lore = new ArrayList<>();
                for (String line : loreLines) {
                    lore.add(Text.parse(line));
                }
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack simple(Material material, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.parse(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> lore = new ArrayList<>();
                for (String line : loreLines) {
                    lore.add(Text.parse(line));
                }
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static String rankBadge(CardRank rank) {
        return rank.display();
    }
}
