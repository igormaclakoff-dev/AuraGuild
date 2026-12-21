package ru.auracode.auraguild.dialog;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Сборка строки для action bar в кастомном шрифте mm:dialog:
 * курсор двигается отрицательными/положительными пробелами, каждая
 * последующая строка рисуется своим "подъёмом" (lift).
 */
public final class DialogOut {
    public static final String FONT = "mm:dialog";
    private static final int NEG = 61184;
    private static final int POS = 61192;

    private static final class Part {
        final String text;
        final String color;

        Part(String text, String color) {
            this.text = text;
            this.color = color;
        }
    }

    private final List<Part> parts = new ArrayList<>();
    public int cursor;

    public void move(int x) {
        int diff = x - this.cursor;
        if (diff == 0) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        int rem = Math.abs(diff);
        int base = diff >= 0 ? POS : NEG;
        while (rem >= 128) {
            sb.append((char) (base + 7));
            rem -= 128;
        }
        for (int bit = 6; bit >= 0; bit--) {
            int val = 1 << bit;
            if (rem >= val) {
                sb.append((char) (base + bit));
                rem -= val;
            }
        }
        this.add(sb.toString(), "#FFFFFF");
        this.cursor = x;
    }

    public void add(String text, String color) {
        if (text == null || text.isEmpty()) {
            return;
        }
        this.parts.add(new Part(text, color == null || color.isBlank() ? "#FFFFFF" : color));
    }

    public void text(String s, int lift, String color) {
        if (s == null || s.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(DialogFont.glyph(c, lift));
            this.cursor += DialogFont.width(c);
        }
        this.add(sb.toString(), color);
    }

    public void cells(List<DialogFont.Cell> cells, int count, int lift) {
        if (cells == null || count <= 0) {
            return;
        }
        int n = Math.min(count, cells.size());
        StringBuilder sb = new StringBuilder();
        String cur = null;
        for (int i = 0; i < n; i++) {
            DialogFont.Cell cell = cells.get(i);
            if (cur != null && !cur.equals(cell.color)) {
                this.add(sb.toString(), cur);
                sb.setLength(0);
            }
            cur = cell.color;
            sb.append(DialogFont.glyph(cell.ch, lift));
            this.cursor += DialogFont.width(cell.ch);
        }
        if (cur != null) {
            this.add(sb.toString(), cur);
        }
    }

    public Component build() {
        this.move(DialogFont.PAGE_W);
        Component root = Component.text("").font(Key.key("mm", "dialog"))
                .decoration(TextDecoration.ITALIC, false);
        for (Part part : this.parts) {
            TextColor color = TextColor.fromHexString(part.color);
            Component child = Component.text(part.text);
            if (color != null) {
                child = child.color(color);
            }
            child = child.decoration(TextDecoration.ITALIC, false);
            root = root.append(child);
        }
        return root;
    }
}
