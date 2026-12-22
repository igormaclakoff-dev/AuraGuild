package ru.auracode.auraguild.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.model.RankDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GuildCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = Arrays.asList("help", "menu", "card", "stats", "quests", "story", "track", "talk", "pack", "answer", "close");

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
            case "card":
                this.plugin.getCardScreen().open(player);
                break;
            case "stats": {
                CardService cs = this.plugin.getCardService();
                CardService.Stats s = cs.stats(data);
                CardRank rank = cs.rank(data);
                RankDef def = cs.def(data);
                RankDef next = this.plugin.getRankRegistry().next(rank);
                player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                player.sendMessage(Text.parse("<#FBBF24>Карта авантюриста <#64748B>· <#CBD5E1>владелец <#FBBF24>" + player.getName()));
                player.sendMessage(Text.parse(" <#CBD5E1>Ранг: " + rank.display() + " <#CBD5E1>" + def.title + "   <#CBD5E1>Уровень карты: <#FBBF24>" + data.getCardLevel()));
                player.sendMessage(Text.parse(" <#CBD5E1>Опыт: <#38BDF8>" + data.getCardXp() + "/" + cs.xpNeeded(data) + " <#64748B>" + CardService.bar(cs.progress(data))));
                player.sendMessage(Text.parse(" <#F87171>⚔ Атака: <#CBD5E1>" + s.attack() + "   <#38BDF8>⛨ Защита: <#CBD5E1>" + s.defense()
                        + "   <#4ADE80>☀ Удача: <#CBD5E1>" + s.luck() + "   <#FBBF24>✦ Сила: <#CBD5E1>" + cs.power(data)));
                player.sendMessage(Text.parse(" <#64748B>Бонусы: <#CBD5E1>+" + String.format("%.2f", cs.bonusAttack(data)) + " урона, <#CBD5E1>-"
                        + String.format("%.1f", cs.damageReduction(data) * 100.0) + "% получаемого урона, <#CBD5E1>x"
                        + String.format("%.2f", cs.luckMultiplier(data)) + " к награде"));
                if (next != null) {
                    player.sendMessage(Text.parse(" <#64748B>Следующий ранг: " + next.rank.display() + " <#CBD5E1>" + next.title + " <#64748B>(через " + Math.max(0, next.level - data.getCardLevel()) + " ур.)"));
                } else {
                    player.sendMessage(Text.parse(" <#FBBF24>Достигнут высший ранг гильдии!"));
                }
                player.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                break;
            }
            case "quests":
                this.plugin.getDialogService().openQuests(player);
                break;
            case "story":
                this.plugin.getDialogService().openStory(player);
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
                if (args.length < 2) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Укажите номер ответа: <#38BDF8>/guild answer 1"));
                    break;
                }
                int idx;
                try {
                    idx = Integer.parseInt(args[1]) - 1;
                } catch (NumberFormatException e) {
                    idx = -1;
                }
                this.plugin.getDialogService().choose(player, idx);
                break;
            }
            case "close":
                this.plugin.getCardScreen().close(player);
                this.plugin.getDialogService().close(player);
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
        player.sendMessage(Text.parse(" <#38BDF8>/guild <#64748B>— <#CBD5E1>диалог с мастером гильдии (Shift / F — далее, 1–9 — ответ)"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild card <#64748B>— <#CBD5E1>личная карта авантюриста"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild stats <#64748B>— <#CBD5E1>характеристики и ранг карты"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild quests <#64748B>— <#CBD5E1>задания гильдии в диалоге"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild story <#64748B>— <#CBD5E1>сюжетное задание"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild track <id> <#64748B>— <#CBD5E1>отслеживать задание в actionbar"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild talk <#64748B>— <#CBD5E1>поговорить с мастером"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild pack [toggle] <#64748B>— <#CBD5E1>ресурспак"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild answer <номер> <#64748B>— <#CBD5E1>выбрать ответ в диалоге"));
        player.sendMessage(Text.parse(" <#38BDF8>/guild close <#64748B>— <#CBD5E1>закрыть диалог и меню"));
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
            if (sub.equals("track")) {
                List<String> out = new ArrayList<>();
                for (String id : this.plugin.getQuestRegistry().ids()) {
                    if (id.startsWith(args[1].toLowerCase())) {
                        out.add(id);
                    }
                }
                return out;
            }
            if (sub.equals("pack")) {
                return Arrays.asList("toggle");
            }
            if (sub.equals("answer")) {
                return Arrays.asList("1", "2", "3", "4");
            }
        }
        return new ArrayList<>();
    }
}
