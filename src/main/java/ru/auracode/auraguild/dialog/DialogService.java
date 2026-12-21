package ru.auracode.auraguild.dialog;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Диалоги мастера гильдии в чате с кликабельными кнопками (по мотивам MistersDialog):
 * ветвление по ключам, ответы через /guild answer <key>.
 */
public class DialogService {
    private static final String[] RUMORS = {
            "Говорят, у южного ручья шаманы лечат своих сородичей быстрее, чем ты успеваешь моргнуть.",
            "Старики рассказывают, что Дракон Пустоты спит в северных горах и видит сны о нашем мире.",
            "В пещерах под гильдией водятся крысы размером с собаку. Их карточки ценятся у новичков.",
            "Кровожадный Хобгоблин собрал под своим началом целую орду. Его голову уже заказывали трижды.",
            "Ледяной Колосс — не просто голем. В нём бьётся сердце древнего зимы.",
            "Древний Лич Ксарот не разговаривает с живыми. По крайней мере, дважды.",
            "Если карта долго не выпадает — не отчаивайся. Удача приходит к тем, кто охотится."
    };

    private final AuraGuild plugin;

    public DialogService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    private Component line(String text) {
        return Text.parse(text);
    }

    private Component button(String label, String key, String hover) {
        return Text.bracketed(label, "/guild answer " + key, hover);
    }

    private Component buttonLine(String... buttons) {
        Component result = Text.parse(" <#64748B>");
        Component space = Text.parse(" ");
        for (int i = 0; i < buttons.length; i += 3) {
            if (i > 0) {
                result = result.append(space);
            }
            result = result.append(Text.bracketed(buttons[i], "/guild answer " + buttons[i + 1], buttons.length > i + 2 ? buttons[i + 2] : ""));
        }
        return result;
    }

