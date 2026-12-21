package ru.auracode.auraguild.dialog;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Шрифт окна диалога (технология MistersDialog: bitmap-шрифт mm:dialog,
 * отрицательные/положительные пробелы, подъёмы строк).
 */
public final class DialogFont {
    public static final int TEXT_W = 294;
    public static final int TEXT_X = 58;
    public static final int PAGE_W = 361;
    public static final String DEFAULT_COLOR = "#F2EEFF";

    public static final class Cell {
        public final char ch;
        public final String color;

        public Cell(char ch, String color) {
            this.ch = ch;
            this.color = color;
        }
    }

    private static final Map<Character, int[]> T = new HashMap<>();

    static {
        try (InputStream in = DialogFont.class.getClassLoader().getResourceAsStream("dialogui/glyphs.txt")) {
            if (in != null) {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        String[] parts = line.split("\t");
                        if (parts.length == 3) {
                            try {
                                char c = (char) Integer.parseInt(parts[0].trim());
                                int idx = Integer.parseInt(parts[1].trim());
                                int w = Integer.parseInt(parts[2].trim());
                                T.put(c, new int[]{idx, w});
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private DialogFont() {
    }

    public static int width(char c) {
        if (c == ' ') {
            return 4;
        }
        int[] t = T.get(c);
        if (t == null) {
            t = T.get('?');
        }
        return t == null ? 5 : t[1];
    }

    public static int width(String s) {
        if (s == null) {
            return 0;
        }
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            w += width(s.charAt(i));
        }
        return w;
    }

    public static int widthOf(List<Cell> cells, int count) {
        if (cells == null) {
            return 0;
        }
        int w = 0;
        int n = Math.min(count, cells.size());
        for (int i = 0; i < n; i++) {
            w += width(cells.get(i).ch);
        }
        return w;
    }

    public static int setBase(int lift) {
        return lift < 8 ? 61440 + lift * 160 : 62864 + (lift - 8) * 150;
    }

    public static char glyph(char c, int lift) {
        if (c == ' ') {
            return ' ';
        }
        int[] t = T.get(c);
        if (t == null) {
            t = T.get('?');
        }
        if (t == null) {
            return ' ';
        }
        return (char) (setBase(lift) + t[0]);
    }

    public static int answersIndent() {
        int max = width("[1]");
        for (int i = 2; i <= 9; i++) {
            max = Math.max(max, width("[" + i + "]"));
        }
        return max + 2;
    }

    public static List<Cell> parse(String text, String baseColor) {
        List<Cell> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return out;
        }
        String base = baseColor == null || baseColor.isBlank() ? DEFAULT_COLOR : baseColor;
        String cur = base;
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '<') {
                int j = text.indexOf('>', i + 1);
                if (j > i) {
                    String tag = text.substring(i + 1, j).trim();
                    String hex = hexOf(tag);
                    if (hex != null) {
                        cur = hex;
                        i = j + 1;
                        continue;
                    }
                    if (tag.startsWith("/")) {
                        cur = base;
                        i = j + 1;
                        continue;
                    }
                    if (tag.equalsIgnoreCase("br")) {
                        out.add(new Cell('\n', cur));
                        i = j + 1;
                        continue;
                    }
                    if (tag.matches("[a-zA-Z_#/+0-9 ()]+")) {
                        i = j + 1;
                        continue;
                    }
                }
            }
            if ((c == '&' || c == '§') && i + 1 < text.length()) {
                char n = Character.toLowerCase(text.charAt(i + 1));
                if (n == '#' && i + 8 < text.length()) {
                    String hex = text.substring(i + 2, i + 8);
                    if (isHex(hex)) {
                        cur = "#" + hex.toUpperCase();
                        i += 8;
                        continue;
                    }
                }
                String mapped = legacy(n);
                if (mapped != null) {
                    cur = mapped.isEmpty() ? base : mapped;
                    i += 2;
                    continue;
                }
                if ("lnmok".indexOf(n) >= 0) {
                    i += 2;
                    continue;
                }
            }
            out.add(new Cell(c, cur));
            i++;
        }
        return out;
    }

    public static List<List<Cell>> parseLines(String text, String baseColor, int maxWidth) {
        List<List<Cell>> lines = new ArrayList<>();
        if (text == null) {
            return lines;
        }
        String[] paragraphs = text.split("\n", -1);
        for (String paragraph : paragraphs) {
            List<Cell> cells = parse(paragraph, baseColor);
            if (cells.isEmpty()) {
                lines.add(new ArrayList<>());
            } else {
                lines.addAll(wrap(cells, maxWidth));
            }
        }
        if (lines.isEmpty()) {
            lines.add(new ArrayList<>());
        }
        return lines;
    }

    public static List<List<Cell>> wrap(List<Cell> cells, int maxWidth) {
        List<List<Cell>> lines = new ArrayList<>();
        List<Cell> line = new ArrayList<>();
        int lineW = 0;
        int i = 0;
        int guard = 0;
        while (i < cells.size() && guard++ < 10000) {
            Cell c = cells.get(i);
            if (c.ch == '\n') {
                lines.add(line);
                line = new ArrayList<>();
                lineW = 0;
                i++;
                continue;
            }
            int w = width(c.ch);
            if (lineW + w > maxWidth && !line.isEmpty()) {
                int lastSpace = -1;
                for (int k = line.size() - 1; k >= 0; k--) {
                    if (line.get(k).ch == ' ') {
                        lastSpace = k;
                        break;
                    }
                }
                if (c.ch != ' ' && lastSpace > 0) {
                    List<Cell> rest = new ArrayList<>(line.subList(lastSpace + 1, line.size()));
                    List<Cell> keep = new ArrayList<>(line.subList(0, lastSpace));
                    lines.add(keep);
                    line = rest;
                    lineW = widthOf(rest, rest.size());
                    continue;
                }
                lines.add(line);
                line = new ArrayList<>();
                lineW = 0;
                if (c.ch == ' ') {
                    i++;
                }
                continue;
            }
            line.add(c);
            lineW += w;
            i++;
        }
        if (!line.isEmpty() || lines.isEmpty()) {
            lines.add(line);
        }
        return lines;
    }

    public static List<Cell> fitText(String text, String baseColor, int maxWidth) {
        List<Cell> cells = parse(text, baseColor);
        return fitCells(cells, maxWidth);
    }

    public static List<Cell> fitCells(List<Cell> cells, int maxWidth) {
        List<Cell> out = new ArrayList<>();
        int w = 0;
        for (Cell c : cells) {
            int cw = width(c.ch);
            if (w + cw > maxWidth) {
                break;
            }
            out.add(c);
            w += cw;
        }
        return out;
    }

    private static String hexOf(String tag) {
        if (tag == null) {
            return null;
        }
        String s = tag.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() == 6 && isHex(s)) {
            return "#" + s.toUpperCase();
        }
        return null;
    }

    private static boolean isHex(String s) {
        if (s == null || s.length() != 6) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static String legacy(char n) {
        return switch (n) {
            case '0' -> "#000000";
            case '1' -> "#0000AA";
            case '2' -> "#00AA00";
            case '3' -> "#00AAAA";
            case '4' -> "#AA0000";
            case '5' -> "#AA00AA";
            case '6' -> "#FFAA00";
            case '7' -> "#AAAAAA";
            case '8' -> "#555555";
            case '9' -> "#5555FF";
            case 'a' -> "#55FF55";
            case 'b' -> "#55FFFF";
            case 'c' -> "#FF5555";
            case 'd' -> "#FF55FF";
            case 'e' -> "#FFFF55";
            case 'f' -> "#FFFFFF";
            case 'r' -> "";
            default -> null;
        };
    }
}
