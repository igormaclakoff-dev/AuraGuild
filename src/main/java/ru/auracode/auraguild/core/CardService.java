package ru.auracode.auraguild.core;

import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.RankDef;
import ru.auracode.auraguild.util.Items;
import ru.auracode.auraguild.util.Text;

public class CardService {
    private final AuraGuild plugin;

    public CardService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public RankDef def(PlayerData data) {
        return this.plugin.getRankRegistry().get(this.rank(data));
    }

    public CardRank rank(PlayerData data) {
        return data.getRank();
    }

    public int level(PlayerData data) {
        return data.getCardLevel();
    }

    public long xp(PlayerData data) {
        return data.getCardXp();
    }

    public long xpNeeded(int level) {
        return this.plugin.getRankRegistry().getBaseXp()
                + (long) Math.max(0, level - 1) * this.plugin.getRankRegistry().getStepXp();
    }

    public long xpNeeded(PlayerData data) {
        return this.xpNeeded(data.getCardLevel());
    }

    public double progress(PlayerData data) {
        long need = Math.max(1, this.xpNeeded(data));
        return Math.max(0.0, Math.min(1.0, (double) data.getCardXp() / need));
    }

    public int levelsUntilRank(PlayerData data, CardRank target) {
        RankDef def = this.plugin.getRankRegistry().get(target);
        return def == null ? 0 : Math.max(0, def.level - data.getCardLevel());
    }

    public long addXp(Player player, long amount) {
        if (player == null || amount <= 0) {
            return 0;
        }
        long scaled = Math.max(1, Math.round(amount * Math.max(0.1, this.plugin.getRankRegistry().getXpMultiplier())));
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        CardRank oldRank = data.getRank();
        data.addCardXp(scaled);
        int levelUps = 0;
        while (data.getCardXp() >= this.xpNeeded(data.getCardLevel()) && data.getCardLevel() < 1000) {
            long need = this.xpNeeded(data.getCardLevel());
            data.setCardXp(data.getCardXp() - need);
            data.setCardLevel(data.getCardLevel() + 1);
            levelUps++;
        }
        CardRank newRank = this.plugin.getRankRegistry().rankForLevel(data.getCardLevel());
        if (newRank != oldRank && newRank.atLeast(oldRank)) {
            data.setRank(newRank);
            RankDef d = this.plugin.getRankRegistry().get(newRank);
            player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            player.sendMessage(Text.parse("<#FBBF24>✦ Повышение ранга! <#CBD5E1>Твоя карта авантюриста теперь ранга " + newRank.display()));
            player.sendMessage(Text.parse(" <#CBD5E1>Новый титул: <#FBBF24>" + d.title));
            player.sendMessage(Text.parse(" <#4ADE80>Характеристики карты выросли!"));
            player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            player.showTitle(Title.title(
                    Text.parse("<#FBBF24>Повышение ранга!"),
                    Text.parse(newRank.display() + " <#CBD5E1>" + d.title)));
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }
        if (levelUps > 0) {
            player.sendMessage(Text.parse("<#4ADE80>▲ <#CBD5E1>Уровень карты повышен: <#FBBF24>" + data.getCardLevel()
                    + " <#64748B>(+" + scaled + " опыта карты)"));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.3f);
        }
        Items.syncCardItem(this.plugin, player, data);
        this.plugin.getPlayerDataStore().save();
        return scaled;
    }

    public Stats stats(PlayerData data) {
        RankDef def = this.def(data);
        int extra = Math.max(0, data.getCardLevel() - 1);
        int attack = def.attack + (int) Math.floor(extra * this.plugin.getRankRegistry().getPerLevelAttack());
        int defense = def.defense + (int) Math.floor(extra * this.plugin.getRankRegistry().getPerLevelDefense());
        int luck = def.luck + (int) Math.floor(extra * this.plugin.getRankRegistry().getPerLevelLuck());
        return new Stats(Math.max(1, attack), Math.max(0, defense), Math.max(0, luck));
    }

    public int power(PlayerData data) {
        Stats s = this.stats(data);
        return s.attack() + s.defense() + s.luck();
    }

    public double bonusAttack(PlayerData data) {
        return this.stats(data).attack() * this.plugin.getConfig().getDouble("guild.bonuses.attack-per-point", 0.25);
    }

    public double damageReduction(PlayerData data) {
        double percent = this.stats(data).defense() * this.plugin.getConfig().getDouble("guild.bonuses.defense-percent-per-point", 0.4);
        double max = this.plugin.getConfig().getDouble("guild.bonuses.max-defense-percent", 60.0);
        return Math.min(max, Math.max(0.0, percent)) / 100.0;
    }

    public double luckMultiplier(PlayerData data) {
        return 1.0 + this.stats(data).luck() * this.plugin.getConfig().getDouble("guild.bonuses.luck-percent-per-point", 0.5) / 100.0;
    }

    public void describeCard(Player player) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        RankDef def = this.def(data);
        Stats s = this.stats(data);
        CardRank rank = this.rank(data);
        RankDef next = this.plugin.getRankRegistry().next(rank);
        long need = this.xpNeeded(data);
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        player.sendMessage(Text.parse(" " + rank.display() + " <#CBD5E1>Карта авантюриста <#64748B>· <#FBBF24>" + def.title));
        player.sendMessage(Text.parse(" <#CBD5E1>Владелец: <#FBBF24>" + player.getName() + "   <#CBD5E1>Уровень карты: <#FBBF24>" + data.getCardLevel()));
        player.sendMessage(Text.parse(" <#CBD5E1>Опыт карты: <#38BDF8>" + data.getCardXp() + "/" + need + " <#64748B>" + bar(progress(data))) );
        player.sendMessage(Text.parse(" <#F87171>⚔ Атака: <#CBD5E1>" + s.attack() + "   <#38BDF8>⛨ Защита: <#CBD5E1>" + s.defense()
                + "   <#4ADE80>☀ Удача: <#CBD5E1>" + s.luck() + "   <#FBBF24>✦ Сила: <#CBD5E1>" + power(data)));
        player.sendMessage(Text.parse(" <#64748B>" + def.description));
        if (next != null) {
            int diff = Math.max(0, next.level - data.getCardLevel());
            player.sendMessage(Text.parse(" <#CBD5E1>Следующий ранг: " + next.rank.display() + " <#CBD5E1>" + next.title
                    + " <#64748B>(через " + diff + " ур.)"));
        } else {
            player.sendMessage(Text.parse(" <#FBBF24>Ты достиг высшего ранга гильдии!"));
        }
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    public static String bar(double progress) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, progress)) * 10);
        StringBuilder sb = new StringBuilder("<#FBBF24>");
        for (int i = 0; i < 10; i++) {
            if (i == filled) {
                sb.append("<#64748B>");
            }
            sb.append(i < filled ? '■' : '□');
        }
        return sb.toString();
    }

    public record Stats(int attack, int defense, int luck) {
    }
}
