package ru.auracode.auraguild.generator;

import ru.auracode.auraguild.data.RankRegistry;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.RankDef;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Генератор ресурспака AuraGuild: рисует 10 карточек рангов F–SSS+, спрайты
 * монстров, распаковывает шрифт окна диалога mm:dialog (технология MistersDialog)
 * и собирает ZIP с прямыми слешами.
 */
public final class ResourcePackGenerator {
    private static final String NAMESPACE = "auraguild";

    private ResourcePackGenerator() {
    }

    private static final String[][] EMBLEMS = {
            {"goblin", "..######..", ".#......#.", "#.#....#.#", "#........#", "#..####..#", "#.#....#.#", ".#.#..#.#.", "..#....#..", "..##..##..", "...####..."},
            {"fang", "#........#", "##......##", "###....###", "####..####", ".########.", "..######..", "..#.##.#..", "..#.##.#..", "...#..#...", "...#..#..."},
            {"wolf", "#........#", "##......##", "#.#....#.#", "#.#....#.#", "#..#..#..#", ".#..##..#.", "..######..", "...####...", "...#..#...", "...#..#..."},
            {"flame", "....#.....", "...#.#....", "..#..#.#..", ".#.#..#.#.", ".#..#.#.#.", "#..#..#.#.", ".#.#.#.#..", "..#.#.#...", "...#.#....", "....#....."},
            {"bones", "##......##", ".#.##.#.#.", "..#..#..#.", ".########.", ".########.", "..#..#..#.", ".#.##.#.#.", "##......##", "..#....#..", "..#....#.."},
            {"club", "..####....", "..####....", "..####....", "...##.....", "...##.....", "..#..#....", "..#..#....", ".#....#...", ".#....#...", "##....##.."},
            {"orc", "#........#", "##......##", "#.######.#", "#.#....#.#", "#.######.#", "#.#....#.#", ".#.####.#.", "..######..", "..#....#..", ".########."},
            {"eye", "..........", "..######..", ".#......#.", "#...##...#", "#..####..#", "#...#.#..#", ".#.....#..", "..#####...", "....#.....", ".........."},
            {"snow", "....#.....", "#...#...#.", ".#..#..#..", "..#####...", "#########.", "..#####...", ".#..#..#..", "#...#...#.", "....#.....", ".........."},
            {"dragon", "#........#", "##......##", "#.#....#.#", "#..#..#..#", "#...##...#", "#..####..#", ".#.####.#.", "..##..##..", "..#....#..", ".#......#."},
            {"blade", "........##", ".......###", "......###.", ".....###..", "....###...", "...###....", "..###.....", ".###......", "###.......", "##........"},
            {"hydra", "#..#..#...", "##.##.#...", ".#..#.#...", "..#.#.....", "..###.....", "..#.#.....", ".#...#....", ".#...#....", "#.....#...", "#.....#..."},
            {"skull", "..######..", ".########.", "#.##..##.#", "#.##..##.#", "#.######.#", ".#......#.", "..#.##.#..", "...#..#...", "...#..#...", "..#....#.."},
            {"titan", "#..#..#..#", ".########.", "##......##", "#.#....#.#", "#.######.#", "#.#....#.#", "##.####.##", ".#......#.", "..##..##..", "...#..#..."},
            {"star", "....#.....", "....#.....", "...###....", "#########.", ".#######..", "..#####...", ".##...##..", ".#.....#..", "#.......#.", ".........."},
            {"void", "..######..", ".#......#.", "#...##...#", "#..#..#..#", "#..#..#..#", "#...##...#", ".#......#.", "..######..", "....##....", "...####..."}
    };

    public static File generatePack(File packDir, File zipFile, RankRegistry ranks, List<MobDef> mobs) throws IOException {
        File assetsDir = new File(packDir, "assets" + File.separator + NAMESPACE);
        File texDir = new File(assetsDir, "textures" + File.separator + "item");
        File itemsDir = new File(assetsDir, "items");
        File modelsDir = new File(assetsDir, "models" + File.separator + "item");
        deleteTree(packDir);
        texDir.mkdirs();
        itemsDir.mkdirs();
        modelsDir.mkdirs();

        writePackMeta(packDir);
        extractDialogUi(packDir);

        int count = 0;
        for (CardRank rank : CardRank.values()) {
            RankDef def = ranks == null ? null : ranks.get(rank);
            String name = "card_" + rank.id();
            drawRankCard(rank, def == null ? "star" : def.emblem, new File(texDir, name + ".png"));
            writeItemJson(new File(itemsDir, name + ".json"), name);
            writeModelJson(new File(modelsDir, name + ".json"), name);
            count++;
        }
        installCardFont(packDir, texDir);
        for (MobDef mob : mobs) {
            String sprite = mob.displaySprite();
            MobModelArt.generate(mob, texDir, modelsDir, itemsDir, NAMESPACE);
            count++;
        }
        if (count == 0) {
            throw new IllegalStateException("В ресурспак не добавлено ни одной текстуры");
        }
        File parent = zipFile.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        zipDirectory(packDir, zipFile);
        return zipFile;
    }