    public void openMain(Player player) {
        player.sendMessage(line("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        player.sendMessage(line("<#FBBF24>Мастер гильдии <#64748B>· <#CBD5E1>Добро пожаловать в Гильдию авантюристов, <#FBBF24>" + player.getName() + "<#CBD5E1>!"));
        player.sendMessage(line(" <#CBD5E1>Я выдаю задания, принимаю трофеи и помогаю призывать карты в коллекцию. Чем ты займёшься?"));
        player.sendMessage(buttonLine(
                "Задания", "quests", "Взять или сдать задание",
                "Коллекция", "cards", "Открыть коллекцию карт",
                "Призыв карт", "draw", "Потратить монеты на призыв",
                "Статистика", "stats", "Твои ранги и сила",
                "Ресурспак", "pack", "Получить ресурспак AuraGuild",
                "Уйти", "close", "Закрыть диалог"
        ));
        player.sendMessage(line("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    public void handle(Player player, String key) {
        if (key == null || key.isBlank()) {
            this.openMain(player);
            return;
        }
        String k = key.trim().toLowerCase();
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        switch (k) {
            case "main", "start":
                this.openMain(player);
                break;
            case "close":
                player.sendMessage(line("<#64748B>Мастер кивает тебе вслед. <#CBD5E1>До встречи, " + player.getName() + "."));
                break;
            case "quests":
                this.openQuests(player, data);
                break;
            case "draw":
                this.openDraw(player, data);
                break;
            case "stats":
                this.openStats(player, data);
                break;
            case "cards":
                this.plugin.getGuildGui().openCollection(player, 0);
                break;
            case "pack":
                this.plugin.getResourcePack().send(player);
                break;
            case "rumor": {
                String r = RUMORS[ThreadLocalRandom.current().nextInt(RUMORS.length)];
                player.sendMessage(line(" <#64748B>Слух: <#CBD5E1>" + r));
                player.sendMessage(buttonLine("Назад", "main", "В главное меню"));
                break;
            }
            case "story": {
                QuestDef q = this.plugin.getQuestService().currentStory(data);
                if (q == null) {
                    player.sendMessage(line(" <#CBD5E1>Ты прошёл все сюжетные задания гильдии. <#FBBF24>Гордись собой!"));
                    player.sendMessage(buttonLine("Назад", "main", "В главное меню"));
                } else {
                    this.openQuestOffer(player, q);
                }
                break;
            }
            case "draw1":
                this.plugin.getCardService().draw(player, 1);
                this.openMain(player);
                break;
            case "draw10":
                this.plugin.getCardService().draw(player, 10);
                this.openMain(player);
                break;
            default:
                if (k.startsWith("offer:")) {
                    QuestDef q = this.plugin.getQuestRegistry().get(k.substring("offer:".length()));
                    this.acceptFromDialog(player, data, q);
                } else if (k.startsWith("turnin:")) {
                    QuestDef q = this.plugin.getQuestRegistry().get(k.substring("turnin:".length()));
                    this.turnInFromDialog(player, data, q);
                } else if (k.startsWith("progress:")) {
                    QuestDef q = this.plugin.getQuestRegistry().get(k.substring("progress:".length()));
                    this.openQuestProgress(player, data, q);
                } else if (k.startsWith("list:")) {
                    this.openQuestGroup(player, data, k.substring("list:".length()));
                } else {
                    this.openMain(player);
                }
                break;
        }
    }

    private void openQuests(Player player, PlayerData data) {
        QuestDef story = this.plugin.getQuestService().currentStory(data);
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>Задания гильдии <#64748B>━━━"));
        if (story != null) {
            player.sendMessage(line(" <#FBBF24>Сюжет: <#CBD5E1>" + story.title + " <#64748B>— " + story.description));
            player.sendMessage(buttonLine("Подробнее", "offer:" + story.id, "Обсудить задание"));
        } else {
            player.sendMessage(line(" <#4ADE80>Сюжетная линия пройдена полностью."));
        }
        int active = data.getActive().size();
        player.sendMessage(line(" <#CBD5E1>Активных заданий: <#FBBF24>" + active + "<#CBD5E1>. Ты можешь взять новые из списка ниже."));
        player.sendMessage(buttonLine(
                "Сюжет", "list:story", "Сюжетные задания",
                "Ежедневные", "list:daily", "Повторяемые каждый день",
                "Контракты", "list:bounty", "Охота на боссов",
                "Сдать задание", "list:active", "Проверить выполнение",
                "Слух", "rumor", "Услышать сплетню",
                "Назад", "main", "В главное меню"
        ));
    }

    private void openQuestGroup(Player player, PlayerData data, String group) {
        if (group.equals("active")) {
            this.openActive(player, data);
            return;
        }
        List<QuestDef> list;
        String label;
        switch (group) {
            case "daily":
                list = this.plugin.getQuestRegistry().daily();
                label = "Ежедневные задания";
                break;
            case "bounty":
                list = this.plugin.getQuestRegistry().bounty();
                label = "Контракты на боссов";
                break;
            case "story":
                list = this.plugin.getQuestRegistry().story();
                label = "Сюжетные задания";
                break;
            default:
                list = this.plugin.getQuestRegistry().all();
                label = "Задания";
                break;
        }
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>" + label + " <#64748B>━━━"));
        boolean any = false;
        for (QuestDef q : list) {
            if (!this.plugin.getQuestService().isAvailable(data, q)) {
                if (!(group.equals("story") && this.plugin.getQuestService().currentStory(data) == q)) {
                    continue;
                }
            }
            any = true;
            long cd = this.plugin.getQuestService().cooldownRemaining(data, q);
            String status;
            if (data.getActive().containsKey(q.id)) {
                status = "<#FBBF24>уже взято";
            } else if (cd > 0) {
                status = "<#F87171>перезарядка " + formatDuration(cd);
            } else {
                status = "<#4ADE80>доступно";
            }
            player.sendMessage(line(" <#64748B>• " + q.title + " <#64748B>(" + status + "<#64748B>) <#CBD5E1>" + q.description));
            player.sendMessage(buttonLine("Взять", "offer:" + q.id, "взять задание «" + q.title + "»"));
        }
        if (!any) {
            player.sendMessage(line(" <#64748B>Сейчас нет доступных заданий в этом разделе."));
        }
        player.sendMessage(buttonLine("Назад", "quests", "К заданиям", "Главное меню", "main", "В главное меню"));
    }

    private void openActive(Player player, PlayerData data) {
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>Активные задания <#64748B>━━━"));
        if (data.getActive().isEmpty()) {
            player.sendMessage(line(" <#64748B>У тебя пока нет активных заданий."));
            player.sendMessage(buttonLine("Взять задание", "quests", "Список заданий", "Назад", "main", "В главное меню"));
            return;
        }
        for (String id : new ArrayList<>(data.getActive().keySet())) {
            QuestDef q = this.plugin.getQuestRegistry().get(id);
            if (q == null) {
                continue;
            }
            boolean done = this.plugin.getQuestService().isComplete(player, data, q);
            player.sendMessage(line(" <#64748B>• " + q.title + " <#64748B>— " + (done ? "<#4ADE80>выполнено!" : "<#CBD5E1>в процессе")));
            for (String line : this.plugin.getQuestService().progressLines(player, data, q)) {
                player.sendMessage(line("   " + line));
            }
            if (done) {
                player.sendMessage(buttonLine("Сдать", "turnin:" + q.id, "получить награду"));
            } else {
                player.sendMessage(buttonLine("Отслеживать", "progress:" + q.id, "показать прогресс в actionbar"));
            }
        }
        player.sendMessage(buttonLine("Назад", "quests", "К заданиям", "Главное меню", "main", "В главное меню"));
    }

    public void openQuestOffer(Player player, QuestDef q) {
        if (q == null) {
            return;
        }
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>" + q.title + " <#64748B>━━━"));
        String offer = q.offer == null || q.offer.isBlank() ? q.description : q.offer;
        player.sendMessage(line(" <#CBD5E1>" + offer));
        for (String line : rewardSummary(q)) {
            player.sendMessage(line(" <#CBD5E1>" + line));
        }
        if (data.getActive().containsKey(q.id)) {
            player.sendMessage(line(" <#FBBF24>Это задание уже взято."));
            this.openQuestProgress(player, data, q);
            return;
        }
        player.sendMessage(buttonLine("Принять", "accept:" + q.id, "взять задание", "Назад", "quests", "К заданиям"));
    }

    private void openQuestProgress(Player player, PlayerData data, QuestDef q) {
        if (q == null) {
            return;
        }
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>" + q.title + " <#64748B>━━━"));
        String progress = q.progress == null || q.progress.isBlank() ? "Как продвигается дело, " + player.getName() + "?" : q.progress;
        player.sendMessage(line(" <#CBD5E1>" + progress));
        for (String line : this.plugin.getQuestService().progressLines(player, data, q)) {
            player.sendMessage(line("   " + line));
        }
        boolean done = data.getActive().containsKey(q.id) && this.plugin.getQuestService().isComplete(player, data, q);
        if (done) {
            player.sendMessage(buttonLine("Сдать", "turnin:" + q.id, "получить награду", "Назад", "quests", "К заданиям"));
        } else {
            player.sendMessage(buttonLine("Отслеживать", "progress:" + q.id, "показать прогресс в actionbar", "Назад", "quests", "К заданиям"));
        }
    }

    private List<String> rewardSummary(QuestDef q) {
        List<String> lines = new ArrayList<>();
        lines.add("<#FBBF24>Награда: <#CBD5E1>" + q.coins + " монет, " + q.xp + " опыта гильдии");
        if (!q.cardRewards.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (CardRank r : q.cardRewards) {
                if (sb.length() > 0) {
                    sb.append("<#64748B>, ");
                }
                sb.append(r.display());
            }
            lines.add("<#FBBF24>Карточки: <#CBD5E1>" + sb);
        }
        for (String id : q.guaranteedCards) {
            ru.auracode.auraguild.model.Card card = this.plugin.getCardRegistry().get(id);
            if (card != null) {
                lines.add("<#FBBF24>Гарантированно: " + card.getRank().display() + " <#CBD5E1>" + card.getName());
            }
        }
        lines.add("<#64748B>Цели: " + q.description);
        return lines;
    }

    private void acceptFromDialog(Player player, PlayerData data, QuestDef q) {
        if (q == null) {
            return;
        }
        if (this.plugin.getQuestService().accept(player, q)) {
            player.sendMessage(line(" <#4ADE80>Мастер кивает: <#CBD5E1>«Ступай, " + player.getName() + ". Я буду ждать твоих трофеев»."));
        }
        player.sendMessage(buttonLine("Мои задания", "list:active", "Проверить прогресс", "Главное меню", "main", "В главное меню"));
    }

    private void turnInFromDialog(Player player, PlayerData data, QuestDef q) {
        if (q == null) {
            return;
        }
        if (this.plugin.getQuestService().turnIn(player, q)) {
            String text = q.complete == null || q.complete.isBlank() ? "Отличная работа!" : q.complete;
            player.sendMessage(line(" <#CBD5E1>" + text));
        }
        player.sendMessage(buttonLine("Ещё задания", "quests", "К заданиям", "Главное меню", "main", "В главное меню"));
    }

    private void openDraw(Player player, PlayerData data) {
        long single = this.plugin.getConfig().getLong("guild.draw.single-cost", 100);
        long multi = this.plugin.getConfig().getLong("guild.draw.multi-cost", 900);
        int multiCount = this.plugin.getConfig().getInt("guild.draw.multi-count", 10);
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>Призыв карт <#64748B>━━━"));
        player.sendMessage(line(" <#CBD5E1>У тебя <#FBBF24>" + data.getCoins() + " монет<#CBD5E1>. Каждый призыв пополняет коллекцию случайной картой ранга от <#9CA3AF>F <#CBD5E1>до <#FDE047>SSS+<#CBD5E1>."));
        player.sendMessage(buttonLine(
                "Призыв ×1", "draw1", single + " монет",
                "Призыв ×" + multiCount, "draw10", multi + " монет",
                "Назад", "main", "В главное меню"
        ));
    }

    private void openStats(Player player, PlayerData data) {
        ru.auracode.auraguild.core.CardService.Stats s = this.plugin.getCardService().stats(data);
        CardRank rank = this.plugin.getCardService().adventurerRank(data);
        player.sendMessage(line("<#64748B>━━━ <#FBBF24>Твоя карточка авантюриста <#64748B>━━━"));
        player.sendMessage(line(" <#CBD5E1>Имя: <#FBBF24>" + player.getName() + "   <#CBD5E1>Ранг авантюриста: " + rank.display()));
        player.sendMessage(line(" <#CBD5E1>Монеты: <#FBBF24>" + data.getCoins() + "   <#CBD5E1>Опыт гильдии: <#38BDF8>" + data.getGuildXp()));
        player.sendMessage(line(" <#CBD5E1>Карт в коллекции: <#FBBF24>" + this.plugin.getCardService().uniqueCount(data) + "<#CBD5E1> уникальных, <#CBD5E1>" + this.plugin.getCardService().totalCount(data) + " всего"));
        player.sendMessage(line(" <#F87171>⚔ Атака: <#CBD5E1>" + s.attack() + "   <#38BDF8>⛨ Защита: <#CBD5E1>" + s.defense() + "   <#4ADE80>☀ Удача: <#CBD5E1>" + s.luck() + "   <#FBBF24>Сила: <#CBD5E1>" + this.plugin.getCardService().power(data)));
        player.sendMessage(line(" <#64748B>Бонусы: +" + String.format("%.1f", this.plugin.getCardService().bonusAttack(data)) + " к урону, -"
                + String.format("%.1f", this.plugin.getCardService().damageReduction(data) * 100.0) + "% получаемого урона, x"
                + String.format("%.2f", this.plugin.getCardService().luckMultiplier(data)) + " к удаче"));
        player.sendMessage(buttonLine("Коллекция", "cards", "Открыть коллекцию карт", "Назад", "main", "В главное меню"));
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
