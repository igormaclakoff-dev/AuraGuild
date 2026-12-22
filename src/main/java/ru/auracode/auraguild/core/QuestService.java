package ru.auracode.auraguild.core;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;

public class QuestService {
    private final AuraGuild plugin;
    private BukkitTask hudTask;

    public QuestService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public void startHudTask() {
        this.stopHudTask();
        int interval = Math.max(5, this.plugin.getConfig().getInt("guild.quests.hud-interval-ticks", 20));
        this.hudTask = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                this.sendHud(p);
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
            if (data.getCompleted().containsKey(q.id)) {
                continue;
            }
            if (q.requires != null && !q.requires.isBlank() && !data.getCompleted().containsKey(q.requires)) {
                continue;
            }
            return q;
        }
        return null;
    }

    public long cooldownRemaining(PlayerData data, QuestDef q) {
        if (q == null || q.cooldownSeconds <= 0) {
            return 0;
        }
        Long done = data.getCompleted().get(q.id);
        if (done == null) {
            return 0;
        }
        long ready = done + q.cooldownSeconds * 1000L;
        return Math.max(0, ready - System.currentTimeMillis());
    }

    public boolean isAvailable(PlayerData data, QuestDef q) {
        if (q == null) {
            return false;
        }
        if (data.getActive().containsKey(q.id)) {
            return false;
        }
        if (q.requires != null && !q.requires.isBlank() && !data.getCompleted().containsKey(q.requires)) {
            return false;
        }
        if (this.cooldownRemaining(data, q) > 0) {
            return false;
        }
        if (q.isStory()) {
            return this.currentStory(data) == q;
        }
        return true;
    }

    public boolean accept(Player player, QuestDef q) {
        if (player == null || q == null) {
            return false;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        if (!this.isAvailable(data, q)) {
            return false;
        }
        int max = Math.max(1, this.plugin.getConfig().getInt("guild.quests.max-active", 6));
        if (data.getActive().size() >= max) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Достигнут лимит активных заданий (<#FBBF24>" + max + "<#CBD5E1>). Сдай что-нибудь или откажись от задания."));
            return false;
        }
        data.getActive().put(q.id, new PlayerData.QuestProgress());
        if (data.getTracked() == null) {
            data.setTracked(q.id);
        }
        this.plugin.getPlayerDataStore().save();
        player.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Задание взято: " + q.title));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.8f, 1.1f);
        this.sendHud(player);
        return true;
    }

    public int current(PlayerData data, QuestDef q, int index) {
        if (data == null || q == null || index < 0 || index >= q.objectives.size()) {
            return 0;
        }
        PlayerData.QuestProgress qp = data.getActive().get(q.id);
        if (qp == null) {
            return 0;
        }
        return Math.min(q.objectives.get(index).amount, qp.progress.getOrDefault(index, 0));
    }

    public int current(Player player, PlayerData data, QuestDef q, int index) {
        return this.current(data, q, index);
    }

    public boolean isComplete(Player player, PlayerData data, QuestDef q) {
        if (q == null || data == null || !data.getActive().containsKey(q.id)) {
            return false;
        }
        for (int i = 0; i < q.objectives.size(); i++) {
            if (this.current(data, q, i) < q.objectives.get(i).amount) {
                return false;
            }
        }
        return true;
    }

    public boolean isComplete(QuestDef q, PlayerData data) {
        if (q == null || data == null || !data.getActive().containsKey(q.id)) {
            return false;
        }
        for (int i = 0; i < q.objectives.size(); i++) {
            if (this.current(data, q, i) < q.objectives.get(i).amount) {
                return false;
            }
        }
        return true;
    }

    public void progressKill(Player player, String mobId, boolean boss) {
        if (player == null || mobId == null) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        boolean changed = false;
        for (String id : new ArrayList<>(data.getActive().keySet())) {
            QuestDef q = this.plugin.getQuestRegistry().get(id);
            if (q == null) {
                continue;
            }
            PlayerData.QuestProgress qp = data.getActive().get(id);
            if (qp == null) {
                continue;
            }
            boolean wasDone = this.isComplete(player, data, q);
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective obj = q.objectives.get(i);
                boolean match = switch (obj.type) {
                    case KILL_MOB -> obj.target.equalsIgnoreCase(mobId);
                    case KILL_BOSS -> boss && (obj.target.equalsIgnoreCase(mobId) || obj.target.equalsIgnoreCase("boss") || obj.target.equalsIgnoreCase("any"));
                    case KILL_ANY -> "boss".equalsIgnoreCase(obj.target) ? boss
                            : ("any".equalsIgnoreCase(obj.target) || obj.target.isBlank() || obj.target.equalsIgnoreCase(mobId));
                };
                if (!match) {
                    continue;
                }
                int cur = qp.progress.getOrDefault(i, 0);
                if (cur < obj.amount) {
                    qp.progress.put(i, cur + 1);
                    changed = true;
                }
            }
            if (!wasDone && this.isComplete(player, data, q)) {
                player.sendMessage(Text.parse("<#4ADE80>✔ <#CBD5E1>Задание выполнено: " + q.title + " <#64748B>— вернись к мастеру гильдии!"));
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            }
        }
        if (changed) {
            this.plugin.getPlayerDataStore().save();
        }
        this.sendHud(player);
    }

    public boolean turnIn(Player player, QuestDef q) {
        if (player == null || q == null) {
            return false;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        if (!data.getActive().containsKey(q.id)) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Это задание не взято."));
            return false;
        }
        if (!this.isComplete(player, data, q)) {
            player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Задание ещё не выполнено."));
            return false;
        }
        data.getActive().remove(q.id);
        data.getCompleted().put(q.id, System.currentTimeMillis());
        if (q.id.equals(data.getTracked())) {
            data.setTracked(null);
        }
        double luck = this.plugin.getCardService().luckMultiplier(data);
        long coins = Math.max(0, Math.round(q.coins * luck));
        data.addCoins(coins);
        this.plugin.getPlayerDataStore().save();
        player.sendMessage(Text.parse("<#64748B>━━━ <#FBBF24>Задание сдано <#64748B>━━━"));
        player.sendMessage(Text.parse(" " + q.title));
        player.sendMessage(Text.parse(" <#CBD5E1>Награда: <#FBBF24>+" + coins + " монет <#64748B>· <#38BDF8>+" + q.xp + " опыта карты"));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.1f);
        if (q.xp > 0) {
            this.plugin.getCardService().addXp(player, q.xp);
        }
        this.sendHud(player);
        return true;
    }

    public String objectiveName(QuestDef q) {
        if (q == null) {
            return "Цель";
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective obj = q.objectives.get(i);
            String target;
            switch (obj.type) {
                case KILL_BOSS -> target = "Босс: " + this.mobName(obj.target);
                case KILL_ANY -> target = "boss".equalsIgnoreCase(obj.target) || "any".equalsIgnoreCase(obj.target) || obj.target.isBlank()
                        ? "Любой босс" : "Убить: " + this.mobName(obj.target);
                default -> target = "Убить: " + this.mobName(obj.target);
            }
            parts.add(target);
        }
        return String.join(", ", parts);
    }

    private String mobName(String id) {
        MobDef def = this.plugin.getMobRegistry().get(id);
        return def == null ? id : def.name;
    }

    public void progressKill(Player player, MobDef def) {
        if (def != null) {
            this.progressKill(player, def.id, def.boss);
        }
    }

    public List<String> progressLines(Player player, PlayerData data, QuestDef q) {
        List<String> lines = new ArrayList<>();
        if (q == null) {
            return lines;
        }
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective obj = q.objectives.get(i);
            int cur = this.current(data, q, i);
            boolean done = cur >= obj.amount;
            String target = switch (obj.type) {
                case KILL_BOSS -> "Босс: " + this.mobName(obj.target);
                case KILL_ANY -> "boss".equalsIgnoreCase(obj.target) || "any".equalsIgnoreCase(obj.target) || obj.target.isBlank()
                        ? "Любой босс" : "Убить: " + this.mobName(obj.target);
                default -> "Убить: " + this.mobName(obj.target);
            };
            lines.add((done ? "<#4ADE80>✔ " : "<#64748B>• ") + "<#CBD5E1>" + target + ": "
                    + (done ? "<#4ADE80>" : "<#FBBF24>") + cur + "<#64748B>/" + obj.amount);
        }
        return lines;
    }

    public void sendHud(Player player) {
        if (player == null || !player.isOnline() || !this.plugin.getConfig().getBoolean("guild.quests.actionbar-hud", true)) {
            return;
        }
        if (this.plugin.getDialogService() != null && this.plugin.getDialogService().isOpen(player)) {
            return;
        }
        if (this.plugin.getCardScreen() != null && this.plugin.getCardScreen().isOpen(player)) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        QuestDef q = null;
        if (data.getTracked() != null && data.getActive().containsKey(data.getTracked())) {
            q = this.plugin.getQuestRegistry().get(data.getTracked());
        }
        if (q == null && !data.getActive().isEmpty()) {
            q = this.plugin.getQuestRegistry().get(data.getActive().keySet().iterator().next());
        }
        if (q == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<#FBBF24>").append(q.title);
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective obj = q.objectives.get(i);
            int cur = this.current(data, q, i);
            sb.append(" <#64748B>· ").append(cur >= obj.amount ? "<#4ADE80>" : "<#CBD5E1>")
                    .append(cur).append("<#64748B>/").append(obj.amount);
        }
        player.sendActionBar(Text.parse(sb.toString()));
    }

    public void resetQuest(Player player, String questId) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        data.getActive().remove(questId);
        data.getCompleted().remove(questId);
        if (questId.equals(data.getTracked())) {
            data.setTracked(null);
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
            qp.progress.put(i, q.objectives.get(i).amount);
        }
        return this.turnIn(target, q);
    }
}
