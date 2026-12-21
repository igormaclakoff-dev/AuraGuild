package ru.auracode.auraguild.core;

import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class CardService {
    private final AuraGuild plugin;

    public CardService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public CardRank rollRank() {
        double total = 0.0;
        for (CardRank r : CardRank.values()) {
            total += Math.max(0.0, this.plugin.getCardRegistry().weight(r));
        }
        if (total <= 0) {
            return CardRank.F;
        }
        double roll = ThreadLocalRandom.current().nextDouble() * total;
        double acc = 0.0;
        for (CardRank r : CardRank.values()) {
            acc += Math.max(0.0, this.plugin.getCardRegistry().weight(r));
            if (roll <= acc) {
                return r;
            }
        }
        return CardRank.F;
    }

    public Card rollCard(CardRank rank) {
        List<Card> pool = this.plugin.getCardRegistry().byRank(rank);
        if (pool.isEmpty()) {
            for (CardRank r : CardRank.values()) {
                pool = this.plugin.getCardRegistry().byRank(r);
                if (!pool.isEmpty()) {
                    break;
                }
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    public Card grant(Player player, String cardId) {
        Card card = this.plugin.getCardRegistry().get(cardId);
        if (card == null || player == null) {
            return null;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        int before = data.getCards().getOrDefault(card.getId(), 0);
        data.getCards().merge(card.getId(), 1, Integer::sum);
        String suffix = before > 0 ? " <#64748B>(повтор ×" + (before + 1) + ")" : " <#4ADE80>(новая!)";
        player.sendMessage(Text.parse("<#FBBF24>✦ <#CBD5E1>Карта в коллекции: " + card.getRank().display() + " " + card.getName() + suffix));
        this.plugin.getPlayerDataStore().save();
        return card;
    }

    public Card grantRandom(Player player, CardRank rank) {
        Card card = this.rollCard(rank);
        if (card == null) {
            return null;
        }
        return this.grant(player, card.getId());
    }

    public List<Card> draw(Player player, int requested) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        boolean multi = requested >= 10;
        int count = multi ? Math.max(1, this.plugin.getConfig().getInt("guild.draw.multi-count", 10)) : 1;
        long cost = multi
                ? this.plugin.getConfig().getLong("guild.draw.multi-cost", 900)
                : this.plugin.getConfig().getLong("guild.draw.single-cost", 100) * count;
        if (data.getCoins() < cost) {
            player.sendMessage(this.plugin.getMessages().component("messages.not-enough-coins",
                    "<#F87171>› <#CBD5E1>Недостаточно монет: нужно <#FBBF24>{cost}<#CBD5E1>.",
                    "cost", String.valueOf(cost)));
            return new ArrayList<>();
        }
        data.addCoins(-cost);
        List<Card> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CardRank rank = this.rollRank();
            Card card = this.rollCard(rank);
            if (card == null) {
                continue;
            }
            data.getCards().merge(card.getId(), 1, Integer::sum);
            result.add(card);
            this.plugin.getQuestService().onCardDrawn(player, card);
        }
        player.sendMessage(Text.parse("<#FBBF24>━━━ Призыв карт <#64748B>×" + count + " <#FBBF24>━ <#FBBF24>-" + cost + " монет <#FBBF24>━━━"));
        for (Card card : result) {
            player.sendMessage(Text.parse(" <#64748B>• " + card.getRank().display() + " " + card.getName()
                    + " <#64748B>[<#F87171>⚔" + card.getAttack() + " <#38BDF8>⛨" + card.getDefense()
                    + " <#4ADE80>☀" + card.getLuck() + "<#64748B>]"));
            player.sendMessage(Text.parse("   <#4ADE80>Карта добавлена в коллекцию <#64748B>(уже есть: "
                    + data.getCards().getOrDefault(card.getId(), 0) + ")"));
        }
        if (!result.isEmpty()) {
            player.sendActionBar(Text.parse("<#FBBF24>Призыв завершён <#64748B>· <#CBD5E1>вытянуто карт: <#38BDF8>" + result.size()));
        }
        this.plugin.getPlayerDataStore().save();
        return result;
    }

    public int copies(PlayerData data, String cardId) {
        return data.getCards().getOrDefault(cardId, 0);
    }

    public int uniqueCount(PlayerData data) {
        int n = 0;
        for (int v : data.getCards().values()) {
            if (v > 0) {
                n++;
            }
        }
        return n;
    }

    public int totalCount(PlayerData data) {
        int n = 0;
        for (int v : data.getCards().values()) {
            n += Math.max(0, v);
        }
        return n;
    }

    public Stats stats(PlayerData data) {
        int attack = 0, defense = 0, luck = 0;
        for (Map.Entry<String, Integer> e : data.getCards().entrySet()) {
            if (e.getValue() <= 0) {
                continue;
            }
            Card card = this.plugin.getCardRegistry().get(e.getKey());
            if (card == null) {
                continue;
            }
            attack += card.getAttack() * e.getValue();
            defense += card.getDefense() * e.getValue();
            luck += card.getLuck() * e.getValue();
        }
        return new Stats(attack, defense, luck);
    }

    public int power(PlayerData data) {
        Stats s = this.stats(data);
        return s.attack() + s.defense() + s.luck();
    }

    public CardRank adventurerRank(PlayerData data) {
        int power = this.power(data);
        CardRank result = CardRank.F;
        for (CardRank rank : CardRank.values()) {
            if (rank == CardRank.F) {
                continue;
            }
            int threshold = this.plugin.getConfig().getInt("guild.rank-thresholds." + rank.label(), Integer.MAX_VALUE);
            if (power >= threshold) {
                result = rank;
            }
        }
        return result;
    }

    public double bonusAttack(PlayerData data) {
        return this.stats(data).attack() * this.plugin.getConfig().getDouble("guild.bonuses.attack-per-point", 0.12);
    }

    public double damageReduction(PlayerData data) {
        double percent = this.stats(data).defense() * this.plugin.getConfig().getDouble("guild.bonuses.defense-percent-per-point", 0.4);
        double max = this.plugin.getConfig().getDouble("guild.bonuses.max-defense-percent", 50.0);
        return Math.min(max, Math.max(0.0, percent)) / 100.0;
    }

    public double luckMultiplier(PlayerData data) {
        return 1.0 + this.stats(data).luck() * this.plugin.getConfig().getDouble("guild.bonuses.luck-percent-per-point", 0.5) / 100.0;
    }

    public void describeCard(Player player, Card card) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        int copies = this.copies(data, card.getId());
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        player.sendMessage(Text.parse(" " + card.getRank().display() + " <#CBD5E1>" + card.getName() + " <#64748B>· <#CBD5E1>сила <#FBBF24>" + card.getPower()));
        player.sendMessage(Text.parse(" <#F87171>Атака: <#CBD5E1>" + card.getAttack() + "   <#38BDF8>Защита: <#CBD5E1>" + card.getDefense() + "   <#4ADE80>Удача: <#CBD5E1>" + card.getLuck()));
        player.sendMessage(Text.parse(" <#64748B>" + card.getDescription()));
        if (copies > 0) {
            player.sendMessage(Text.parse(" <#4ADE80>В коллекции: <#CBD5E1>×" + copies));
        } else {
            player.sendMessage(Text.parse(" <#F87171>Карта ещё не открыта."));
        }
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    public record Stats(int attack, int defense, int luck) {
    }
}
