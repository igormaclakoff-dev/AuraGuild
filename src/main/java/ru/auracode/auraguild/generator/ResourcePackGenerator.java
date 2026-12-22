package ru.auracode.auraguild.generator;

import ru.auracode.auraguild.data.RankRegistry;
import ru.auracode.auraguild.model.CardRank;
import ru.auracode.auraguild.model.MobDef;
import ru.auracode.auraguild.model.RankDef;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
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
                + "  \"parent\": \"minecraft:item/generated\",\n"
                + "  \"textures\": {\n"
                + "    \"layer0\": \"" + NAMESPACE + ":item/" + name + "\"\n"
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
        int s = 64;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Color rc = parseColor(rank.color());
        Color rcDark = mix(rc, Color.BLACK, 0.58);
        Color rcDeep = mix(rc, Color.BLACK, 0.84);
        Color bright = mix(rc, Color.WHITE, 0.35);
        Color gold = new Color(0xFBBF24);
        Color goldDark = new Color(0xB45309);
        Color ink = new Color(0x0B1120);
        int tier = rank.tier();
        Random rnd = new Random(rank.id().hashCode() * 977L + 11);
        clear(g);

        // силуэт карты со срезанными углами
        g.setColor(Color.BLACK);
        g.fillRect(3, 1, 58, 62);
        g.fillRect(1, 3, 62, 58);
        g.setColor(rcDark);
        g.fillRect(4, 2, 56, 60);
        g.fillRect(2, 4, 60, 56);
        g.setColor(rc);
        g.fillRect(5, 3, 54, 58);
        g.fillRect(3, 5, 58, 54);
        g.setColor(bright);
        g.fillRect(6, 4, 52, 1);
        g.fillRect(4, 6, 1, 52);
        g.setColor(rcDark);
        g.fillRect(6, 59, 52, 1);
        g.fillRect(59, 6, 1, 52);

        // внутренняя тёмная панель
        g.setColor(ink);
        g.fillRect(6, 6, 52, 52);
        g.setColor(rcDeep);
        g.fillRect(7, 7, 50, 50);
        for (int i = 0; i < 170; i++) {
            g.setColor(mix(rcDeep, rnd.nextBoolean() ? Color.WHITE : Color.BLACK, 0.08 + rnd.nextDouble() * 0.2));
            g.fillRect(8 + rnd.nextInt(48), 8 + rnd.nextInt(48), 1, 1);
        }
        g.setColor(mix(rcDeep, rc, 0.22));
        for (int i = -48; i < 64; i += 9) {
            g.drawLine(i + 7, 56, i + 63, 8);
        }

        // золотая филигрань
        g.setColor(goldDark);
        g.drawRect(9, 9, 46, 46);
        g.setColor(gold);
        g.drawLine(10, 10, 54, 10);
        g.drawLine(10, 10, 10, 54);
        g.setColor(mix(gold, Color.BLACK, 0.3));
        g.drawLine(10, 54, 54, 54);
        g.drawLine(54, 10, 54, 54);

        // угловые самоцветы
        int[][] corners = {{12, 12}, {48, 12}, {12, 48}, {48, 48}};
        for (int[] c : corners) {
            g.setColor(ink);
            g.fillRect(c[0] - 1, c[1] - 1, 5, 5);
            g.setColor(tier >= 6 ? gold : bright);
            g.fillRect(c[0], c[1], 3, 3);
            g.setColor(Color.WHITE);
            g.fillRect(c[0], c[1], 1, 1);
        }
        g.setColor(goldDark);
        for (int y = 22; y <= 46; y += 7) {
            g.fillRect(9, y, 1, 3);
            g.fillRect(54, y, 1, 3);
        }

        // медальон
        int cx = 32, cy = 35, rad = 14;
        g.setColor(ink);
        for (int y = -rad - 2; y <= rad + 2; y++) {
            for (int x = -rad - 2; x <= rad + 2; x++) {
                if (Math.hypot(x, y) <= rad + 2) {
                    g.fillRect(cx + x, cy + y, 1, 1);
                }
            }
        }
        g.setColor(rcDark);
        for (int y = -rad; y <= rad; y++) {
            for (int x = -rad; x <= rad; x++) {
                if (Math.hypot(x, y) <= rad) {
                    g.fillRect(cx + x, cy + y, 1, 1);
                }
            }
        }
        g.setColor(mix(rcDeep, Color.BLACK, 0.25));
        for (int y = -rad + 2; y <= rad - 2; y++) {
            for (int x = -rad + 2; x <= rad - 2; x++) {
                if (Math.hypot(x, y) <= rad - 2) {
                    g.fillRect(cx + x, cy + y, 1, 1);
                }
            }
        }
        g.setColor(gold);
        for (int a = 0; a < 360; a += 3) {
            double r = Math.toRadians(a);
            g.fillRect(cx + (int) Math.round(Math.cos(r) * (rad - 1)), cy + (int) Math.round(Math.sin(r) * (rad - 1)), 1, 1);
        }
        if (tier >= 6) {
            g.setColor(mix(gold, Color.WHITE, 0.3));
            int[][] rays = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
            for (int[] d : rays) {
                for (int k = rad + 2; k < rad + 6; k++) {
                    g.fillRect(cx + d[0] * k, cy + d[1] * k, 1, 1);
                }
            }
        }

        // эмблема ранга с тенью
        String[] pattern = emblemPattern(emblem);
        int px = 2;
        int gw = pattern[0].length() * px;
        int gh = pattern.length * px;
        int ox = cx - gw / 2;
        int oy = cy - gh / 2;
        for (int pass = 0; pass < 2; pass++) {
            int off = pass == 0 ? 1 : 0;
            for (int y = 0; y < pattern.length; y++) {
                for (int x = 0; x < pattern[y].length(); x++) {
                    char ch = pattern[y].charAt(x);
                    if (ch == '#') {
                        g.setColor(pass == 0 ? mix(rcDeep, Color.BLACK, 0.5) : bright);
                        g.fillRect(ox + x * px + off, oy + y * px + off, px, px);
                    } else if (ch == '+') {
                        g.setColor(pass == 0 ? mix(rcDeep, Color.BLACK, 0.5) : gold);
                        g.fillRect(ox + x * px + off, oy + y * px + off, px, px);
                    }
                }
            }
        }

        // лента с названием ранга
        g.setColor(ink);
        g.fillRect(5, 1, 54, 16);
        g.fillRect(3, 4, 58, 10);
        g.setColor(rcDark);
        g.fillRect(7, 2, 50, 14);
        g.fillRect(4, 5, 56, 8);
        g.setColor(rc);
        g.fillRect(9, 3, 46, 12);
        g.fillRect(6, 5, 52, 8);
        g.setColor(bright);
        g.fillRect(9, 3, 46, 1);
        g.setColor(ink);
        g.fillRect(4, 5, 2, 3);
        g.fillRect(4, 10, 2, 3);
        g.fillRect(58, 5, 2, 3);
        g.fillRect(58, 10, 2, 3);
        drawPixelText(g, rank.label(), 32, 2, 2, ink, mix(ink, rcDark, 0.35));

        // звёзды ранга
        int totalW = tier * 4 - 1;
        int sx = 32 - totalW / 2;
        for (int i = 0; i < tier; i++) {
            int x = sx + i * 4;
            int y = 52;
            g.setColor(ink);
            g.fillRect(x - 1, y - 1, 5, 5);
            g.setColor(tier >= 8 ? gold : bright);
            g.fillRect(x, y, 3, 3);
            g.setColor(Color.WHITE);
            g.fillRect(x, y, 1, 1);
        }
        g.setColor(goldDark);
        g.fillRect(14, 50, 36, 1);
        g.setColor(ink);
        g.fillRect(51, 48, 5, 5);
        g.setColor(gold);
        g.fillRect(52, 49, 3, 3);
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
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
