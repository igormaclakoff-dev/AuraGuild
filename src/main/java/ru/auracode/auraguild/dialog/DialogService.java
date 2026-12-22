package ru.auracode.auraguild.dialog;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Диалоговое окно мастера гильдии над хотбаром (как в MistersDialog):
 * портрет, имя, печатающийся текст, ответы. Shift / F — далее,
 * клавиши 1–9 — выбор ответа.
 */
public class DialogService {
    private static final String NPC_NAME = "Мастер гильдии";
    private static final String NPC_COLOR = "#FBBF24";

    private final AuraGuild plugin;
    private final Map<UUID, DialogSession> sessions = new ConcurrentHashMap<>();
    private BukkitTask ticker;

    public DialogService(AuraGuild plugin) {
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
        this.closeAll();
    }

    private void tick() {
        for (DialogSession session : new ArrayList<>(this.sessions.values())) {
            if (!session.getPlayer().isOnline() || !session.inRange()) {
                this.close(session.getPlayer());
                continue;
            }
            session.tick();
        }
    }

    public boolean isOpen(Player player) {
        return player != null && this.sessions.containsKey(player.getUniqueId());
    }

    public boolean isChoosing(Player player) {
        DialogSession s = player == null ? null : this.sessions.get(player.getUniqueId());
        return s != null && s.choosing();
    }

    public DialogSession get(Player player) {
        return player == null ? null : this.sessions.get(player.getUniqueId());
    }

    public void remove(Player player) {
        if (player != null) {
            this.sessions.remove(player.getUniqueId());
        }
    }

    public void close(Player player) {
        DialogSession s = player == null ? null : this.sessions.remove(player.getUniqueId());
        if (s != null) {
            s.close();
        } else if (player != null && player.isOnline()) {
            player.sendActionBar(Component.empty());
        }
    }

    public void closeAll() {
        for (UUID id : new ArrayList<>(this.sessions.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                this.close(p);
            } else {
                this.sessions.remove(id);
            }
        }
    }

    public void advance(Player player) {
        DialogSession s = this.get(player);
        if (s != null) {
            s.advance();
        }
    }

    public void choose(Player player, int index) {
        DialogSession s = this.get(player);
        if (s != null) {
            s.choose(index);
        }
    }

    public void show(Player player, List<DialogPage> pages) {
        if (player == null || pages == null || pages.isEmpty()) {
            return;
        }
        if (this.plugin.getCardScreen() != null) {
            this.plugin.getCardScreen().close(player);
        }
        Location anchor = null;
        if (this.plugin.getNpcService().getNpc() != null) {
            anchor = this.plugin.getNpcService().getNpc().getLocation().clone();
        }
        if (anchor == null || anchor.getWorld() != player.getWorld()
                || anchor.distanceSquared(player.getLocation()) > 144) {
            anchor = player.getLocation().clone();
        }
        DialogSession session = new DialogSession(this.plugin, this, player, anchor, pages);
        this.sessions.put(player.getUniqueId(), session);
        session.start();
    }

