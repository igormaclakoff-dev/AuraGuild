package ru.auracode.auraguild.generator;

import ru.auracode.auraguild.model.MobDef;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Чистые модульные 3D-модели монстров и боссов для ItemDisplay.
 * Каждая часть собрана из цельных кубов с отдельными пиксельными
 * текстурами (лицо, кожа, ткань, броня, кость, дерево, металл, магия, лёд).
 */
public final class MobModelArt {
    private MobModelArt() {
    }

    static final class Pal {
        Color skin = new Color(0x6BAA4F);
        Color skin2 = new Color(0x3F6B33);
        Color cloth = new Color(0x6B7280);
        Color cloth2 = new Color(0x374151);
        Color armor = new Color(0x64748B);
        Color metal = new Color(0x94A3B8);
        Color bone = new Color(0xE5E7EB);
        Color wood = new Color(0x8B5A2B);
        Color accent = new Color(0x8B5CF6);
        Color glow = new Color(0xF0ABFC);
        Color eye = new Color(0xFDE047);
        Color gold = new Color(0xFBBF24);
        Color horn = new Color(0xD6D3D1);

        Pal skin(Color a, Color b) { this.skin = a; this.skin2 = b; return this; }
        Pal cloth(Color a, Color b) { this.cloth = a; this.cloth2 = b; return this; }
        Pal cloth2(Color a, Color b) { this.cloth2 = a; this.armor = b; return this; }
        Pal armor(Color a, Color b) { this.armor = a; this.metal = b; return this; }
        Pal metal(Color a) { this.metal = a; return this; }
        Pal bone(Color a) { this.bone = a; return this; }
        Pal wood(Color a) { this.wood = a; return this; }
        Pal gold(Color a) { this.gold = a; return this; }
        Pal horn(Color a) { this.horn = a; return this; }
        Pal accent(Color a) { this.accent = a; return this; }
        Pal glow(Color a) { this.glow = a; return this; }
        Pal eye(Color a) { this.eye = a; return this; }
    }

    static final class Cube {
        double x1, y1, z1, x2, y2, z2;
        String tex;
        String front;
        String rotAxis;
        double rotAngle;
        double ox, oy, oz;
    }

    static final class Spec {
        Pal pal = new Pal();
        String faceStyle = "goblin";
        final List<Cube> cubes = new ArrayList<>();
        final Map<String, String> kinds = new LinkedHashMap<>();
    }

    static Cube box(Spec s, String tex, double x1, double y1, double z1, double x2, double y2, double z2) {
        return boxF(s, tex, tex, x1, y1, z1, x2, y2, z2);
    }

    static Cube boxF(Spec s, String tex, String front, double x1, double y1, double z1, double x2, double y2, double z2) {
        s.kinds.putIfAbsent(tex, tex);
        s.kinds.putIfAbsent(front, front);
        Cube c = new Cube();
        c.x1 = Math.min(x1, x2);
        c.y1 = Math.min(y1, y2);
        c.z1 = Math.min(z1, z2);
        c.x2 = Math.max(x1, x2);
        c.y2 = Math.max(y1, y2);
        c.z2 = Math.max(z1, z2);
        c.tex = tex;
        c.front = front;
        s.cubes.add(c);
        return c;
    }

    static void rot(Cube c, String axis, double angle, double ox, double oy, double oz) {
        c.rotAxis = axis;
        c.rotAngle = Math.max(-45.0, Math.min(45.0, angle));
        c.ox = ox;
        c.oy = oy;
        c.oz = oz;
    }

