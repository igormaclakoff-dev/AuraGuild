package ru.auracode.auraguild.core;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class QuestService {
    private final AuraGuild plugin;
    private BukkitTask hudTask;

    public QuestService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public void startHudTask() {
        int interval = Math.max(10, this.plugin.getConfig().getInt("guild.quests.hud-interval-ticks", 20));
        this.hudTask = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            if (!this.plugin.getConfig().getBoolean("guild.quests.actionbar-hud", true)) {
                return;
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                this.sendHud(online);
            }
        }, interval, interval);
    }

    public void stopHudTask() {
        if (this.hudTask != null) {
            this.hudTask.cancel();
            this.hudTask = null;
        }
    }

    public QuestDef currentStory(PlayerData data) {
        for (QuestDef q : this.plugin.getQuestRegistry().story()) {
            if (!data.getCompleted().containsKey(q.id)) {
                return q;
            }
        }
        return null;
    }

    public long cooldownRemaining(PlayerData data, QuestDef q) {
        Long last = data.getCompleted().get(q.id);
        if (last == null || q.cooldownSeconds <= 0) {
            return 0;
        }
        long remain = q.cooldownSeconds * 1000L - (System.currentTimeMillis() - last);
        return Math.max(0, remain);
    }

    public boolean isAvailable(PlayerData data, QuestDef q) {
        if (q == null || data.getActive().containsKey(q.id)) {
            return false;
        }
        if (q.isStory()) {
            if (data.getCompleted().containsKey(q.id)) {
                return false;
            }
            return q.requires == null || q.requires.isBlank() || data.getCompleted().containsKey(q.requires);
        }
        return this.cooldownRemaining(data, q) <= 0;
    }

    public boolean accept(Player player, QuestDef q) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        if (q == null) {
            return false;
        }
        if (data.getActive().containsKey(q.id)) {
            player.sendMessage(Text.parse("<#FBBF24>› <#CBD5E1>Задание «" + q.title + "» уже взято."));
            return false;
        }
        if (!this.isAvailable(data, q)) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Задание «" + q.title + "» сейчас недоступно."));
            return false;
        }
        int max = this.plugin.getConfig().getInt("guild.quests.max-active", 6);
        if (data.getActive().size() >= max) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Достигнут лимит активных заданий: <#FBBF24>" + max + "<#CBD5E1>."));
            return false;
        }
        data.getActive().put(q.id, new PlayerData.QuestProgress());
        if (data.getTracked() == null || !data.getActive().containsKey(data.getTracked())) {
            data.setTracked(q.id);
        }
        this.plugin.getPlayerDataStore().save();
        player.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Задание взято: " + q.title + " <#64748B>— <#CBD5E1>" + q.description));
        this.sendHud(player);
        return true;
    }

    public int current(Player player, PlayerData data, QuestDef q, int idx) {
        QuestDef.Objective o = q.objectives.get(idx);
        if (o.type == QuestDef.ObjectiveType.OWN_CARD) {
            int count = 0;
            if (o.target.startsWith("rank:")) {
                CardRank min = CardRank.parse(o.target.substring(5));
                for (Map.Entry<String, Integer> e : data.getCards().entrySet()) {
                    Card card = this.plugin.getCardRegistry().get(e.getKey());
                    if (card != null && card.getRank().atLeast(min)) {
                        count += Math.max(0, e.getValue());
                    }
                }
            } else {
                count = data.getCards().getOrDefault(o.target, 0);
            }
            return Math.min(o.amount, count);
        }
        PlayerData.QuestProgress qp = data.getActive().get(q.id);
        if (qp == null) {
            return 0;
        }
        return Math.min(o.amount, qp.progress.getOrDefault(idx, 0));
    }

    public boolean isComplete(Player player, PlayerData data, QuestDef q) {
        for (int i = 0; i < q.objectives.size(); i++) {
            if (this.current(player, data, q, i) < q.objectives.get(i).amount) {
                return false;
            }
        }
        return true;
    }

    public void progressKill(Player killer, String mobId, boolean boss) {
        if (killer == null) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(killer);
        boolean changed = false;
        for (Map.Entry<String, PlayerData.QuestProgress> entry : new ArrayList<>(data.getActive().entrySet())) {
            QuestDef q = this.plugin.getQuestRegistry().get(entry.getKey());
            if (q == null) {
                continue;
            }
            boolean wasComplete = this.isComplete(killer, data, q);
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective o = q.objectives.get(i);
                boolean match = false;
                if (o.type == QuestDef.ObjectiveType.KILL_MOB) {
                    match = o.target.equalsIgnoreCase(mobId);
                } else if (o.type == QuestDef.ObjectiveType.KILL_BOSS) {
                    match = boss && o.target.equalsIgnoreCase(mobId);
                } else if (o.type == QuestDef.ObjectiveType.KILL_ANY) {
                    match = "any".equalsIgnoreCase(o.target)
                            || ("boss".equalsIgnoreCase(o.target) && boss)
                            || ("mob".equalsIgnoreCase(o.target) && !boss);
                }
                if (match) {
                    int cur = entry.getValue().progress.getOrDefault(i, 0);
                    if (cur < o.amount) {
                        entry.getValue().progress.put(i, cur + 1);
                        changed = true;
                    }
                }
            }
            if (!wasComplete && this.isComplete(killer, data, q)) {
                killer.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Все цели задания " + q.title + " выполнены! <#64748B>Сдайте его мастеру гильдии."));
            }
        }
        if (changed) {
            this.plugin.getPlayerDataStore().save();
            this.sendHud(killer);
        }
    }

    public void onCardDrawn(Player player, Card card) {
        if (player == null || card == null) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        boolean changed = false;
        for (Map.Entry<String, PlayerData.QuestProgress> entry : new ArrayList<>(data.getActive().entrySet())) {
            QuestDef q = this.plugin.getQuestRegistry().get(entry.getKey());
            if (q == null) {
                continue;
            }
            boolean wasComplete = this.isComplete(player, data, q);
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective o = q.objectives.get(i);
                if (o.type != QuestDef.ObjectiveType.DRAW_CARD) {
                    continue;
                }
                boolean match = "any".equalsIgnoreCase(o.target);
                if (!match && o.target.startsWith("rank:")) {
                    CardRank min = CardRank.parse(o.target.substring(5));
                    match = card.getRank().atLeast(min);
                }
                if (match) {
                    int cur = entry.getValue().progress.getOrDefault(i, 0);
                    if (cur < o.amount) {
                        entry.getValue().progress.put(i, cur + 1);
                        changed = true;
                    }
                }
            }
            if (!wasComplete && this.isComplete(player, data, q)) {
                player.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Все цели задания " + q.title + " выполнены! <#64748B>Сдайте его мастеру гильдии."));
            }
        }
        if (changed) {
            this.plugin.getPlayerDataStore().save();
            this.sendHud(player);
        }
    }

    public boolean turnIn(Player player, QuestDef q) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        if (q == null || !data.getActive().containsKey(q.id)) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Это задание не взято."));
            return false;
        }
        if (!this.isComplete(player, data, q)) {
            player.sendMessage(Text.parse("<#FBBF24>› <#CBD5E1>Задание ещё не выполнено."));
            return false;
        }
        data.getActive().remove(q.id);
        data.getCompleted().put(q.id, System.currentTimeMillis());
        if (q.id.equals(data.getTracked())) {
            data.setTracked(data.getActive().isEmpty() ? null : data.getActive().keySet().iterator().next());
        }
        double luck = this.plugin.getCardService().luckMultiplier(data);
        long coins = Math.round(q.coins * luck);
        data.addCoins(coins);
        data.addGuildXp(q.xp);
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        player.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Задание сдано: " + q.title));
        player.sendMessage(Text.parse(" <#FBBF24>+ " + coins + " монет   <#38BDF8>+ " + q.xp + " опыта гильдии"));
        for (CardRank rank : q.cardRewards) {
            Card card = this.plugin.getCardService().grantRandom(player, rank);
            if (card != null) {
                player.sendMessage(Text.parse(" <#FBBF24>✦ Награда-карта: " + card.getRank().display() + " " + card.getName()));
            }
        }
        for (String cardId : q.guaranteedCards) {
            Card card = this.plugin.getCardService().grant(player, cardId);
            if (card != null) {
                player.sendMessage(Text.parse(" <#FBBF24>✦ Гарантированная карта: " + card.getRank().display() + " " + card.getName()));
            }
        }
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        this.plugin.getPlayerDataStore().save();
        this.sendHud(player);
        return true;
    }

    public String objectiveName(QuestDef.Objective o) {
        switch (o.type) {
            case KILL_MOB, KILL_BOSS: {
                MobDef mob = this.plugin.getMobRegistry().get(o.target);
                return mob == null ? o.target : mob.name;
            }
            case KILL_ANY: {
                if ("boss".equalsIgnoreCase(o.target)) {
                    return "Побеждённые боссы";
                }
                return "Побеждённые монстры";
            }
            case OWN_CARD: {
                if (o.target.startsWith("rank:")) {
                    return "Карты ранга " + CardRank.parse(o.target.substring(5)).display() + " <#CBD5E1>и выше";
                }
                Card card = this.plugin.getCardRegistry().get(o.target);
                return "Карта " + (card == null ? o.target : card.getName());
            }
            case DRAW_CARD: {
                if (o.target.startsWith("rank:")) {
                    return "Призыв карт ранга " + CardRank.parse(o.target.substring(5)).display() + " <#CBD5E1>и выше";
                }
                return "Призыв карт";
            }
            default:
                return "Цель";
        }
    }

    public List<String> progressLines(Player player, PlayerData data, QuestDef q) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective o = q.objectives.get(i);
            int cur = this.current(player, data, q, i);
            String color = cur >= o.amount ? "#4ADE80>✔ " : "#CBD5E1>• ";
            lines.add("<" + color + this.objectiveName(o) + " <#64748B>— <#CBD5E1>" + cur + "/" + o.amount);
        }
        return lines;
    }

    public void sendHud(Player player) {
        if (!this.plugin.getConfig().getBoolean("guild.quests.actionbar-hud", true)) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        String tracked = data.getTracked();
        if (tracked == null || !data.getActive().containsKey(tracked)) {
            return;
        }
        QuestDef q = this.plugin.getQuestRegistry().get(tracked);
        if (q == null) {
            return;
        }
        StringBuilder sb = new StringBuilder("<#FBBF24>Квест: <#CBD5E1>" + q.title + " <#64748B>» ");
        for (int i = 0; i < q.objectives.size(); i++) {
            if (i > 0) {
                sb.append("<#64748B> · ");
            }
            QuestDef.Objective o = q.objectives.get(i);
            int cur = this.current(player, data, q, i);
            String color = cur >= o.amount ? "<#4ADE80>" : "<#CBD5E1>";
            sb.append(color).append(this.objectiveName(o)).append(" ").append(cur).append("/").append(o.amount);
        }
        player.sendActionBar(Text.parse(sb.toString()));
    }

    public void resetQuest(Player target, String questId) {
        PlayerData data = this.plugin.getPlayerDataStore().get(target);
        data.getActive().remove(questId);
        data.getCompleted().remove(questId);
        if (questId.equals(data.getTracked())) {
            data.setTracked(data.getActive().isEmpty() ? null : data.getActive().keySet().iterator().next());
        }
        this.plugin.getPlayerDataStore().save();
    }

    public void resetAll(Player target) {
        PlayerData data = this.plugin.getPlayerDataStore().get(target);
        data.getActive().clear();
        data.getCompleted().clear();
        data.setTracked(null);
        this.plugin.getPlayerDataStore().save();
    }

    public boolean completeAdmin(Player target, QuestDef q) {
        PlayerData data = this.plugin.getPlayerDataStore().get(target);
        PlayerData.QuestProgress qp = data.getActive().computeIfAbsent(q.id, k -> new PlayerData.QuestProgress());
        for (int i = 0; i < q.objectives.size(); i++) {
            if (q.objectives.get(i).type != QuestDef.ObjectiveType.OWN_CARD) {
                qp.progress.put(i, q.objectives.get(i).amount);
            }
        }
        return this.turnIn(target, q);
    }
}
