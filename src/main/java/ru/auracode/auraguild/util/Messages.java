package ru.auracode.auraguild.util;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import ru.auracode.auraguild.AuraGuild;

public class Messages {
    private final AuraGuild plugin;

    public Messages(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public String raw(String path, String fallback, String... pairs) {
        String value = this.plugin.getConfig().getString(path, fallback);
        if (value == null) {
            value = fallback;
        }
        return Text.apply(value, pairs);
    }

    public Component component(String path, String fallback, String... pairs) {
        return Text.parse(this.raw(path, fallback, pairs));
    }

    public Component prefixed(String path, String fallback, String... pairs) {
        String prefix = this.plugin.getConfig().getString("messages.prefix", "<#FBBF24>Гильдия <#64748B>» ");
        return Text.parse(prefix + this.raw(path, fallback, pairs));
    }

    public void send(CommandSender sender, Component message) {
        if (sender != null && message != null) {
            sender.sendMessage(message);
        }
    }

    public void send(CommandSender sender, String path, String fallback, String... pairs) {
        this.send(sender, this.prefixed(path, fallback, pairs));
    }

    public void sendRaw(CommandSender sender, String path, String fallback, String... pairs) {
        this.send(sender, this.component(path, fallback, pairs));
    }
}