    public static void generate(MobDef mob, File texturesDir, File modelsDir, File itemsDir, String ns) throws IOException {
        String sprite = mob.displaySprite();
        Spec spec = buildSpec(sprite.toLowerCase());
        int seed = sprite.hashCode();
        for (Map.Entry<String, String> e : spec.kinds.entrySet()) {
            File tex = new File(texturesDir, "mob_" + sprite + "_" + e.getKey() + ".png");
            drawTexture(e.getValue(), spec.pal, spec.faceStyle, seed + e.getKey().hashCode(), tex);
        }
        String modelName = "mob_" + sprite;
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"textures\": {\n");
        int ti = 0;
        for (Map.Entry<String, String> e : spec.kinds.entrySet()) {
            if (ti++ > 0) {
                sb.append(",\n");
            }
            sb.append("    \"").append(e.getKey()).append("\": \"").append(ns).append(":item/")
                    .append(modelName).append("_").append(e.getKey()).append("\"");
        }
        sb.append("\n  },\n  \"elements\": [\n");
        for (int i = 0; i < spec.cubes.size(); i++) {
            Cube c = spec.cubes.get(i);
            if (i > 0) {
                sb.append(",\n");
            }
            sb.append("    {\n      \"from\": [").append(f(c.x1)).append(", ").append(f(c.y1)).append(", ").append(f(c.z1)).append("],\n");
            sb.append("      \"to\": [").append(f(c.x2)).append(", ").append(f(c.y2)).append(", ").append(f(c.z2)).append("],\n");
            if (c.rotAxis != null) {
                sb.append("      \"rotation\": {\"angle\": ").append(f(c.rotAngle)).append(", \"axis\": \"").append(c.rotAxis)
                        .append("\", \"origin\": [").append(f(c.ox)).append(", ").append(f(c.oy)).append(", ").append(f(c.oz)).append("]},\n");
            }
            sb.append("      \"faces\": {");
            String[] faces = {"north", "east", "south", "west", "up", "down"};
            for (int fi = 0; fi < faces.length; fi++) {
                String tex = faces[fi].equals("south") ? c.front : c.tex;
                if (fi > 0) {
                    sb.append(", ");
                }
                sb.append("\"").append(faces[fi]).append("\": {\"uv\": [0, 0, 16, 16], \"texture\": \"#").append(tex).append("\"}");
            }
            sb.append("}\n    }");
        }
        sb.append("\n  ]\n}");
        writeString(new File(modelsDir, modelName + ".json"), sb.toString());
        String item = "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"" + ns + ":item/" + modelName + "\"\n  }\n}";
        writeString(new File(itemsDir, modelName + ".json"), item);
    }

    static String f(double v) {
        if (v == Math.floor(v)) {
            return String.valueOf((int) v);
        }
        return String.valueOf(Math.round(v * 1000.0) / 1000.0);
    }

    static void writeString(File file, String text) throws IOException {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    static Spec buildSpec(String id) {
        return switch (id) {
            case "goblin_scout" -> goblinScout();
            case "goblin_warrior" -> goblinWarrior();
            case "goblin_archer" -> goblinArcher();
            case "goblin_shaman" -> goblinShaman();
            case "hobgoblin" -> hobgoblin();
            case "hobgoblin_chief" -> hobgoblinChief();
            case "skeleton_archer" -> skeletonArcher();
            case "forest_wolf" -> forestWolf();
            case "orc_warrior" -> orcWarrior();
            case "orc_brute" -> orcBrute();
            case "dark_mage" -> darkMage();
            case "ice_golem" -> iceGolem();
            case "orc_warlord" -> orcWarlord();
            case "ancient_lich" -> ancientLich();
            case "ice_colossus" -> iceColossus();
            case "void_dragon" -> voidDragon();
            default -> goblinScout();
        };
    }

    // ==================== ТЕКСТУРЫ ====================

    static void drawTexture(String kind, Pal p, String faceStyle, int seed, File out) throws IOException {
        int sz = 32;
        BufferedImage img = new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setComposite(java.awt.AlphaComposite.Src);
        Random rnd = new Random(seed * 31L + 7);
        switch (kind) {
            case "face" -> drawFace(g, p, faceStyle, rnd);
            case "skin" -> noiseFill(g, p.skin, p.skin2, rnd, 0);
            case "skin2" -> noiseFill(g, p.skin2, mix(p.skin2, Color.BLACK, 0.4), rnd, 0);
            case "cloth" -> clothFill(g, p.cloth, p.cloth2, rnd);
            case "cloth2" -> clothFill(g, p.cloth2, mix(p.cloth2, Color.BLACK, 0.35), rnd);
            case "armor" -> armorFill(g, p.armor, p.metal, rnd);
            case "metal" -> metalFill(g, p.metal, rnd);
            case "bone" -> boneFill(g, p.bone, rnd);
            case "wood" -> woodFill(g, p.wood, rnd);
            case "horn" -> hornFill(g, p.horn, rnd);
            case "gold" -> goldFill(g, p.gold, rnd);
            case "glow" -> glowFill(g, p.glow);
            case "fur" -> furFill(g, p.skin, p.skin2, rnd);
            case "scale" -> scaleFill(g, p.skin, p.skin2, false);
            case "scale2" -> scaleFill(g, p.skin2, mix(p.skin2, Color.BLACK, 0.3), true);
            case "membrane" -> membraneFill(g, p.cloth, p.cloth2);
            case "accent" -> clothFill(g, p.accent, mix(p.accent, Color.BLACK, 0.45), rnd);
            case "ice" -> iceFill(g, p.armor, p.metal, false, rnd);
            case "ice2" -> iceFill(g, p.skin2, p.skin, true, rnd);
            default -> noiseFill(g, p.skin, p.skin2, rnd, 0);
        }
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
    }

    static void base(Graphics2D g, Color c) {
        g.setColor(c);
        g.fillRect(0, 0, 32, 32);
    }

    static void noiseFill(Graphics2D g, Color base, Color dark, Random rnd, int type) {
        base(g, base);
        for (int i = 0; i < 22; i++) {
            int x = rnd.nextInt(31);
            int y = rnd.nextInt(31);
            g.setColor(mix(base, rnd.nextBoolean() ? Color.WHITE : dark, 0.06 + rnd.nextDouble() * 0.10));
            g.fillRect(x, y, 1 + rnd.nextInt(2), 1);
        }
        g.setColor(mix(base, Color.WHITE, 0.12));
        g.fillRect(1, 1, 30, 1);
        g.fillRect(1, 1, 1, 30);
        g.setColor(mix(base, Color.BLACK, 0.25));
        g.fillRect(1, 30, 30, 1);
        g.fillRect(30, 1, 1, 30);
    }

    static void clothFill(Graphics2D g, Color base, Color dark, Random rnd) {
        base(g, base);
        g.setColor(mix(base, dark, 0.55));
        for (int y = 4; y < 30; y += 5) {
            g.fillRect(0, y, 32, 1);
        }
        g.setColor(mix(base, Color.WHITE, 0.10));
        for (int x = 3; x < 30; x += 6) {
            g.fillRect(x, 0, 1, 32);
        }
        g.setColor(mix(base, Color.BLACK, 0.24));
        g.drawRect(0, 0, 31, 31);
        g.setColor(mix(base, Color.WHITE, 0.14));
        g.drawLine(1, 1, 30, 1);
    }

    static void armorFill(Graphics2D g, Color base, Color trim, Random rnd) {
        base(g, base);
        g.setColor(mix(base, trim, 0.45));
        g.fillRect(0, 2, 32, 3);
        g.fillRect(0, 27, 32, 3);
        g.setColor(mix(base, Color.BLACK, 0.4));
        g.drawRect(1, 5, 30, 21);
        g.fillRect(0, 15, 32, 2);
        g.setColor(trim);
        for (int x = 4; x < 30; x += 8) {
            g.fillRect(x, 8, 2, 2);
            g.fillRect(x, 21, 2, 2);
        }
        g.setColor(mix(base, Color.WHITE, 0.25));
        g.drawLine(2, 6, 29, 6);
    }

    static void metalFill(Graphics2D g, Color base, Random rnd) {
        base(g, base);
        for (int i = 0; i < 8; i++) {
            g.setColor(mix(base, Color.WHITE, 0.18));
            int y = 3 + i * 4;
            g.drawLine(2, y, 20 + rnd.nextInt(8), y);
            g.setColor(mix(base, Color.BLACK, 0.3));
            g.drawLine(4, y + 2, 28, y + 2);
        }
        g.setColor(mix(base, Color.BLACK, 0.45));
        g.drawRect(0, 0, 31, 31);
    }

    static void boneFill(Graphics2D g, Color base, Random rnd) {
        base(g, base);
        for (int i = 0; i < 12; i++) {
            g.setColor(mix(base, Color.BLACK, 0.18 + rnd.nextDouble() * 0.15));
            g.fillRect(rnd.nextInt(31), rnd.nextInt(31), 1, 2 + rnd.nextInt(3));
        }
        g.setColor(mix(base, Color.WHITE, 0.35));
        g.drawLine(1, 1, 30, 1);
        g.setColor(mix(base, Color.BLACK, 0.3));
        g.drawRect(0, 0, 31, 31);
    }

    static void woodFill(Graphics2D g, Color base, Random rnd) {
        base(g, base);
        for (int x = 2; x < 32; x += 5) {
            g.setColor(mix(base, Color.BLACK, 0.35));
            g.drawLine(x, 0, x + rnd.nextInt(3) - 1, 32);
            g.setColor(mix(base, Color.WHITE, 0.14));
            g.drawLine(x + 1, 0, x + 1, 32);
        }
        g.setColor(mix(base, Color.BLACK, 0.4));
        g.drawRect(0, 0, 31, 31);
    }

    static void hornFill(Graphics2D g, Color base, Random rnd) {
        base(g, base);
        for (int y = 2; y < 32; y += 5) {
            g.setColor(mix(base, Color.BLACK, 0.28));
            g.fillRect(0, y, 32, 1);
            g.setColor(mix(base, Color.WHITE, 0.18));
            g.fillRect(0, y + 1, 32, 1);
        }
        g.setColor(mix(base, Color.BLACK, 0.4));
        g.drawRect(0, 0, 31, 31);
    }

    static void goldFill(Graphics2D g, Color base, Random rnd) {
        base(g, base);
        g.setColor(mix(base, Color.WHITE, 0.35));
        g.fillRect(2, 2, 28, 2);
        g.fillRect(2, 2, 2, 28);
        g.setColor(mix(base, Color.BLACK, 0.35));
        g.fillRect(2, 27, 28, 3);
        g.fillRect(27, 2, 3, 28);
        g.setColor(mix(base, Color.WHITE, 0.55));
        g.fillRect(5, 5, 3, 3);
        g.drawRect(0, 0, 31, 31);
    }

    static void glowFill(Graphics2D g, Color glow) {
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double d = Math.hypot(x - 15.5, y - 15.5) / 16.0;
                double k = Math.max(0.0, Math.min(1.0, 1.0 - d));
                g.setColor(mix(mix(glow, Color.BLACK, 0.4), Color.WHITE, k * k));
                g.fillRect(x, y, 1, 1);
            }
        }
        g.setColor(Color.WHITE);
        g.fillRect(13, 13, 6, 6);
    }

    static void furFill(Graphics2D g, Color base, Color dark, Random rnd) {
        base(g, base);
        for (int i = 0; i < 26; i++) {
            int x = rnd.nextInt(30);
            int y = rnd.nextInt(27);
            g.setColor(mix(base, dark, 0.35 + rnd.nextDouble() * 0.4));
            g.fillRect(x, y, 2, 4);
            g.drawLine(x, y, x + 2, y + 3);
        }
        g.setColor(mix(base, Color.BLACK, 0.35));
        g.drawRect(0, 0, 31, 31);
    }

    static void scaleFill(Graphics2D g, Color base, Color deep, boolean small) {
        base(g, deep);
        int step = small ? 6 : 8;
        for (int y = -step; y < 32; y += step) {
            for (int x = -step; x < 32; x += step * 2) {
                int off = ((y / step) & 1) == 0 ? 0 : step;
                int sx = x + off;
                g.setColor(base);
                g.fillRect(sx, y + 1, step, step - 2);
                g.fillRect(sx + 1, y, step - 2, step);
                g.setColor(mix(base, Color.WHITE, 0.22));
                g.fillRect(sx + 2, y + 1, step - 4, 1);
            }
        }
        g.setColor(mix(base, Color.BLACK, 0.38));
        g.drawRect(0, 0, 31, 31);
    }

    static void membraneFill(Graphics2D g, Color base, Color deep) {
        base(g, base);
        g.setColor(mix(base, deep, 0.75));
        for (int i = 0; i < 4; i++) {
            g.drawLine(0, i * 8, 32, i * 8 + 6);
            g.drawLine(i * 8, 0, i * 8 + 5, 32);
        }
        g.setColor(mix(base, Color.WHITE, 0.18));
        for (int i = 0; i < 14; i++) {
            g.fillRect((i * 7) % 32, (i * 11) % 32, 1, 1);
        }
        g.setColor(mix(base, Color.BLACK, 0.42));
        g.drawRect(0, 0, 31, 31);
    }

    static void iceFill(Graphics2D g, Color base, Color deep, boolean dark, Random rnd) {
        base(g, dark ? mix(base, Color.BLACK, 0.22) : base);
        for (int i = 0; i < 5; i++) {
            int x = rnd.nextInt(26);
            int y = rnd.nextInt(26);
            g.setColor(mix(base, Color.WHITE, 0.55));
            g.drawLine(x, y, x + 5, y + 3);
            g.fillRect(x, y, 2, 1);
            g.setColor(mix(base, deep, 0.45));
            g.drawLine(x + 8, y + 9, x + 5, y + 14);
        }
        g.setColor(mix(base, Color.WHITE, 0.7));
        g.drawRect(0, 0, 31, 31);
        g.setColor(mix(base, deep, 0.45));
        g.drawRect(2, 2, 27, 27);
    }

    static void drawFace(Graphics2D g, Pal p, String style, Random rnd) {
        boolean dark = style.equals("mage");
        Color base = dark ? p.cloth2 : (style.equals("skull") || style.equals("lich") ? p.bone : (style.equals("wolf") ? p.skin : p.skin));
        Color shade = dark ? mix(p.cloth2, Color.BLACK, 0.4) : (style.equals("skull") || style.equals("lich") ? mix(p.bone, Color.BLACK, 0.3) : p.skin2);
        noiseFill(g, base, shade, rnd, 0);
        switch (style) {
            case "goblin", "shaman" -> {
                if (style.equals("shaman")) {
                    g.setColor(p.accent);
                    g.fillRect(2, 9, 3, 14);
                    g.fillRect(27, 9, 3, 14);
                    g.fillRect(7, 6, 18, 2);
                }
                g.setColor(shade);
                g.fillRect(4, 8, 9, 2);
                g.fillRect(19, 8, 9, 2);
                g.setColor(p.eye);
                g.fillRect(6, 11, 7, 5);
                g.fillRect(19, 11, 7, 5);
                g.setColor(Color.BLACK);
                g.fillRect(9, 12, 2, 3);
                g.fillRect(21, 12, 2, 3);
                g.setColor(mix(shade, Color.BLACK, 0.25));
                g.fillRect(12, 16, 8, 8);
                g.setColor(mix(p.skin2, Color.BLACK, 0.55));
                g.fillRect(9, 23, 14, 4);
                g.setColor(p.bone);
                g.fillRect(11, 23, 2, 3);
                g.fillRect(15, 23, 2, 3);
                g.fillRect(19, 23, 2, 3);
            }
            case "orc" -> {
                g.setColor(shade);
                g.fillRect(3, 9, 26, 3);
                g.setColor(p.eye);
                g.fillRect(7, 12, 5, 3);
                g.fillRect(20, 12, 5, 3);
                g.setColor(Color.BLACK);
                g.fillRect(9, 13, 2, 2);
                g.fillRect(21, 13, 2, 2);
                g.setColor(mix(p.skin, p.skin2, 0.5));
                g.fillRect(4, 19, 24, 9);
                g.setColor(mix(p.skin2, Color.BLACK, 0.55));
                g.fillRect(9, 23, 14, 3);
                g.setColor(p.bone);
                g.fillRect(5, 19, 3, 8);
                g.fillRect(24, 19, 3, 8);
                g.fillRect(10, 23, 2, 2);
                g.fillRect(20, 23, 2, 2);
            }
            case "skull", "lich" -> {
                g.setColor(mix(base, Color.BLACK, 0.22));
                g.fillRect(3, 6, 26, 2);
                g.setColor(Color.BLACK);
                g.fillRect(6, 11, 7, 7);
                g.fillRect(19, 11, 7, 7);
                g.setColor(style.equals("lich") ? p.glow : p.eye);
                g.fillRect(8, 13, 3, 3);
                g.fillRect(21, 13, 3, 3);
                g.setColor(mix(Color.BLACK, base, 0.25));
                g.fillRect(13, 19, 6, 4);
                g.setColor(mix(base, Color.BLACK, 0.35));
                g.fillRect(8, 24, 16, 4);
                g.setColor(base);
                for (int x = 9; x < 23; x += 4) {
                    g.fillRect(x, 24, 2, 4);
                }
                if (style.equals("lich")) {
                    g.setColor(p.gold);
                    g.fillRect(3, 4, 26, 2);
                }
            }
            case "wolf" -> {
                g.setColor(mix(base, p.skin2, 0.45));
                g.fillRect(4, 18, 24, 9);
                g.setColor(p.eye);
                g.fillRect(6, 10, 6, 3);
                g.fillRect(20, 10, 6, 3);
                g.setColor(Color.BLACK);
                g.fillRect(8, 11, 4, 2);
                g.fillRect(22, 11, 4, 2);
                g.setColor(mix(p.skin2, Color.BLACK, 0.6));
                g.fillRect(13, 18, 6, 5);
                g.fillRect(11, 26, 10, 2);
                g.setColor(p.bone);
                g.fillRect(11, 24, 2, 3);
                g.fillRect(19, 24, 2, 3);
            }
            case "mage" -> {
                g.setColor(mix(p.cloth2, Color.BLACK, 0.25));
                g.fillRect(0, 0, 32, 10);
                g.setColor(p.eye);
                g.fillRect(6, 12, 7, 4);
                g.fillRect(19, 12, 7, 4);
                g.setColor(p.glow);
                g.fillRect(9, 13, 2, 2);
                g.fillRect(21, 13, 2, 2);
                g.setColor(mix(base, Color.BLACK, 0.45));
                g.fillRect(10, 23, 12, 2);
            }
            case "golem" -> {
                g.setColor(mix(base, Color.WHITE, 0.35));
                g.fillRect(4, 8, 24, 2);
                g.setColor(p.eye);
                g.fillRect(5, 12, 8, 4);
                g.fillRect(19, 12, 8, 4);
                g.setColor(mix(p.metal, Color.WHITE, 0.2));
                g.fillRect(7, 13, 4, 2);
                g.fillRect(21, 13, 4, 2);
                g.setColor(mix(base, p.metal, 0.5));
                g.fillRect(12, 18, 8, 3);
                g.fillRect(4, 23, 24, 2);
                g.setColor(p.glow);
                g.fillRect(14, 24, 4, 4);
            }
            case "dragon" -> {
                g.setColor(mix(base, p.skin2, 0.5));
                g.fillRect(2, 5, 28, 4);
                g.setColor(p.eye);
                g.fillRect(6, 11, 8, 4);
                g.fillRect(18, 11, 8, 4);
                g.setColor(Color.BLACK);
                g.fillRect(9, 11, 2, 4);
                g.fillRect(21, 11, 2, 4);
                g.setColor(p.skin2);
                g.fillRect(12, 17, 8, 6);
                g.setColor(mix(p.skin2, Color.BLACK, 0.55));
                g.fillRect(8, 23, 16, 5);
                g.setColor(p.bone);
                for (int x = 9; x < 24; x += 4) {
                    g.fillRect(x, 23, 2, 4);
                }
            }
            default -> {
                g.setColor(p.eye);
                g.fillRect(6, 12, 6, 4);
                g.fillRect(20, 12, 6, 4);
                g.setColor(Color.BLACK);
                g.fillRect(8, 13, 2, 2);
                g.fillRect(22, 13, 2, 2);
            }
        }
        g.setColor(mix(base, Color.BLACK, 0.35));
        g.drawRect(0, 0, 31, 31);
    }

    static Color mix(Color a, Color b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) Math.round(a.getRed() * (1 - k) + b.getRed() * k);
        int gr = (int) Math.round(a.getGreen() * (1 - k) + b.getGreen() * k);
        int bl = (int) Math.round(a.getBlue() * (1 - k) + b.getBlue() * k);
        return new Color(clamp(r), clamp(gr), clamp(bl));
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }


    // ==================== МОДЕЛИ МОБОВ ====================

    static Spec goblinScout() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x6FAE52), new Color(0x3F6B33)).cloth(new Color(0x7C5A3A), new Color(0x4B3421))
                .armor(new Color(0x64748B), new Color(0x94A3B8)).eye(new Color(0xFDE047));
        box(s, "cloth2", 4, 0, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0, 6, 12, 5, 10);
        box(s, "cloth", 4, 0, 5.4, 7, 1.6, 10.6);
        box(s, "cloth", 9, 0, 5.4, 12, 1.6, 10.6);
        box(s, "skin", 4.5, 5, 5.5, 11.5, 10.5, 10.5);
        box(s, "cloth", 4.5, 5.4, 5.8, 11.5, 10.1, 11);
        box(s, "cloth2", 4.5, 5, 5.4, 11.5, 6.3, 11.1);
        box(s, "gold", 7.4, 5, 10.9, 8.6, 6.5, 11.5);
        box(s, "cloth2", 4.8, 8.4, 10.7, 6.2, 10.2, 11.3);
        box(s, "skin", 1, 4.2, 6, 4, 10, 10);
        box(s, "skin", 12, 4.2, 6, 15, 10, 10);
        box(s, "cloth2", 1, 4.2, 5.6, 4, 6.6, 10.4);
        box(s, "cloth2", 12, 4.2, 5.6, 15, 6.6, 10.4);
        box(s, "skin2", 1.2, 2.5, 6.2, 3.8, 4.2, 9.8);
        box(s, "skin2", 12.2, 2.5, 6.2, 14.8, 4.2, 9.8);
        box(s, "armor", 0.4, 9.8, 5, 4.2, 11.6, 11);
        box(s, "metal", 0.4, 11.4, 5, 4.2, 12.2, 11);
        box(s, "cloth2", 4.5, 7, 3, 9, 10, 5.2);
        box(s, "cloth", 5, 8.2, 2.5, 8.5, 9.8, 4.2);
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 12.8);
        box(s, "skin2", 5, 14.1, 10.6, 11, 15, 11.3);
        box(s, "cloth2", 4, 15.2, 5, 12, 16.2, 11);
        box(s, "cloth", 4.2, 11.2, 4.2, 11.8, 15.4, 5.8);
        Cube earL = box(s, "skin", 0, 12.5, 7, 4, 14.3, 9);
        rot(earL, "z", 25, 4, 13.4, 8);
        Cube earR = box(s, "skin", 12, 12.5, 7, 16, 14.3, 9);
        rot(earR, "z", -25, 12, 13.4, 8);
        box(s, "wood", 13.3, 2.2, 10.2, 14.7, 4.8, 11.6);
        box(s, "metal", 12.2, 4.8, 10, 15.8, 5.7, 12);
        box(s, "metal", 13.5, 5.7, 10.6, 14.5, 10.8, 11.4);
        box(s, "metal", 13.8, 10.8, 10.8, 14.2, 11.8, 11.2);
        box(s, "cloth2", 5, 4.5, 10.6, 7, 6.4, 11.8);
        box(s, "gold", 5.7, 5.1, 11.8, 6.3, 5.8, 12.2);
        return s;
    }

    static Spec goblinWarrior() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x5E9E45), new Color(0x355E2C)).cloth(new Color(0x6B5A45), new Color(0x3E3328))
                .armor(new Color(0x64748B), new Color(0xA8B4C4)).eye(new Color(0xFDE047));
        box(s, "cloth2", 4, 0, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0, 6, 12, 5, 10);
        box(s, "armor", 4, 0, 8.6, 7, 3.2, 11.3);
        box(s, "armor", 9, 0, 8.6, 12, 3.2, 11.3);
        box(s, "metal", 4, 2.8, 8.6, 7, 3.6, 11.5);
        box(s, "metal", 9, 2.8, 8.6, 12, 3.6, 11.5);
        box(s, "cloth2", 4, 4.2, 5.6, 7, 5.6, 10.4);
        box(s, "cloth2", 9, 4.2, 5.6, 12, 5.6, 10.4);
        boxF(s, "armor", "armor", 3.6, 5, 5, 12.4, 11.4, 11);
        box(s, "metal", 3.6, 10.8, 10.6, 12.4, 11.7, 11.5);
        box(s, "metal", 3.6, 5, 10.6, 4.6, 11.4, 11.5);
        box(s, "metal", 11.4, 5, 10.6, 12.4, 11.4, 11.5);
        box(s, "cloth2", 3.6, 5, 4.8, 12.4, 6.3, 11.5);
        box(s, "gold", 7.3, 5, 11.2, 8.7, 6.5, 12);
        box(s, "armor", 3.4, 3.4, 4.6, 7.4, 5.2, 5.8);
        box(s, "armor", 8.6, 3.4, 4.6, 12.6, 5.2, 5.8);
        box(s, "armor", 4.6, 3.4, 10.8, 7, 5, 11.8);
        box(s, "armor", 9, 3.4, 10.8, 11.4, 5, 11.8);
        box(s, "skin", 1, 4, 6, 4, 10, 10);
        box(s, "skin", 12, 4, 6, 15, 10, 10);
        box(s, "skin2", 1, 2.2, 6, 4, 4, 10);
        box(s, "skin2", 12, 2.2, 6, 15, 4, 10);
        box(s, "cloth2", 1, 4, 5.5, 4, 6.5, 10.5);
        box(s, "cloth2", 12, 4, 5.5, 15, 6.5, 10.5);
        box(s, "armor", 0, 9.8, 4.5, 4.5, 12.2, 11.5);
        box(s, "metal", 0, 11.8, 4.5, 4.5, 12.8, 11.5);
        box(s, "armor", 11.5, 9.8, 4.5, 16, 12.2, 11.5);
        box(s, "metal", 11.5, 11.8, 4.5, 16, 12.8, 11.5);
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 12.8);
        box(s, "armor", 3.8, 15, 4.8, 12.2, 16.7, 11.2);
        box(s, "metal", 7.3, 12, 11, 8.7, 15.6, 12);
        box(s, "armor", 3.4, 11.2, 5, 4.6, 15.2, 9.4);
        box(s, "armor", 11.4, 11.2, 5, 12.6, 15.2, 9.4);
        Cube earL = box(s, "skin", 0, 12.5, 7, 4, 14.3, 9);
        rot(earL, "z", 25, 4, 13.4, 8);
        Cube earR = box(s, "skin", 12, 12.5, 7, 16, 14.3, 9);
        rot(earR, "z", -25, 12, 13.4, 8);
        box(s, "wood", 0.4, 3, 11.4, 3.2, 5.4, 12.8);
        box(s, "wood", 0, 5.4, 11.2, 2.8, 9.6, 12.8);
        box(s, "wood", 0.4, 9.6, 11.4, 3.2, 12, 12.8);
        box(s, "metal", 0, 5, 11.6, 3.4, 5.8, 12.9);
        box(s, "metal", 0, 9.2, 11.6, 3.4, 10, 12.9);
        box(s, "metal", 0, 3, 11.8, 0.9, 12, 12.9);
        box(s, "metal", 2.4, 3, 11.8, 3.3, 12, 12.9);
        box(s, "metal", 1.1, 6.2, 12.6, 2.6, 8.8, 13.6);
        box(s, "gold", 1.6, 7, 13.4, 2.1, 8, 13.8);
        box(s, "wood", 13.2, 1.6, 10.3, 14.8, 10.6, 11.7);
        box(s, "cloth2", 13, 2, 10.1, 15, 4.4, 11.9);
        box(s, "metal", 12.2, 9.8, 9.8, 15.8, 12.4, 12.2);
        box(s, "metal", 11.4, 10.7, 10.4, 16.6, 11.5, 11.6);
        box(s, "metal", 13.3, 8.8, 10.4, 14.7, 13.4, 11.6);
        box(s, "gold", 13.5, 10.6, 12, 14.5, 11.4, 12.6);
        return s;
    }

    static Spec goblinArcher() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x74B35A), new Color(0x3F6B33)).cloth(new Color(0x4A5D3A), new Color(0x2A3622))
                .armor(new Color(0x5B6B4A), new Color(0x93A37C)).eye(new Color(0xFDE047));
        box(s, "cloth2", 4, 0.5, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0.5, 6, 12, 5, 10);
        box(s, "cloth", 4, 0, 5.4, 7, 1.5, 10.6);
        box(s, "cloth", 9, 0, 5.4, 12, 1.5, 10.6);
        box(s, "cloth", 4.5, 5, 5.5, 11.5, 10.5, 10.5);
        boxF(s, "cloth", "cloth", 4.5, 5.4, 5.7, 11.5, 10.2, 11);
        box(s, "cloth2", 4.5, 5, 5.4, 11.5, 6.3, 11.1);
        box(s, "gold", 7.4, 5, 10.9, 8.6, 6.5, 11.5);
        box(s, "cloth2", 3.8, 4.2, 3.6, 12.2, 11.6, 5);
        box(s, "cloth", 4.2, 3.4, 3.2, 7.8, 5, 4.4);
        box(s, "cloth", 8.2, 3.8, 3.2, 11.4, 5.4, 4.4);
        box(s, "cloth2", 2, 5, 5.5, 4, 10, 10.5);
        box(s, "cloth2", 12, 5, 5.5, 14, 10, 10.5);
        box(s, "skin", 2, 3.5, 6, 4, 5.3, 10);
        box(s, "skin", 12, 3.5, 6, 14, 5.3, 10);
        box(s, "armor", 2, 3.5, 5.5, 4, 5, 10.5);
        box(s, "armor", 12, 3.5, 5.5, 14, 5, 10.5);
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 12.8);
        box(s, "cloth2", 3.8, 14.8, 4.8, 12.2, 16.3, 11.2);
        box(s, "cloth2", 4, 10.8, 4, 12, 15.4, 5.7);
        box(s, "cloth2", 3.2, 11, 5.2, 4.4, 15.4, 9.6);
        box(s, "cloth2", 11.6, 11, 5.2, 12.8, 15.4, 9.6);
        Cube earL = box(s, "skin", 1, 12.2, 7, 4, 14, 9);
        rot(earL, "z", 25, 4, 13.1, 8);
        Cube earR = box(s, "skin", 12, 12.2, 7, 15, 14, 9);
        rot(earR, "z", -25, 12, 13.1, 8);
        box(s, "cloth2", 8.5, 6.5, 2.8, 11.5, 12.5, 5);
        box(s, "armor", 8.3, 11.6, 2.6, 11.7, 12.8, 5.2);
        box(s, "wood", 9.1, 12.6, 3.2, 9.6, 15.8, 3.7);
        box(s, "wood", 10.2, 12.6, 3.8, 10.7, 16.2, 4.3);
        box(s, "wood", 10.9, 12.6, 2.8, 11.4, 15.4, 3.3);
        box(s, "accent", 8.7, 15, 2.8, 10, 16.4, 4);
        box(s, "accent", 9.8, 15.4, 3.4, 11.1, 16.9, 4.6);
        box(s, "accent", 10.5, 14.6, 2.4, 11.8, 16, 3.5);
        box(s, "wood", 0.6, 3.6, 10.5, 1.6, 6.6, 11.5);
        box(s, "wood", 0.9, 6.6, 10.4, 1.8, 9.4, 11.4);
        box(s, "wood", 0.6, 9.4, 10.5, 1.6, 12.2, 11.5);
        box(s, "wood", 0, 2.2, 10.7, 0.9, 4.4, 11.3);
        box(s, "wood", 0, 11.4, 10.7, 0.9, 13.4, 11.3);
        box(s, "cloth2", 0.4, 6, 10, 1.8, 8, 12);
        box(s, "bone", 1.7, 2.6, 10.7, 1.9, 13, 10.9);
        box(s, "metal", 0.2, 12.8, 10.4, 1.5, 13.6, 11.6);
        return s;
    }

    static Spec goblinShaman() {
        Spec s = new Spec();
        s.faceStyle = "shaman";
        s.pal.skin(new Color(0x3FA36B), new Color(0x1E5E3A)).cloth(new Color(0x5B2A86), new Color(0x31134F))
                .armor(new Color(0x0E7490), new Color(0x67E8F9)).accent(new Color(0x22D3EE)).glow(new Color(0xA5F3FC))
                .eye(new Color(0xFDE047));
        box(s, "cloth", 3.2, 0, 4.2, 12.8, 6, 11.8);
        box(s, "cloth2", 2.8, 0, 4, 13.2, 1.8, 12);
        box(s, "cloth2", 4, 4.8, 5, 12, 7, 11.4);
        box(s, "cloth", 4, 5, 4.8, 12, 10.6, 11.4);
        box(s, "cloth2", 3.4, 8.8, 4.4, 12.6, 11.2, 11);
        box(s, "accent", 4, 5, 11, 12, 5.9, 11.8);
        box(s, "gold", 7.3, 5, 11.2, 8.7, 6.4, 12);
        box(s, "accent", 7.2, 1.2, 11.5, 8.8, 4.8, 12.3);
        box(s, "glow", 7.6, 2.2, 12.1, 8.4, 4, 12.7);
        box(s, "cloth2", 1, 5, 5, 4, 10.5, 11);
        box(s, "cloth2", 12, 5, 5, 15, 10.5, 11);
        box(s, "cloth", 0.4, 4.2, 4.8, 2.4, 5.8, 11.4);
        box(s, "cloth", 13.6, 4.2, 4.8, 15.6, 5.8, 11.4);
        box(s, "skin", 1, 2.8, 6, 4, 5, 10);
        box(s, "skin", 12, 2.8, 6, 15, 5, 10);
        box(s, "gold", 1, 4.2, 5.5, 4, 5, 10.5);
        box(s, "gold", 12, 4.2, 5.5, 15, 5, 10.5);
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 12.8);
        box(s, "bone", 4, 14.8, 5, 12, 16, 11.2);
        box(s, "bone", 3, 16, 5.4, 5, 17.4, 8.2);
        rot(box(s, "bone", 0.8, 17.2, 5.8, 3.2, 18.6, 8), "z", 25, 3.2, 17.4, 6.9);
        rot(box(s, "bone", -0.8, 18.4, 6.2, 1.4, 19.6, 7.8), "z", 40, 1.4, 18.6, 7);
        box(s, "bone", 11, 16, 5.4, 13, 17.4, 8.2);
        rot(box(s, "bone", 12.8, 17.2, 5.8, 15.2, 18.6, 8), "z", -25, 12.8, 17.4, 6.9);
        rot(box(s, "bone", 14.6, 18.4, 6.2, 16.8, 19.6, 7.8), "z", -40, 14.6, 18.6, 7);
        box(s, "accent", 6.2, 16, 5, 9.8, 17.4, 7.4);
        box(s, "glow", 7.4, 16.6, 6.2, 8.6, 17.8, 7.2);
        box(s, "bone", 5, 9.2, 11, 6.4, 10.4, 12);
        box(s, "bone", 7.2, 8.6, 11.1, 8.8, 10, 12.1);
        box(s, "bone", 9.6, 9.2, 11, 11, 10.4, 12);
        for (int side = 0; side < 2; side++) {
            double x1 = side == 0 ? 0.4 : 13.4;
            double x2 = side == 0 ? 3.4 : 16.4;
            Cube f = box(s, "accent", x1, 9.6, 4.2, x2, 10.8, 6.2);
            rot(f, "z", side == 0 ? 20 : -20, side == 0 ? 2 : 14, 10.2, 5.2);
            Cube f2 = box(s, "cloth2", x1 - 0.4, 8.2, 4.6, x2 - 0.6, 9.4, 6.4);
            rot(f2, "z", side == 0 ? 30 : -30, side == 0 ? 1.6 : 14.4, 8.8, 5.5);
        }
        box(s, "wood", 14.2, 0, 9.4, 15.2, 14.6, 11);
        box(s, "cloth", 14, 6, 9.2, 15.4, 7.2, 11.2);
        box(s, "cloth2", 14, 11, 9.2, 15.4, 12.2, 11.2);
        box(s, "bone", 12.8, 13.2, 9, 16.4, 15.4, 12);
        box(s, "glow", 13.8, 15.2, 9.8, 15.6, 17.4, 11.8);
        box(s, "accent", 13, 15.6, 10.4, 13.8, 17.2, 11.2);
        box(s, "accent", 15.6, 15.6, 10.4, 16.4, 17.2, 11.2);
        box(s, "accent", 14.3, 17.2, 10.4, 15.1, 18.6, 11.2);
        box(s, "wood", 0, 4, 10, 1.2, 11, 11.2);
        box(s, "glow", -0.3, 10.6, 9.8, 1.5, 12.4, 11.6);
        box(s, "accent", 0.2, 8.4, 9.9, 1, 10.4, 11.7);
        box(s, "cloth2", 12.4, 2, 11.2, 14, 4.2, 12.4);
        box(s, "gold", 12.7, 2.7, 12.2, 13.7, 3.5, 12.8);
        return s;
    }

    static Spec hobgoblin() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x9A5B2E), new Color(0x5C3418)).cloth(new Color(0x7C4A24), new Color(0x3F2412))
                .armor(new Color(0x57534E), new Color(0xA8A29E)).eye(new Color(0xFDE047));
        box(s, "cloth2", 3.5, 0, 5.6, 7, 6.4, 10);
        box(s, "cloth2", 9, 0, 5.6, 12.5, 6.4, 10);
        box(s, "armor", 3.5, 0, 8.4, 7, 3, 11.6);
        box(s, "armor", 9, 0, 8.4, 12.5, 3, 11.6);
        box(s, "metal", 3.5, 0, 11, 7, 1.6, 12.2);
        box(s, "metal", 9, 0, 11, 12.5, 1.6, 12.2);
        box(s, "metal", 3.5, 2.6, 8.4, 7, 3.4, 11.8);
        box(s, "metal", 9, 2.6, 8.4, 12.5, 3.4, 11.8);
        box(s, "cloth2", 3.8, 4.6, 5.6, 7, 6.2, 10.4);
        box(s, "cloth2", 9, 4.6, 5.6, 12.2, 6.2, 10.4);
        boxF(s, "armor", "armor", 3, 6, 4.6, 13, 13, 11.6);
        box(s, "metal", 3, 12, 11, 13, 13.2, 12.2);
        box(s, "gold", 3, 6, 11.2, 13, 7, 12.2);
        for (int row = 0; row < 3; row++) {
            double y = 7.6 + row * 1.5;
            for (int c = 0; c < 4; c++) {
                double x = 3.3 + c * 2.45;
                box(s, "metal", x, y, 11.4, x + 2.1, y + 0.8, 12.1);
            }
        }
        box(s, "cloth2", 3, 5.4, 4.2, 13, 6.6, 11.8);
        box(s, "gold", 7.2, 5.3, 11.5, 8.8, 6.8, 12.5);
        box(s, "armor", 3, 3.4, 4.2, 7.4, 5.4, 6);
        box(s, "armor", 8.6, 3.4, 4.2, 13, 5.4, 6);
        box(s, "cloth", 5, 3, 10.8, 7.4, 5, 11.9);
        box(s, "cloth", 8.6, 3, 10.8, 11, 5, 11.9);
        box(s, "armor", 0, 10, 4.2, 4.6, 13.2, 12);
        box(s, "metal", 0, 12.6, 4.2, 4.6, 13.6, 12);
        box(s, "armor", 11.4, 10, 4.2, 16, 13.2, 12);
        box(s, "metal", 11.4, 12.6, 4.2, 16, 13.6, 12);
        box(s, "skin", 0.8, 4, 5.5, 3.8, 10.4, 10.5);
        box(s, "skin", 12.2, 4, 5.5, 15.2, 10.4, 10.5);
        box(s, "skin2", 0.8, 1.8, 5.9, 3.8, 4, 10.2);
        box(s, "skin2", 12.2, 1.8, 5.9, 15.2, 4, 10.2);
        box(s, "armor", 0.8, 4.2, 5.1, 3.8, 6.6, 10.9);
        box(s, "armor", 12.2, 4.2, 5.1, 15.2, 6.6, 10.9);
        boxF(s, "skin", "face", 4, 12.2, 5, 12, 17, 11);
        box(s, "skin2", 7, 13, 11, 9, 14.6, 13);
        box(s, "skin2", 4.8, 11.8, 10.6, 11.2, 13, 12.6);
        box(s, "bone", 5.2, 13, 12, 6, 14.6, 13.2);
        box(s, "bone", 10, 13, 12, 10.8, 14.6, 13.2);
        box(s, "armor", 3.6, 16.2, 4.4, 12.4, 17.8, 11.4);
        box(s, "metal", 7.2, 13.4, 11, 8.8, 16.6, 12);
        box(s, "cloth", 6.5, 17.6, 4.8, 9.5, 19.2, 8.8);
        rot(box(s, "cloth2", 7.2, 18.8, 5.4, 8.8, 20.2, 8.2), "x", 20, 8, 19.4, 6.8);
        Cube earL = box(s, "skin", 1.2, 13.6, 7, 4, 15.4, 9);
        rot(earL, "z", 25, 4, 14.5, 8);
        Cube earR = box(s, "skin", 12, 13.6, 7, 14.8, 15.4, 9);
        rot(earR, "z", -25, 12, 14.5, 8);
        box(s, "wood", 0, 2, 11, 3, 14, 12.4);
        box(s, "metal", 0, 2, 11.2, 0.9, 14, 12.6);
        box(s, "metal", 2.1, 2, 11.2, 3, 14, 12.6);
        box(s, "metal", 0, 13, 10.8, 3, 14.4, 12.8);
        box(s, "metal", 0, 1.6, 10.8, 3, 3, 12.8);
        box(s, "armor", 0.7, 5, 12.2, 2.3, 11, 13);
        box(s, "gold", 1.2, 7.2, 12.8, 1.8, 8.8, 13.3);
        box(s, "wood", 13.3, 2.5, 10.2, 14.7, 4.5, 11.8);
        box(s, "metal", 11.8, 4.4, 9.8, 16.2, 5.3, 12);
        box(s, "metal", 13.4, 5.3, 10.3, 14.6, 16.4, 11.7);
        box(s, "metal", 13.7, 16.4, 10.6, 14.3, 18, 11.4);
        return s;
    }

    static Spec hobgoblinChief() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x8B3A1E), new Color(0x4A1D0E)).cloth(new Color(0x9F1D1D), new Color(0x521010))
                .armor(new Color(0x3F4654), new Color(0x9AA6B8)).gold(new Color(0xFBBF24)).bone(new Color(0xE5E7EB))
                .horn(new Color(0xD6D3D1)).eye(new Color(0xFDE047));
        box(s, "cloth2", 3, 0, 5, 7, 6, 10);
        box(s, "cloth2", 9, 0, 5, 13, 6, 10);
        box(s, "armor", 3, 0, 8, 7, 3.4, 11.8);
        box(s, "armor", 9, 0, 8, 13, 3.4, 11.8);
        box(s, "metal", 3, 2.8, 8, 7, 3.8, 12);
        box(s, "metal", 9, 2.8, 8, 13, 3.8, 12);
        box(s, "gold", 3.2, 0.6, 11.4, 6.8, 1.6, 12.6);
        box(s, "gold", 9.2, 0.6, 11.4, 12.8, 1.6, 12.6);
        box(s, "cloth2", 3.2, 4.4, 5.4, 7, 6, 10.6);
        box(s, "cloth2", 9, 4.4, 5.4, 12.8, 6, 10.6);
        boxF(s, "armor", "armor", 2, 5, 4, 14, 13.4, 12);
        box(s, "metal", 2, 12.4, 11.4, 14, 13.6, 12.6);
        box(s, "gold", 2, 5, 11.2, 14, 6, 12.4);
        box(s, "gold", 6.3, 6.4, 11.8, 9.7, 12, 13);
        box(s, "armor", 7.2, 7.2, 12.8, 8.8, 11, 13.6);
        box(s, "accent", 7.6, 8, 13.4, 8.4, 10, 13.9);
        box(s, "armor", 2, 3, 4, 7.4, 5.2, 6.2);
        box(s, "armor", 8.6, 3, 4, 14, 5.2, 6.2);
        box(s, "cloth", 4.2, 2.8, 11.4, 7, 4.8, 12.6);
        box(s, "cloth", 9, 2.8, 11.4, 11.8, 4.8, 12.6);
        box(s, "gold", 5, 2.8, 12.2, 7, 3.8, 13);
        box(s, "gold", 9, 2.8, 12.2, 11, 3.8, 13);
        box(s, "armor", -0.4, 10, 3, 4.6, 13.4, 12.2);
        box(s, "gold", -0.4, 12.6, 3, 4.6, 13.8, 12.6);
        box(s, "armor", 11.4, 10, 3, 16.4, 13.4, 12.2);
        box(s, "gold", 11.4, 12.6, 3, 16.4, 13.8, 12.6);
        box(s, "bone", 0.6, 13.4, 7.2, 3.8, 15.6, 9.8);
        box(s, "bone", 12.2, 13.4, 7.2, 15.4, 15.6, 9.8);
        box(s, "cloth2", 1.4, 13.6, 9.2, 2.8, 14.8, 10);
        box(s, "cloth2", 13.2, 13.6, 9.2, 14.6, 14.8, 10);
        Cube hornL1 = box(s, "horn", -1.6, 12, 4.4, 0.8, 13.8, 7.2);
        rot(hornL1, "z", 35, 0, 12.8, 5.8);
        rot(box(s, "horn", -4, 10.8, 5, -1.4, 12.2, 7.2), "z", 45, -1.4, 11.4, 6.1);
        Cube hornR1 = box(s, "horn", 15.2, 12, 4.4, 17.6, 13.8, 7.2);
        rot(hornR1, "z", -35, 16, 12.8, 5.8);
        rot(box(s, "horn", 17.4, 10.8, 5, 20, 12.2, 7.2), "z", -45, 17.4, 11.4, 6.1);
        box(s, "skin", 0, 3.5, 5, 3.4, 10.4, 11);
        box(s, "skin", 12.6, 3.5, 5, 16, 10.4, 11);
        box(s, "armor", 0, 4.2, 4.4, 3.4, 6.6, 11.6);
        box(s, "armor", 12.6, 4.2, 4.4, 16, 6.6, 11.6);
        box(s, "metal", 0, 1.6, 4.8, 3.6, 3.8, 11.2);
        box(s, "metal", 12.4, 1.6, 4.8, 16, 3.8, 11.2);
        boxF(s, "skin", "face", 4, 12, 5, 12, 17.5, 11);
        box(s, "skin2", 7, 13, 11, 9, 14.8, 13.2);
        box(s, "skin2", 4.8, 11.6, 10.4, 11.2, 12.8, 12.4);
        box(s, "bone", 5.2, 12.8, 12, 6, 15, 13.2);
        box(s, "bone", 10, 12.8, 12, 10.8, 15, 13.2);
        box(s, "gold", 3.8, 17, 4.8, 12.2, 18.2, 11.2);
        box(s, "gold", 4.2, 18.2, 5, 5.8, 20, 8);
        box(s, "gold", 6.3, 18.2, 5, 7.9, 21, 8);
        box(s, "gold", 8.1, 18.2, 5, 9.7, 21, 8);
        box(s, "gold", 10.2, 18.2, 5, 11.8, 20, 8);
        box(s, "accent", 7.2, 18.4, 8, 8.8, 20.2, 9.2);
        box(s, "glow", 7.5, 18.7, 9, 8.5, 19.7, 9.6);
        Cube earL = box(s, "skin", 1, 13.4, 7, 4, 15.2, 9);
        rot(earL, "z", 25, 4, 14.4, 8);
        Cube earR = box(s, "skin", 12, 13.4, 7, 15, 15.2, 9);
        rot(earR, "z", -25, 12, 14.4, 8);
        box(s, "cloth", 2.4, 1.2, 2.2, 13.6, 13, 4);
        box(s, "cloth2", 2.4, 0.6, 2.2, 13.6, 2.2, 4.4);
        box(s, "gold", 3.2, 4.8, 3.8, 12.8, 5.6, 4.6);
        box(s, "gold", 7.2, 1.2, 1.9, 8.8, 12.6, 2.5);
        box(s, "fur", 3.4, 12.4, 3, 12.6, 14, 5.8);
        box(s, "fur", 4.4, 13.2, 2.6, 8, 14.6, 5.2);
        box(s, "fur", 8, 13.2, 2.6, 11.6, 14.6, 5.2);
        box(s, "wood", 14, 0, 10, 15.4, 18.4, 11.8);
        box(s, "cloth2", 13.7, 2, 9.8, 15.7, 4.4, 12);
        box(s, "metal", 11.2, 13.6, 9.4, 16.8, 15.8, 12.4);
        box(s, "metal", 11.2, 7.8, 9.4, 16.8, 10, 12.4);
        box(s, "metal", 12.2, 10, 9.8, 13.6, 13.6, 12);
        box(s, "metal", 14.4, 10, 9.8, 15.8, 13.6, 12);
        box(s, "gold", 13.6, 10, 9.6, 14.4, 13.6, 12.6);
        box(s, "gold", 12.2, 13.2, 9, 15.8, 14.2, 12.8);
        box(s, "gold", 12.2, 7.2, 9, 15.8, 8.2, 12.8);
        box(s, "metal", 15.2, 16, 10.2, 16, 19, 11.2);
        box(s, "gold", 14.2, 18.2, 10.2, 15.6, 19.6, 11.6);
        box(s, "wood", 2.2, 13, 2.4, 3.2, 21, 3.6);
        box(s, "cloth", 0.2, 15.6, 2.6, 9.2, 20.4, 3.2);
        box(s, "gold", 0.6, 19.6, 2.2, 8.8, 20.4, 3.4);
        box(s, "accent", 4, 16.8, 3.2, 6, 18.8, 3.6);
        rot(box(s, "cloth", 6.8, 15.8, 2.6, 9.8, 17.2, 3.2), "z", -10, 8, 16.5, 2.9);
        rot(box(s, "cloth2", 7.2, 17.6, 2.6, 10, 19, 3.2), "z", -14, 8.4, 18.3, 2.9);
        return s;
    }

    static Spec skeletonArcher() {
        Spec s = new Spec();
        s.faceStyle = "skull";
        s.pal.bone(new Color(0xE5E7EB)).skin(new Color(0xE5E7EB), new Color(0x6B7280))
                .cloth(new Color(0x3F4855), new Color(0x1E242C)).armor(new Color(0x9CA3AF), new Color(0xD1D5DB))
                .wood(new Color(0x8B5A2B)).accent(new Color(0xFBBF24)).eye(new Color(0xFDE047));
        box(s, "bone", 5.2, 0, 7, 6.8, 5, 9);
        box(s, "bone", 9.2, 0, 7, 10.8, 5, 9);
        box(s, "bone", 4.8, 4.3, 7, 7, 5.4, 9.6);
        box(s, "bone", 9, 4.3, 7, 11.2, 5.4, 9.6);
        box(s, "bone", 5, 0, 8.6, 7, 1.3, 11.6);
        box(s, "bone", 9, 0, 8.6, 11, 1.3, 11.6);
        box(s, "cloth2", 5.1, 2.4, 6.8, 6.9, 3.2, 7.8);
        box(s, "cloth2", 9.1, 2.4, 6.8, 10.9, 3.2, 7.8);
        box(s, "bone", 4.5, 5.2, 7.2, 11.5, 6.6, 10.4);
        box(s, "bone", 7.2, 6.2, 7.6, 8.8, 12, 9);
        box(s, "bone", 4.2, 8.6, 7.4, 7.6, 9.4, 9.8);
        box(s, "bone", 8.4, 8.6, 7.4, 11.8, 9.4, 9.8);
        box(s, "bone", 4, 9.8, 7.4, 7.6, 10.6, 10);
        box(s, "bone", 8.4, 9.8, 7.4, 12, 10.6, 10);
        box(s, "bone", 4.2, 11, 7.4, 7.4, 11.8, 9.8);
        box(s, "bone", 8.6, 11, 7.4, 11.8, 11.8, 9.8);
        box(s, "cloth2", 4.4, 4.8, 9.4, 11.6, 6.2, 10.7);
        box(s, "gold", 7.4, 5, 10.4, 8.6, 6.2, 11.2);
        box(s, "cloth2", 3.6, 4.8, 3.8, 12.4, 12, 5.2);
        box(s, "cloth", 4.2, 3.4, 3.2, 7.8, 5.2, 4.4);
        box(s, "cloth", 8.2, 3.8, 3.2, 11.8, 5.4, 4.4);
        box(s, "cloth2", 4, 15, 4.8, 12, 16.8, 11);
        box(s, "cloth2", 3.6, 11.2, 4.4, 5, 16.2, 10);
        box(s, "cloth2", 11, 11.2, 4.4, 12.4, 16.2, 10);
        box(s, "bone", 2.4, 5.4, 7.2, 4, 10.6, 9);
        box(s, "bone", 12, 5.4, 7.2, 13.6, 10.6, 9);
        box(s, "bone", 1.4, 10.2, 6.8, 4.6, 11.4, 10);
        box(s, "bone", 11.4, 10.2, 6.8, 14.6, 11.4, 10);
        box(s, "bone", 1.6, 3.4, 7.2, 3.8, 5.5, 9.4);
        box(s, "bone", 12.2, 3.4, 7.2, 14.4, 5.5, 9.4);
        box(s, "cloth2", 1.2, 4.2, 6.8, 4.2, 5.3, 10);
        box(s, "cloth2", 11.8, 4.2, 6.8, 14.8, 5.3, 10);
        boxF(s, "bone", "face", 5, 11, 6, 11, 15.6, 11);
        box(s, "bone", 5.8, 10, 8, 10.2, 11.1, 11.2);
        box(s, "bone", 6.7, 9.5, 10.6, 9.3, 10.7, 12);
        box(s, "bone", 6.2, 15.4, 6.6, 9.8, 16.4, 10.4);
        box(s, "cloth2", 8.2, 6, 2.6, 11.4, 12.8, 5);
        box(s, "armor", 8, 12, 2.4, 11.6, 13.2, 5.2);
        box(s, "bone", 9.2, 13, 3.2, 9.7, 16.4, 3.7);
        box(s, "bone", 10.3, 13, 3.8, 10.8, 17, 4.3);
        box(s, "bone", 10.9, 13, 2.8, 11.4, 15.8, 3.3);
        box(s, "accent", 8.8, 15.2, 2.9, 10, 16.6, 4);
        box(s, "accent", 9.9, 15.6, 3.5, 11.1, 17.2, 4.7);
        box(s, "accent", 10.5, 14.8, 2.5, 11.7, 16.2, 3.6);
        box(s, "wood", 0.8, 3.6, 10.5, 1.7, 6.8, 11.4);
        box(s, "wood", 1, 6.8, 10.4, 1.9, 9.6, 11.3);
        box(s, "wood", 0.8, 9.6, 10.5, 1.7, 12.2, 11.4);
        box(s, "wood", 0.2, 2.2, 10.6, 1, 4.4, 11.2);
        box(s, "wood", 0.2, 11.4, 10.6, 1, 13.6, 11.2);
        box(s, "cloth2", 0.6, 6.2, 9.9, 2, 8.2, 11.8);
        box(s, "bone", 1.8, 2.6, 10.7, 2, 13, 10.9);
        box(s, "metal", 0.2, 13, 10.4, 1.6, 13.8, 11.6);
        box(s, "wood", 13.2, 2.4, 10.2, 14.6, 4.4, 11.8);
        box(s, "metal", 12, 4.4, 9.8, 15.4, 5.2, 12);
        box(s, "metal", 13.1, 5.2, 10.3, 14.3, 14.2, 11.7);
        box(s, "metal", 13.4, 14.2, 10.6, 14, 15.6, 11.4);
        return s;
    }

    static Spec forestWolf() {
        Spec s = new Spec();
        s.faceStyle = "wolf";
        s.pal.skin(new Color(0x6B7280), new Color(0x374151)).cloth(new Color(0x4B5563), new Color(0x1F2937))
                .eye(new Color(0xF87171)).bone(new Color(0xE5E7EB));
        box(s, "skin", 4.2, 6, 3, 11.8, 10.2, 13);
        box(s, "fur", 4.2, 8.4, 4, 11.8, 10.8, 12.4);
        box(s, "skin2", 4.4, 5.2, 8.8, 11.6, 8, 13);
        box(s, "fur", 4, 7.8, 9.2, 12, 10.4, 13.2);
        box(s, "skin", 4.8, 9.6, 11, 11.2, 14, 15.4);
        boxF(s, "skin", "face", 4.8, 9.6, 11, 11.2, 14, 15.4);
        box(s, "fur", 4.2, 12.6, 10.6, 11.8, 14.4, 13.2);
        box(s, "skin2", 6.2, 9.8, 15.2, 9.8, 11.6, 16.8);
        box(s, "skin2", 6.4, 8.8, 14.8, 9.6, 9.9, 16.2);
        box(s, "cloth2", 7.2, 10.6, 16.8, 8.8, 11.4, 17.4);
        box(s, "bone", 6.5, 8.8, 15.5, 7.1, 9.8, 16.1);
        box(s, "bone", 8.9, 8.8, 15.5, 9.5, 9.8, 16.1);
        Cube earL = box(s, "skin2", 4, 14, 11, 6, 16.6, 13);
        rot(earL, "z", 20, 5, 14, 12);
        box(s, "fur", 4.6, 14.2, 12.8, 5.8, 15.8, 13.8);
        Cube earR = box(s, "skin2", 10, 14, 11, 12, 16.6, 13);
        rot(earR, "z", -20, 11, 14, 12);
        box(s, "fur", 10.2, 14.2, 12.8, 11.4, 15.8, 13.8);
        for (int i = 0; i < 4; i++) {
            double z = 4.4 + i * 1.8;
            Cube tuft = box(s, "fur", 6.8, 10.4, z, 9.2, 12, z + 1.6);
            rot(tuft, "x", -18, 8, 11, z + 0.8);
        }
        box(s, "fur", 3.6, 8.6, 6.4, 4.8, 11.4, 10.4);
        box(s, "fur", 11.2, 8.6, 6.4, 12.4, 11.4, 10.4);
        for (int side = 0; side < 2; side++) {
            double x1 = side == 0 ? 4.2 : 9.4;
            box(s, "skin2", x1, 3.4, 9.8, x1 + 2.4, 7.2, 12.2);
            box(s, "skin", x1 + 0.2, 0.8, 10.2, x1 + 2.2, 3.6, 11.8);
            box(s, "skin2", x1 - 0.2, 0, 9.8, x1 + 2.6, 1.4, 13.2);
            box(s, "bone", x1 + 0.1, 0, 12.6, x1 + 0.7, 0.8, 13.8);
            box(s, "bone", x1 + 1.7, 0, 12.6, x1 + 2.3, 0.8, 13.8);
            double bx = side == 0 ? 4.2 : 9.4;
            box(s, "skin2", bx, 3.6, 3.4, bx + 2.4, 7.4, 5.8);
            box(s, "skin", bx + 0.2, 0.8, 3.8, bx + 2.2, 3.8, 5.4);
            box(s, "skin2", bx - 0.2, 0, 3.4, bx + 2.6, 1.4, 6.6);
            box(s, "bone", bx + 0.1, 0, 6, bx + 0.7, 0.8, 7);
            box(s, "bone", bx + 1.7, 0, 6, bx + 2.3, 0.8, 7);
        }
        Cube tail1 = box(s, "skin2", 6.8, 7, 0.6, 9.2, 9.4, 3.8);
        rot(tail1, "x", -22, 8, 8.2, 3.4);
        Cube tail2 = box(s, "skin2", 7.1, 8, -2.4, 8.9, 9.8, 0.6);
        rot(tail2, "x", -32, 8, 8.8, 0.2);
        Cube tail3 = box(s, "fur", 7.3, 9, -4.8, 8.7, 10.6, -2.4);
        rot(tail3, "x", -42, 8, 9.6, -2.6);
        box(s, "cloth2", 4, 8.4, 12.2, 12, 9.6, 13.4);
        box(s, "gold", 7.2, 7.8, 13.4, 8.8, 9, 14.2);
        box(s, "bone", 7.6, 6.6, 13.8, 8.4, 7.8, 14.4);
        return s;
    }


    static Spec orcWarrior() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x4D7C0F), new Color(0x27430A)).cloth(new Color(0x4B5563), new Color(0x1F2937))
                .armor(new Color(0x64748B), new Color(0xBFC9D6)).wood(new Color(0x8B5A2B)).gold(new Color(0xFBBF24))
                .eye(new Color(0xFDE047));
        box(s, "skin2", 4, 0, 6, 7.2, 5.5, 10);
        box(s, "skin2", 8.8, 0, 6, 12, 5.5, 10);
        box(s, "armor", 4, 0, 8.4, 7.2, 2.6, 11.4);
        box(s, "armor", 8.8, 0, 8.4, 12, 2.6, 11.4);
        box(s, "metal", 4, 2.2, 8.4, 7.2, 3, 11.6);
        box(s, "metal", 8.8, 2.2, 8.4, 12, 3, 11.6);
        box(s, "cloth2", 3.8, 4.4, 5.6, 7.2, 5.8, 10.4);
        box(s, "cloth2", 8.8, 4.4, 5.6, 12.2, 5.8, 10.4);
        box(s, "skin", 3, 5, 4.6, 13, 12, 11.6);
        boxF(s, "armor", "armor", 3, 6.4, 11, 13, 11.8, 12.4);
        box(s, "metal", 3, 11.2, 10.6, 13, 12.2, 12.8);
        box(s, "metal", 3, 6.2, 11.2, 4, 11.8, 12.6);
        box(s, "metal", 12, 6.2, 11.2, 13, 11.8, 12.6);
        box(s, "cloth2", 3, 5, 4.2, 13, 6.2, 11.8);
        box(s, "gold", 7.2, 5, 11.4, 8.8, 6.6, 12.6);
        box(s, "cloth", 5.4, 2.6, 10.8, 8, 5.4, 12);
        box(s, "cloth", 8, 2.9, 10.8, 10.6, 5.2, 12);
        box(s, "bone", 3.2, 4.6, 10.8, 4.8, 6, 12);
        box(s, "bone", 11.2, 4.6, 10.8, 12.8, 6, 12);
        box(s, "skin", 0.4, 4, 5, 4, 10.8, 11);
        box(s, "skin", 12, 4, 5, 15.6, 10.8, 11);
        box(s, "skin2", 0.4, 1.8, 5.2, 3.8, 4.2, 10.8);
        box(s, "skin2", 12.2, 1.8, 5.2, 15.6, 4.2, 10.8);
        box(s, "armor", 0, 10, 4.2, 4.2, 12.6, 11.8);
        box(s, "armor", 11.8, 10, 4.2, 16, 12.6, 11.8);
        box(s, "metal", 0, 12.2, 4.2, 4.2, 13.2, 11.8);
        box(s, "metal", 11.8, 12.2, 4.2, 16, 13.2, 11.8);
        rot(box(s, "horn", 0.8, 12.6, 6, 2.6, 15.4, 8), "z", 25, 2.2, 13.2, 7);
        box(s, "cloth2", 0.2, 4.2, 4.6, 4, 6.2, 11.4);
        box(s, "cloth2", 12, 4.2, 4.6, 15.8, 6.2, 11.4);
        box(s, "gold", 0.2, 5.6, 10.8, 4, 6.2, 11.8);
        box(s, "gold", 12, 5.6, 10.8, 15.8, 6.2, 11.8);
        boxF(s, "skin", "face", 4, 11.4, 5, 12, 16.4, 11);
        box(s, "skin2", 7, 12.4, 11, 9, 14.2, 13.2);
        box(s, "skin2", 4.8, 11, 10.4, 11.2, 12.2, 12.6);
        box(s, "bone", 5.2, 12, 12, 6, 14, 13.2);
        box(s, "bone", 10, 12, 12, 10.8, 14, 13.2);
        box(s, "cloth2", 5.2, 16, 5, 10.8, 17.2, 10.2);
        Cube earL = box(s, "skin", 1, 13, 7, 4, 15, 9);
        rot(earL, "z", 25, 4, 14, 8);
        Cube earR = box(s, "skin", 12, 13, 7, 15, 15, 9);
        rot(earR, "z", -25, 12, 14, 8);
        box(s, "wood", 13.4, 1.5, 10.4, 15, 8, 11.8);
        box(s, "cloth2", 13.2, 2, 10.2, 15.2, 4.2, 12);
        box(s, "metal", 12, 8, 9.6, 16.4, 10.4, 12.4);
        box(s, "metal", 12.4, 10.2, 9.8, 16, 15.4, 12.2);
        box(s, "metal", 14.4, 13.4, 9.6, 17.2, 16.6, 12.4);
        box(s, "metal", 12.8, 15, 9.8, 14.8, 17.2, 12.2);
        box(s, "gold", 15.2, 14, 9.4, 16.4, 16, 12.6);
        box(s, "gold", 13.8, 8.2, 9.4, 15.2, 9.8, 12.6);
        return s;
    }

    static Spec orcBrute() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x3F6212), new Color(0x1A2E05)).cloth(new Color(0x57534E), new Color(0x292524))
                .armor(new Color(0x4B5563), new Color(0x9CA3AF)).horn(new Color(0xD6D3D1)).bone(new Color(0xE5E7EB))
                .eye(new Color(0xF87171));
        box(s, "skin2", 3.6, 0, 4.5, 7.2, 5.5, 10);
        box(s, "skin2", 8.8, 0, 4.5, 12.4, 5.5, 10);
        box(s, "cloth2", 3.4, 0, 8, 7.2, 2.2, 10.8);
        box(s, "cloth2", 8.8, 0, 8, 12.6, 2.2, 10.8);
        box(s, "metal", 3.4, 0, 10, 7.2, 1.2, 11.4);
        box(s, "metal", 8.8, 0, 10, 12.6, 1.2, 11.4);
        box(s, "skin", 2.5, 5, 3, 13.5, 12.5, 12);
        box(s, "skin2", 4, 10.5, 4, 12, 14, 10.5);
        box(s, "armor", 3.4, 6.5, 11.4, 12.6, 11.2, 12.8);
        box(s, "metal", 3.4, 10.8, 11.2, 12.6, 11.8, 13);
        box(s, "metal", 6.8, 8, 12.6, 9.2, 10, 13.5);
        box(s, "cloth2", 2.5, 5, 2.8, 13.5, 6.4, 12.2);
        box(s, "bone", 5, 5.2, 11.8, 6.6, 6.8, 12.8);
        box(s, "bone", 7.2, 5.2, 11.8, 8.8, 6.8, 12.8);
        box(s, "bone", 9.4, 5.2, 11.8, 11, 6.8, 12.8);
        box(s, "skin", -0.4, 3.5, 4, 3.4, 11.4, 12);
        box(s, "skin", 12.6, 3.5, 4, 16.4, 11.4, 12);
        box(s, "armor", -0.6, 6.8, 3.6, 3.6, 9.6, 12.4);
        box(s, "armor", 12.4, 6.8, 3.6, 16.6, 9.6, 12.4);
        box(s, "metal", -0.6, 9, 10, 3.6, 10, 13);
        box(s, "metal", 12.4, 9, 10, 16.6, 10, 13);
        box(s, "metal", -0.8, 0.5, 3.2, 3.8, 4.6, 12.8);
        box(s, "metal", 12.2, 0.5, 3.2, 16.8, 4.6, 12.8);
        box(s, "horn", -1, 2.4, 4.2, 0.4, 4.2, 11.8);
        box(s, "horn", 15.6, 2.4, 4.2, 17, 4.2, 11.8);
        box(s, "horn", -0.4, 1.2, 11, 3.2, 3.6, 13.2);
        box(s, "horn", 12.8, 1.2, 11, 16.4, 3.6, 13.2);
        box(s, "horn", -0.6, 4.4, 5, 3.4, 5.2, 11);
        box(s, "horn", 12.6, 4.4, 5, 16.6, 5.2, 11);
        rot(box(s, "horn", 7.2, 12.4, 2.4, 8.8, 16.4, 4.4), "x", 25, 8, 13, 3.4);
        rot(box(s, "horn", 7.2, 12.8, 5.6, 8.8, 15.8, 7.6), "x", 25, 8, 13.4, 6.6);
        rot(box(s, "horn", 7.4, 12.4, 8.6, 8.6, 15, 10.6), "x", 25, 8, 13, 9.6);
        rot(box(s, "horn", 3.4, 11.4, 4.4, 5.2, 14.8, 6.4), "x", 32, 4.3, 12.2, 5.4);
        rot(box(s, "horn", 10.8, 11.4, 4.4, 12.6, 14.8, 6.4), "x", 32, 11.7, 12.2, 5.4);
        boxF(s, "skin", "face", 4.8, 10.8, 9.8, 11.2, 15.4, 14.6);
        box(s, "skin2", 7.2, 11.8, 14.6, 8.8, 13.4, 16);
        box(s, "skin2", 5.2, 10.6, 13.8, 10.8, 11.8, 15.6);
        box(s, "bone", 5.6, 11.4, 15.2, 6.4, 13.2, 16.2);
        box(s, "bone", 9.6, 11.4, 15.2, 10.4, 13.2, 16.2);
        box(s, "armor", 4.4, 15, 9.4, 11.6, 16.2, 14);
        Cube earL = box(s, "skin2", 3, 12.6, 11.4, 4.6, 14.4, 13);
        rot(earL, "z", 25, 4, 13.4, 12.2);
        Cube earR = box(s, "skin2", 11.4, 12.6, 11.4, 13, 14.4, 13);
        rot(earR, "z", -25, 12, 13.4, 12.2);
        box(s, "cloth", 5, 3, 11, 8, 5.4, 12.4);
        box(s, "cloth", 8, 3.4, 11, 11, 5.2, 12.4);
        box(s, "bone", 7.2, 3.4, 12, 8.8, 4.8, 12.8);
        return s;
    }

    static Spec darkMage() {
        Spec s = new Spec();
        s.faceStyle = "mage";
        s.pal.cloth(new Color(0x4C1D95), new Color(0x2E1065)).cloth2(new Color(0x1E1B4B), new Color(0x0F0F2D))
                .accent(new Color(0xA78BFA)).glow(new Color(0xF472B6)).wood(new Color(0x3F2A1D)).gold(new Color(0xFBBF24))
                .eye(new Color(0xF472B6));
        box(s, "cloth", 3, 0, 4, 13, 8, 12);
        box(s, "cloth2", 2.4, 0, 3.6, 13.6, 2, 12.4);
        box(s, "cloth", 4, 7, 4.4, 12, 11.6, 11.6);
        box(s, "cloth2", 3.2, 8, 4, 12.8, 10.8, 11.2);
        box(s, "accent", 3.4, 1, 11.4, 12.6, 1.9, 12.6);
        box(s, "gold", 7.2, 8.8, 10.8, 8.8, 10.4, 12);
        box(s, "glow", 7.7, 9.2, 11.8, 8.3, 10, 12.4);
        box(s, "accent", 7.2, 2.2, 11.8, 8.8, 8.6, 12.4);
        box(s, "cloth2", 1, 5, 5, 4, 11, 11);
        box(s, "cloth2", 12, 5, 5, 15, 11, 11);
        box(s, "cloth", 0.2, 4.2, 4.6, 2.4, 6, 11.6);
        box(s, "cloth", 13.6, 4.2, 4.6, 15.8, 6, 11.6);
        box(s, "accent", 0.2, 5.2, 11, 4, 5.8, 12);
        box(s, "accent", 12, 5.2, 11, 15.8, 5.8, 12);
        box(s, "skin2", 0.8, 3, 6, 3.6, 4.8, 10);
        box(s, "skin2", 12.4, 3, 6, 15.2, 4.8, 10);
        boxF(s, "cloth2", "face", 5, 11.4, 6, 11, 15.4, 11);
        box(s, "cloth2", 4, 15, 4.6, 12, 17, 11.4);
        box(s, "cloth2", 3.2, 11.4, 4.4, 5, 16.6, 11);
        box(s, "cloth2", 11, 11.4, 4.4, 12.8, 16.6, 11);
        box(s, "cloth2", 4.6, 11.8, 4, 11.4, 16, 6.2);
        box(s, "cloth", 5.4, 16.6, 4.8, 10.6, 18.4, 9);
        box(s, "cloth2", 6.2, 18.2, 5.2, 9.8, 20.2, 8.6);
        box(s, "cloth", 6.9, 20, 5.8, 9.1, 21.8, 8);
        rot(box(s, "cloth2", 7.4, 21.4, 6.2, 8.6, 23, 7.4), "x", 15, 8, 22.2, 6.8);
        box(s, "accent", 4.6, 16.3, 10.4, 11.4, 17.1, 11.8);
        box(s, "glow", 7.4, 17.4, 6, 8.6, 18.6, 7.2);
        box(s, "cloth2", 2.4, 11.6, 4, 13.6, 13.2, 12);
        box(s, "accent", 2.4, 12.2, 11.2, 4.4, 13, 12.3);
        box(s, "accent", 11.6, 12.2, 11.2, 13.6, 13, 12.3);
        box(s, "cloth", 3.6, 1.4, 2.4, 12.4, 12.2, 4.2);
        box(s, "cloth2", 3.6, 0.4, 2.4, 6.2, 2, 4.2);
        box(s, "cloth2", 6.4, 0.8, 2.4, 9.4, 2.4, 4.2);
        box(s, "cloth2", 9.6, 0.4, 2.4, 12.4, 1.8, 4.2);
        box(s, "glow", 7.4, 4, 3.9, 8.6, 10, 4.4);
        box(s, "wood", 14, 0, 9.2, 15.2, 16.6, 11);
        box(s, "cloth", 13.8, 5, 9, 15.4, 6.4, 11.2);
        box(s, "accent", 13.8, 12, 9, 15.4, 12.8, 11.2);
        box(s, "cloth2", 12.4, 15.4, 9, 13.6, 18.2, 10.6);
        box(s, "cloth2", 15.6, 15.4, 9, 16.8, 18.2, 10.6);
        box(s, "cloth2", 13.8, 16.6, 9.2, 15.4, 19.2, 10.8);
        box(s, "glow", 13.4, 15.8, 10, 15.8, 18.6, 12.6);
        box(s, "accent", 14, 16.2, 12.2, 15.2, 18.2, 13.2);
        box(s, "cloth", 0, 10, 11.4, 3.8, 12.8, 12.8);
        box(s, "cloth2", 0, 9.2, 12.8, 3.8, 12.2, 13.6);
        box(s, "bone", 0.4, 9.5, 12.2, 3.4, 12.3, 13.2);
        box(s, "accent", 1.2, 10.2, 13.5, 2.6, 11.8, 13.9);
        return s;
    }

    static Spec iceGolem() {
        Spec s = new Spec();
        s.faceStyle = "golem";
        s.pal.armor(new Color(0x7DD3FC), new Color(0x0369A1)).skin(new Color(0xBAE6FD), new Color(0x38BDF8))
                .glow(new Color(0xE0F2FE)).eye(new Color(0xFFFFFF)).cloth(new Color(0x0EA5E9), new Color(0x075985));
        box(s, "ice2", 3.6, 0, 5, 7.2, 5.8, 10.8);
        box(s, "ice2", 8.8, 0, 5, 12.4, 5.8, 10.8);
        box(s, "ice", 3.3, 0, 10, 7.4, 2.4, 12.6);
        box(s, "ice", 8.6, 0, 10, 12.7, 2.4, 12.6);
        box(s, "ice2", 3.8, 4.4, 9.6, 7.2, 6, 11.8);
        box(s, "ice2", 8.8, 4.4, 9.6, 12.2, 6, 11.8);
        box(s, "ice", 4, 1.8, 4.4, 7, 4.2, 5.6);
        box(s, "ice", 9, 1.8, 4.4, 12, 4.2, 5.6);
        box(s, "ice", 3, 5, 3.8, 13, 12.6, 11.8);
        box(s, "ice2", 2.6, 5.4, 3.4, 13.4, 8, 12.2);
        box(s, "ice2", 4.4, 11.4, 4, 11.6, 13.4, 11.2);
        box(s, "ice2", 3, 8, 11.2, 13, 12, 12.6);
        box(s, "ice2", 5.4, 8.4, 12, 10.6, 11.6, 13.2);
        box(s, "glow", 6.4, 8.8, 12.8, 9.6, 11.2, 13.8);
        box(s, "ice", 7, 7.4, 12.8, 9, 8.8, 13.6);
        box(s, "cloth", 3.4, 5, 4.4, 12.6, 6.2, 12);
        box(s, "ice2", 7.2, 5, 12, 8.8, 6.6, 13);
        box(s, "ice", 0, 9, 3.4, 4.4, 13.2, 12);
        box(s, "ice", 11.6, 9, 3.4, 16, 13.2, 12);
        box(s, "ice2", 0.4, 12.2, 3.8, 4.4, 13.8, 11.8);
        box(s, "ice2", 11.6, 12.2, 3.8, 15.6, 13.8, 11.8);
        rot(box(s, "ice2", 1, 13.2, 4.4, 3, 16.4, 6.4), "z", 24, 2, 13.6, 5.4);
        rot(box(s, "ice2", 13, 13.2, 4.4, 15, 16.4, 6.4), "z", -24, 14, 13.6, 5.4);
        rot(box(s, "glow", 2.2, 13.8, 6, 3.4, 15.6, 7.2), "z", 30, 2.8, 14.2, 6.6);
        rot(box(s, "glow", 12.6, 13.8, 6, 13.8, 15.6, 7.2), "z", -30, 13.2, 14.2, 6.6);
        box(s, "ice2", 0, 4.4, 5, 3.8, 9.4, 10.6);
        box(s, "ice2", 12.2, 4.4, 5, 16, 9.4, 10.6);
        box(s, "ice", 0.2, 6, 4.4, 3.6, 7.6, 11.2);
        box(s, "ice", 12.4, 6, 4.4, 15.8, 7.6, 11.2);
        box(s, "ice", -0.4, 1.6, 3.6, 4, 5, 12);
        box(s, "ice", 12, 1.6, 3.6, 16.4, 5, 12);
        box(s, "ice2", -0.4, 1.2, 3.2, 4, 2.8, 12.4);
        box(s, "ice2", 12, 1.2, 3.2, 16.4, 2.8, 12.4);
        box(s, "glow", 0.4, 3.2, 11.6, 3.2, 4.4, 12.6);
        box(s, "glow", 12.8, 3.2, 11.6, 15.6, 4.4, 12.6);
        boxF(s, "ice", "face", 4.8, 12.4, 5, 11.2, 16.4, 11);
        box(s, "ice2", 5, 13, 11, 11, 15.8, 11.8);
        box(s, "ice2", 5.2, 11.8, 9.8, 10.8, 13, 12.2);
        box(s, "bone", 5.6, 11.2, 11.4, 6.4, 12.4, 12.6);
        box(s, "bone", 9.6, 11.2, 11.4, 10.4, 12.4, 12.6);
        box(s, "ice2", 4.4, 16, 5, 7.4, 17.6, 9.4);
        box(s, "ice2", 8.6, 16, 5, 11.6, 17.6, 9.4);
        rot(box(s, "ice", 2.6, 16.4, 5.6, 4.4, 19.6, 7.6), "z", 20, 3.5, 16.8, 6.6);
        rot(box(s, "ice", 11.6, 16.4, 5.6, 13.4, 19.6, 7.6), "z", -20, 12.5, 16.8, 6.6);
        rot(box(s, "glow", 7.4, 17.2, 6.2, 8.6, 19.4, 7.4), "x", 18, 8, 17.6, 6.8);
        box(s, "ice2", 6.6, 15.8, 4.2, 9.4, 17.2, 6);
        rot(box(s, "ice", 4, 10.6, 1.4, 6.4, 15.6, 3.6), "x", 25, 5.2, 11.2, 2.6);
        rot(box(s, "ice", 9.6, 10.6, 1.4, 12, 15.6, 3.6), "x", 25, 10.8, 11.2, 2.6);
        rot(box(s, "ice2", 7.2, 11.6, 1, 8.8, 17.4, 3.4), "x", 30, 8, 12, 2.2);
        box(s, "ice2", 5, 6, 2.4, 11, 8, 3.8);
        return s;
    }

    static Spec orcWarlord() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x365314), new Color(0x1A2E05)).cloth(new Color(0xA51D1D), new Color(0x541010))
                .armor(new Color(0x3F4A5A), new Color(0x9AA8BC)).gold(new Color(0xFBBF24)).bone(new Color(0xE5E7EB))
                .horn(new Color(0xD6D3D1)).eye(new Color(0xFDE047));
        box(s, "cloth2", 3, 0, 5, 7, 6, 10);
        box(s, "cloth2", 9, 0, 5, 13, 6, 10);
        box(s, "armor", 3, 0, 8, 7, 3.6, 11.9);
        box(s, "armor", 9, 0, 8, 13, 3.6, 11.9);
        box(s, "metal", 3, 3, 8, 7, 4, 12.1);
        box(s, "metal", 9, 3, 8, 13, 4, 12.1);
        box(s, "gold", 3.2, 0.6, 11.4, 6.8, 1.6, 12.6);
        box(s, "gold", 9.2, 0.6, 11.4, 12.8, 1.6, 12.6);
        box(s, "cloth2", 3.2, 4.4, 5.4, 7, 6, 10.6);
        box(s, "cloth2", 9, 4.4, 5.4, 12.8, 6, 10.6);
        boxF(s, "armor", "armor", 2, 5, 4, 14, 13.6, 12);
        box(s, "metal", 2, 12.6, 11.4, 14, 13.8, 12.6);
        box(s, "gold", 2, 5, 11.2, 14, 6, 12.4);
        box(s, "gold", 6.2, 6.2, 11.8, 9.8, 12.2, 13);
        box(s, "glow", 7.6, 7.4, 13.4, 8.4, 11, 13.9);
        box(s, "armor", 2, 3, 4, 7.4, 5.2, 6.2);
        box(s, "armor", 8.6, 3, 4, 14, 5.2, 6.2);
        box(s, "cloth", 4.2, 2.8, 11.2, 7, 5.2, 12.6);
        box(s, "cloth", 9, 2.8, 11.2, 11.8, 5.2, 12.6);
        box(s, "gold", 5, 2.8, 12.2, 7, 3.8, 13);
        box(s, "gold", 9, 2.8, 12.2, 11, 3.8, 13);
        box(s, "bone", 3, 4.4, 11.2, 5, 5.8, 12.8);
        box(s, "bone", 11, 4.4, 11.2, 13, 5.8, 12.8);
        box(s, "armor", -1, 9.6, 2.6, 4.8, 13.5, 12.4);
        box(s, "gold", -1, 12.8, 2.6, 4.8, 14, 12.8);
        box(s, "armor", 11.2, 9.6, 2.6, 17, 13.5, 12.4);
        box(s, "gold", 11.2, 12.8, 2.6, 17, 14, 12.8);
        box(s, "bone", 0.4, 13.4, 7, 3.6, 15.6, 9.6);
        box(s, "bone", 12.4, 13.4, 7, 15.6, 15.6, 9.6);
        box(s, "cloth2", 1.4, 13.6, 9, 2.6, 14.8, 9.8);
        box(s, "cloth2", 13.4, 13.6, 9, 14.6, 14.8, 9.8);
        rot(box(s, "horn", -3.2, 11, 4, -1, 13.4, 7), "z", 40, -1, 12.2, 5.5);
        rot(box(s, "horn", 17, 11, 4, 19.2, 13.4, 7), "z", -40, 17, 12.2, 5.5);
        box(s, "skin", 0, 3.5, 4.8, 3.6, 10.4, 11.2);
        box(s, "skin", 12.4, 3.5, 4.8, 16, 10.4, 11.2);
        box(s, "armor", 0, 4.2, 4, 3.6, 6.6, 11.8);
        box(s, "armor", 12.4, 4.2, 4, 16, 6.6, 11.8);
        box(s, "gold", 0, 4.2, 10.8, 3.6, 5, 12.2);
        box(s, "gold", 12.4, 4.2, 10.8, 16, 5, 12.2);
        box(s, "metal", 0, 1.4, 4.4, 3.8, 3.8, 11.4);
        box(s, "metal", 12.2, 1.4, 4.4, 16, 3.8, 11.4);
        box(s, "horn", 0.4, 2.2, 11.2, 3.4, 3.4, 13);
        box(s, "horn", 12.6, 2.2, 11.2, 15.6, 3.4, 13);
        boxF(s, "skin", "face", 4, 12, 5, 12, 17.4, 11);
        box(s, "skin2", 7, 13, 11, 9, 15, 13.4);
        box(s, "skin2", 4.8, 11.4, 10.4, 11.2, 12.8, 12.8);
        box(s, "bone", 5.2, 12.2, 12, 6, 14.6, 13.2);
        box(s, "bone", 10, 12.2, 12, 10.8, 14.6, 13.2);
        box(s, "armor", 3.6, 16.2, 4.6, 12.4, 18, 11.4);
        box(s, "gold", 3.4, 17, 4.2, 12.6, 17.8, 11.8);
        box(s, "metal", 7, 13.6, 11.2, 9, 16.6, 12.4);
        box(s, "gold", 7.2, 16.8, 9.6, 8.8, 18.4, 11.2);
        box(s, "glow", 7.6, 17.2, 11, 8.4, 18, 11.6);
        Cube hL = box(s, "horn", 1.4, 16.6, 5.4, 4.4, 18.6, 8.4);
        rot(hL, "z", 33, 4, 17.6, 6.9);
        rot(box(s, "horn", -2.2, 17.8, 5.8, 1.2, 19.6, 8), "z", 44, 1.2, 18.6, 6.9);
        Cube hR = box(s, "horn", 11.6, 16.6, 5.4, 14.6, 18.6, 8.4);
        rot(hR, "z", -33, 12, 17.6, 6.9);
        rot(box(s, "horn", 14.8, 17.8, 5.8, 18.2, 19.6, 8), "z", -44, 14.8, 18.6, 6.9);
        Cube earL = box(s, "skin", 1, 13.4, 7, 4, 15.2, 9);
        rot(earL, "z", 25, 4, 14.4, 8);
        Cube earR = box(s, "skin", 12, 13.4, 7, 15, 15.2, 9);
        rot(earR, "z", -25, 12, 14.4, 8);
        box(s, "cloth", 2.2, 1, 2, 13.8, 13, 4);
        box(s, "cloth2", 2.2, 0.4, 2, 13.8, 2, 4.4);
        box(s, "gold", 3, 4.8, 3.8, 13, 5.8, 4.6);
        box(s, "gold", 7.2, 1, 1.8, 8.8, 12.8, 2.6);
        box(s, "fur", 3, 12.4, 3, 13, 14, 5.8);
        box(s, "fur", 4, 13.2, 2.6, 8, 14.6, 5.4);
        box(s, "fur", 8, 13.2, 2.6, 12, 14.6, 5.4);
        box(s, "wood", 2.2, 12, 2.4, 3.4, 21, 3.6);
        box(s, "cloth", 0.2, 15.6, 2.6, 9.4, 20.6, 3.2);
        box(s, "gold", 0.6, 19.8, 2.2, 9, 20.6, 3.4);
        box(s, "bone", 4.2, 16.8, 3.2, 6, 18.6, 3.6);
        box(s, "bone", 4.6, 18.6, 3.2, 5.6, 19.2, 3.6);
        rot(box(s, "cloth", 6.8, 15.8, 2.6, 9.8, 17.2, 3.2), "z", -10, 8, 16.5, 2.9);
        rot(box(s, "cloth2", 7.2, 17.6, 2.6, 10, 19, 3.2), "z", -14, 8.4, 18.3, 2.9);
        box(s, "wood", 14, 0, 10, 15.4, 19.8, 11.8);
        box(s, "cloth2", 13.7, 2, 9.8, 15.7, 4.6, 12);
        box(s, "gold", 13.8, 14.6, 9.8, 15.6, 15.6, 12);
        box(s, "gold", 13.8, 8.2, 9.8, 15.6, 9.2, 12);
        box(s, "metal", 10.2, 13.4, 9.2, 16.8, 15.8, 12.6);
        box(s, "metal", 10.2, 7.6, 9.2, 16.8, 10, 12.6);
        box(s, "metal", 11.2, 10, 9.6, 13, 13.4, 12.2);
        box(s, "metal", 14, 10, 9.6, 15.8, 13.4, 12.2);
        box(s, "gold", 13.2, 10, 9.4, 13.8, 13.4, 12.6);
        box(s, "metal", 8.4, 14.6, 10, 10.2, 16, 11.8);
        box(s, "metal", 8.4, 7.4, 10, 10.2, 8.8, 11.8);
        box(s, "gold", 10.2, 12.8, 8.8, 16.4, 13.8, 13);
        box(s, "gold", 10.2, 7, 8.8, 16.4, 8, 13);
        box(s, "metal", 15.2, 16.4, 10.2, 16, 20.2, 11.2);
        box(s, "gold", 14.2, 19.2, 10.2, 15.6, 20.4, 11.6);
        return s;
    }

    static Spec ancientLich() {
        Spec s = new Spec();
        s.faceStyle = "lich";
        s.pal.bone(new Color(0xD8DDE6)).cloth(new Color(0x4C1D95), new Color(0x2E1065))
                .cloth2(new Color(0x191438), new Color(0x0D0A22)).accent(new Color(0x8B5CF6)).glow(new Color(0x22D3EE))
                .gold(new Color(0xFBBF24)).wood(new Color(0x3F2A1D)).metal(new Color(0x64748B)).eye(new Color(0x22D3EE));
        box(s, "cloth", 3, 1.5, 4, 13, 8.4, 12);
        box(s, "cloth2", 2.4, 0.4, 3.6, 13.6, 2.2, 12.4);
        box(s, "cloth", 4.2, 7.6, 4.4, 11.8, 11.6, 11.6);
        box(s, "cloth2", 3.2, 8, 3.8, 12.8, 11, 11.2);
        box(s, "gold", 3.2, 1.4, 11.4, 12.8, 2.4, 12.8);
        box(s, "gold", 7.2, 2.4, 11.6, 8.8, 8.8, 12.8);
        box(s, "accent", 7.6, 3, 12.4, 8.4, 7.8, 13.1);
        for (int i = 0; i < 4; i++) {
            double x = 3 + i * 2.6;
            double len = 0.8 + (i % 2) * 0.8;
            box(s, "cloth2", x, len, 4, x + 1.8, 1.6 + len, 11.6);
        }
        box(s, "bone", 7.3, 5.8, 11.6, 8.7, 12, 12.8);
        for (int i = 0; i < 4; i++) {
            double y = 6.6 + i * 1.4;
            box(s, "bone", 4.6, y, 11.6, 7.2, y + 0.6, 12.6);
            box(s, "bone", 8.8, y, 11.6, 11.4, y + 0.6, 12.6);
        }
        box(s, "bone", 4.4, 11.2, 11.4, 11.6, 12.4, 12.6);
        box(s, "cloth2", 3.4, 10.6, 4.2, 8, 15.2, 6.4);
        box(s, "cloth2", 8, 10.6, 4.2, 12.6, 15.2, 6.4);
        box(s, "gold", 3.4, 14.6, 4.4, 4.8, 15.4, 6.6);
        box(s, "gold", 11.2, 14.6, 4.4, 12.6, 15.4, 6.6);
        box(s, "bone", 1, 10.6, 4, 4.4, 12.2, 10.8);
        box(s, "bone", 11.6, 10.6, 4, 15, 12.2, 10.8);
        box(s, "cloth2", 1, 10.2, 4, 4.4, 11, 11.2);
        box(s, "cloth2", 11.6, 10.2, 4, 15, 11, 11.2);
        box(s, "cloth2", 1, 5, 4.6, 4, 11, 11);
        box(s, "cloth2", 12, 5, 4.6, 15, 11, 11);
        box(s, "cloth", 0.4, 4, 4.2, 2.2, 5.4, 11.8);
        box(s, "cloth", 13.8, 4, 4.2, 15.6, 5.4, 11.8);
        box(s, "bone", 1, 3.2, 6.2, 3.8, 5, 9.6);
        box(s, "bone", 12.2, 3.2, 6.2, 15, 5, 9.6);
        box(s, "gold", 0.8, 4.2, 5.6, 4, 5, 10.2);
        box(s, "gold", 12, 4.2, 5.6, 15.2, 5, 10.2);
        box(s, "bone", 1.2, 1.8, 6.6, 3.6, 3.2, 9.4);
        box(s, "bone", 12.4, 1.8, 6.6, 14.8, 3.2, 9.4);
        boxF(s, "bone", "face", 5, 11.2, 5.4, 11, 16.2, 11);
        box(s, "bone", 5.8, 10.3, 7.6, 10.2, 11.4, 11.4);
        box(s, "bone", 6.6, 9.8, 10.6, 9.4, 11, 12);
        box(s, "gold", 4.8, 15.8, 5, 11.2, 17, 11.2);
        box(s, "gold", 5, 17, 5.4, 6.2, 19, 8);
        box(s, "gold", 6.8, 17, 5.4, 8.2, 20.8, 8);
        box(s, "gold", 8.8, 17, 5.4, 10.2, 20.8, 8);
        box(s, "gold", 10.8, 17, 5.4, 12, 19, 8);
        box(s, "accent", 6.2, 17, 8, 7.4, 18.4, 9.2);
        box(s, "glow", 7.5, 18.4, 8, 8.5, 19.8, 9.2);
        box(s, "accent", 9.6, 17, 8, 10.8, 18.4, 9.2);
        box(s, "gold", 7, 7.8, 12.6, 9, 9.8, 13.8);
        box(s, "glow", 7.4, 8.2, 13.4, 8.6, 9.4, 14.2);
        box(s, "wood", 14, 0, 9.2, 15.2, 17.2, 11);
        box(s, "gold", 13.8, 6, 9, 15.4, 7, 11.2);
        box(s, "gold", 13.8, 12.6, 9, 15.4, 13.6, 11.2);
        box(s, "bone", 12.8, 16, 8.8, 16.4, 18.4, 11.8);
        box(s, "glow", 13.8, 14.6, 9.8, 15.4, 16.2, 12.2);
        box(s, "accent", 13, 18.4, 9.4, 14.2, 20.4, 11.2);
        box(s, "accent", 15, 18.4, 9.4, 16.2, 20.4, 11.2);
        box(s, "glow", 14, 19, 9.6, 15.2, 21.8, 11.4);
        box(s, "glow", 13.2, 20.6, 10, 16, 21.8, 11.2);
        box(s, "glow", -0.8, 9, 10.4, 0.8, 10.6, 12);
        box(s, "accent", 0.8, 9.8, 10.8, 1.6, 10.6, 11.6);
        box(s, "glow", 16.4, 8, 8.2, 18, 9.6, 9.8);
        box(s, "accent", 15.6, 8.8, 8.6, 16.4, 9.6, 9.4);
        box(s, "glow", 2.6, 13.4, 2.8, 4.2, 15, 4.4);
        box(s, "cloth2", 11.4, 6.6, 12.2, 14.4, 9, 13.4);
        box(s, "cloth", 11.8, 7, 13.4, 14, 8.6, 14);
        box(s, "bone", 12, 7.2, 13.2, 13.8, 8.4, 14.1);
        return s;
    }

    static Spec iceColossus() {
        Spec s = new Spec();
        s.faceStyle = "golem";
        s.pal.armor(new Color(0x7DD3FC), new Color(0x0369A1)).skin(new Color(0xBAE6FD), new Color(0x0EA5E9))
                .glow(new Color(0xE0F2FE)).eye(new Color(0xFFFFFF)).cloth(new Color(0x38BDF8), new Color(0x075985));
        box(s, "ice2", 2.8, 0, 4, 7.2, 6.8, 11);
        box(s, "ice2", 8.8, 0, 4, 13.2, 6.8, 11);
        box(s, "ice", 2.4, 0, 10, 7.6, 2.6, 13.2);
        box(s, "ice", 8.4, 0, 10, 13.6, 2.6, 13.2);
        box(s, "ice2", 2.4, 4.8, 10.6, 7.6, 7, 12.8);
        box(s, "ice2", 8.4, 4.8, 10.6, 13.6, 7, 12.8);
        box(s, "ice", 3.4, 2, 3.4, 7, 4.4, 4.6);
        box(s, "ice", 9, 2, 3.4, 12.6, 4.4, 4.6);
        box(s, "ice", 1.8, 5.8, 3, 14.2, 13.5, 12);
        box(s, "ice2", 1.4, 6.2, 2.6, 14.6, 9.2, 12.4);
        box(s, "ice", 2.4, 9, 3.2, 13.6, 11, 13);
        box(s, "ice2", 3.2, 11, 3.8, 12.8, 14.5, 12);
        box(s, "ice2", 1.8, 9.4, 11.4, 14.2, 13, 13);
        box(s, "ice2", 4.2, 9.8, 12.2, 11.8, 12.8, 13.6);
        box(s, "glow", 5.6, 9.8, 13, 10.4, 12.4, 14.4);
        box(s, "ice", 7, 8.2, 13, 9, 9.8, 14.2);
        box(s, "cloth", 2, 6, 3.6, 14, 7.4, 12.4);
        box(s, "ice2", 6.4, 5.8, 12.2, 9.6, 8.2, 13.6);
        box(s, "ice", -1.4, 9.6, 2.6, 4.6, 14.6, 12.6);
        box(s, "ice", 11.4, 9.6, 2.6, 17.4, 14.6, 12.6);
        box(s, "ice2", -1.8, 13.6, 2.2, 4.8, 15.6, 13);
        box(s, "ice2", 11.2, 13.6, 2.2, 17.8, 15.6, 13);
        rot(box(s, "ice2", -0.4, 15.2, 3.2, 2.6, 19.4, 6), "z", 24, 1.1, 15.8, 4.6);
        rot(box(s, "ice2", 13.4, 15.2, 3.2, 16.4, 19.4, 6), "z", -24, 14.9, 15.8, 4.6);
        rot(box(s, "glow", 1.4, 16, 5, 3, 18.6, 6.8), "z", 30, 2.2, 16.6, 5.9);
        rot(box(s, "glow", 13, 16, 5, 14.6, 18.6, 6.8), "z", -30, 13.8, 16.6, 5.9);
        box(s, "ice2", 0.6, 14.2, 7, 4.2, 15.8, 10.2);
        box(s, "ice2", 11.8, 14.2, 7, 15.4, 15.8, 10.2);
        box(s, "ice2", -1.6, 4.6, 4.6, 3.2, 10, 11);
        box(s, "ice2", 12.8, 4.6, 4.6, 17.6, 10, 11);
        box(s, "ice", -1.4, 6.4, 4, 3, 8.4, 11.6);
        box(s, "ice", 13, 6.4, 4, 17.4, 8.4, 11.6);
        box(s, "ice", -2.4, 1.2, 3, 3.6, 5.4, 12.6);
        box(s, "ice", 12.4, 1.2, 3, 18.4, 5.4, 12.6);
        box(s, "ice2", -2.4, 0.8, 2.6, 3.6, 2.8, 13);
        box(s, "ice2", 12.4, 0.8, 2.6, 18.4, 2.8, 13);
        box(s, "ice2", -1.8, 4.4, 12.2, 3, 5.6, 13.4);
        box(s, "ice2", 13, 4.4, 12.2, 17.8, 5.6, 13.4);
        box(s, "horn", -2, 1.6, 12, -0.6, 3.2, 14);
        box(s, "horn", 0.4, 1.6, 12, 1.8, 3.2, 14);
        box(s, "horn", 1.8, 1.6, 12, 3.2, 3.2, 14);
        box(s, "horn", 12.8, 1.6, 12, 14.2, 3.2, 14);
        box(s, "horn", 14.2, 1.6, 12, 15.6, 3.2, 14);
        box(s, "horn", 15.6, 1.6, 12, 17, 3.2, 14);
        boxF(s, "ice", "face", 4.4, 13.4, 4.8, 11.6, 18, 11.4);
        box(s, "ice2", 4.8, 14.4, 11.2, 11.2, 17.4, 12.4);
        box(s, "ice2", 4.6, 12.4, 10, 11.4, 14, 12.6);
        box(s, "bone", 5, 11.4, 11.6, 6, 13, 13);
        box(s, "bone", 10, 11.4, 11.6, 11, 13, 13);
        box(s, "ice2", 4, 17.6, 4.8, 7.4, 19.4, 9.4);
        box(s, "ice2", 8.6, 17.6, 4.8, 12, 19.4, 9.4);
        rot(box(s, "ice", 2, 18.2, 5.4, 4, 21.6, 7.6), "z", 20, 3, 18.6, 6.5);
        rot(box(s, "ice", 12, 18.2, 5.4, 14, 21.6, 7.6), "z", -20, 13, 18.6, 6.5);
        rot(box(s, "glow", 7.2, 19, 6, 8.8, 22, 7.4), "x", 18, 8, 19.6, 6.7);
        box(s, "ice2", 6.2, 17.4, 4, 9.8, 18.8, 6);
        rot(box(s, "ice", 3.2, 11.4, 0.2, 6, 17.4, 2.8), "x", 26, 4.6, 12.2, 1.6);
        rot(box(s, "ice", 10, 11.4, 0.2, 12.8, 17.4, 2.8), "x", 26, 11.4, 12.2, 1.6);
        rot(box(s, "ice2", 6.8, 12.6, -0.8, 9.2, 19.2, 2.2), "x", 32, 8, 13.2, 0.9);
        box(s, "ice2", 4.6, 6.6, 1.8, 11.4, 8.6, 3.4);
        return s;
    }

    static Spec voidDragon() {
        Spec s = new Spec();
        s.faceStyle = "dragon";
        s.pal.skin(new Color(0x4C1D95), new Color(0x1E1B4B)).cloth(new Color(0x6D28D9), new Color(0x2E1065))
                .accent(new Color(0xA855F7)).glow(new Color(0xF472B6)).horn(new Color(0xC4B5FD))
                .eye(new Color(0xF472B6)).bone(new Color(0xE9D5FF));
        box(s, "scale", 4.8, 6, 2, 11.2, 10.4, 11);
        box(s, "scale2", 4.2, 5, 7, 11.8, 11.2, 12.2);
        box(s, "scale", 5.4, 9.6, 4.4, 10.6, 11.4, 10.4);
        box(s, "scale2", 5, 4.2, 2.4, 11, 6.4, 10);
        box(s, "scale", 5.8, 9.8, 9.2, 10.2, 12.8, 13.2);
        box(s, "scale2", 6, 11.8, 11.4, 10, 14.8, 15.2);
        box(s, "scale", 5.4, 13.4, 13.2, 10.6, 17, 16.8);
        boxF(s, "scale", "face", 4.8, 15, 16, 10.8, 18.8, 19.6);
        box(s, "scale2", 5.4, 16, 19.4, 10.2, 17.8, 21.4);
        box(s, "scale2", 5.6, 14.2, 17, 10, 15.8, 20.8);
        box(s, "cloth2", 6.6, 14.6, 20.4, 9, 15.6, 21.6);
        box(s, "bone", 5.6, 14.6, 20, 6.4, 16.2, 21);
        box(s, "bone", 9.2, 14.6, 20, 10, 16.2, 21);
        box(s, "bone", 7, 13.8, 20.2, 7.8, 14.8, 21);
        box(s, "bone", 8.2, 13.8, 20.2, 9, 14.8, 21);
        box(s, "scale2", 4.6, 18, 15.8, 7.2, 19.4, 18.6);
        box(s, "scale2", 8.4, 18, 15.8, 11, 19.4, 18.6);
        rot(box(s, "horn", 5.4, 19, 15.4, 7, 21.6, 17.4), "x", -20, 6.2, 20.2, 16.4);
        rot(box(s, "horn", 4.4, 21, 14.2, 6, 23, 16.2), "x", -35, 5.2, 22, 15.2);
        rot(box(s, "horn", 9, 19, 15.4, 10.6, 21.6, 17.4), "x", -20, 9.8, 20.2, 16.4);
        rot(box(s, "horn", 10, 21, 14.2, 11.6, 23, 16.2), "x", -35, 10.8, 22, 15.2);
        for (int i = 0; i < 5; i++) {
            double z = 9.6 + i * 1.2;
            double y = 15.8 + i * 0.4;
            rot(box(s, "horn", 7.6, y, z, 8.4, y + 2, z + 1), "x", -20, 8, y, z + 0.5);
        }
        for (int i = 0; i < 4; i++) {
            double z = 5 + i * 1.6;
            rot(box(s, "horn", 7.6, 11.2, z, 8.4, 13.2, z + 1), "x", -20, 8, 12, z + 0.5);
        }
        box(s, "glow", 6.2, 9.8, 11.8, 9.8, 12.8, 12.8);
        box(s, "scale2", 5.8, 9.4, 12.2, 10.2, 10, 13.2);
        box(s, "scale2", 5.8, 12.8, 12.2, 10.2, 13.4, 13.2);
        for (int side = 0; side < 2; side++) {
            double sgn = side == 0 ? -1 : 1;
            double x1 = side == 0 ? 1.8 : 11.4;
            box(s, "scale2", x1, 10.8, 6.2, x1 + 2.8, 12.6, 8.2);
            Cube arm1 = box(s, "scale2", side == 0 ? -3.2 : 19.2, 11.6, 6.4, side == 0 ? 1.8 : 24.2, 13, 8);
            rot(arm1, "z", side == 0 ? 20 : -20, side == 0 ? 1.8 : 19.2, 12, 7.2);
            Cube arm2 = box(s, "scale2", side == 0 ? -7.8 : 23.8, 12.8, 6.6, side == 0 ? -3.2 : 28.4, 13.8, 8);
            rot(arm2, "z", side == 0 ? 30 : -30, side == 0 ? -3.2 : 23.8, 12.9, 7.3);
            box(s, "membrane", side == 0 ? -7.6 : 11.4, 6.6, 6.2, side == 0 ? 1.8 : 20.8, 12, 7);
            rot(box(s, "membrane", side == 0 ? -9.2 : 18.2, 6.4, 6.1, side == 0 ? -4 : 23.4, 11.4, 6.9),
                    "z", side == 0 ? 24 : -24, side == 0 ? -4 : 18.2, 9.6, 6.5);
            rot(box(s, "membrane", side == 0 ? -5.6 : 18.8, 4, 6, side == 0 ? -1 : 23.4, 8, 6.8),
                    "z", side == 0 ? 18 : -18, side == 0 ? -1 : 18.8, 6.4, 6.4);
            box(s, "accent", side == 0 ? -3 : 13.8, 11.8, 5.8, side == 0 ? 1.8 : 19, 12.8, 6.6);
            double lx = side == 0 ? 4.4 : 9.6;
            box(s, "scale2", lx, 3, 9, lx + 2, 6.6, 11);
            box(s, "scale", lx, 0.6, 9.4, lx + 2, 3.4, 12);
            box(s, "bone", lx + 0.1, 0, 11.6, lx + 0.8, 1.1, 13.2);
            box(s, "bone", lx + 1.2, 0, 11.6, lx + 1.9, 1.1, 13.2);
            double hx = side == 0 ? 4.6 : 9.6;
            box(s, "scale2", hx, 3.2, 3.8, hx + 2, 6.8, 6);
            box(s, "scale", hx, 0.6, 3.8, hx + 2, 3.4, 6.8);
            box(s, "bone", hx + 0.1, 0, 6.2, hx + 0.8, 1.1, 7.8);
            box(s, "bone", hx + 1.2, 0, 6.2, hx + 1.9, 1.1, 7.8);
        }
        Cube tail1 = box(s, "scale2", 6.4, 5.6, -0.2, 9.6, 8.2, 2.4);
        rot(tail1, "x", -20, 8, 6.9, 1.8);
        Cube tail2 = box(s, "scale", 6.8, 5.4, -2.8, 9.2, 7.6, 0.2);
        rot(tail2, "x", -30, 8, 6.5, -0.2);
        Cube tail3 = box(s, "scale2", 7.1, 5.6, -5, 8.9, 7.4, -2.4);
        rot(tail3, "x", -40, 8, 6.5, -2.6);
        Cube tail4 = box(s, "scale", 7.4, 6.4, -7, 8.6, 7.8, -4.6);
        rot(tail4, "x", -45, 8, 6.9, -4.8);
        Cube fin = box(s, "membrane", 6.6, 7, -9.6, 9.4, 8.4, -6.8);
        rot(fin, "x", -45, 8, 7.4, -7);
        box(s, "horn", 7.7, 7.8, 0, 8.3, 9.6, 1);
        rot(box(s, "horn", 7.7, 8.2, -2.6, 8.3, 9.8, -1.6), "x", -30, 8, 8.4, -2.1);
        rot(box(s, "horn", 7.7, 8.6, -5, 8.3, 10, -4), "x", -40, 8, 8.4, -4.5);
        box(s, "glow", 0.2, 15, 9.4, 1.6, 16.4, 10.8);
        box(s, "accent", 0.8, 14.2, 9.8, 1, 15, 10.4);
        box(s, "glow", 14.4, 15, 9.4, 15.8, 16.4, 10.8);
        box(s, "accent", 15, 14.2, 9.8, 15.2, 15, 10.4);
        box(s, "glow", 7.2, 19, 8.2, 8.8, 20.6, 9.8);
        return s;
    }
}