    public void openMain(Player player) {
        if (player == null) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        String text = "Приветствую, {player}! Я мастер гильдии авантюристов. Твоя личная карта уже открыта: выполняй задания гильдии, сражайся с монстрами, копи опыт — и карта будет расти вместе с тобой, поднимая твой ранг от F до SSS+."
                + "\n<#64748B>Сейчас у тебя " + this.plugin.getCardService().rank(data).display() + " <#CBD5E1>" + this.plugin.getCardService().def(data).title + ", уровень карты " + data.getCardLevel() + ".";
        List<DialogChoice> choices = List.of(
                new DialogChoice("Задания гильдии", () -> this.openQuests(player)),
                new DialogChoice("Моя карта", () -> {
                    this.close(player);
                    this.plugin.getCardScreen().open(player);
                }),
                new DialogChoice("Как прокачать карту?", () -> this.openGuide(player)),
                new DialogChoice("Уйти", () -> {
                    player.sendMessage(Text.parse("<#64748B>Мастер кивает тебе вслед. <#CBD5E1>До встречи, " + player.getName() + "."));
                    this.close(player);
                })
        );
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, text.replace("{player}", player.getName()), choices)));
    }

    private void openGuide(Player player) {
        String text = "Карта авантюриста — твоя личная реликвия. Она одна, и её нельзя потерять."
                + "\n<#FBBF24>Где брать опыт карты:<#CBD5E1> сдавай задания гильдии и побеждай монстров."
                + "\n<#FBBF24>Что даёт прокачка:<#CBD5E1> каждый уровень повышает атаку, защиту и удачу карты."
                + "\n<#FBBF24>Ранги:<#CBD5E1> F → E → D → C → B → A → S → SS → SSS → SSS+. Когда карта достигает нужного уровня, ранг повышается сам."
                + "\n<#64748B>Загляни в «Моя карта», чтобы увидеть прогресс.";
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, text, List.of(
                new DialogChoice("К заданиям", () -> this.openQuests(player)),
                new DialogChoice("Назад", () -> this.openMain(player))))));
    }

    public void openStory(Player player) {
        this.openQuests(player);
    }

    public void openQuests(Player player) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        QuestDef story = this.plugin.getQuestService().currentStory(data);
        if (story == null) {
            String text = "Ты прошёл все сюжетные задания гильдии! Но гильдия всегда найдёт для тебя работу: ежедневные заказы и контракты на боссов ждут."
                    + "\n<#64748B>Твоя карта: " + this.plugin.getCardService().rank(data).display() + " <#CBD5E1>уровень " + data.getCardLevel() + ".";
            this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, text, List.of(
                    new DialogChoice("Ежедневные заказы", () -> this.openQuestList(player, "DAILY", 0)),
                    new DialogChoice("Контракты на боссов", () -> this.openQuestList(player, "BOUNTY", 0)),
                    new DialogChoice("Назад", () -> this.openMain(player))))));
            return;
        }
        boolean active = data.getActive().containsKey(story.id);
        boolean complete = active && this.plugin.getQuestService().isComplete(player, data, story);
        StringBuilder sb = new StringBuilder();
        List<DialogChoice> choices = new ArrayList<>();
        if (active && complete) {
            sb.append("Цели задания закрыты. Сдай задание мастеру — и награда твоя.");
            sb.append(this.rewardLine(story));
            choices.add(new DialogChoice("Сдать задание", () -> this.turnInThen(player, story)));
        } else if (active) {
            sb.append(story.progress == null || story.progress.isBlank() ? "Как продвигается задание?" : story.progress);
            sb.append("\n");
            sb.append(String.join("\n", this.plugin.getQuestService().progressLines(player, data, story)));
            choices.add(new DialogChoice("Отслеживать", () -> this.trackThen(player, story)));
        } else {
            sb.append(story.offer == null || story.offer.isBlank() ? story.description : story.offer);
            sb.append("\n");
            sb.append(String.join("\n", this.plugin.getQuestService().progressLines(player, data, story)));
            sb.append(this.rewardLine(story));
            choices.add(new DialogChoice("Взять задание", () -> this.acceptThen(player, story)));
        }
        choices.add(new DialogChoice("Ежедневные заказы", () -> this.openQuestList(player, "DAILY", 0)));
        choices.add(new DialogChoice("Контракты", () -> this.openQuestList(player, "BOUNTY", 0)));
        choices.add(new DialogChoice("Назад", () -> this.openMain(player)));
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, sb.toString(), choices)));
    }

    private String rewardLine(QuestDef q) {
        return "\n<#FBBF24>Награда: <#CBD5E1>" + q.coins + " монет, " + q.xp + " опыта карты";
    }

    private void openQuestList(Player player, String type, int index) {
        List<QuestDef> list = "DAILY".equalsIgnoreCase(type) ? this.plugin.getQuestRegistry().daily() : this.plugin.getQuestRegistry().bounty();
        String label = "DAILY".equalsIgnoreCase(type) ? "Ежедневные заказы" : "Контракты на боссов";
        if (list.isEmpty()) {
            this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, "В разделе «" + label + "» пока нет заданий.", List.of(
                    new DialogChoice("Назад", () -> this.openQuests(player))))));
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        int idx = ((index % list.size()) + list.size()) % list.size();
        QuestDef q = list.get(idx);
        boolean active = data.getActive().containsKey(q.id);
        boolean complete = active && this.plugin.getQuestService().isComplete(player, data, q);
        boolean available = this.plugin.getQuestService().isAvailable(data, q);
        long cd = this.plugin.getQuestService().cooldownRemaining(data, q);
        StringBuilder sb = new StringBuilder();
        sb.append(q.title).append(" <#64748B>(").append(idx + 1).append("/").append(list.size()).append(")");
        sb.append("\n<#CBD5E1>").append(q.description);
        if (active) {
            sb.append("\n").append(String.join("\n", this.plugin.getQuestService().progressLines(player, data, q)));
        } else if (cd > 0) {
            sb.append("\n<#F87171>Перезарядка: ").append(formatDuration(cd));
        }
        sb.append(this.rewardLine(q));
        List<DialogChoice> choices = new ArrayList<>();
        if (active && complete) {
            choices.add(new DialogChoice("Сдать задание", () -> this.turnInThen(player, q)));
        } else if (active) {
            choices.add(new DialogChoice("Отслеживать", () -> this.trackThen(player, q)));
        } else if (available) {
            choices.add(new DialogChoice("Взять задание", () -> this.acceptThen(player, q)));
        }
        choices.add(new DialogChoice("Следующее", () -> this.openQuestList(player, type, idx + 1)));
        choices.add(new DialogChoice("Назад", () -> this.openQuests(player)));
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, sb.toString(), choices)));
    }

    private void acceptThen(Player player, QuestDef q) {
        boolean ok = this.plugin.getQuestService().accept(player, q);
        String text = ok
                ? "Задание «" + q.title + " <#CBD5E1>» принято, " + player.getName() + "! Ступай и возвращайся с победой."
                : "Не удалось взять задание: проверь требования, перезарядку и лимит активных заданий.";
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, text, List.of(
                new DialogChoice("К заданиям", () -> this.openQuests(player)),
                new DialogChoice("Моя карта", () -> {
                    this.close(player);
                    this.plugin.getCardScreen().open(player);
                }),
                new DialogChoice("Уйти", () -> this.close(player))))));
    }

    private void turnInThen(Player player, QuestDef q) {
        boolean ok = this.plugin.getQuestService().turnIn(player, q);
        String text;
        if (ok) {
            String done = q.complete == null || q.complete.isBlank() ? "Отличная работа!" : q.complete;
            text = done + "\n<#4ADE80>Награда получена: <#FBBF24>" + q.coins + " монет, <#38BDF8>" + q.xp + " опыта карты";
        } else {
            text = "Задание ещё не выполнено — проверь цели и возвращайся.";
        }
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0, text, List.of(
                new DialogChoice("К заданиям", () -> this.openQuests(player)),
                new DialogChoice("Моя карта", () -> {
                    this.close(player);
                    this.plugin.getCardScreen().open(player);
                }),
                new DialogChoice("Уйти", () -> this.close(player))))));
    }

    private void trackThen(Player player, QuestDef q) {
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        data.setTracked(q.id);
        this.plugin.getPlayerDataStore().save();
        this.plugin.getQuestService().sendHud(player);
        this.show(player, List.of(new DialogPage(NPC_NAME, NPC_COLOR, 0,
                "Задание «" + q.title + " <#CBD5E1>» теперь отслеживается — его прогресс виден над хотбаром.", List.of(
                new DialogChoice("К заданиям", () -> this.openQuests(player)),
                new DialogChoice("Назад", () -> this.openMain(player))))));
    }

    private static String formatDuration(long ms) {
        long sec = Math.max(1, ms / 1000);
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) {
            return h + " ч " + m + " мин";
        }
        if (m > 0) {
            return m + " мин " + s + " с";
        }
        return s + " с";
    }
}
