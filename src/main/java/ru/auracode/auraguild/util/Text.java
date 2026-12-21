package ru.auracode.auraguild.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Text {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");
    private static final Pattern ITALIC_TAG = Pattern.compile("(?i)</?(i|italic|em)>");

    private Text() {
    }

    public static String apply(String template, String... pairs) {
        if (template == null) {
            return "";
        }
        String text = template;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            String name = pairs[i];
            String value = pairs[i + 1] == null ? "" : pairs[i + 1];
            text = text.replace("{" + name + "}", value)
                    .replace("<" + name + ">", value)
                    .replace("%" + name + "%", value);
        }
        return text;
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        Component parsed = MINI.deserialize(toMiniMessage(input));
        return parsed.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component parse(String input, String... pairs) {
        return parse(apply(input, pairs));
    }

    public static Component button(String label, String command, String hover) {
        Component component = parse(label);
        if (command != null && !command.isEmpty()) {
            component = component.clickEvent(ClickEvent.runCommand(command));
        }
        if (hover != null && !hover.isEmpty()) {
            component = component.hoverEvent(HoverEvent.showText(parse(hover)));
        }
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component bracketed(String label, String command, String hover) {
        return Component.text()
                .append(parse("<#64748B>["))
                .append(button(label, command, hover))
                .append(parse("<#64748B>]"))
                .build()
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static String toMiniMessage(String input) {
        String text = ITALIC_TAG.matcher(HEX.matcher(input).replaceAll("<#$1>")).replaceAll("");
        Matcher code = CODE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (code.find()) {
            char c = Character.toLowerCase(code.group(1).charAt(0));
            if (c == 'o') {
                continue;
            }
            String tag = switch (c) {
                case '0' -> "black";
                case '1' -> "dark_blue";
                case '2' -> "dark_green";
                case '3' -> "dark_aqua";
                case '4' -> "dark_red";
                case '5' -> "dark_purple";
                case '6' -> "gold";
                case '7' -> "gray";
                case '8' -> "dark_gray";
                case '9' -> "blue";
                case 'a' -> "green";
                case 'b' -> "aqua";
                case 'c' -> "red";
                case 'd' -> "light_purple";
                case 'e' -> "yellow";
                case 'f' -> "white";
                case 'l' -> "bold";
                case 'n' -> "underlined";
                case 'm' -> "strikethrough";
                case 'k' -> "obfuscated";
                default -> "reset";
            };
            code.appendReplacement(out, Matcher.quoteReplacement("<" + tag + ">"));
        }
        code.appendTail(out);
        return out.toString();
    }
}