    private static void installCardFont(File packDir, File texDir) throws IOException {
        File fontFile = new File(packDir, "assets" + File.separator + "mm" + File.separator + "font" + File.separator + "dialog.json");
        File fontTexDir = new File(packDir, "assets" + File.separator + "mm" + File.separator + "textures" + File.separator + "font" + File.separator + "dialog");
        if (!fontFile.exists()) {
            throw new IOException("Не найден assets/mm/font/dialog.json для глифов карточек");
        }
        fontTexDir.mkdirs();
        String json = new String(Files.readAllBytes(fontFile.toPath()), StandardCharsets.UTF_8);
        int close = json.lastIndexOf("]}");
        if (close < 0) {
            throw new IOException("Повреждён assets/mm/font/dialog.json");
        }
        StringBuilder sb = new StringBuilder(json.substring(0, close));
        for (CardRank rank : CardRank.values()) {
            String name = "card_" + rank.id();
            File srcFile = new File(texDir, name + ".png");
            if (!srcFile.exists()) {
                continue;
            }
            BufferedImage src = ImageIO.read(srcFile);
            BufferedImage big = new BufferedImage(384, 240, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = big.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(src, 0, 0, 384, 240, null);
            g.dispose();
            ImageIO.write(big, "png", new File(fontTexDir, name + ".png"));
            sb.append(", {\"type\": \"bitmap\", \"file\": \"mm:font/dialog/").append(name)
                    .append(".png\", \"height\": 240, \"ascent\": 313, \"chars\": [\"")
                    .append((char) (0xE000 + rank.ordinal())).append("\"]}");
        }
        sb.append(json.substring(close));
        writeString(fontFile, sb.toString());
    }

    private static void extractDialogUi(File packDir) throws IOException {
        try (InputStream in = ResourcePackGenerator.class.getClassLoader().getResourceAsStream("dialogui/dialogui.zip")) {
            if (in == null) {
                throw new IOException("В jar отсутствует dialogui/dialogui.zip");
            }
            try (ZipInputStream zis = new ZipInputStream(in, StandardCharsets.UTF_8)) {
                ZipEntry entry;
                byte[] buf = new byte[8192];
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) {
                        continue;
                    }
                    String rel = entry.getName().replace('\\', '/');
                    if (rel.startsWith("/")) {
                        rel = rel.substring(1);
                    }
                    File out = new File(packDir, rel.replace('/', File.separatorChar));
                    File parent = out.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        int n;
                        while ((n = zis.read(buf)) > 0) {
                            fos.write(buf, 0, n);
                        }
                    }
                }
            }
        }
        // Свой портрет мастера гильдии вместо стандартной заглушки p00.png
        File portrait = new File(packDir, "assets/mm/textures/font/dialog/p/p00.png");
        portrait.getParentFile().mkdirs();
        drawMasterPortrait(portrait);
    }

    private static void writePackMeta(File packDir) throws IOException {
        String json = "{\n"
                + "  \"pack\": {\n"
                + "    \"pack_format\": 46,\n"
                + "    \"supported_formats\": {\n"
                + "      \"min_inclusive\": 46,\n"
                + "      \"max_inclusive\": 99\n"
                + "    },\n"
                + "    \"description\": \"AuraGuild — карты авантюристов, бестиарий и окно диалога\"\n"
                + "  }\n"
                + "}\n";
        writeString(new File(packDir, "pack.mcmeta"), json);
    }

    private static void writeItemJson(File file, String name) throws IOException {
        String json = "{\n"
                + "  \"model\": {\n"
                + "    \"type\": \"minecraft:model\",\n"
                + "    \"model\": \"" + NAMESPACE + ":item/" + name + "\"\n"
                + "  }\n"
                + "}";
        writeString(file, json);
    }

    private static void writeModelJson(File file, String name) throws IOException {
        String json = "{\n"
                + "  \"textures\": {\n"
                + "    \"0\": \"" + NAMESPACE + ":item/" + name + "\",\n"
                + "    \"particle\": \"" + NAMESPACE + ":item/" + name + "\"\n"
                + "  },\n"
                + "  \"elements\": [\n"
                + "    {\n"
                + "      \"from\": [0, 3, 7.6],\n"
                + "      \"to\": [16, 13, 8.4],\n"
                + "      \"faces\": {\n"
                + "        \"north\": {\"uv\": [0, 0, 16, 16], \"texture\": \"#0\"},\n"
                + "        \"south\": {\"uv\": [0, 0, 16, 16], \"texture\": \"#0\"}\n"
                + "      }\n"
                + "    }\n"
                + "  ],\n"
                + "  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [0, 0, 0], \"translation\": [0, 0, 0], \"scale\": [0.9, 0.9, 0.9]},\n"
                + "    \"ground\": {\"rotation\": [90, 0, 0], \"translation\": [0, 2, 0], \"scale\": [0.5, 0.5, 0.5]},\n"
                + "    \"fixed\": {\"rotation\": [0, 0, 0], \"translation\": [0, 0, 0], \"scale\": [1, 1, 1]},\n"
                + "    \"thirdperson_righthand\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 1], \"scale\": [0.45, 0.45, 0.45]},\n"
                + "    \"thirdperson_lefthand\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 1], \"scale\": [0.45, 0.45, 0.45]},\n"
                + "    \"firstperson_righthand\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 0], \"scale\": [0.55, 0.55, 0.55]},\n"
                + "    \"firstperson_lefthand\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 0], \"scale\": [0.55, 0.55, 0.55]}\n"
                + "  }\n"
                + "}";
        writeString(file, json);
    }

    private static final Map<Character, String[]> PIXEL_FONT = new java.util.HashMap<>();

    static {
        PIXEL_FONT.put('F', new String[]{"#####", "#....", "#....", "####.", "#....", "#....", "#...."});
        PIXEL_FONT.put('E', new String[]{"#####", "#....", "#....", "####.", "#....", "#....", "#####"});
        PIXEL_FONT.put('D', new String[]{"####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."});
        PIXEL_FONT.put('C', new String[]{".####", "#....", "#....", "#....", "#....", "#....", ".####"});
        PIXEL_FONT.put('B', new String[]{"####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."});
        PIXEL_FONT.put('A', new String[]{".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"});
        PIXEL_FONT.put('S', new String[]{".####", "#....", "#....", ".###.", "....#", "....#", "####."});
        PIXEL_FONT.put('+', new String[]{".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."});
    }

    private static void drawPixelText(Graphics2D g, String text, int cx, int y, int scale, Color color, Color shadow) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += 5 * scale + (i + 1 < text.length() ? scale : 0);
        }
        int x = cx - width / 2;
        for (int pass = 0; pass < 2; pass++) {
            int px = x;
            g.setColor(pass == 0 ? shadow : color);
            int off = pass == 0 ? Math.max(1, scale / 2) : 0;
            for (int i = 0; i < text.length(); i++) {
                String[] rows = PIXEL_FONT.get(text.charAt(i));
                if (rows != null) {
                    for (int r = 0; r < rows.length; r++) {
                        for (int c = 0; c < rows[r].length(); c++) {
                            if (rows[r].charAt(c) == '#') {
                                g.fillRect(px + c * scale + off, y + r * scale + off, scale, scale);
                            }
                        }
                    }
                }
                px += 6 * scale;
            }
        }
    }

    private static void drawRankCard(CardRank rank, String emblem, File out) throws IOException {
        int W = 192;
        int H = 120;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);

        Color rc = parseColor(rank.color());
        int tier = rank.tier();
        boolean scroll = tier >= 6;
        Color gold = new Color(0xF6C453);
        Color goldDark = new Color(0x8A5A12);
        Color goldLight = new Color(0xFFE08A);
        Color ink = new Color(0x1B1308);
        Color cream = new Color(0xFFF3D0);

        Color base;
        Color base2;
        Color baseDeep;
        Color headerBg;
        Color headerText;
        Color bodyText;
        Color subText;
        Color accent;
        Color panelBg;
        Color panelDark;
        if (scroll) {
            Color paper = mix(new Color(0xE9DFC2), rc, 0.12);
            Color paperDark = mix(new Color(0xCBB98F), rc, 0.18);
            ink = mix(new Color(0x2C2A1A), rc, 0.10);
            base = paper;
            base2 = mix(paper, paperDark, 0.65);
            baseDeep = mix(paperDark, ink, 0.18);
            headerBg = mix(new Color(0x3B3420), rc, 0.22);
            headerText = new Color(0xF7EBCB);
            subText = mix(new Color(0xF7EBCB), headerBg, 0.35);
            bodyText = ink;
            accent = mix(rc, gold, 0.55);
            panelBg = mix(paperDark, ink, 0.12);
            panelDark = mix(panelBg, ink, 0.38);
        } else {
            base = mix(rc, new Color(0x3A1E16), 0.22);
            base2 = mix(rc, Color.BLACK, 0.52);
            baseDeep = mix(rc, Color.BLACK, 0.80);
            headerBg = mix(rc, Color.BLACK, 0.72);
            headerText = cream;
            subText = mix(cream, headerBg, 0.25);
            bodyText = cream;
            accent = gold;
            panelBg = baseDeep;
            panelDark = mix(rc, Color.BLACK, 0.88);
        }
        Random rnd = new Random(rank.id().hashCode() * 977L + 31);
        clear(g);

        // Тень, внешняя рамка и карточная основа
        g.setColor(new Color(0, 0, 0, 90));
        g.fillRoundRect(3, 4, 186, 114, 10, 10);
        g.setColor(mix(headerBg, Color.BLACK, 0.42));
        g.fillRoundRect(1, 1, 188, 116, 9, 9);
        g.setColor(goldDark);
        g.fillRoundRect(2, 2, 186, 114, 8, 8);
        g.setPaint(new GradientPaint(0, 0, base, 0, H, base2));
        g.fillRoundRect(4, 4, 182, 110, 7, 7);

        Shape oldClip = g.getClip();
        g.setClip(new RoundRectangle2D.Double(4, 4, 182, 110, 7, 7));

        // Зернистость картона / пергамента
        int speckles = scroll ? 260 : 190;
        for (int i = 0; i < speckles; i++) {
            g.setColor(mix(base2, rnd.nextBoolean() ? Color.WHITE : Color.BLACK, 0.05 + rnd.nextDouble() * 0.12));
            g.fillRect(5 + rnd.nextInt(180), 5 + rnd.nextInt(108), 1 + (rnd.nextInt(5) == 0 ? 1 : 0), 1);
        }
        // Тонкие гильошные диагонали
        g.setColor(withAlpha(mix(base2, Color.WHITE, 0.12), scroll ? 38 : 34));
        for (int x = -H; x < W; x += 11) {
            g.drawLine(x, 40, x + 76, 116);
        }

        String[] emblemPat = emblemPattern(emblem);
        // Крупный водяной знак-эмблема справа
        drawEmblem(g, emblemPat, 132, 45, 5, withAlpha(scroll ? ink : Color.WHITE, scroll ? 22 : 18), null);

        // Верхняя плашка
        g.setColor(headerBg);
        g.fillRect(4, 4, 182, 34);
        g.setColor(mix(headerBg, Color.WHITE, 0.08));
        for (int i = 0; i < 40; i++) {
            g.fillRect(5 + rnd.nextInt(180), 5 + rnd.nextInt(32), 1, 1);
        }
        g.setColor(goldDark);
        g.fillRect(4, 36, 182, 2);
        g.setColor(gold);
        g.fillRect(4, 38, 182, 1);

        // Герб в щите слева в шапке
        g.setColor(mix(headerBg, Color.BLACK, 0.35));
        g.fillRoundRect(8, 6, 28, 26, 5, 5);
        g.setColor(gold);
        g.drawRoundRect(8, 6, 28, 26, 5, 5);
        g.setColor(goldLight);
        g.drawRoundRect(9, 7, 26, 24, 4, 4);
        drawEmblem(g, emblemPat, 12, 9, 2, headerText, withAlpha(Color.BLACK, 120));

        // Заголовок
        tinyText(g, "AURAGUILD", 41, 5, 2, headerText, mix(headerBg, Color.BLACK, 0.55));
        tinyText(g, "ADVENTURER ID CARD", 41, 18, 1, subText, mix(headerBg, Color.BLACK, 0.4));
        tinyText(g, "AURACODE GUILD REGISTRY", 41, 27, 1, mix(subText, headerBg, 0.32), null);

        // Серийный номер, звёзды класса и подпись класса справа
        String serial = "ID AG-" + rank.label() + "-" + (100 + tier * 37);
        tinyTextRight(g, serial, 183, 5, 1, headerText, mix(headerBg, Color.BLACK, 0.5));
        for (int i = 0; i < tier; i++) {
            int sx = 183 - (tier - i) * 5;
            drawStar(g, sx, 16, 2, tier >= 8 ? goldLight : headerText, mix(headerBg, Color.BLACK, 0.55));
        }
        tinyTextRight(g, "CLASS " + tier + "/10", 183, 25, 1, accent, mix(headerBg, Color.BLACK, 0.5));

        // Фоновая схема-компас (референс пергаментного сертификата)
        if (scroll) {
            drawSchematic(g, 169, 82, 25, withAlpha(ink, 52), withAlpha(ink, 28));
        } else {
            drawSchematic(g, 169, 82, 24, withAlpha(cream, 34), withAlpha(cream, 20));
        }

        // Двойная рамка и уголки
        g.setColor(withAlpha(scroll ? ink : goldDark, 190));
        g.drawRect(5, 5, 180, 108);
        g.setColor(withAlpha(scroll ? accent : gold, 185));
        g.drawRect(6, 6, 178, 106);
        for (int[] c : new int[][]{{5, 5}, {183, 5}, {5, 110}, {183, 110}}) {
            g.setColor(scroll ? ink : goldDark);
            g.fillRect(c[0], c[1], 5, 5);
            g.setColor(scroll ? accent : goldLight);
            g.fillRect(c[0] + 1, c[1] + 1, 3, 3);
        }

        // Портретная рамка с гербом ранга
        g.setColor(panelDark);
        g.fillRoundRect(8, 42, 60, 67, 5, 5);
        g.setColor(gold);
        g.drawRoundRect(8, 42, 60, 67, 5, 5);
        g.setColor(accent);
        g.drawRoundRect(9, 43, 58, 65, 4, 4);
        g.setColor(panelBg);
        g.fillRect(11, 45, 54, 61);

        int pcx = 38;
        int pcy = 75;
        for (int i = 0; i < 16; i++) {
            double a1 = Math.toRadians(i * 22.5);
            double a2 = Math.toRadians(i * 22.5 + 11.25);
            int x1 = pcx + (int) (Math.cos(a1) * 34);
            int y1 = pcy + (int) (Math.sin(a1) * 34);
            int x2 = pcx + (int) (Math.cos(a2) * 34);
            int y2 = pcy + (int) (Math.sin(a2) * 34);
            g.setColor(withAlpha(i % 2 == 0 ? accent : goldLight, scroll ? 42 : 56));
            Polygon tri = new Polygon();
            tri.addPoint(pcx, pcy);
            tri.addPoint(x1, y1);
            tri.addPoint(x2, y2);
            g.fillPolygon(tri);
        }
        g.setColor(withAlpha(accent, 190));
        g.drawOval(pcx - 20, pcy - 20, 40, 40);
        g.drawOval(pcx - 16, pcy - 16, 32, 32);
        drawEmblem(g, emblemPat, pcx - 15, pcy - 15, 3, scroll ? ink : headerText, withAlpha(Color.BLACK, 115));
        for (int[] pt : new int[][]{{11, 46}, {63, 46}, {11, 104}, {63, 104}}) {
            g.setColor(gold);
            g.fillRect(pt[0], pt[1], 2, 2);
        }
        tinyTextCentered(g, "GUILD SEAL", pcx, 100, 1, accent, withAlpha(Color.BLACK, 90));

        // Правая часть: ранг, титул, гильдия
        Color textShadow = scroll ? withAlpha(Color.BLACK, 60) : mix(baseDeep, Color.BLACK, 0.4);
        tinyText(g, "RANK " + rank.label(), 76, 42, 2, bodyText, textShadow);
        tinyText(g, rankEnglishTitle(rank), 76, 55, 1, scroll ? mix(ink, accent, 0.35) : accent, null);
        tinyText(g, "AURAGUILD ADVENTURER GUILD", 76, 63, 1, scroll ? mix(ink, base, 0.28) : subText, null);
        g.setColor(withAlpha(scroll ? ink : goldDark, 170));
        g.fillRect(76, 71, 110, 1);
        g.setColor(withAlpha(scroll ? ink : gold, 95));
        g.fillRect(76, 73, 110, 1);

        // Поля удостоверения
        tinyText(g, "EXP: QUESTS", 76, 77, 1, bodyText, null);
        tinyTextRight(g, "TIER " + String.format("%02d", tier) + "/10", 183, 77, 1, bodyText, null);
        tinyText(g, "OWNER: MEMBER", 76, 85, 1, bodyText, null);
        tinyTextRight(g, "WORLD: GUILD", 183, 85, 1, bodyText, null);

        // Полоски характеристик
        int barY = 93;
        tinyText(g, "ATK", 76, barY, 1, bodyText, null);
        drawStatBar(g, 90, barY, 4, Math.min(4, 1 + tier / 3), accent, goldLight, scroll ? ink : panelDark);
        tinyText(g, "DEF", 110, barY, 1, bodyText, null);
        drawStatBar(g, 124, barY, 4, Math.min(4, 1 + tier / 4), accent, goldLight, scroll ? ink : panelDark);
        tinyText(g, "LUCK", 144, barY, 1, bodyText, null);
        drawStatBar(g, 162, barY, 4, Math.min(4, 1 + (tier + 1) / 3), accent, goldLight, scroll ? ink : panelDark);

        tinyText(g, "STATUS: ACTIVE", 76, 101, 1, scroll ? mix(ink, accent, 0.25) : subText, null);
        tinyTextRight(g, "SIGN", 154, 101, 1, scroll ? ink : subText, null);

        // Штрихкод
        g.setColor(scroll ? ink : cream);
        int bx = 76;
        for (int i = 0; i < 18; i++) {
            int bw = (i % 3 == 1) ? 2 : 1;
            if ((i + rnd.nextInt(2)) % 2 == 0) {
                g.fillRect(bx, 106, bw, 7);
            }
            bx += bw + 1;
            if (bx > 108) {
                break;
            }
        }

        // Подпись и восковая печать
        drawSignature(g, 114, 104, tier, scroll ? ink : ink, scroll ? null : mix(baseDeep, Color.BLACK, 0.4));
        drawWaxSeal(g, 174, 104, 8, mix(rc, new Color(0xB4231A), scroll ? 0.42 : 0.32), gold, goldLight);

        g.setClip(oldClip);
        g.setColor(withAlpha(Color.WHITE, 58));
        g.drawRoundRect(4, 4, 182, 110, 7, 7);
        g.dispose();

        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
    }

    private static String rankEnglishTitle(CardRank rank) {
        return switch (rank) {
            case F -> "NOVICE ADVENTURER";
            case E -> "SEEKER OF ADVENTURE";
            case D -> "BRONZE ADVENTURER";
            case C -> "SILVER ADVENTURER";
            case B -> "GOLD ADVENTURER";
            case A -> "PLATINUM ADVENTURER";
            case S -> "MASTER ADVENTURER";
            case SS -> "LEGENDARY ADVENTURER";
            case SSS -> "MYTHIC ADVENTURER";
            case SSS_PLUS -> "ASCENDED ADVENTURER";
        };
    }

    private static Color withAlpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static String[] tinyGlyph(char c) {
        return switch (c) {
            case 'A' -> new String[]{"010", "101", "111", "101", "101"};
            case 'B' -> new String[]{"110", "101", "110", "101", "110"};
            case 'C' -> new String[]{"011", "100", "100", "100", "011"};
            case 'D' -> new String[]{"110", "101", "101", "101", "110"};
            case 'E' -> new String[]{"111", "100", "110", "100", "111"};
            case 'F' -> new String[]{"111", "100", "110", "100", "100"};
            case 'G' -> new String[]{"011", "100", "101", "101", "011"};
            case 'H' -> new String[]{"101", "101", "111", "101", "101"};
            case 'I' -> new String[]{"111", "010", "010", "010", "111"};
            case 'J' -> new String[]{"001", "001", "001", "101", "010"};
            case 'K' -> new String[]{"101", "101", "110", "101", "101"};
            case 'L' -> new String[]{"100", "100", "100", "100", "111"};
            case 'M' -> new String[]{"101", "111", "111", "101", "101"};
            case 'N' -> new String[]{"101", "111", "111", "111", "101"};
            case 'O' -> new String[]{"010", "101", "101", "101", "010"};
            case 'P' -> new String[]{"110", "101", "110", "100", "100"};
            case 'Q' -> new String[]{"010", "101", "101", "111", "011"};
            case 'R' -> new String[]{"110", "101", "110", "101", "101"};
            case 'S' -> new String[]{"011", "100", "010", "001", "110"};
            case 'T' -> new String[]{"111", "010", "010", "010", "010"};
            case 'U' -> new String[]{"101", "101", "101", "101", "111"};
            case 'V' -> new String[]{"101", "101", "101", "101", "010"};
            case 'W' -> new String[]{"101", "101", "111", "111", "101"};
            case 'X' -> new String[]{"101", "101", "010", "101", "101"};
            case 'Y' -> new String[]{"101", "101", "010", "010", "010"};
            case 'Z' -> new String[]{"111", "001", "010", "100", "111"};
            case '0' -> new String[]{"111", "101", "101", "101", "111"};
            case '1' -> new String[]{"010", "110", "010", "010", "111"};
            case '2' -> new String[]{"111", "001", "111", "100", "111"};
            case '3' -> new String[]{"111", "001", "111", "001", "111"};
            case '4' -> new String[]{"101", "101", "111", "001", "001"};
            case '5' -> new String[]{"111", "100", "111", "001", "111"};
            case '6' -> new String[]{"111", "100", "111", "101", "111"};
            case '7' -> new String[]{"111", "001", "001", "010", "010"};
            case '8' -> new String[]{"111", "101", "111", "101", "111"};
            case '9' -> new String[]{"111", "101", "111", "001", "111"};
            case '-' -> new String[]{"000", "000", "111", "000", "000"};
            case '+' -> new String[]{"000", "010", "111", "010", "000"};
            case ':' -> new String[]{"000", "010", "000", "010", "000"};
            case '.' -> new String[]{"000", "000", "000", "000", "010"};
            case '/' -> new String[]{"001", "001", "010", "100", "100"};
            case '\'' -> new String[]{"010", "010", "000", "000", "000"};
            default -> null;
        };
    }

    private static int tinyWidth(String text, int scale) {
        return text.length() * 4 * scale - scale;
    }

    private static int tinyText(Graphics2D g, String text, int x, int y, int scale, Color color, Color shadow) {
        String up = text == null ? "" : text.toUpperCase();
        int cursor = x;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0 && shadow == null) {
                continue;
            }
            int px = x;
            int off = pass == 0 ? (scale > 1 ? 2 : 1) : 0;
            g.setColor(pass == 0 ? shadow : color);
            for (int i = 0; i < up.length(); i++) {
                String[] rows = tinyGlyph(up.charAt(i));
                if (rows != null) {
                    for (int r = 0; r < rows.length; r++) {
                        String row = rows[r];
                        for (int c = 0; c < row.length(); c++) {
                            if (row.charAt(c) == '1') {
                                g.fillRect(px + c * scale + off, y + r * scale + off, scale, scale);
                            }
                        }
                    }
                }
                px += 4 * scale;
            }
            cursor = px;
        }
        return cursor - x - scale;
    }

    private static void tinyTextRight(Graphics2D g, String text, int rightX, int y, int scale, Color color, Color shadow) {
        int w = tinyWidth(text, scale);
        tinyText(g, text, rightX - w, y, scale, color, shadow);
    }

    private static void tinyTextCentered(Graphics2D g, String text, int centerX, int y, int scale, Color color, Color shadow) {
        int w = tinyWidth(text, scale);
        tinyText(g, text, centerX - w / 2, y, scale, color, shadow);
    }

    private static void drawStar(Graphics2D g, int cx, int cy, int r, Color fill, Color outline) {
        Polygon p = new Polygon();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2.0 + i * Math.PI / 5.0;
            double rr = (i % 2 == 0) ? r : r * 0.42;
            p.addPoint(cx + (int) Math.round(Math.cos(a) * rr), cy + (int) Math.round(Math.sin(a) * rr));
        }
        g.setColor(fill);
        g.fillPolygon(p);
        if (outline != null) {
            g.setColor(outline);
            g.drawPolygon(p);
        }
    }

    private static void drawEmblem(Graphics2D g, String[] pattern, int ox, int oy, int px, Color main, Color shadow) {
        if (pattern == null) {
            return;
        }
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0 && shadow == null) {
                continue;
            }
            int off = pass == 0 ? 1 : 0;
            for (int y = 0; y < pattern.length; y++) {
                String row = pattern[y];
                for (int x = 0; x < row.length(); x++) {
                    if (row.charAt(x) == '#') {
                        g.setColor(pass == 0 ? shadow : main);
                        g.fillRect(ox + x * px + off, oy + y * px + off, px, px);
                    }
                }
            }
        }
    }

    private static void drawSchematic(Graphics2D g, int cx, int cy, int r, Color outer, Color inner) {
        g.setColor(outer);
        g.drawOval(cx - r, cy - r, r * 2, r * 2);
        g.drawOval(cx - r * 2 / 3, cy - r * 2 / 3, r * 4 / 3, r * 4 / 3);
        g.setColor(inner);
        g.drawLine(cx - r, cy, cx + r, cy);
        g.drawLine(cx, cy - r, cx, cy + r);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            int x1 = cx + (int) Math.round(Math.cos(a) * r * 0.35);
            int y1 = cy + (int) Math.round(Math.sin(a) * r * 0.35);
            int x2 = cx + (int) Math.round(Math.cos(a) * r);
            int y2 = cy + (int) Math.round(Math.sin(a) * r);
            g.drawLine(x1, y1, x2, y2);
        }
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8.0;
            int x1 = cx + (int) Math.round(Math.cos(a) * r * 0.9);
            int y1 = cy + (int) Math.round(Math.sin(a) * r * 0.9);
            g.fillRect(x1, y1, 2, 2);
        }
        g.setColor(outer);
        g.drawOval(cx - 7, cy - 7, 14, 14);
        g.fillOval(cx - 2, cy - 2, 4, 4);
        // Маленькая схема-пирамида сверху справа
        g.drawLine(cx - 14, cy - r - 6, cx + 2, cy - r - 16);
        g.drawLine(cx + 2, cy - r - 16, cx + 14, cy - r - 6);
        g.drawLine(cx - 14, cy - r - 6, cx + 14, cy - r - 6);
        g.drawLine(cx - 6, cy - r - 6, cx + 2, cy - r - 16);
        g.drawLine(cx + 8, cy - r - 6, cx + 2, cy - r - 16);
    }

    private static void drawStatBar(Graphics2D g, int x, int y, int segments, int filled, Color fill, Color highlight, Color bg) {
        for (int i = 0; i < segments; i++) {
            g.setColor(bg);
            g.fillRect(x + i * 4, y - 1, 4, 7);
            if (i < filled) {
                g.setColor(fill);
                g.fillRect(x + i * 4, y, 3, 5);
                g.setColor(highlight);
                g.fillRect(x + i * 4, y, 3, 1);
            } else {
                g.setColor(withAlpha(fill, 70));
                g.fillRect(x + i * 4, y, 3, 5);
            }
        }
    }

    private static void drawSignature(Graphics2D g, int x, int y, int tier, Color ink, Color shadow) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y + 5);
        p.curveTo(x + 3, y - 2, x + 5, y + 8, x + 10, y + 4);
        p.curveTo(x + 14, y + 1, x + 15, y + 7, x + 22, y + 5);
        p.curveTo(x + 27, y + 4, x + 31, y + 6, x + 35, y + 2);
        p.curveTo(x + 38, y - 2, x + 39, y + 7, x + 46, y + 4);
        p.curveTo(x + 49, y + 3, x + 51, y + 1, x + 53, y + 4);
        if (tier >= 5) {
            p.lineTo(x + 55, y + 4);
            p.curveTo(x + 57, y + 7, x + 58, y + 1, x + 60, y + 4);
        }
        Path2D flourish = new Path2D.Double();
        flourish.moveTo(x - 2, y + 7);
        flourish.curveTo(x + 14, y + 11, x + 36, y + 10, x + 56, y + 6);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (shadow != null) {
            g.setColor(shadow);
            g.translate(1, 1);
            g.draw(p);
            g.draw(flourish);
            g.translate(-1, -1);
        }
        g.setColor(ink);
        g.draw(p);
        g.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(flourish);
        g.setStroke(new BasicStroke(1.0f));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    private static void drawWaxSeal(Graphics2D g, int cx, int cy, int r, Color seal, Color gold, Color goldLight) {
        g.setColor(mix(seal, Color.BLACK, 0.4));
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            int sx = cx + (int) Math.round(Math.cos(a) * (r - 1));
            int sy = cy + (int) Math.round(Math.sin(a) * (r - 1));
            g.fillOval(sx - 2, sy - 2, 5, 5);
        }
        g.setColor(seal);
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(mix(seal, Color.WHITE, 0.18));
        g.fillOval(cx - r + 2, cy - r + 2, r * 2 - 5, r * 2 - 5);
        g.setColor(mix(seal, Color.BLACK, 0.28));
        g.fillOval(cx - r + 3, cy - r + 3, r * 2 - 6, r * 2 - 6);
        g.setColor(gold);
        g.drawOval(cx - r + 3, cy - r + 3, r * 2 - 6, r * 2 - 6);
        tinyTextCentered(g, "AG", cx, cy - 2, 1, goldLight, withAlpha(Color.BLACK, 120));
    }

    private static String[] emblemPattern(String emblem) {
        if (emblem != null) {
            for (String[] e : EMBLEMS) {
                if (e[0].equalsIgnoreCase(emblem)) {
                    String[] rows = new String[e.length - 1];
                    System.arraycopy(e, 1, rows, 0, rows.length);
                    return rows;
                }
            }
        }
        for (String[] e : EMBLEMS) {
            if (e[0].equalsIgnoreCase("star")) {
                String[] rows = new String[e.length - 1];
                System.arraycopy(e, 1, rows, 0, rows.length);
                return rows;
            }
        }
        return new String[10];
    }

    private static void drawMasterPortrait(File out) throws IOException {
        int w = 32;
        int h = 57;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        clear(g);
        Color cloak = new Color(0x1E3A5F);
        Color cloakDark = new Color(0x0F2138);
        Color cloakGold = new Color(0xFBBF24);
        Color skin = new Color(0xE8C39E);
        Color skinDark = new Color(0xC69C76);
        Color hat = new Color(0x4C1D95);
        Color hatDark = new Color(0x2E1065);
        Color beard = new Color(0xE2E8F0);
        Color beardDark = new Color(0x94A3B8);
        Color eye = new Color(0x0F172A);

        // плечи и плащ
        g.setColor(cloakDark);
        g.fillRect(0, 42, w, 15);
        g.setColor(cloak);
        g.fillRect(3, 40, w - 6, 15);
        g.setColor(cloakGold);
        g.fillRect(14, 40, 4, 15);
        g.fillRect(9, 44, 14, 2);
        // шея
        g.setColor(skinDark);
        g.fillRect(13, 34, 6, 8);
        // голова
        g.setColor(skin);
        g.fillRect(9, 14, 14, 20);
        g.setColor(skinDark);
        g.fillRect(9, 14, 2, 20);
        g.fillRect(21, 14, 2, 20);
        // борода
        g.setColor(beard);
        g.fillRect(8, 28, 16, 3);
        g.fillRect(10, 31, 12, 7);
        g.fillRect(12, 38, 8, 3);
        g.setColor(beardDark);
        g.fillRect(13, 30, 6, 1);
        g.fillRect(15, 34, 2, 5);
        // усы и рот
        g.setColor(beardDark);
        g.fillRect(11, 27, 10, 1);
        // глаза и брови
        g.setColor(eye);
        g.fillRect(12, 22, 2, 2);
        g.fillRect(18, 22, 2, 2);
        g.setColor(beard);
        g.fillRect(11, 20, 4, 1);
        g.fillRect(17, 20, 4, 1);
        // нос
        g.setColor(skinDark);
        g.fillRect(15, 23, 2, 3);
        // шляпа мастера
        g.setColor(hatDark);
        g.fillRect(4, 12, 24, 3);
        g.fillRect(7, 6, 18, 7);
        g.fillRect(9, 3, 14, 4);
        g.setColor(hat);
        g.fillRect(8, 12, 16, 2);
        g.fillRect(8, 7, 16, 5);
        g.fillRect(10, 4, 12, 3);
        g.setColor(cloakGold);
        g.fillRect(8, 11, 16, 2);
        g.fillRect(14, 6, 4, 4);
        // перо на шляпе
        g.setColor(new Color(0x38BDF8));
        g.fillRect(24, 4, 2, 8);
        g.fillRect(26, 2, 2, 4);
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
    }

    private static void drawMobTexture(MobDef mob, File out) throws IOException {
        int size = 16;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Palette p = paletteFor(mob);
        String style = styleFor(mob);
        clear(g);

        if (style.equals("beast")) {
            g.setColor(p.dark);
            g.fillRect(4, 1, 2, 3);
            g.fillRect(10, 1, 2, 3);
            g.setColor(p.main);
            g.fillRect(4, 3, 8, 6);
            g.fillRect(5, 9, 6, 5);
            g.setColor(p.dark);
            g.fillRect(6, 11, 1, 4);
            g.fillRect(9, 11, 1, 4);
            g.setColor(p.eye);
            g.fillRect(5, 5, 2, 2);
            g.fillRect(9, 5, 2, 2);
            g.setColor(p.dark);
            g.fillRect(7, 8, 2, 1);
            g.setColor(p.accent);
            g.fillRect(3, 6, 1, 3);
            g.fillRect(12, 6, 1, 3);
        } else if (style.equals("dragon")) {
            g.setColor(p.accent);
            g.fillRect(0, 7, 4, 2);
            g.fillRect(12, 7, 4, 2);
            g.setColor(p.dark);
            g.fillRect(5, 1, 2, 2);
            g.fillRect(9, 1, 2, 2);
            g.setColor(p.main);
            g.fillRect(4, 3, 8, 7);
            g.fillRect(3, 10, 10, 5);
            g.setColor(p.dark);
            g.fillRect(5, 12, 2, 3);
            g.fillRect(9, 12, 2, 3);
            g.setColor(p.eye);
            g.fillRect(5, 5, 2, 2);
            g.fillRect(9, 5, 2, 2);
            g.setColor(p.accent);
            g.fillRect(7, 8, 2, 2);
        } else if (style.equals("golem")) {
            g.setColor(p.dark);
            g.fillRect(2, 2, 12, 12);
            g.setColor(p.main);
            g.fillRect(3, 3, 10, 10);
            g.setColor(p.accent);
            g.fillRect(3, 1, 3, 2);
            g.fillRect(10, 1, 3, 2);
            g.setColor(p.eye);
            g.fillRect(5, 6, 2, 2);
            g.fillRect(9, 6, 2, 2);
            g.setColor(p.dark);
            g.fillRect(5, 10, 6, 1);
            g.fillRect(2, 13, 12, 2);
        } else if (style.equals("skeleton")) {
            g.setColor(p.main);
            g.fillRect(4, 2, 8, 7);
            g.fillRect(4, 9, 8, 5);
            g.setColor(p.dark);
            g.fillRect(5, 4, 2, 2);
            g.fillRect(9, 4, 2, 2);
            g.fillRect(6, 7, 4, 1);
            g.fillRect(6, 10, 4, 1);
            g.fillRect(6, 12, 4, 1);
            g.setColor(p.eye);
            g.fillRect(5, 4, 1, 1);
            g.fillRect(10, 4, 1, 1);
            g.setColor(p.accent);
            g.fillRect(0, 5, 2, 8);
        } else if (style.equals("mage")) {
            g.setColor(p.accent);
            g.fillRect(3, 1, 10, 3);
            g.setColor(p.main);
            g.fillRect(4, 3, 8, 6);
            g.fillRect(3, 9, 10, 6);
            g.setColor(p.dark);
            g.fillRect(6, 9, 4, 6);
            g.setColor(p.eye);
            g.fillRect(5, 5, 2, 2);
            g.fillRect(9, 5, 2, 2);
            g.setColor(p.accent);
            g.fillRect(1, 3, 2, 12);
            g.fillRect(1, 2, 2, 2);
        } else {
            g.setColor(p.main);
            g.fillRect(4, 2, 8, 7);
            g.fillRect(3, 9, 10, 6);
            g.setColor(p.dark);
            g.fillRect(5, 4, 2, 2);
            g.fillRect(9, 4, 2, 2);
            g.fillRect(6, 7, 4, 1);
            g.fillRect(4, 12, 8, 1);
            g.setColor(p.accent);
            g.fillRect(2, 5, 2, 2);
            g.fillRect(12, 5, 2, 2);
            g.fillRect(0, 8, 1, 5);
            g.fillRect(15, 8, 1, 5);
            if (mob.boss) {
                g.setColor(p.gold);
                g.fillRect(4, 0, 1, 2);
                g.fillRect(7, 0, 2, 2);
                g.fillRect(11, 0, 1, 2);
            }
            if (style.equals("goblin")) {
                g.setColor(p.main);
                g.fillRect(2, 4, 2, 2);
                g.fillRect(12, 4, 2, 2);
            }
            if (style.equals("orc")) {
                g.setColor(p.gold);
                g.fillRect(5, 8, 1, 2);
                g.fillRect(10, 8, 1, 2);
            }
        }
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
    }

    private static final class Palette {
        Color main;
        Color dark;
        Color accent;
        Color eye;
        Color gold = new Color(0xFDE047);
    }

    private static Palette paletteFor(MobDef mob) {
        Palette p = new Palette();
        String id = mob.id == null ? "" : mob.id.toLowerCase();
        p.eye = new Color(0xFDE047);
        if (id.contains("goblin_shaman")) {
            p.main = new Color(0x3FA36B);
            p.dark = new Color(0x1E5E3A);
            p.accent = new Color(0x7C3AED);
        } else if (id.contains("goblin_archer")) {
            p.main = new Color(0x74B35A);
            p.dark = new Color(0x3F6B33);
            p.accent = new Color(0x4B5563);
        } else if (id.contains("goblin")) {
            p.main = new Color(0x5E9E45);
            p.dark = new Color(0x3F6B33);
            p.accent = new Color(0x6B7280);
            if (id.contains("chief")) {
                p.main = new Color(0xB45309);
                p.dark = new Color(0x7C2D12);
                p.accent = new Color(0xFBBF24);
            }
        } else if (id.contains("wolf")) {
            p.main = new Color(0x6B7280);
            p.dark = new Color(0x374151);
            p.accent = new Color(0x9CA3AF);
            p.eye = new Color(0xF87171);
        } else if (id.contains("skeleton")) {
            p.main = new Color(0xE5E7EB);
            p.dark = new Color(0x4B5563);
            p.accent = new Color(0xFBBF24);
        } else if (id.contains("dark_mage")) {
            p.main = new Color(0x4C1D95);
            p.dark = new Color(0x2E1065);
            p.accent = new Color(0xA78BFA);
            p.eye = new Color(0xF472B6);
        } else if (id.contains("ice_colossus")) {
            p.main = new Color(0xBAE6FD);
            p.dark = new Color(0x0EA5E9);
            p.accent = new Color(0x7DD3FC);
            p.eye = new Color(0xFFFFFF);
        } else if (id.contains("ice_golem")) {
            p.main = new Color(0x7DD3FC);
            p.dark = new Color(0x0369A1);
            p.accent = new Color(0xE0F2FE);
            p.eye = new Color(0xFFFFFF);
        } else if (id.contains("lich")) {
            p.main = new Color(0xD1D5DB);
            p.dark = new Color(0x4C1D95);
            p.accent = new Color(0x7C3AED);
            p.eye = new Color(0x22D3EE);
        } else if (id.contains("void_dragon")) {
            p.main = new Color(0x4C1D95);
            p.dark = new Color(0x1E1B4B);
            p.accent = new Color(0xA855F7);
            p.eye = new Color(0xF472B6);
        } else if (id.contains("orc_warlord")) {
            p.main = new Color(0x3F6212);
            p.dark = new Color(0x1A2E05);
            p.accent = new Color(0xFBBF24);
            p.eye = new Color(0xF87171);
        } else if (id.contains("orc")) {
            p.main = new Color(0x4D7C0F);
            p.dark = new Color(0x2F4A0A);
            p.accent = new Color(0x9CA3AF);
        } else {
            p.main = new Color(0x5E9E45);
            p.dark = new Color(0x3F6B33);
            p.accent = new Color(0x6B7280);
        }
        return p;
    }

    private static String styleFor(MobDef mob) {
        String base = mob.base == null ? "" : mob.base.toUpperCase();
        String id = mob.id == null ? "" : mob.id.toLowerCase();
        if (base.equals("WOLF") || id.contains("wolf")) {
            return "beast";
        }
        if (base.equals("PHANTOM") || id.contains("dragon")) {
            return "dragon";
        }
        if (id.contains("golem") || id.contains("colossus")) {
            return "golem";
        }
        if (base.equals("SKELETON") || base.equals("WITHER_SKELETON")) {
            return "skeleton";
        }
        if (base.equals("WITCH") || base.equals("EVOKER") || id.contains("mage") || id.contains("shaman")) {
            return "mage";
        }
        if (base.equals("RAVAGER")) {
            return "beast";
        }
        if (id.contains("goblin")) {
            return "goblin";
        }
        if (id.contains("orc") || id.contains("hobgoblin")) {
            return "orc";
        }
        return "humanoid";
    }

    private static void clear(Graphics2D g) {
        g.setComposite(java.awt.AlphaComposite.Clear);
        g.fillRect(0, 0, 4096, 4096);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
    }

    private static Color parseColor(String hex) {
        try {
            String s = hex == null ? "" : hex.replace("#", "").trim();
            if (s.length() == 6) {
                return new Color(Integer.parseInt(s, 16));
            }
        } catch (Exception ignored) {
        }
        return new Color(0x9CA3AF);
    }

    private static Color mix(Color a, Color b, double ratioB) {
        double r = 1.0 - ratioB;
        int red = (int) Math.round(a.getRed() * r + b.getRed() * ratioB);
        int green = (int) Math.round(a.getGreen() * r + b.getGreen() * ratioB);
        int blue = (int) Math.round(a.getBlue() * r + b.getBlue() * ratioB);
        return new Color(Math.max(0, Math.min(255, red)), Math.max(0, Math.min(255, green)), Math.max(0, Math.min(255, blue)));
    }

    private static void writeString(File file, String text) throws IOException {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void deleteTree(File file) {
        if (!file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteTree(c);
            }
        }
        file.delete();
    }

    private static void zipDirectory(File sourceDir, File zipFile) throws IOException {
        if (zipFile.exists() && !zipFile.delete()) {
            throw new IOException("Не удалось удалить старый архив " + zipFile);
        }
        List<File> files = new ArrayList<>();
        collect(sourceDir, files);
        String root = sourceDir.getAbsolutePath();
        List<String> rels = new ArrayList<>();
        for (File f : files) {
            String abs = f.getAbsolutePath();
            String rel = abs.substring(root.length()).replace('\\', '/');
            if (rel.startsWith("/")) {
                rel = rel.substring(1);
            }
            rels.add(rel);
        }
        rels.sort(Comparator.naturalOrder());
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile), StandardCharsets.UTF_8)) {
            zos.setLevel(Deflater.DEFAULT_COMPRESSION);
            for (String rel : rels) {
                File f = new File(sourceDir, rel.replace('/', File.separatorChar));
                ZipEntry entry = new ZipEntry(rel);
                zos.putNextEntry(entry);
                Files.copy(f.toPath(), zos);
                zos.closeEntry();
            }
        }
    }

    private static void collect(File dir, List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File c : children) {
            if (c.isDirectory()) {
                collect(c, out);
            } else if (c.isFile()) {
                out.add(c);
            }
        }
    }
}
