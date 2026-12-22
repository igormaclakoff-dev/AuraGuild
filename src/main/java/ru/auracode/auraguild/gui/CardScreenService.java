package ru.auracode.auraguild.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.dialog.DialogFont;
import ru.auracode.auraguild.dialog.DialogOut;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.RankDef;
import ru.auracode.auraguild.util.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Полноэкранное меню карты авантюриста без инвентаря: рисуется поверх игры
 * через actionbar и кастомный шрифт mm:dialog. При открытии карточка
 * появляется с анимацией (масштаб, яркость, строки, звук).
 */
public class CardScreenService {
    private static final int[] LINE_LIFTS = {1, 2, 3, 8, 9};
    private static final int[] FRAME_HEIGHTS = {64, 108, 150, 188, 218, 240, 252, 240, 240};
    private static final int FRAME_COUNT = FRAME_HEIGHTS.length;
    private static final int CARD_GLYPH_BASE = 0xE000;
    private static final int ANIM_TICKS = 12;

    private final AuraGuild plugin;
    private final Map<UUID, Long> opened = new ConcurrentHashMap<>();
    private BukkitTask ticker;
    private long clock;

    public CardScreenService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.stop();
        this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (this.ticker != null) {
            this.ticker.cancel();
            this.ticker = null;
        }
        for (UUID id : new ArrayList<>(this.opened.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                p.sendActionBar(Component.empty());
            }
        }
        this.opened.clear();
    }

    public boolean isOpen(Player player) {
        return player != null && this.opened.containsKey(player.getUniqueId());
    }

    private void tick() {
        this.clock++;
        for (UUID id : new ArrayList<>(this.opened.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) {
                this.opened.remove(id);
                continue;
            }
            if (this.plugin.getDialogService() != null && this.plugin.getDialogService().isOpen(p)) {
                this.opened.remove(id);
                continue;
            }
            long age = this.clock - this.opened.get(id);
            if (age <= ANIM_TICKS) {
                this.render(p, (int) age);
            } else if ((age - ANIM_TICKS) % 4 == 0) {
                this.render(p, ANIM_TICKS);
            }
        }
    }

    public void open(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (this.plugin.getDialogService() != null) {
            this.plugin.getDialogService().close(player);
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        Items.syncCardItem(this.plugin, player, data);
        this.opened.put(player.getUniqueId(), this.clock);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.9f, 1.35f);
        this.render(player, 0);
    }

    public void close(Player player) {
        if (player == null) {
            return;
        }
        if (this.opened.remove(player.getUniqueId()) != null && player.isOnline()) {
            if (this.plugin.getDialogService() == null || !this.plugin.getDialogService().isOpen(player)) {
                player.sendActionBar(Component.empty());
            }
        }
    }

    private void render(Player player, int age) {
        if (!this.opened.containsKey(player.getUniqueId()) || !player.isOnline()) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        CardService cs = this.plugin.getCardService();
        CardRank rank = cs.rank(data);
        RankDef def = cs.def(data);
        CardService.Stats stats = cs.stats(data);
        long need = cs.xpNeeded(data);

        int frame = age >= ANIM_TICKS ? FRAME_COUNT - 1 : Math.min(FRAME_COUNT - 1, age * FRAME_COUNT / ANIM_TICKS);
        int height = FRAME_HEIGHTS[frame];
        int width = Math.round(height * 1.6f);
        int imageX = (DialogFont.PAGE_W - width) / 2;

        double t = Math.min(1.0, Math.max(0.0, age / (double) ANIM_TICKS));
        double eased = 1.0 - Math.pow(1.0 - t, 2.0);
        int shade = (int) Math.round(62 + 193 * eased);
        String tint = String.format("#%02X%02X%02X", shade, shade, shade);

        DialogOut out = new DialogOut();
        out.move(imageX);
        out.add(String.valueOf((char) (CARD_GLYPH_BASE + rank.ordinal() * FRAME_COUNT + frame)), tint);
        out.cursor = imageX + width;
        out.move(0);

        // Панель под карточкой в том же тоне, что и анимируемая картинка.
        out.add(String.valueOf((char) 62784), tint);
        out.cursor = 181;
        out.move(180);
        out.add(String.valueOf((char) 62787), tint);
        out.cursor = 361;
        out.move(12);
        out.add(String.valueOf((char) 62816), tint);
        out.cursor += 33;
        out.move(DialogFont.TEXT_X);

        String[] lines = {
                "<#FBBF24>Карта авантюриста <#64748B>- " + rank.display() + " <#CBD5E1>" + def.title,
                "<#CBD5E1>Владелец: <#FBBF24>" + player.getName() + " <#64748B>- <#CBD5E1>Ур. <#FBBF24>" + data.getCardLevel(),
                "<#38BDF8>Опыт: <#CBD5E1>" + data.getCardXp() + "/" + need + " " + progressBar(cs.progress(data)),
                "<#F87171>Атака: <#CBD5E1>" + stats.attack() + "  <#38BDF8>Защита: <#CBD5E1>" + stats.defense() + "  <#4ADE80>Удача: <#CBD5E1>" + stats.luck(),
                "<#64748B>Shift / F - закрыть меню"
        };
        int visible = age >= ANIM_TICKS ? lines.length : Math.min(lines.length, Math.max(0, (age - 1) / 2));
        for (int i = 0; i < visible; i++) {
            List<DialogFont.Cell> cells = DialogFont.parse(lines[i], DialogFont.DEFAULT_COLOR);
            cells = DialogFont.fitCells(cells, DialogFont.TEXT_W);
            out.move(DialogFont.TEXT_X);
            out.cells(cells, cells.size(), LINE_LIFTS[i]);
        }
        player.sendActionBar(out.build());
    }

    private static String progressBar(double progress) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, progress)) * 10.0);
        StringBuilder sb = new StringBuilder("<#FBBF24>[");
        for (int i = 0; i < 10; i++) {
            if (i == filled) {
                sb.append("<#64748B>");
            }
            sb.append(i < filled ? '#' : '.');
        }
        sb.append("<#FBBF24>]");
        return sb.toString();
    }
}
