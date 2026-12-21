package ru.auracode.auraguild.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.PlayerData;
import ru.auracode.auraguild.model.QuestDef;
import ru.auracode.auraguild.model.RankDef;
import ru.auracode.auraguild.util.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GuildAdminCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = Arrays.asList("reload", "npc", "mob", "boss", "killall", "xp", "level", "coins", "quest", "gui", "list", "pack");

    private final AuraGuild plugin;

    public GuildAdminCommand(AuraGuild plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("auraguild.admin")) {
            this.plugin.getMessages().send(sender, "messages.no-permission", "<#F87171>› <#CBD5E1>Недостаточно прав.");
            return true;
        }
        if (args.length == 0) {
            this.help(sender);
            return true;
        }
        String sub = args[0].toLowerCase();
        switch (sub) {
            case "reload":
                this.plugin.reloadPlugin();
                this.plugin.getMessages().send(sender, "messages.reloaded", "<#4ADE80>› <#CBD5E1>Конфигурация AuraGuild перезагружена.");
                break;
            case "npc": {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Команда доступна только игрокам."));
                    break;
                }
                this.plugin.getNpcService().spawnAt(player.getLocation(), true);
                player.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Мастер гильдии поставлен на твою позицию."));
                break;
            }
            case "mob":
            case "boss": {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Команда доступна только игрокам."));
                    break;
                }
                if (args.length < 2) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Укажите id моба: <#38BDF8>/guildadmin " + sub + " <id> [кол-во]"));
                    break;
                }
                MobDef def = this.plugin.getMobRegistry().get(args[1]);
                if (def == null) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Моб <#38BDF8>" + args[1] + " <#CBD5E1>не найден. Список: <#38BDF8>/guildadmin list"));
                    break;
                }
                if (sub.equals("boss") && !def.boss) {
                    player.sendMessage(Text.parse("<#F87171>› <#CBD5E1>" + def.name + " <#CBD5E1>— не босс. Используйте <#38BDF8>/guildadmin mob " + def.id));
                    break;
                }
                if (sub.equals("mob") && def.boss) {
                    player.sendMessage(Text.parse("<#FBBF24>› <#CBD5E1>" + def.name + " <#CBD5E1>— босс, использую <#38BDF8>/guildadmin boss " + def.id));
                }
                int count = 1;
                if (args.length >= 3) {
                    try {
                        count = Math.max(1, Math.min(20, Integer.parseInt(args[2])));
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (def.boss && count > 3) {
                    count = 1;
                }
                for (int i = 0; i < count; i++) {
                    double ang = count == 1 ? 0 : (Math.PI * 2 * i) / count;
                    double dist = count == 1 ? 3.0 : Math.max(3.0, count * 0.8);
                    org.bukkit.Location loc = player.getLocation().clone().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
                    loc.setY(loc.getWorld().getHighestBlockYAt(loc.getBlockX(), loc.getBlockZ()) + 1.0);
                    this.plugin.getMobService().spawn(def, loc);
                }
                player.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Заспавнено: " + def.name + " <#64748B>×" + count));
                break;
            }
            case "killall":
                this.plugin.getMobService().killAll();
                sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Все кастомные монстры и боссы удалены."));
                break;
            case "xp": {
                if (args.length < 3) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Использование: <#38BDF8>/guildadmin xp <игрок> <количество>"));
                    break;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    this.plugin.getMessages().send(sender, "messages.player-not-found", "<#F87171>› <#CBD5E1>Игрок <#38BDF8>{target} <#CBD5E1>не найден.", "target", args[1]);
                    break;
                }
                long amount;
                try {
                    amount = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Количество должно быть числом."));
                    break;
                }
                long gained = this.plugin.getCardService().addXp(target, amount);
                sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Игроку <#FBBF24>" + target.getName() + " <#CBD5E1>начислено <#38BDF8>" + gained + " <#CBD5E1>опыта карты."));
                break;
            }
            case "level": {
                if (args.length < 3) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Использование: <#38BDF8>/guildadmin level <игрок> <уровень>"));
                    break;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    this.plugin.getMessages().send(sender, "messages.player-not-found", "<#F87171>› <#CBD5E1>Игрок <#38BDF8>{target} <#CBD5E1>не найден.", "target", args[1]);
                    break;
                }
                int lvl;
                try {
                    lvl = Math.max(1, Integer.parseInt(args[2]));
                } catch (NumberFormatException e) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Уровень должен быть числом."));
                    break;
                }
                PlayerData data = this.plugin.getPlayerDataStore().get(target);
                data.setCardLevel(lvl);
                data.setCardXp(0);
                CardRank newRank = this.plugin.getRankRegistry().rankForLevel(lvl);
                data.setRank(newRank);
                this.plugin.getPlayerDataStore().save();
                RankDef def = this.plugin.getRankRegistry().get(newRank);
                sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Карта игрока <#FBBF24>" + target.getName() + " <#CBD5E1>теперь уровня <#FBBF24>" + lvl + " <#CBD5E1>ранга " + newRank.display() + " <#CBD5E1>" + def.title));
                break;
            }
            case "coins": {
                if (args.length < 3) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Использование: <#38BDF8>/guildadmin coins <игрок> <сумма>"));
                    break;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    this.plugin.getMessages().send(sender, "messages.player-not-found", "<#F87171>› <#CBD5E1>Игрок <#38BDF8>{target} <#CBD5E1>не найден.", "target", args[1]);
                    break;
                }
                long amount;
                try {
                    amount = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Сумма должна быть числом."));
                    break;
                }
                PlayerData data = this.plugin.getPlayerDataStore().get(target);
                data.addCoins(amount);
                this.plugin.getPlayerDataStore().save();
                sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Баланс <#FBBF24>" + target.getName() + " <#CBD5E1>теперь <#FBBF24>" + data.getCoins() + " монет."));
                break;
            }
            case "quest": {
                if (args.length < 4) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Использование: <#38BDF8>/guildadmin quest <игрок> <id> <complete|reset|accept>"));
                    break;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    this.plugin.getMessages().send(sender, "messages.player-not-found", "<#F87171>› <#CBD5E1>Игрок <#38BDF8>{target} <#CBD5E1>не найден.", "target", args[1]);
                    break;
                }
                QuestDef q = this.plugin.getQuestRegistry().get(args[2]);
                if (q == null) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Задание <#38BDF8>" + args[2] + " <#CBD5E1>не найдено."));
                    break;
                }
                String action = args[3].toLowerCase();
                if (action.equals("complete")) {
                    this.plugin.getQuestService().completeAdmin(target, q);
                    sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Задание «" + q.title + "» засчитано игроку <#FBBF24>" + target.getName()));
                } else if (action.equals("reset")) {
                    this.plugin.getQuestService().resetQuest(target, q.id);
                    sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Задание «" + q.title + "» сброшено игроку <#FBBF24>" + target.getName()));
                } else if (action.equals("accept")) {
                    this.plugin.getQuestService().accept(target, q);
                    sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Задание «" + q.title + "» выдано игроку <#FBBF24>" + target.getName()));
                } else {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Неизвестное действие. Используйте complete | reset | accept"));
                }
                break;
            }
            case "gui": {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Text.parse("<#F87171>› <#CBD5E1>Команда доступна только игрокам."));
                    break;
                }
                this.plugin.getGuildGui().openCard(player);
                break;
            }
            case "pack": {
                this.plugin.getResourcePack().reload();
                sender.sendMessage(Text.parse("<#4ADE80>› <#CBD5E1>Ресурспак пересобран: <#38BDF8>" + this.plugin.getResourcePack().getUrl()));
                break;
            }
            case "list": {
                sender.sendMessage(Text.parse("<#FBBF24>Мобы (" + this.plugin.getMobRegistry().all().size() + "): <#CBD5E1>" + String.join(", ", this.plugin.getMobRegistry().ids())));
                sender.sendMessage(Text.parse("<#FBBF24>Ранги карты: <#CBD5E1>" + String.join(", ", Arrays.stream(CardRank.values()).map(CardRank::label).toList())));
                sender.sendMessage(Text.parse("<#FBBF24>Квесты (" + this.plugin.getQuestRegistry().all().size() + "): <#CBD5E1>" + String.join(", ", this.plugin.getQuestRegistry().ids())));
                break;
            }
            default:
                this.help(sender);
                break;
        }
        return true;
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        sender.sendMessage(Text.parse("<#FBBF24>AuraGuild <#64748B>— <#CBD5E1>администрирование"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin reload <#64748B>— <#CBD5E1>перечитать конфигурацию и контент"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin npc <#64748B>— <#CBD5E1>поставить мастера гильдии"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin mob <id> [n] <#64748B>— <#CBD5E1>заспавнить монстров"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin boss <id> <#64748B>— <#CBD5E1>заспавнить босса"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin killall <#64748B>— <#CBD5E1>убрать всех кастомных монстров"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin xp <игрок> <кол-во> <#64748B>— <#CBD5E1>начислить опыт личной карты"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin level <игрок> <уровень> <#64748B>— <#CBD5E1>установить уровень и ранг карты"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin coins <игрок> <сумма> <#64748B>— <#CBD5E1>изменить монеты"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin quest <игрок> <id> <complete|reset|accept>"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin gui <#64748B>— <#CBD5E1>открыть карту авантюриста"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin pack <#64748B>— <#CBD5E1>пересобрать ресурспак"));
        sender.sendMessage(Text.parse(" <#38BDF8>/guildadmin list <#64748B>— <#CBD5E1>список мобов, рангов и квестов"));
        sender.sendMessage(Text.parse("<#64748B>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("auraguild.admin")) {
            return new ArrayList<>();
        }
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
            if (sub.equals("mob") || sub.equals("boss")) {
                List<String> out = new ArrayList<>();
                for (MobDef m : (sub.equals("boss") ? this.plugin.getMobRegistry().bosses() : this.plugin.getMobRegistry().all())) {
                    if (m.id.startsWith(args[1].toLowerCase())) {
                        out.add(m.id);
                    }
                }
                return out;
            }
            if (sub.equals("xp") || sub.equals("level") || sub.equals("coins") || sub.equals("quest")) {
                List<String> out = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        out.add(p.getName());
                    }
                }
                return out;
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("quest")) {
            List<String> out = new ArrayList<>();
            for (String id : this.plugin.getQuestRegistry().ids()) {
                if (id.startsWith(args[2].toLowerCase())) {
                    out.add(id);
                }
            }
            return out;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("quest")) {
            return Arrays.asList("complete", "reset", "accept");
        }
        return new ArrayList<>();
    }
}
