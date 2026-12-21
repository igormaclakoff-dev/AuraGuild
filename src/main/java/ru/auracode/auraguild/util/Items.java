package ru.auracode.auraguild.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;

import java.util.ArrayList;
import java.util.List;

public final class Items {
    private Items() {
    }

    public static ItemStack cardItem(AuraGuild plugin, Card card, int copies, boolean owned) {
        ItemStack item = new ItemStack(owned ? Material.PAPER : Material.GRAY_DYE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (owned) {
                meta.setItemModel(new NamespacedKey(plugin, "card_" + card.getId()));
            }
            meta.displayName(Text.parse(card.getRank().display() + " <#CBD5E1>" + card.getName()));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.parse("<#64748B>Ранг: " + card.getRank().display()));
            lore.add(Text.parse("<#F87171>⚔ Атака: <#CBD5E1>" + card.getAttack()
                    + "  <#38BDF8>⛨ Защита: <#CBD5E1>" + card.getDefense()
                    + "  <#4ADE80>☀ Удача: <#CBD5E1>" + card.getLuck()));
            lore.add(Text.parse("<#FBBF24>✦ Сила: <#CBD5E1>" + card.getPower()));
            lore.add(Component.empty());
            lore.add(Text.parse("<#64748B>" + card.getDescription()));
            lore.add(Component.empty());
            if (owned) {
                lore.add(Text.parse("<#4ADE80>В коллекции: <#CBD5E1>×" + copies));
            } else {
                lore.add(Text.parse("<#F87171>Ещё не открыта"));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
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
