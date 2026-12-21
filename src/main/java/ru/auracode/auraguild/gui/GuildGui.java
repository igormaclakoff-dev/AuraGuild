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
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.util.Items;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Коллекция карт: карточки не лежат в инвентаре — они хранятся в профиле игрока
 * и открываются в виде меню с уникальной текстурой item_model auraguild:card_<id>.
 */
public class GuildGui implements Listener, InventoryHolder {
    public static final int SIZE = 54;
    private final AuraGuild plugin;
    private Inventory inventory;
    private int page;
    private List<Card> view = new ArrayList<>();
    private static final int[] CARD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    public GuildGui(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    public void openCollection(Player player, int page) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        List<Card> all = new ArrayList<>(this.plugin.getCardRegistry().all());
        all.sort(Comparator.comparingInt((Card c) -> c.getRank().tier()).thenComparingInt(Card::getPower).thenComparing(Card::getId));
        int perPage = CARD_SLOTS.length;
        int maxPage = Math.max(1, (all.size() + perPage - 1) / perPage);
        this.page = Math.max(0, Math.min(maxPage - 1, page));
        this.view = all;
        Inventory inv = Bukkit.createInventory(this, SIZE, Text.parse("<#FBBF24>Коллекция карт <#64748B>· <#CBD5E1>стр. " + (this.page + 1) + "/" + maxPage));
        ItemStack filler = Items.simple(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < SIZE; i++) {
            inv.setItem(i, filler);
        }
        int start = this.page * perPage;
        for (int i = 0; i < perPage && start + i < all.size(); i++) {
            Card card = all.get(start + i);
            int copies = this.plugin.getCardService().copies(data, card.getId());
            inv.setItem(CARD_SLOTS[i], Items.cardItem(this.plugin, card, copies, copies > 0));
        }
        inv.setItem(45, Items.simple(Material.ARROW, "<#FBBF24>‹ Назад", List.of("<#64748B>Предыдущая страница")));
        inv.setItem(49, Items.simple(Material.PAPER, "<#FBBF24>Статистика", List.of(
                "<#CBD5E1>Уникальных карт: <#FBBF24>" + this.plugin.getCardService().uniqueCount(data) + "/" + all.size(),
                "<#CBD5E1>Всего карт: <#FBBF24>" + this.plugin.getCardService().totalCount(data),
                "<#CBD5E1>Ранг авантюриста: " + this.plugin.getCardService().adventurerRank(data).display())));
        inv.setItem(53, Items.simple(Material.BARRIER, "<#F87171>Закрыть", List.of("<#64748B>Закрыть коллекцию")));
        inv.setItem(50, Items.simple(Material.ARROW, "<#FBBF24>Вперёд ›", List.of("<#64748B>Следующая страница")));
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
        if (slot == 45) {
            if (this.page > 0) {
                this.openCollection(player, this.page - 1);
            }
            return;
        }
        if (slot == 50) {
            int perPage = CARD_SLOTS.length;
            int maxPage = Math.max(1, (this.view.size() + perPage - 1) / perPage);
            if (this.page + 1 < maxPage) {
                this.openCollection(player, this.page + 1);
            }
            return;
        }
        if (slot == 53) {
            player.closeInventory();
            return;
        }
        for (int i = 0; i < CARD_SLOTS.length; i++) {
            if (CARD_SLOTS[i] == slot) {
                int idx = this.page * CARD_SLOTS.length + i;
                if (idx < this.view.size()) {
                    Card card = this.view.get(idx);
                    this.plugin.getCardService().describeCard(player, card);
                }
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof GuildGui) {
            event.setCancelled(true);
        }
    }
}
