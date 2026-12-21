package ru.auracode.auraguild.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.model.Card;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class GuildCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = Arrays.asList("help", "menu", "cards", "card", "draw", "stats", "quests", "story", "track", "talk", "pack", "answer", "close");

    private final AuraGuild plugin;

    public GuildCommand(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "messages.player-only", "<#F87171>› <#CBD5E1>Команда доступна только игрокам.");
            return true;
        }
        if (!player.hasPermission("auraguild.use")) {
            this.plugin.getMessages().send(player, "messages.no-permission", "<#F87171>› <#CBD5E1>Недостаточно прав.");
            return true;
        }
        if (args.length == 0) {
            this.plugin.getDialogService().openMain(player);
            return true;
        }
        String sub = args[0].toLowerCase();
        PlayerData data = this.plugin.getPlayerDataStore().get(player);
        switch (sub) {
            case "help":
                this.help(player);
                break;
            case "menu":
                this.plugin.getDialogService().openMain(player);
                break;
            case "cards":
                this.plugin.getGuildGui().openCollection(player, 0);
                break;
            case "card": {
                if (args.length < 2) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Укажите id карты: <#38BDF8>/guild card goblin_scout"));
                    break;
                }
                Card card = this.plugin.getCardRegistry().get(args[1]);
                if (card == null) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Карта <#38BDF8>" + args[1] + " <#CBD5E1>не найдена."));
                    break;
                }
                this.plugin.getCardService().describeCard(player, card);
                break;
            }
            case "draw": {
                int requested = 1;
                if (args.length >= 2) {
                    try {
                        requested = Integer.parseInt(args[1]);
                    } catch (NumberFormatException e) {
                        requested = 1;
                    }
                }
                this.plugin.getCardService().draw(player, requested);
                break;
            }
            case "stats": {
                CardService.Stats s = this.plugin.getCardService().stats(data);
                CardRank rank = this.plugin.getCardService().adventurerRank(data);
                player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                player.sendMessage(Text.parse("<#FBBF24>Гильдия авантюристов <#64748B>· <#CBD5E1>профиль <#FBBF24>" + player.getName()));
                player.sendMessage(Text.parse(" <#CBD5E1>Ранг авантюриста: " + rank.display() + "   <#CBD5E1>Сила коллекции: <#FBBF24>" + this.plugin.getCardService().power(data)));
                player.sendMessage(Text.parse(" <#FBBF24>Монеты: <#CBD5E1>" + data.getCoins() + "   <#38BDF8>Опыт гильдии: <#CBD5E1>" + data.getGuildXp()));
                player.sendMessage(Text.parse(" <#CBD5E1>Карты: <#FBBF24>" + this.plugin.getCardService().uniqueCount(data) + " <#CBD5E1>уникальных / <#FBBF24>" + this.plugin.getCardService().totalCount(data) + " <#CBD5E1>всего"));
                player.sendMessage(Text.parse(" <#F87171>⚔ " + s.attack() + "   <#38BDF8>⛨ " + s.defense() + "   <#4ADE80>☀ " + s.luck()));
                player.sendMessage(Text.parse(" <#64748B>Бонусы: <#CBD5E1>+" + String.format("%.1f", this.plugin.getCardService().bonusAttack(data)) + " урона, <#CBD5E1>-"
                        + String.format("%.1f", this.plugin.getCardService().damageReduction(data) * 100.0) + "% получаемого урона, <#CBD5E1>x"
                        + String.format("%.2f", this.plugin.getCardService().luckMultiplier(data)) + " удачи"));
                player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                break;
            }
            case "quests":
            case "story":
                this.plugin.getDialogService().handle(player, sub.equals("story") ? "story" : "quests");
                break;
            case "track": {
                if (args.length < 2) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Укажите id задания: <#38BDF8>/guild track story_1"));
                    break;
                }
                QuestDef q = this.plugin.getQuestRegistry().get(args[1]);
                if (q == null) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Задание <#38BDF8>" + args[1] + " <#CBD5E1>не найдено."));
                    break;
                }
                if (!data.getActive().containsKey(q.id)) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Задание «" + q.title + "» не взято."));
                    break;
                }
                data.setTracked(q.id);
                this.plugin.getPlayerDataStore().save();
                player.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Отслеживается: " + q.title));
                this.plugin.getQuestService().sendHud(player);
                break;
            }
            case "talk":
                if (this.plugin.getNpcService().getNpc() == null) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Мастер гильдии ещё не появился на сервере."));
                    break;
                }
                this.plugin.getDialogService().openMain(player);
                break;
            case "pack": {
                if (args.length >= 2 && args[1].equalsIgnoreCase("toggle")) {
                    boolean on = this.plugin.getResourcePack().toggleAuto(player);
                    if (on) {
                        if (this.plugin.getResourcePack().send(player)) {
                            this.plugin.getMessages().send(player, "messages.pack.auto-on", "<#4ADE80>› <#CBD5E1>Автозагрузка ресурспака при входе включена — ресурспак отправлен.");
                        } else {
                            this.plugin.getMessages().send(player, "messages.pack.not-ready", "<#F87171>› <#CBD5E1>Ресурспак ещё не готов или отключён.");
                        }
                    } else {
                        this.plugin.getMessages().send(player, "messages.pack.auto-off", "<#FBBF24>› <#CBD5E1>Автозагрузка ресурспака при входе выключена.");
                    }
                    break;
                }
                if (!this.plugin.getResourcePack().send(player)) {
                    this.plugin.getMessages().send(player, "messages.pack.not-ready", "<#F87171>› <#CBD5E1>Ресурспак ещё не готов или отключён.");
                } else {
                    this.plugin.getMessages().send(player, "messages.pack.sending", "<#38BDF8>› <#CBD5E1>Отправляю ресурспак.");
                }
                break;
            }
            case "answer": {
                String key = args.length >= 2 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "main";
                this.plugin.getDialogService().handle(player, key);
                break;
            }
            case "close":
                player.closeInventory();
                player.sendMessage(Text.parse("<#64748B>Диалог закрыт."));
                break;
            default:
                this.plugin.getMessages().send(player, "messages.unknown-subcommand", "<#F87171>› <#CBD5E1>Неизвестная подкоманда. Используйте <#38BDF8>/guild<#CBD5E1>.");
                break;
        }
        return true;
    }

    private void help(Player player) {
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        player.sendMessage(Text.parse("<#FBBF24>Гильдия авантюристов <#64748B>— <#CBD5E1>команды"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild <#64748B>— <#CBD5E1>открыть диалог с мастером гильдии"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild cards <#64748B>— <#CBD5E1>коллекция карт"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild card <id> <#64748B>— <#CBD5E1>описание карты"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild draw [1|10] <#64748B>— <#CBD5E1>призыв карт за монеты"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild quests <#64748B>— <#CBD5E1>задания и прогресс"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild story <#64748B>— <#CBD5E1>сюжетное задание"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild track <id> <#64748B>— <#CBD5E1>отслеживать задание в actionbar"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild stats <#64748B>— <#CBD5E1>профиль авантюриста"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild talk <#64748B>— <#CBD5E1>поговорить с мастером"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild pack [toggle] <#64748B>— <#CBD5E1>ресурспак"));
        player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String s : SUBS) {
                if (s.startsWith(args[0].toLowerCase())) {
                    out.add(s);
                }
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("card")) {
                List<String> out = new ArrayList<>();
                for (String id : this.plugin.getCardRegistry().ids()) {
                    if (id.startsWith(args[1].toLowerCase())) {
                        out.add(id);
                    }
                }
                return out;
            }
            if (sub.equals("track")) {
                List<String> out = new ArrayList<>();
                for (String id : this.plugin.getQuestRegistry().ids()) {
                    if (id.startsWith(args[1].toLowerCase())) {
                        out.add(id);
                    }
                }
                return out;
            }
            if (sub.equals("draw")) {
                return Arrays.asList("1", "10");
            }
            if (sub.equals("pack")) {
                return Arrays.asList("toggle");
            }
            if (sub.equals("answer")) {
                return Arrays.asList("main", "quests", "story", "draw", "stats", "cards", "rumor", "list:story", "list:daily", "list:bounty", "list:active");
            }
        }
        return new ArrayList<>();
    }
}
