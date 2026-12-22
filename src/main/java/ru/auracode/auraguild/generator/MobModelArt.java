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
 * Процедурные 3D-модели мобов и боссов (элементы item-модели Minecraft):
 * каждый монстр собирается из кубов (голова, торс, конечности, оружие,
 * крылья, рога, шипы, плащи) со своими текстурами.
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
        // модель
        String modelName = "mob_" + sprite;
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"textures\": {\n");
        int ti = 0;
        for (Map.Entry<String, String> e : spec.kinds.entrySet()) {
            if (ti++ > 0) {
                sb.append(",\n");
            }
            sb.append("    \"").append(e.getKey()).append("\": \"").append(ns).append(":item/").append(modelName).append("_").append(e.getKey()).append("\"");
        }
        sb.append("\n  },\n  \"elements\": [\n");
        for (int i = 0; i < spec.cubes.size(); i++) {
            Cube c = spec.cubes.get(i);
            if (i > 0) {
                sb.append(",\n");
            }
            sb.append("    {\n");
            sb.append("      \"from\": [").append(f(c.x1)).append(", ").append(f(c.y1)).append(", ").append(f(c.z1)).append("],\n");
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
            case "skeleton_archer" -> skeletonArcher();
            case "forest_wolf" -> forestWolf();
            case "orc_warrior" -> orcWarrior();
            case "orc_brute" -> orcBrute();
            case "dark_mage" -> darkMage();
            case "ice_golem" -> iceGolem();
            case "hobgoblin_chief" -> hobgoblinChief();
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
            case "skin" -> noiseFill(g, p.skin, p.skin2, rnd, 5, 0);
            case "skin2" -> noiseFill(g, p.skin2, mix(p.skin2, Color.BLACK, 0.35), rnd, 4, 0);
            case "cloth" -> patternFill(g, p.cloth, p.cloth2, rnd, 1);
            case "cloth2" -> patternFill(g, p.cloth2, mix(p.cloth2, Color.BLACK, 0.3), rnd, 2);
            case "armor" -> patternFill(g, p.armor, p.metal, rnd, 3);
            case "metal" -> patternFill(g, p.metal, mix(p.metal, Color.BLACK, 0.4), rnd, 4);
            case "bone" -> noiseFill(g, p.bone, mix(p.bone, Color.BLACK, 0.3), rnd, 2, 2);
            case "wood" -> patternFill(g, p.wood, mix(p.wood, Color.BLACK, 0.35), rnd, 5);
            case "horn" -> patternFill(g, p.horn, mix(p.horn, Color.BLACK, 0.35), rnd, 6);
            case "gold" -> patternFill(g, p.gold, mix(p.gold, Color.WHITE, 0.4), rnd, 7);
            case "glow" -> glowFill(g, p.glow);
            case "fur" -> noiseFill(g, p.skin, p.skin2, rnd, 8, 1);
            case "scale" -> scaleFill(g, p.skin, p.skin2, false);
            case "scale2" -> scaleFill(g, p.skin2, mix(p.skin2, Color.BLACK, 0.25), true);
            case "membrane" -> membraneFill(g, p.cloth, p.cloth2);
            case "accent" -> patternFill(g, p.accent, mix(p.accent, Color.BLACK, 0.4), rnd, 2);
            case "ice" -> iceFill(g, p.armor.equals(Color.WHITE) ? new Color(0xBAE6FD) : p.armor, p.metal, false, rnd);
            case "ice2" -> iceFill(g, p.skin2, p.skin, true, rnd);
            default -> noiseFill(g, p.skin, p.skin2, rnd, 5, 0);
        }
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", out);
    }

    static void noiseFill(Graphics2D g, Color base, Color dark, Random rnd, int extra, int kind) {
        g.setColor(base);
        g.fillRect(0, 0, 32, 32);
        for (int i = 0; i < 90; i++) {
            int x = rnd.nextInt(32);
            int y = rnd.nextInt(32);
            int r = rnd.nextInt(4);
            g.setColor(r == 0 ? mix(base, Color.WHITE, 0.18) : mix(base, dark, 0.35 + rnd.nextDouble() * 0.35));
            g.fillRect(x, y, 1 + (r == 1 ? 1 : 0), 1 + (r == 2 ? 1 : 0));
        }
        if (kind == 1) {
            for (int i = 0; i < 16; i++) {
                g.setColor(mix(base, dark, 0.55));
                int x = rnd.nextInt(30);
                int y = rnd.nextInt(28);
                g.fillRect(x, y, 2, 4);
                g.drawLine(x, y, x + 2, y + 3);
            }
        } else if (kind == 2) {
            for (int i = 0; i < 6; i++) {
                g.setColor(mix(base, Color.BLACK, 0.45));
                int x = rnd.nextInt(32);
                int y = rnd.nextInt(32);
                g.drawLine(x, y, x + 4, y + rnd.nextInt(5) - 2);
            }
        }
        g.setColor(mix(base, Color.BLACK, 0.35));
        g.drawRect(0, 0, 31, 31);
        g.setColor(mix(base, Color.WHITE, 0.2));
        g.drawLine(1, 1, 30, 1);
        g.drawLine(1, 1, 1, 30);
    }

    static void patternFill(Graphics2D g, Color base, Color accent, Random rnd, int type) {
        g.setColor(base);
        g.fillRect(0, 0, 32, 32);
        switch (type) {
            case 1 -> {
                for (int x = 0; x < 32; x += 4) {
                    g.setColor(mix(base, accent, 0.35));
                    g.fillRect(x, 0, 1, 32);
                }
                for (int y = 0; y < 32; y += 8) {
                    g.setColor(mix(base, Color.WHITE, 0.12));
                    g.fillRect(0, y, 32, 1);
                }
            }
            case 2 -> {
                for (int y = 0; y < 32; y += 6) {
                    g.setColor(mix(base, accent, 0.4));
                    g.fillRect(0, y, 32, 1);
                }
                for (int x = 2; x < 32; x += 8) {
                    g.setColor(mix(base, Color.BLACK, 0.2));
                    g.fillRect(x, 0, 1, 32);
                }
            }
            case 3 -> {
                g.setColor(mix(base, accent, 0.35));
                g.fillRect(0, 0, 32, 3);
                g.fillRect(0, 29, 32, 3);
                g.setColor(mix(base, Color.BLACK, 0.35));
                g.fillRect(0, 14, 32, 2);
                g.drawRect(1, 1, 30, 30);
                g.setColor(mix(base, Color.WHITE, 0.5));
                for (int x = 4; x < 32; x += 8) {
                    g.fillRect(x, 6, 2, 2);
                    g.fillRect(x, 21, 2, 2);
                }
            }
            case 4 -> {
                for (int i = -32; i < 32; i += 8) {
                    g.setColor(mix(base, accent, 0.45));
                    g.drawLine(i, 32, i + 32, 0);
                    g.setColor(mix(base, Color.WHITE, 0.25));
                    g.drawLine(i + 2, 32, i + 34, 0);
                }
                g.drawRect(0, 0, 31, 31);
            }
            case 5 -> {
                for (int x = 0; x < 32; x += 5) {
                    g.setColor(mix(base, accent, 0.5));
                    g.drawLine(x, 0, x + rnd.nextInt(3) - 1, 32);
                }
                g.setColor(mix(base, Color.BLACK, 0.3));
                g.drawRect(0, 0, 31, 31);
            }
            case 6 -> {
                for (int y = 0; y < 32; y += 5) {
                    g.setColor(mix(base, accent, 0.55));
                    g.fillRect(0, y, 32, 2);
                    g.setColor(mix(base, Color.WHITE, 0.25));
                    g.fillRect(0, y + 2, 32, 1);
                }
            }
            default -> {
                g.setColor(mix(base, Color.WHITE, 0.35));
                g.fillRect(2, 2, 28, 3);
                g.fillRect(2, 2, 3, 28);
                g.setColor(mix(base, Color.BLACK, 0.35));
                g.fillRect(2, 27, 28, 3);
                g.fillRect(27, 2, 3, 28);
                g.setColor(Color.WHITE);
                g.fillRect(5, 5, 3, 3);
                g.fillRect(24, 24, 3, 3);
            }
        }
        for (int i = 0; i < 35; i++) {
            g.setColor(mix(base, rnd.nextBoolean() ? Color.WHITE : Color.BLACK, 0.12 + rnd.nextDouble() * 0.15));
            g.fillRect(rnd.nextInt(32), rnd.nextInt(32), 1, 1);
        }
        g.setColor(mix(base, Color.BLACK, 0.4));
        g.drawRect(0, 0, 31, 31);
    }

    static void glowFill(Graphics2D g, Color glow) {
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double d = Math.hypot(x - 15.5, y - 15.5) / 16.0;
                double k = Math.max(0.0, Math.min(1.0, 1.0 - d));
                Color c = mix(mix(glow, Color.BLACK, 0.45), Color.WHITE, k * k);
                g.setColor(c);
                g.fillRect(x, y, 1, 1);
            }
        }
        g.setColor(Color.WHITE);
        g.fillRect(13, 13, 6, 6);
    }

    static void scaleFill(Graphics2D g, Color base, Color deep, boolean small) {
        g.setColor(deep);
        g.fillRect(0, 0, 32, 32);
        int step = small ? 6 : 8;
        for (int y = -step; y < 32; y += step) {
            for (int x = -step; x < 32; x += step * 2) {
                int off = ((y / step) & 1) == 0 ? 0 : step;
                drawDiamond(g, x + off, y, step, base, mix(base, Color.WHITE, 0.18));
            }
        }
        g.setColor(mix(base, Color.BLACK, 0.4));
        g.drawRect(0, 0, 31, 31);
    }

    static void drawDiamond(Graphics2D g, int x, int y, int size, Color base, Color hi) {
        g.setColor(base);
        for (int i = 0; i < size / 2; i++) {
            int w = i * 2 + 2;
            g.fillRect(x + size / 2 - w / 2, y + i, w, 1);
            g.fillRect(x + size / 2 - w / 2, y + size - 1 - i, w, 1);
        }
        g.setColor(hi);
        g.fillRect(x + size / 2 - 1, y + 1, 2, 1);
    }

    static void membraneFill(Graphics2D g, Color base, Color deep) {
        g.setColor(base);
        g.fillRect(0, 0, 32, 32);
        g.setColor(mix(base, deep, 0.7));
        for (int i = 0; i < 5; i++) {
            g.drawLine(0, i * 8, 32, i * 8 + 5);
            g.drawLine(i * 8, 0, i * 8 + 4, 32);
        }
        g.setColor(mix(base, Color.WHITE, 0.15));
        for (int i = 0; i < 20; i++) {
            g.fillRect((i * 7) % 32, (i * 11) % 32, 1, 1);
        }
        g.setColor(mix(base, Color.BLACK, 0.45));
        g.drawRect(0, 0, 31, 31);
    }

    static void iceFill(Graphics2D g, Color base, Color deep, boolean dark, Random rnd) {
        g.setColor(dark ? mix(base, Color.BLACK, 0.25) : base);
        g.fillRect(0, 0, 32, 32);
        g.setColor(mix(base, Color.WHITE, 0.5));
        for (int i = 0; i < 8; i++) {
            int x = rnd.nextInt(32);
            int y = rnd.nextInt(32);
            g.drawLine(x, y, x + 4, y + 3);
            g.fillRect(x, y, 2, 1);
        }
        g.setColor(mix(base, deep, 0.45));
        for (int i = 0; i < 6; i++) {
            int x = rnd.nextInt(32);
            int y = rnd.nextInt(32);
            g.drawLine(x, y, x - 3, y + 5);
        }
        g.setColor(mix(base, Color.WHITE, 0.7));
        g.drawRect(0, 0, 31, 31);
        g.setColor(mix(base, deep, 0.5));
        g.drawRect(1, 1, 29, 29);
    }

    static void drawFace(Graphics2D g, Pal p, String style, Random rnd) {
        boolean dark = style.equals("mage");
        Color base = dark ? p.cloth2 : (style.equals("skull") || style.equals("lich") ? p.bone : p.skin);
        Color shade = dark ? mix(p.cloth2, Color.BLACK, 0.35) : p.skin2;
        noiseFill(g, base, shade, rnd, 5, 0);
        switch (style) {
            case "goblin", "shaman" -> {
                if (style.equals("shaman")) {
                    g.setColor(p.accent);
                    g.fillRect(3, 10, 3, 12);
                    g.fillRect(26, 10, 3, 12);
                }
                g.setColor(shade);
                g.fillRect(4, 9, 9, 2);
                g.fillRect(19, 9, 9, 2);
                g.setColor(p.eye);
                g.fillRect(6, 12, 7, 5);
                g.fillRect(19, 12, 7, 5);
                g.setColor(Color.BLACK);
                g.fillRect(9, 13, 2, 3);
                g.fillRect(21, 13, 2, 3);
                g.setColor(mix(shade, Color.BLACK, 0.25));
                g.fillRect(12, 16, 8, 8);
                g.setColor(mix(p.skin2, Color.BLACK, 0.5));
                g.fillRect(9, 23, 14, 4);
                g.setColor(p.bone);
                g.fillRect(11, 23, 2, 3);
                g.fillRect(15, 23, 2, 3);
                g.fillRect(19, 23, 2, 3);
            }
            case "orc" -> {
                g.setColor(shade);
                g.fillRect(4, 10, 24, 3);
                g.setColor(p.eye);
                g.fillRect(7, 13, 5, 3);
                g.fillRect(20, 13, 5, 3);
                g.setColor(Color.BLACK);
                g.fillRect(9, 14, 2, 2);
                g.fillRect(21, 14, 2, 2);
                g.setColor(mix(p.skin, p.skin2, 0.6));
                g.fillRect(5, 20, 22, 8);
                g.setColor(mix(p.skin2, Color.BLACK, 0.55));
                g.fillRect(9, 23, 14, 3);
                g.setColor(p.bone);
                g.fillRect(6, 20, 3, 7);
                g.fillRect(23, 20, 3, 7);
                g.fillRect(9, 23, 2, 2);
                g.fillRect(21, 23, 2, 2);
            }
            case "skull", "lich" -> {
                g.setColor(mix(p.bone, Color.BLACK, 0.25));
                g.fillRect(4, 6, 24, 2);
                g.setColor(Color.BLACK);
                g.fillRect(6, 11, 7, 6);
                g.fillRect(19, 11, 7, 6);
                if (style.equals("lich")) {
                    g.setColor(p.glow);
                    g.fillRect(8, 13, 3, 3);
                    g.fillRect(21, 13, 3, 3);
                }
                g.setColor(mix(p.bone, Color.BLACK, 0.5));
                g.fillRect(14, 17, 4, 4);
                g.setColor(mix(p.bone, Color.BLACK, 0.65));
                g.fillRect(9, 23, 14, 1);
                for (int x = 10; x < 23; x += 3) {
                    g.setColor(mix(p.bone, Color.BLACK, 0.55));
                    g.fillRect(x, 23, 1, 5);
                }
                g.setColor(mix(p.bone, Color.BLACK, 0.3));
                g.fillRect(5, 15, 1, 8);
                g.fillRect(26, 15, 1, 8);
            }
            case "wolf" -> {
                g.setColor(shade);
                g.fillRect(3, 11, 26, 2);
                g.setColor(p.eye);
                g.fillRect(7, 14, 5, 3);
                g.fillRect(20, 14, 5, 3);
                g.setColor(Color.BLACK);
                g.fillRect(9, 14, 2, 3);
                g.fillRect(21, 14, 2, 3);
                g.setColor(mix(p.skin2, Color.BLACK, 0.35));
                g.fillRect(9, 19, 14, 11);
                g.setColor(mix(Color.WHITE, p.skin, 0.2));
                g.fillRect(12, 23, 3, 6);
                g.fillRect(17, 23, 3, 6);
                g.setColor(Color.BLACK);
                g.fillRect(13, 21, 6, 4);
                g.setColor(mix(p.skin, Color.WHITE, 0.25));
                g.fillRect(4, 6, 3, 5);
                g.fillRect(25, 6, 3, 5);
            }
            case "mage" -> {
                g.setColor(mix(p.cloth2, Color.BLACK, 0.45));
                g.fillRect(5, 8, 22, 16);
                g.setColor(p.glow);
                g.fillRect(8, 13, 6, 4);
                g.fillRect(18, 13, 6, 4);
                g.setColor(Color.WHITE);
                g.fillRect(10, 14, 2, 2);
                g.fillRect(20, 14, 2, 2);
                g.setColor(mix(p.cloth2, Color.WHITE, 0.2));
                g.fillRect(3, 12, 2, 9);
                g.fillRect(27, 12, 2, 9);
                g.setColor(mix(p.accent, Color.BLACK, 0.2));
                g.fillRect(13, 24, 6, 2);
            }
            case "golem" -> {
                g.setColor(mix(p.metal, Color.WHITE, 0.6));
                g.fillRect(6, 12, 7, 4);
                g.fillRect(19, 12, 7, 4);
                g.setColor(Color.WHITE);
                g.fillRect(8, 13, 3, 2);
                g.fillRect(21, 13, 3, 2);
                g.setColor(mix(p.skin2, Color.BLACK, 0.4));
                g.fillRect(10, 21, 12, 3);
                g.fillRect(13, 22, 6, 2);
                g.setColor(mix(p.skin, Color.WHITE, 0.5));
                g.drawLine(4, 8, 10, 18);
                g.drawLine(27, 7, 22, 19);
            }
            case "dragon" -> {
                g.setColor(scaleColor(p, 0.35));
                g.fillRect(3, 9, 26, 3);
                g.setColor(p.eye);
                g.fillRect(6, 13, 6, 5);
                g.fillRect(20, 13, 6, 5);
                g.setColor(Color.BLACK);
                g.fillRect(8, 13, 2, 5);
                g.fillRect(22, 13, 2, 5);
                g.setColor(mix(p.skin2, Color.BLACK, 0.4));
                g.fillRect(8, 21, 16, 9);
                g.setColor(Color.BLACK);
                g.fillRect(11, 22, 3, 3);
                g.fillRect(18, 22, 3, 3);
                g.setColor(Color.WHITE);
                for (int x = 10; x < 23; x += 4) {
                    g.fillRect(x, 25, 2, 4);
                }
            }
            default -> {
                g.setColor(shade);
                g.fillRect(5, 8, 22, 2);
                g.setColor(p.eye);
                g.fillRect(6, 12, 7, 4);
                g.fillRect(19, 12, 7, 4);
                g.setColor(Color.BLACK);
                g.fillRect(9, 13, 2, 2);
                g.fillRect(21, 13, 2, 2);
                g.fillRect(11, 23, 10, 2);
            }
        }
        g.setColor(mix(base, Color.BLACK, 0.35));
        g.drawRect(0, 0, 31, 31);
    }

    static Color scaleColor(Pal p, double ratioDark) {
        return mix(p.skin, p.skin2, ratioDark);
    }

    static Color mix(Color a, Color b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) Math.round(a.getRed() * (1 - k) + b.getRed() * k);
        int g = (int) Math.round(a.getGreen() * (1 - k) + b.getGreen() * k);
        int bl = (int) Math.round(a.getBlue() * (1 - k) + b.getBlue() * k);
        return new Color(clamp(r), clamp(g), clamp(bl));
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    // ==================== МОДЕЛИ МОБОВ ====================

    static Spec goblinScout() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x6FAE52), new Color(0x3F6B33)).cloth(new Color(0x7C5A3A), new Color(0x4B3421)).armor(new Color(0x64748B), new Color(0x94A3B8)).eye(new Color(0xFDE047));
        // ноги, обмотки и ступни
        box(s, "cloth2", 4, 1, 6, 7, 5, 10);
        box(s, "cloth2", 9, 1, 6, 12, 5, 10);
        box(s, "cloth", 4, 2, 5.5, 7, 4, 10.5);
        box(s, "cloth", 9, 2, 5.5, 12, 4, 10.5);
        box(s, "skin2", 4, 0, 6, 7, 1, 11);
        box(s, "skin2", 9, 0, 6, 12, 1, 11);
        box(s, "armor", 4, 4.5, 10, 7, 6, 11);
        box(s, "armor", 9, 4.5, 10, 12, 6, 11);
        // торс, ремни и пояс
        boxF(s, "cloth", "cloth", 4, 5, 5, 12, 11, 11);
        box(s, "cloth2", 4, 5, 5, 12, 6.2, 11.4);
        box(s, "gold", 7.4, 5, 11.2, 8.6, 6.4, 12);
        box(s, "cloth2", 4.5, 9.5, 10.8, 6.5, 11, 11.6);
        box(s, "cloth2", 6.3, 8, 10.8, 8.2, 9.6, 11.6);
        box(s, "cloth2", 8, 6.5, 10.8, 9.9, 8.1, 11.6);
        box(s, "skin", 4, 9.5, 11, 5, 11, 11.5);
        // руки с наручами
        box(s, "skin", 1, 4, 6, 4, 10.5, 10);
        box(s, "skin", 12, 4, 6, 15, 10.5, 10);
        box(s, "cloth2", 1, 4.5, 5.5, 4, 7, 10.5);
        box(s, "cloth2", 12, 4.5, 5.5, 15, 7, 10.5);
        box(s, "skin2", 1.2, 2.2, 6.2, 3.8, 4.5, 9.8);
        box(s, "skin2", 12.2, 2.2, 6.2, 14.8, 4.5, 9.8);
        // наплечник и рюкзак
        box(s, "armor", 0.5, 10, 5, 4, 11.5, 11);
        box(s, "metal", 0.5, 11.2, 5, 4, 12, 11);
        box(s, "cloth2", 4, 7, 2.8, 9, 10.5, 5);
        box(s, "cloth", 4.4, 8.2, 2.2, 8.6, 10, 4);
        box(s, "cloth2", 5, 10, 3, 6, 11, 5);
        box(s, "bone", 6, 6.8, 4.5, 8, 8, 5.2);
        // голова, капюшон и уши
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13.2, 13);
        box(s, "skin2", 5, 14.2, 10.5, 11, 15, 11.4);
        box(s, "cloth2", 4, 15.4, 5, 12, 16.2, 11);
        box(s, "cloth", 4, 14.5, 4.2, 12, 16, 6);
        box(s, "cloth2", 3.5, 11, 5, 4.5, 15.5, 9);
        box(s, "cloth2", 11.5, 11, 5, 12.5, 15.5, 9);
        Cube earL = box(s, "skin", 0, 12.5, 7, 4, 14.5, 9);
        rot(earL, "z", 22.5, 4, 13.5, 8);
        Cube earR = box(s, "skin", 12, 12.5, 7, 16, 14.5, 9);
        rot(earR, "z", -22.5, 12, 13.5, 8);
        box(s, "skin2", 0.5, 13, 7.2, 2.5, 14, 8.8);
        box(s, "skin2", 13.5, 13, 7.2, 15.5, 14, 8.8);
        // кинжал и поясная сумка
        box(s, "wood", 13.4, 2, 10.4, 14.8, 5, 11.6);
        box(s, "metal", 12.2, 5, 10, 16, 6, 12);
        box(s, "metal", 13.6, 6, 10.6, 14.6, 11, 11.4);
        box(s, "metal", 13.9, 11, 10.8, 14.3, 12.4, 11.2);
        box(s, "cloth2", 5, 4.5, 10.6, 7, 6.5, 12);
        box(s, "gold", 5.7, 5.2, 11.8, 6.3, 5.8, 12.2);
        return s;
    }

    static Spec goblinWarrior() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x5E9E45), new Color(0x355E2C)).cloth(new Color(0x6B5A45), new Color(0x3E3328)).armor(new Color(0x64748B), new Color(0xA8B4C4)).eye(new Color(0xFDE047));
        // ноги, латы и сапоги
        box(s, "cloth2", 4, 0, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0, 6, 12, 5, 10);
        box(s, "armor", 4, 0, 9, 7, 3, 11.4);
        box(s, "armor", 9, 0, 9, 12, 3, 11.4);
        box(s, "metal", 4, 2.5, 9, 7, 3.2, 11.6);
        box(s, "metal", 9, 2.5, 9, 12, 3.2, 11.6);
        box(s, "cloth2", 4, 4.2, 5.5, 7, 5.5, 10.5);
        box(s, "cloth2", 9, 4.2, 5.5, 12, 5.5, 10.5);
        // кираса, набедренники, пояс
        boxF(s, "armor", "armor", 3.5, 5, 5, 12.5, 11.5, 11);
        box(s, "metal", 3.5, 10.5, 10.4, 12.5, 11.6, 11.6);
        box(s, "metal", 3.5, 5, 10.4, 4.5, 11.5, 11.4);
        box(s, "metal", 11.5, 5, 10.4, 12.5, 11.5, 11.4);
        box(s, "cloth2", 3.5, 5, 4.6, 12.5, 6.4, 11.6);
        box(s, "gold", 7.2, 5, 11.2, 8.8, 6.6, 12.2);
        box(s, "armor", 3.2, 3.4, 4.8, 7.5, 5.4, 6);
        box(s, "armor", 8.5, 3.4, 4.8, 12.8, 5.4, 6);
        box(s, "armor", 7, 2.8, 10.8, 9, 5.6, 12);
        box(s, "cloth", 4.5, 3.2, 10.6, 7, 5, 11.6);
        box(s, "cloth", 9, 3.2, 10.6, 11.5, 5, 11.6);
        // плечи и руки
        box(s, "armor", 0, 10, 4.5, 4.5, 12.5, 11.5);
        box(s, "metal", 0, 12, 4.5, 4.5, 13.2, 11.5);
        box(s, "armor", 11.5, 10, 4.5, 16, 12.5, 11.5);
        box(s, "metal", 11.5, 12, 4.5, 16, 13.2, 11.5);
        box(s, "metal", 0.2, 10.2, 8, 1.2, 12.2, 9.5);
        box(s, "metal", 14.8, 10.2, 8, 15.8, 12.2, 9.5);
        box(s, "skin", 1, 4, 6, 4, 10, 10);
        box(s, "skin", 12, 4, 6, 15, 10, 10);
        box(s, "skin2", 1, 2.2, 6, 4, 4, 10);
        box(s, "skin2", 12, 2.2, 6, 15, 4, 10);
        box(s, "cloth2", 1, 4, 5.5, 4, 6.5, 10.5);
        box(s, "cloth2", 12, 4, 5.5, 15, 6.5, 10.5);
        // голова, шлем с наносником и наушами
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 13);
        box(s, "armor", 4, 14.8, 4.6, 12, 16.4, 11.4);
        box(s, "metal", 3.5, 14.2, 4.2, 12.5, 15.2, 11.8);
        box(s, "metal", 7.2, 11, 11, 8.8, 15.4, 12);
        box(s, "armor", 3.4, 11, 5, 4.6, 15, 9.5);
        box(s, "armor", 11.4, 11, 5, 12.6, 15, 9.5);
        box(s, "cloth2", 5, 16.2, 5, 11, 17, 9);
        Cube earL = box(s, "skin", 0, 12.5, 7, 4, 14.5, 9);
        rot(earL, "z", 22.5, 4, 13.5, 8);
        Cube earR = box(s, "skin", 12, 12.5, 7, 16, 14.5, 9);
        rot(earR, "z", -22.5, 12, 13.5, 8);
        // круглый щит слева: три сегмента и умбон
        box(s, "wood", -0.5, 2.5, 10, 2, 4.5, 12);
        box(s, "wood", -1.5, 4.5, 10, 1.5, 9, 12);
        box(s, "wood", -0.5, 9, 10, 2, 11.5, 12);
        box(s, "metal", -1.8, 4.2, 10.2, 1.8, 5, 12.2);
        box(s, "metal", -1.8, 8.5, 10.2, 1.8, 9.3, 12.2);
        box(s, "metal", -0.8, 2.2, 10.2, 2.3, 3, 12.2);
        box(s, "metal", -0.8, 11, 10.2, 2.3, 11.8, 12.2);
        box(s, "metal", -0.2, 5.5, 11.8, 1.8, 8.2, 12.8);
        box(s, "gold", 0.3, 6.2, 12.4, 1.3, 7.5, 13);
        // булава справа
        box(s, "wood", 13.2, 1.5, 10.3, 14.8, 10.5, 11.7);
        box(s, "cloth2", 13, 2, 10.1, 15, 4.5, 11.9);
        box(s, "metal", 12.4, 9.5, 9.6, 15.6, 12.5, 12.4);
        box(s, "metal", 11.6, 10.3, 10.3, 16.4, 11.7, 11.7);
        box(s, "metal", 13.3, 8.4, 10.3, 14.7, 13.6, 11.7);
        box(s, "gold", 13.5, 10.5, 12.2, 14.5, 11.5, 12.8);
        return s;
    }

    static Spec goblinArcher() {
        Spec s = new Spec();
        s.faceStyle = "goblin";
        s.pal.skin(new Color(0x74B35A), new Color(0x3F6B33)).cloth(new Color(0x4A5D3A), new Color(0x2A3622)).armor(new Color(0x5B6B4A), new Color(0x93A37C)).eye(new Color(0xFDE047));
        // ноги и обмотки
        box(s, "cloth2", 4, 0.5, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0.5, 6, 12, 5, 10);
        box(s, "cloth", 4, 2.5, 5.6, 7, 4, 10.4);
        box(s, "cloth", 9, 2.5, 5.6, 12, 4, 10.4);
        box(s, "skin2", 4, 0, 6, 7, 1, 11);
        box(s, "skin2", 9, 0, 6, 12, 1, 11);
        // торс и походная куртка
        boxF(s, "cloth", "cloth", 4, 5, 5, 12, 10.5, 11);
        box(s, "cloth2", 4, 5, 4.6, 12, 6.3, 11.4);
        box(s, "cloth2", 4.5, 9.4, 10.6, 7, 10.6, 11.7);
        box(s, "cloth2", 9, 9.4, 10.6, 11.5, 10.6, 11.7);
        box(s, "gold", 7.4, 5.1, 11.2, 8.6, 6.2, 12);
        // плащ и капюшон
        box(s, "cloth2", 3.5, 4.5, 3.6, 12.5, 12, 5);
        box(s, "cloth", 4.2, 5, 2.8, 11.8, 9, 4);
        box(s, "cloth2", 5, 3.2, 3.2, 8, 5, 4.4);
        box(s, "cloth2", 8.5, 3.8, 3.2, 11, 5.4, 4.4);
        // руки, перчатки и наруч
        box(s, "cloth2", 2, 5, 5.5, 4, 10, 10.5);
        box(s, "cloth2", 12, 5, 5.5, 14, 10, 10.5);
        box(s, "skin", 1, 3.5, 6, 4, 5.5, 10);
        box(s, "skin", 12, 3.5, 6, 15, 5.5, 10);
        box(s, "armor", 1, 3.5, 5.5, 4, 5, 10.5);
        box(s, "armor", 12, 3.5, 5.5, 15, 5, 10.5);
        // голова, капюшон, уши
        boxF(s, "skin", "face", 4, 10.5, 5.5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 13);
        box(s, "cloth2", 3.8, 15, 5, 12.2, 16.4, 11.2);
        box(s, "cloth2", 4, 10.5, 4, 12, 15.5, 5.8);
        box(s, "cloth2", 3, 11, 5.2, 4.4, 15.5, 10);
        box(s, "cloth2", 11.6, 11, 5.2, 13, 15.5, 10);
        box(s, "cloth", 4, 16.2, 5.5, 12, 17.2, 9);
        Cube earL = box(s, "skin", 1, 12, 7, 4, 14, 9);
        rot(earL, "z", 22.5, 4, 13, 8);
        Cube earR = box(s, "skin", 12, 12, 7, 15, 14, 9);
        rot(earR, "z", -22.5, 12, 13, 8);
        // колчан за спиной с тремя стрелами
        box(s, "cloth2", 8.5, 6, 2.6, 11.5, 12.5, 5);
        box(s, "armor", 8.3, 11.5, 2.4, 11.7, 12.8, 5.2);
        box(s, "cloth", 8.5, 8, 2.4, 11.5, 9, 4.8);
        box(s, "wood", 9.2, 12.5, 3.2, 9.7, 15.5, 3.7);
        box(s, "wood", 10.2, 12.5, 3.8, 10.7, 16, 4.3);
        box(s, "wood", 10.8, 12.5, 2.8, 11.3, 15.2, 3.3);
        box(s, "accent", 8.8, 14.8, 2.9, 9.9, 16.2, 4);
        box(s, "accent", 9.8, 15.2, 3.5, 11, 16.8, 4.7);
        box(s, "accent", 10.5, 14.5, 2.5, 11.6, 15.9, 3.6);
        // лук в левой руке: изогнутые сегменты, тетива, рукоять
        box(s, "wood", -1.2, 4, 10.2, 0.2, 7.5, 11.4);
        box(s, "wood", -0.8, 7.5, 10.2, 0.4, 10, 11.4);
        box(s, "wood", -1.8, 2.8, 10.4, -0.6, 5, 11.2);
        box(s, "wood", -0.2, 9.8, 10.4, 0.9, 12, 11.2);
        box(s, "cloth2", -1, 6.2, 9.8, 0.6, 8.2, 11.8);
        box(s, "bone", 0.1, 3.2, 10.6, 0.4, 11.6, 10.9);
        box(s, "metal", -1.4, 11.8, 10.2, 0.3, 12.6, 11.4);
        box(s, "wood", 1.5, 7, 10.8, 12.6, 7.6, 11.4);
        box(s, "metal", 11.8, 6.5, 10.6, 13.2, 8.1, 11.6);
        box(s, "accent", 12.8, 6.7, 10.7, 13.8, 7.9, 11.5);
        return s;
    }

    static Spec goblinShaman() {
        Spec s = new Spec();
        s.faceStyle = "shaman";
        s.pal.skin(new Color(0x3FA36B), new Color(0x1E5E3A)).cloth(new Color(0x6D28D9), new Color(0x3B1A78)).armor(new Color(0x0E7490), new Color(0x67E8F9)).accent(new Color(0x22D3EE)).glow(new Color(0xA5F3FC)).eye(new Color(0xFDE047));
        // длинная роба с подолом
        box(s, "cloth", 2, 0, 4, 14, 6, 12);
        box(s, "cloth2", 2.5, 0, 3.6, 13.5, 2, 12.2);
        box(s, "cloth", 3, 5, 4.6, 13, 10, 11.6);
        box(s, "cloth2", 4, 9, 4.2, 12, 12, 11.2);
        box(s, "accent", 3.5, 1.4, 11.2, 12.5, 2.2, 12.4);
        box(s, "gold", 4, 4.8, 11, 12, 5.6, 12.6);
        box(s, "accent", 7.2, 5.6, 11.6, 8.8, 10.5, 12.4);
        box(s, "glow", 7.6, 7, 12.2, 8.4, 9, 12.8);
        // рукава и кисти
        box(s, "cloth2", 1, 5, 5, 4, 10.5, 11);
        box(s, "cloth2", 12, 5, 5, 15, 10.5, 11);
        box(s, "cloth", 0.6, 4.5, 5, 2, 5.6, 11.4);
        box(s, "cloth", 14, 4.5, 5, 15.4, 5.6, 11.4);
        box(s, "skin", 1, 2.8, 6, 4, 5, 10);
        box(s, "skin", 12, 2.8, 6, 15, 5, 10);
        box(s, "gold", 1, 4.2, 5.5, 4, 4.8, 10.5);
        box(s, "gold", 12, 4.2, 5.5, 15, 4.8, 10.5);
        // голова и маска
        boxF(s, "skin", "face", 4, 10.5, 5, 12, 15.5, 11);
        box(s, "skin2", 7, 11.5, 11, 9, 13, 13);
        box(s, "bone", 4, 10.2, 10.8, 6, 12, 11.8);
        box(s, "bone", 10, 10.2, 10.8, 12, 12, 11.8);
        box(s, "bone", 3.8, 14.8, 5, 12.2, 16.2, 11.4);
        box(s, "accent", 4.2, 13.8, 10.2, 11.8, 14.6, 11.6);
        box(s, "glow", 5, 13.9, 11.5, 6.5, 14.5, 12.1);
        box(s, "glow", 9.5, 13.9, 11.5, 11, 14.5, 12.1);
        // рога-корона из сегментов
        box(s, "bone", 2.5, 15.8, 5.5, 4.5, 17, 8);
        rot(box(s, "bone", 1, 17, 5.8, 3.4, 18.4, 8), "z", 22.5, 3.4, 17, 6.8);
        rot(box(s, "bone", 0.2, 18.2, 6, 2.2, 19.4, 7.8), "z", 34, 2.2, 18.4, 6.9);
        box(s, "bone", 11.5, 15.8, 5.5, 13.5, 17, 8);
        rot(box(s, "bone", 12.6, 17, 5.8, 15, 18.4, 8), "z", -22.5, 12.6, 17, 6.8);
        rot(box(s, "bone", 13.8, 18.2, 6, 15.8, 19.4, 7.8), "z", -34, 13.8, 18.4, 6.9);
        box(s, "accent", 6, 16, 5, 10, 17.6, 7.4);
        box(s, "glow", 7.5, 16.8, 6, 8.5, 18, 7);
        // оперение на плечах и ожерелье из костей
        Cube f1 = box(s, "accent", 0, 9.5, 4.2, 3.5, 10.8, 6);
        rot(f1, "z", 18, 2, 10, 5);
        Cube f2 = box(s, "cloth", -0.5, 8.2, 4.4, 2.5, 9.5, 6.2);
        rot(f2, "z", 26, 1.5, 9, 5.3);
        Cube f3 = box(s, "accent", 12.5, 9.5, 4.2, 16, 10.8, 6);
        rot(f3, "z", -18, 14, 10, 5);
        Cube f4 = box(s, "cloth", 13.5, 8.2, 4.4, 16.5, 9.5, 6.2);
        rot(f4, "z", -26, 14.5, 9, 5.3);
        box(s, "bone", 5, 9.2, 11, 6.5, 10.4, 12);
        box(s, "bone", 7.2, 8.6, 11.2, 8.8, 10, 12.2);
        box(s, "bone", 9.5, 9.2, 11, 11, 10.4, 12);
        box(s, "bone", 6.3, 8.2, 11.4, 7.4, 9.4, 12.1);
        box(s, "bone", 8.6, 8.2, 11.4, 9.7, 9.4, 12.1);
        // посох с черепом и светящимся шаром
        box(s, "wood", 14.2, 0, 9.4, 15.2, 14.5, 11);
        box(s, "cloth", 14, 6, 9.2, 15.4, 7.2, 11.2);
        box(s, "cloth2", 14, 11, 9.2, 15.4, 12.2, 11.2);
        box(s, "bone", 12.8, 13.2, 9, 16.4, 15.4, 12);
        box(s, "glow", 13.8, 12.2, 10, 15.4, 13.6, 12.6);
        box(s, "glow", 13.6, 15.2, 9.8, 15.6, 17.2, 11.8);
        box(s, "accent", 12.9, 15.6, 10.4, 13.6, 17, 11.2);
        box(s, "accent", 15.6, 15.6, 10.4, 16.3, 17, 11.2);
        box(s, "accent", 14.3, 17, 10.4, 14.9, 18.2, 11.2);
        box(s, "wood", 0, 4, 10, 1.2, 11, 11.2);
        box(s, "glow", -0.4, 10.6, 9.8, 1.6, 12.4, 11.6);
        box(s, "accent", 0.2, 8.5, 9.8, 1, 10.4, 11.8);
        box(s, "cloth2", 12.5, 2, 11.2, 14, 4, 12.4);
        box(s, "gold", 12.8, 2.6, 12.2, 13.7, 3.4, 12.8);
        return s;
    }

    static Spec hobgoblin() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x9A5B2E), new Color(0x5C3418)).cloth(new Color(0x7C4A24), new Color(0x3F2412)).armor(new Color(0x57534E), new Color(0xA8A29E)).eye(new Color(0xFDE047));
        // ноги, поножи, сапоги
        box(s, "cloth2", 3.5, 0, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0, 6, 12.5, 5, 10);
        box(s, "armor", 3.5, 0, 8.8, 7, 2.4, 11.2);
        box(s, "armor", 9, 0, 8.8, 12.5, 2.4, 11.2);
        box(s, "metal", 3.5, 0, 10.8, 7, 1.4, 12);
        box(s, "metal", 9, 0, 10.8, 12.5, 1.4, 12);
        box(s, "cloth2", 3.8, 2.5, 6.2, 7, 4.4, 10.8);
        box(s, "cloth2", 9, 2.5, 6.2, 12.2, 4.4, 10.8);
        // ламеллярная кираса и юбка из пластин
        boxF(s, "armor", "armor", 3, 5, 4.6, 13, 12, 11.6);
        box(s, "metal", 3, 11, 10.4, 13, 12, 12);
        for (int row = 0; row < 3; row++) {
            double y = 6.2 + row * 1.7;
            box(s, "metal", 2.8, y, 11.2, 5.2, y + 0.8, 12.2);
            box(s, "metal", 5.4, y, 11.2, 7.4, y + 0.8, 12.2);
            box(s, "metal", 8.6, y, 11.2, 10.6, y + 0.8, 12.2);
            box(s, "metal", 10.8, y, 11.2, 13.2, y + 0.8, 12.2);
        }
        box(s, "cloth2", 3, 5, 4.2, 13, 6.2, 11.8);
        box(s, "gold", 7.2, 5, 11.4, 8.8, 6.5, 12.6);
        box(s, "armor", 3, 3.2, 4.4, 7.4, 5.2, 6.2);
        box(s, "armor", 8.6, 3.2, 4.4, 13, 5.2, 6.2);
        box(s, "cloth", 5, 3, 10.9, 7.4, 5, 12);
        box(s, "cloth", 8.6, 3, 10.9, 11, 5, 12);
        // руки, наплечники, наручи
        box(s, "armor", 0, 10, 4.2, 4.6, 12.8, 12);
        box(s, "metal", 0, 12.4, 4.2, 4.6, 13.4, 12);
        box(s, "metal", 0.2, 10.4, 9, 1.2, 12.2, 10.4);
        box(s, "armor", 11.4, 10, 4.2, 16, 12.8, 12);
        box(s, "metal", 11.4, 12.4, 4.2, 16, 13.4, 12);
        box(s, "metal", 14.8, 10.4, 9, 15.8, 12.2, 10.4);
        box(s, "skin", 0.8, 4, 5.5, 3.8, 10, 10.5);
        box(s, "skin", 12.2, 4, 5.5, 15.2, 10, 10.5);
        box(s, "skin2", 0.8, 1.8, 5.8, 3.8, 4, 10.2);
        box(s, "skin2", 12.2, 1.8, 5.8, 15.2, 4, 10.2);
        box(s, "armor", 0.8, 4.2, 5.1, 3.8, 6.4, 10.9);
        box(s, "armor", 12.2, 4.2, 5.1, 15.2, 6.4, 10.9);
        box(s, "metal", 0.8, 6, 5.1, 3.8, 6.6, 10.9);
        box(s, "metal", 12.2, 6, 5.1, 15.2, 6.6, 10.9);
        // голова, шлем с гребнем, клыки
        boxF(s, "skin", "face", 4, 11.5, 5, 12, 16.2, 11);
        box(s, "skin2", 7, 12.2, 11, 9, 13.8, 13);
        box(s, "bone", 5.2, 12.4, 11.6, 6, 13.8, 12.4);
        box(s, "bone", 10, 12.4, 11.6, 10.8, 13.8, 12.4);
        box(s, "armor", 3.6, 14.8, 4.4, 12.4, 16.6, 11.4);
        box(s, "metal", 3.2, 14.2, 4, 12.8, 15.2, 11.8);
        box(s, "metal", 7.2, 12.4, 11, 8.8, 15.4, 12);
        box(s, "cloth", 6.5, 16.4, 4.8, 9.5, 18, 8.8);
        rot(box(s, "cloth2", 7.2, 17.4, 5.5, 8.8, 19, 8.2), "x", 18, 8, 18, 6.8);
        Cube earL = box(s, "skin", 1.4, 13.2, 7, 4, 15, 9);
        rot(earL, "z", 22.5, 4, 14, 8);
        Cube earR = box(s, "skin", 12, 13.2, 7, 14.6, 15, 9);
        rot(earR, "z", -22.5, 12, 14, 8);
        // большой прямоугольный щит слева
        box(s, "wood", -1.8, 2, 10.4, 1.8, 12.8, 12);
        box(s, "metal", -2, 2, 10.6, 2, 3.2, 12.4);
        box(s, "metal", -2, 11.8, 10.6, 2, 13.2, 12.4);
        box(s, "metal", -2, 2, 10.6, -1, 13.2, 12.4);
        box(s, "metal", 1, 2, 10.6, 2, 13.2, 12.4);
        box(s, "armor", -0.9, 4, 11.8, 0.9, 10.5, 12.6);
        box(s, "gold", 0, 6, 12.4, 0.01, 8.5, 12.5);
        box(s, "gold", -0.7, 7, 12.4, 0.7, 7.7, 12.9);
        // длинный меч справа
        box(s, "wood", 13.3, 2.5, 10.2, 14.7, 4.5, 11.8);
        box(s, "metal", 11.8, 4.4, 9.8, 16.2, 5.2, 12);
        box(s, "metal", 13.4, 5.2, 10.2, 14.6, 15.4, 11.6);
        box(s, "metal", 13.7, 15.4, 10.5, 14.3, 17, 11.3);
        box(s, "glow", 13.9, 5.6, 11.5, 14.1, 9, 11.7);
        return s;
    }

    static Spec hobgoblinChief() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x8B3A1E), new Color(0x4A1D0E)).cloth(new Color(0xB91C1C), new Color(0x5B1010)).armor(new Color(0x475569), new Color(0x94A3B8)).accent(new Color(0x10B981)).glow(new Color(0x6EE7B7)).eye(new Color(0xF87171));
        // ноги, латы, сапоги
        box(s, "cloth2", 3, 0, 5, 7, 5, 10);
        box(s, "cloth2", 9, 0, 5, 13, 5, 10);
        box(s, "armor", 3, 0, 8, 7, 3, 11.8);
        box(s, "armor", 9, 0, 8, 13, 3, 11.8);
        box(s, "metal", 3, 2.6, 8, 7, 3.4, 12);
        box(s, "metal", 9, 2.6, 8, 13, 3.4, 12);
        box(s, "gold", 3.2, 0.6, 11.4, 6.8, 1.6, 12.4);
        box(s, "gold", 9.2, 0.6, 11.4, 12.8, 1.6, 12.4);
        box(s, "cloth2", 3.2, 4, 5.4, 7, 5.6, 10.6);
        box(s, "cloth2", 9, 4, 5.4, 12.8, 5.6, 10.6);
        // кираса с золотой отделкой и нагрудником
        boxF(s, "armor", "armor", 2, 4.5, 4, 14, 12.4, 12);
        box(s, "metal", 2, 11.4, 11.4, 14, 12.6, 12.6);
        box(s, "gold", 2, 4.5, 11.2, 14, 5.5, 12.4);
        box(s, "gold", 6.4, 6, 11.8, 9.6, 11.2, 13);
        box(s, "cloth", 7.2, 7, 12.8, 8.8, 10.4, 13.6);
        box(s, "accent", 7.7, 7.8, 13.4, 8.3, 9.4, 13.9);
        box(s, "armor", 2, 2.8, 4, 7.4, 5, 6.2);
        box(s, "armor", 8.6, 2.8, 4, 14, 5, 6.2);
        box(s, "cloth", 4.2, 2.8, 11.2, 7, 4.8, 12.4);
        box(s, "cloth", 9, 2.8, 11.2, 11.8, 4.8, 12.4);
        box(s, "gold", 6.2, 3.4, 11.4, 7.2, 4.4, 12.6);
        box(s, "gold", 8.8, 3.4, 11.4, 9.8, 4.4, 12.6);
        // массивные наплечники с рогами и шипами
        box(s, "armor", -0.4, 9.8, 3, 4.6, 13, 12);
        box(s, "gold", -0.4, 12.2, 3, 4.6, 13.4, 12.4);
        box(s, "armor", 11.4, 9.8, 3, 16.4, 13, 12);
        box(s, "gold", 11.4, 12.2, 3, 16.4, 13.4, 12.4);
        rot(box(s, "horn", -2.6, 11.4, 4.5, 0, 13, 7), "z", 35, 0, 12, 5.8);
        rot(box(s, "horn", -4.2, 9.6, 5, -2, 11.2, 7.2), "z", 55, -2.4, 10.4, 6.1);
        rot(box(s, "horn", 16, 11.4, 4.5, 18.6, 13, 7), "z", -35, 16, 12, 5.8);
        rot(box(s, "horn", 18.2, 9.6, 5, 20.4, 11.2, 7.2), "z", -55, 18.4, 10.4, 6.1);
        box(s, "metal", 0.8, 13, 6, 2.6, 15, 8);
        box(s, "metal", 13.4, 13, 6, 15.2, 15, 8);
        box(s, "gold", 1, 15, 6.2, 2.4, 16, 7.8);
        box(s, "gold", 13.6, 15, 6.2, 15, 16, 7.8);
        // руки и латные рукавицы
        box(s, "skin", 0, 3.5, 5, 3.4, 10, 11);
        box(s, "skin", 12.6, 3.5, 5, 16, 10, 11);
        box(s, "armor", 0, 4.2, 4.4, 3.4, 6.4, 11.6);
        box(s, "armor", 12.6, 4.2, 4.4, 16, 6.4, 11.6);
        box(s, "metal", 0, 4.2, 10.6, 3.4, 5, 12);
        box(s, "metal", 12.6, 4.2, 10.6, 16, 5, 12);
        box(s, "metal", 0, 1.6, 4.8, 3.6, 3.8, 11.2);
        box(s, "metal", 12.4, 1.6, 4.8, 16, 3.8, 11.2);
        // голова, золотая корона, клыки
        boxF(s, "skin", "face", 4, 11, 5, 12, 16.4, 11);
        box(s, "skin2", 7, 12, 11, 9, 13.6, 13);
        box(s, "bone", 5.2, 12, 11.6, 6, 13.4, 12.4);
        box(s, "bone", 10, 12, 11.6, 10.8, 13.4, 12.4);
        box(s, "gold", 3.8, 15.8, 4.8, 12.2, 17, 11.2);
        box(s, "gold", 4.2, 17, 5, 5.8, 18.8, 8);
        box(s, "gold", 6.3, 17, 5, 7.9, 19.8, 8);
        box(s, "gold", 8.1, 17, 5, 9.7, 19.8, 8);
        box(s, "gold", 10.2, 17, 5, 11.8, 18.8, 8);
        box(s, "accent", 7.2, 17.2, 8, 8.8, 19, 9.2);
        box(s, "glow", 7.5, 17.5, 9, 8.5, 18.5, 9.6);
        Cube earL = box(s, "skin", 1, 12.8, 7, 4, 14.8, 9);
        rot(earL, "z", 22.5, 4, 13.8, 8);
        Cube earR = box(s, "skin", 12, 12.8, 7, 15, 14.8, 9);
        rot(earR, "z", -22.5, 12, 13.8, 8);
        // алая мантия с меховым воротником
        box(s, "cloth", 2.4, 1.2, 2.2, 13.6, 12, 4);
        box(s, "cloth2", 2.4, 0.6, 2.2, 13.6, 2.2, 4.4);
        box(s, "gold", 3.2, 4.6, 3.8, 12.8, 5.4, 4.6);
        box(s, "gold", 7.2, 1.2, 1.9, 8.8, 11.6, 2.5);
        box(s, "fur", 3.4, 11.6, 3.2, 12.6, 12.8, 5.6);
        box(s, "fur", 4.4, 12.4, 2.8, 8, 13.6, 5.2);
        box(s, "fur", 8, 12.4, 2.8, 11.6, 13.6, 5.2);
        // огромная секира справа
        box(s, "wood", 14, 0, 10, 15.4, 17.6, 11.8);
        box(s, "cloth2", 13.7, 2, 9.8, 15.7, 4.2, 12);
        box(s, "metal", 11.4, 13.2, 9.4, 16.6, 15.2, 12.4);
        box(s, "metal", 11.4, 7.6, 9.4, 16.6, 9.6, 12.4);
        box(s, "metal", 12.2, 9.4, 9.8, 13.6, 13.4, 12);
        box(s, "metal", 14.4, 9.4, 9.8, 15.8, 13.4, 12);
        box(s, "gold", 13.6, 9.4, 9.6, 14.4, 13.4, 12.6);
        box(s, "gold", 12.4, 12.8, 9, 15.4, 13.8, 12.8);
        box(s, "gold", 12.4, 7, 9, 15.4, 8, 12.8);
        box(s, "metal", 15.2, 15.2, 10.2, 16, 18.2, 11.2);
        box(s, "gold", 14.2, 17.4, 10.2, 15.6, 18.6, 11.6);
        // знамя за спиной
        box(s, "wood", 2.2, 12.5, 2.4, 3.4, 20, 3.6);
        box(s, "cloth", 0.2, 14.2, 2.6, 3.2, 19.4, 3.2);
        box(s, "cloth", 3.2, 14.2, 2.6, 9.2, 19.4, 3.2);
        box(s, "gold", 0.6, 18.6, 2.2, 8.8, 19.4, 3.4);
        box(s, "accent", 4.4, 16.2, 3.2, 6.4, 18.2, 3.6);
        rot(box(s, "cloth", 6.8, 14.8, 2.6, 9.6, 16.4, 3.2), "z", -10, 8, 15.6, 2.9);
        rot(box(s, "cloth2", 7.2, 16.8, 2.6, 9.8, 18.2, 3.2), "z", -14, 8.4, 17.5, 2.9);
        return s;
    }

    static Spec skeletonArcher() {
        Spec s = new Spec();
        s.faceStyle = "skull";
        s.pal.skin(new Color(0xE5E7EB), new Color(0x6B7280)).cloth(new Color(0x4B5563), new Color(0x1F2937)).armor(new Color(0x9CA3AF), new Color(0xD1D5DB)).wood(new Color(0x8B5A2B)).accent(new Color(0xFBBF24)).eye(new Color(0xFDE047));
        s.pal.bone = new Color(0xE5E7EB);
        // ноги из костей и ступни
        box(s, "bone", 5.2, 0, 7, 6.8, 4.6, 9);
        box(s, "bone", 9.2, 0, 7, 10.8, 4.6, 9);
        box(s, "bone", 4.8, 4, 7, 7, 5, 9.6);
        box(s, "bone", 9, 4, 7, 11.2, 5, 9.6);
        box(s, "bone", 5, 0, 8.6, 7, 1.2, 11.6);
        box(s, "bone", 9, 0, 8.6, 11, 1.2, 11.6);
        box(s, "bone", 5.2, 2.4, 7, 6.8, 3.2, 9);
        box(s, "bone", 9.2, 2.4, 7, 10.8, 3.2, 9);
        // таз, позвоночник, рёбра
        box(s, "bone", 4.4, 4.8, 7.2, 11.6, 6.2, 10.4);
        box(s, "bone", 7.2, 5.8, 7.6, 8.8, 11.8, 9);
        box(s, "bone", 4.2, 8.4, 7.4, 7.6, 9.2, 9.8);
        box(s, "bone", 8.4, 8.4, 7.4, 11.8, 9.2, 9.8);
        box(s, "bone", 4, 9.6, 7.4, 7.6, 10.4, 10);
        box(s, "bone", 8.4, 9.6, 7.4, 12, 10.4, 10);
        box(s, "bone", 4.2, 10.8, 7.4, 7.4, 11.6, 9.8);
        box(s, "bone", 8.6, 10.8, 7.4, 11.8, 11.6, 9.8);
        box(s, "cloth2", 4.4, 5.4, 9.4, 11.6, 6.8, 10.8);
        box(s, "gold", 7.4, 5.4, 10.2, 8.6, 6.8, 11.4);
        // рваный плащ и капюшон
        box(s, "cloth2", 3.4, 4.8, 3.8, 12.6, 12, 5.2);
        box(s, "cloth", 4, 5.2, 3.2, 8, 10, 4.4);
        box(s, "cloth", 8.4, 4.8, 3.2, 11.8, 9.2, 4.4);
        box(s, "cloth2", 5.6, 2.4, 3.6, 7.8, 5, 4.8);
        box(s, "cloth2", 8.2, 3.2, 3.6, 10.2, 5.2, 4.8);
        box(s, "cloth", 3.6, 12, 4.4, 12.4, 15.8, 6.4);
        box(s, "cloth2", 4, 15.2, 5, 12, 16.8, 11);
        // руки из костей с наручами и кистями
        box(s, "bone", 2.4, 5.2, 7.2, 4, 10.4, 9);
        box(s, "bone", 12, 5.2, 7.2, 13.6, 10.4, 9);
        box(s, "bone", 1.2, 10, 6.8, 4.6, 11.2, 10);
        box(s, "bone", 11.4, 10, 6.8, 14.8, 11.2, 10);
        box(s, "bone", 1.6, 3.4, 7.2, 3.8, 5.4, 9.4);
        box(s, "bone", 12.2, 3.4, 7.2, 14.4, 5.4, 9.4);
        box(s, "cloth2", 1.2, 4.2, 6.8, 4.2, 5.2, 10);
        box(s, "cloth2", 11.8, 4.2, 6.8, 14.8, 5.2, 10);
        // череп с челюстью
        boxF(s, "bone", "face", 5, 10.6, 6, 11, 15.2, 11);
        box(s, "bone", 5.8, 9.6, 8, 10.2, 10.8, 11.4);
        box(s, "bone", 6.8, 9.2, 10.8, 9.2, 10.4, 12);
        box(s, "bone", 6.4, 14.8, 6.8, 9.6, 16, 10.2);
        // колчан с костяными стрелами
        box(s, "cloth2", 8.2, 6, 2.6, 11.4, 12.8, 5);
        box(s, "armor", 8, 12, 2.4, 11.6, 13.2, 5.2);
        box(s, "bone", 9.2, 13, 3.2, 9.7, 16.2, 3.7);
        box(s, "bone", 10.4, 13, 3.8, 10.9, 16.8, 4.3);
        box(s, "bone", 10.9, 13, 2.8, 11.4, 15.6, 3.3);
        box(s, "accent", 8.8, 15.4, 2.9, 10, 16.8, 4);
        box(s, "accent", 10, 15.8, 3.5, 11.2, 17.4, 4.7);
        box(s, "accent", 10.6, 15, 2.5, 11.7, 16.4, 3.6);
        // лук слева
        box(s, "wood", -1, 4, 10.2, 0.4, 7.4, 11.2);
        box(s, "wood", -0.6, 7.4, 10.2, 0.6, 10.2, 11.2);
        box(s, "wood", -1.6, 2.6, 10.4, -0.4, 4.8, 11);
        box(s, "wood", 0, 10, 10.4, 1, 12.4, 11);
        box(s, "bone", 0.2, 3, 10.6, 0.5, 11.8, 10.9);
        box(s, "cloth2", -0.8, 6.2, 9.9, 0.8, 8.2, 11.8);
        box(s, "metal", -1.2, 12, 10.2, 0.4, 12.8, 11.4);
        // меч справа
        box(s, "wood", 13, 2.4, 10.2, 14.4, 4.4, 11.8);
        box(s, "metal", 12, 4.4, 9.8, 15.4, 5.2, 12);
        box(s, "metal", 13.1, 5.2, 10.3, 14.3, 13.8, 11.7);
        box(s, "metal", 13.4, 13.8, 10.6, 14, 15, 11.4);
        return s;
    }

    static Spec forestWolf() {
        Spec s = new Spec();
        s.faceStyle = "wolf";
        s.pal.skin(new Color(0x6B7280), new Color(0x374151)).cloth(new Color(0x4B5563), new Color(0x1F2937)).eye(new Color(0xF87171));
        // туловище, грудь, живот
        box(s, "skin", 4, 6, 3, 12, 10, 13);
        box(s, "skin2", 4.2, 5, 10, 11.8, 8, 13.2);
        box(s, "fur", 4, 8, 4, 12, 10.8, 12);
        box(s, "fur", 3.4, 7.6, 9.6, 12.6, 10.4, 13);
        box(s, "skin2", 4.4, 4.8, 4, 11.6, 6.4, 12);
        // голова, морда, челюсть, нос, клыки
        boxF(s, "skin", "face", 4.8, 8.6, 10.8, 11.2, 13.8, 15.4);
        box(s, "fur", 4, 12.4, 10.2, 12, 14.2, 13.2);
        box(s, "skin2", 6, 8.8, 15.2, 10, 10.6, 17);
        box(s, "skin", 5.4, 9, 15, 10.6, 11.4, 16.2);
        box(s, "cloth2", 7, 9.8, 16.8, 9, 10.6, 17.4);
        box(s, "bone", 6.2, 8.2, 15.6, 6.9, 9.4, 16.3);
        box(s, "bone", 9.1, 8.2, 15.6, 9.8, 9.4, 16.3);
        box(s, "skin2", 4.4, 13.2, 11, 6.2, 16.4, 13.2);
        box(s, "skin2", 9.8, 13.2, 11, 11.6, 16.4, 13.2);
        box(s, "fur", 4.8, 13.6, 13, 5.8, 15.6, 13.8);
        box(s, "fur", 10.2, 13.6, 13, 11.2, 15.6, 13.8);
        Cube earL = box(s, "skin2", 3.6, 14, 11, 5.6, 16.6, 13);
        rot(earL, "z", 22.5, 4.6, 14, 12);
        Cube earR = box(s, "skin2", 10.4, 14, 11, 12.4, 16.6, 13);
        rot(earR, "z", -22.5, 11.4, 14, 12);
        // грива из клочьев шерсти
        for (int i = 0; i < 5; i++) {
            double z = 4 + i * 1.7;
            Cube tuft = box(s, "fur", 6.8, 10.4, z, 9.2, 12, z + 1.6);
            rot(tuft, "x", -18, 8, 11, z + 0.8);
        }
        box(s, "fur", 3.6, 9, 7, 4.6, 11.6, 10);
        box(s, "fur", 11.4, 9, 7, 12.4, 11.6, 10);
        // лапы: бедро, голень, ступня, когти
        for (int side = 0; side < 2; side++) {
            double x1 = side == 0 ? 4 : 9.6;
            double x2 = x1 + 2.6;
            box(s, "skin2", x1, 3.2, 10, x2, 7, 12.4);
            box(s, "skin", x1 + 0.2, 0.6, 10.4, x2 - 0.2, 3.6, 12);
            box(s, "skin2", x1 - 0.2, 0, 10, x2 + 0.2, 1.4, 13.2);
            box(s, "bone", x1 + 0.1, 0, 12.6, x1 + 0.7, 0.8, 13.8);
            box(s, "bone", x2 - 0.7, 0, 12.6, x2 - 0.1, 0.8, 13.8);
            double bx1 = side == 0 ? 4 : 9.6;
            box(s, "skin2", bx1, 3.4, 3.6, bx1 + 2.6, 7, 6);
            box(s, "skin", bx1 + 0.2, 0.6, 4, bx1 + 2.4, 3.8, 5.6);
            box(s, "skin2", bx1 - 0.2, 0, 3.6, bx1 + 2.8, 1.4, 6.6);
            box(s, "bone", bx1 + 0.1, 0, 6, bx1 + 0.7, 0.8, 7);
            box(s, "bone", bx1 + 1.9, 0, 6, bx1 + 2.5, 0.8, 7);
        }
        // хвост из трёх сегментов
        Cube tail1 = box(s, "skin2", 6.6, 7.2, 0.4, 9.4, 9.4, 3.6);
        rot(tail1, "x", -28, 8, 8.2, 3.2);
        Cube tail2 = box(s, "skin2", 7, 8.4, -2.4, 9, 10, 0.6);
        rot(tail2, "x", -40, 8, 9, 0.2);
        Cube tail3 = box(s, "fur", 7.3, 9.4, -4.6, 8.7, 11, -2.2);
        rot(tail3, "x", -52, 8, 10, -2.6);
        // ошейник с оберегом
        box(s, "cloth2", 4, 8.2, 12.2, 12, 9.4, 13.6);
        box(s, "gold", 7.2, 7.6, 13.4, 8.8, 8.8, 14.2);
        box(s, "bone", 7.6, 6.4, 13.8, 8.4, 7.6, 14.4);
        return s;
    }

    static Spec orcWarrior() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x4D7C0F), new Color(0x2F4A0A)).cloth(new Color(0x4B5563), new Color(0x1F2937)).armor(new Color(0x64748B), new Color(0xBFC9D6)).wood(new Color(0x8B5A2B)).gold(new Color(0xFBBF24)).eye(new Color(0xFDE047));
        // ноги, поножи, сапоги
        box(s, "cloth2", 4, 0, 6, 7, 5, 10);
        box(s, "cloth2", 9, 0, 6, 12, 5, 10);
        box(s, "armor", 4, 0, 8.6, 7, 2.6, 11.4);
        box(s, "armor", 9, 0, 8.6, 12, 2.6, 11.4);
        box(s, "metal", 4, 2.2, 8.6, 7, 3, 11.6);
        box(s, "metal", 9, 2.2, 8.6, 12, 3, 11.6);
        box(s, "cloth2", 3.8, 4, 5.6, 7, 5.4, 10.4);
        box(s, "cloth2", 9, 4, 5.6, 12.2, 5.4, 10.4);
        // мощный торс, грудная пластина, ремни
        box(s, "skin", 3, 5, 4.6, 13, 12, 11.6);
        boxF(s, "armor", "armor", 3, 6, 11, 13, 11.8, 12.4);
        box(s, "metal", 3, 11.2, 10.6, 13, 12.2, 12.8);
        box(s, "metal", 3, 6, 11.2, 4, 11.8, 12.6);
        box(s, "metal", 12, 6, 11.2, 13, 11.8, 12.6);
        box(s, "cloth2", 3, 5, 4.2, 13, 6.2, 11.8);
        box(s, "gold", 7.2, 5, 11.4, 8.8, 6.6, 12.6);
        box(s, "cloth", 5.4, 2.6, 10.8, 8, 5.4, 12);
        box(s, "cloth", 8, 3, 10.8, 10.6, 5.2, 12);
        box(s, "bone", 3.2, 4.4, 10.8, 4.8, 5.8, 12);
        box(s, "bone", 11.2, 4.4, 10.8, 12.8, 5.8, 12);
        // плечи, руки, наручи
        box(s, "skin", 0.4, 4, 5, 4, 10.6, 11);
        box(s, "skin", 12, 4, 5, 15.6, 10.6, 11);
        box(s, "skin2", 0.4, 1.8, 5.2, 3.8, 4.2, 10.8);
        box(s, "skin2", 12.2, 1.8, 5.2, 15.6, 4.2, 10.8);
        box(s, "armor", 0, 10, 4.2, 4.2, 12.4, 11.8);
        box(s, "armor", 11.8, 10, 4.2, 16, 12.4, 11.8);
        box(s, "metal", 0, 12, 4.2, 4.2, 13, 11.8);
        box(s, "metal", 13.2, 11.8, 5.8, 14.4, 14.8, 7);
        box(s, "cloth2", 0.2, 4, 4.6, 4, 6, 11.4);
        box(s, "cloth2", 12, 4, 4.6, 15.8, 6, 11.4);
        box(s, "gold", 0.2, 5.6, 10.8, 4, 6.2, 11.8);
        box(s, "gold", 12, 5.6, 10.8, 15.8, 6.2, 11.8);
        // голова, нижняя челюсть с клыками, уши
        boxF(s, "skin", "face", 4, 11, 5, 12, 16, 11);
        box(s, "skin2", 7, 12, 11, 9, 13.8, 13);
        box(s, "skin2", 4.8, 10.6, 10.4, 11.2, 11.8, 12.4);
        box(s, "bone", 5.2, 11.4, 11.8, 6, 13.2, 12.8);
        box(s, "bone", 10, 11.4, 11.8, 10.8, 13.2, 12.8);
        box(s, "cloth2", 5.2, 15.6, 5, 10.8, 16.8, 10.2);
        Cube earL = box(s, "skin", 1, 12.6, 7, 4, 14.6, 9);
        rot(earL, "z", 25, 4, 13.6, 8);
        Cube earR = box(s, "skin", 12, 12.6, 7, 15, 14.6, 9);
        rot(earR, "z", -25, 12, 13.6, 8);
        // огромный тесак справа
        box(s, "wood", 13.4, 1.5, 10.4, 15, 8, 11.8);
        box(s, "cloth2", 13.2, 2, 10.2, 15.2, 4.2, 12);
        box(s, "metal", 12, 8, 9.6, 16.4, 10.4, 12.4);
        box(s, "metal", 12.4, 10.2, 9.8, 16, 15.4, 12.2);
        box(s, "metal", 14.4, 13.4, 9.6, 17.2, 16.6, 12.4);
        box(s, "metal", 12.8, 15, 9.8, 14.8, 17.2, 12.2);
        box(s, "gold", 15.2, 14, 9.4, 16.4, 16, 12.6);
        box(s, "gold", 13.8, 8.2, 9.4, 15.2, 9.8, 12.6);
        box(s, "metal", 13.6, 7, 10.2, 14.8, 8, 12);
        return s;
    }

    static Spec orcBrute() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x3F6212), new Color(0x1A2E05)).cloth(new Color(0x57534E), new Color(0x292524)).armor(new Color(0x57534E), new Color(0x9CA3AF)).horn(new Color(0xD6D3D1)).eye(new Color(0xF87171));
        // короткие толстые ноги
        box(s, "skin2", 3.6, 0, 4, 7.2, 5.4, 9.6);
        box(s, "skin2", 8.8, 0, 4, 12.4, 5.4, 9.6);
        box(s, "cloth2", 3.4, 0, 8, 7.2, 2.2, 10.6);
        box(s, "cloth2", 8.8, 0, 8, 12.6, 2.2, 10.6);
        box(s, "metal", 3.4, 0, 10, 7.2, 1.2, 11.2);
        box(s, "metal", 8.8, 0, 10, 12.6, 1.2, 11.2);
        // горбатое туловище
        box(s, "skin", 2.8, 5, 3, 13.2, 12.4, 12);
        box(s, "skin2", 3.8, 10.6, 4, 12.2, 13.6, 10.4);
        box(s, "armor", 3.4, 6, 11.4, 12.6, 11.2, 12.8);
        box(s, "metal", 3.4, 10.8, 11.2, 12.6, 11.8, 13);
        box(s, "metal", 7, 8, 12.6, 9, 10, 13.6);
        box(s, "cloth2", 2.8, 5, 2.8, 13.2, 6.4, 12.2);
        box(s, "bone", 5, 5.2, 11.8, 6.6, 6.8, 12.8);
        box(s, "bone", 7.2, 5.2, 11.8, 8.8, 6.8, 12.8);
        box(s, "bone", 9.4, 5.2, 11.8, 11, 6.8, 12.8);
        // маленькая голова, челюсть, клыки
        boxF(s, "skin", "face", 4.6, 10.6, 9.8, 11.4, 15.2, 15);
        box(s, "skin2", 7.2, 11.4, 14.8, 8.8, 13, 16.4);
        box(s, "skin2", 5.2, 10.2, 14, 10.8, 11.4, 15.8);
        box(s, "bone", 5.6, 11, 15.2, 6.4, 12.8, 16.2);
        box(s, "bone", 9.6, 11, 15.2, 10.4, 12.8, 16.2);
        box(s, "armor", 4.2, 14.8, 9.4, 11.8, 16, 14);
        // гигантские руки и латные кулаки
        box(s, "skin", -1.6, 4, 3.6, 3.2, 11.4, 12);
        box(s, "skin", 12.8, 4, 3.6, 17.6, 11.4, 12);
        box(s, "armor", -1.8, 7, 3.4, 3.4, 9.4, 12.2);
        box(s, "armor", 12.6, 7, 3.4, 17.8, 9.4, 12.2);
        box(s, "metal", -1.8, 8.8, 9.8, 3.4, 9.8, 12.8);
        box(s, "metal", 12.6, 8.8, 9.8, 17.8, 9.8, 12.8);
        box(s, "metal", -2, 0.4, 3, 3.4, 4.4, 12.4);
        box(s, "metal", 12.6, 0.4, 3, 18, 4.4, 12.4);
        box(s, "horn", -2.2, 2.4, 4, -1, 4, 11.6);
        box(s, "horn", 17, 2.4, 4, 18.2, 4, 11.6);
        box(s, "horn", -1.2, 1.2, 10.8, 2.8, 3.6, 13);
        box(s, "horn", 13.2, 1.2, 10.8, 17.2, 3.6, 13);
        // шипы на спине
        Cube spine1 = box(s, "horn", 6.6, 12.4, 3, 9.4, 16, 5.4);
        rot(spine1, "x", 22.5, 8, 13, 4.2);
        Cube spine2 = box(s, "horn", 6.8, 12.8, 6, 9.2, 15.6, 8.2);
        rot(spine2, "x", 22.5, 8, 13.4, 7.1);
        Cube spine3 = box(s, "horn", 7, 12.4, 8.8, 9, 14.8, 11);
        rot(spine3, "x", 22.5, 8, 13, 9.9);
        Cube spine4 = box(s, "horn", 3.2, 11.2, 4.4, 5.4, 14.4, 6.6);
        rot(spine4, "x", 30, 4.3, 12, 5.5);
        Cube spine5 = box(s, "horn", 10.6, 11.2, 4.4, 12.8, 14.4, 6.6);
        rot(spine5, "x", 30, 11.7, 12, 5.5);
        // набедренная повязка с черепом
        box(s, "cloth", 5, 3, 11, 8, 5.4, 12.2);
        box(s, "cloth", 8, 3.4, 11, 11, 5.2, 12.2);
        box(s, "bone", 7.2, 3.4, 12, 8.8, 4.8, 12.8);
        box(s, "cloth2", 3, 2.4, 3.6, 6, 4, 4.8);
        box(s, "cloth2", 10, 2.4, 3.6, 13, 4, 4.8);
        return s;
    }

    static Spec darkMage() {
        Spec s = new Spec();
        s.faceStyle = "mage";
        s.pal.skin(new Color(0x4C1D95), new Color(0x2E1065)).cloth(new Color(0x4C1D95), new Color(0x2E1065)).cloth2(new Color(0x1E1B4B), new Color(0x0F0F2D)).accent(new Color(0xA78BFA)).glow(new Color(0xF472B6)).wood(new Color(0x3F2A1D)).eye(new Color(0xF472B6));
        // роба и подол
        box(s, "cloth", 3, 0, 4, 13, 8, 12);
        box(s, "cloth2", 2.4, 0, 3.6, 13.6, 2, 12.4);
        box(s, "cloth", 4, 7, 4.4, 12, 11, 11.6);
        box(s, "cloth2", 3.2, 8, 4, 12.8, 10.6, 11.2);
        box(s, "accent", 3.4, 1, 11.4, 12.6, 1.8, 12.6);
        box(s, "gold", 7.2, 9, 10.8, 8.8, 10.4, 12);
        box(s, "glow", 7.7, 9.3, 11.8, 8.3, 10.1, 12.4);
        box(s, "accent", 7.2, 2.4, 11.8, 8.8, 8, 12.4);
        // широкие рукава
        box(s, "cloth2", 1, 5, 5, 4, 11, 11);
        box(s, "cloth2", 12, 5, 5, 15, 11, 11);
        box(s, "cloth", 0.2, 4.2, 4.6, 2.4, 6, 11.6);
        box(s, "cloth", 13.6, 4.2, 4.6, 15.8, 6, 11.6);
        box(s, "accent", 0.2, 5.2, 11, 4, 5.8, 12);
        box(s, "accent", 12, 5.2, 11, 15.8, 5.8, 12);
        box(s, "skin2", 0.8, 3.2, 6, 3.6, 4.8, 10);
        box(s, "skin2", 12.4, 3.2, 6, 15.2, 4.8, 10);
        // голова в тени капюшона
        boxF(s, "skin", "face", 5, 11.4, 6, 11, 15.4, 11);
        box(s, "cloth2", 4, 15, 4.6, 12, 17, 11.4);
        box(s, "cloth2", 3.2, 11.4, 4.4, 5, 16.6, 11);
        box(s, "cloth2", 11, 11.4, 4.4, 12.8, 16.6, 11);
        box(s, "cloth2", 4.6, 11.8, 4, 11.4, 16, 6);
        box(s, "cloth", 5.4, 16.6, 4.6, 10.6, 18.2, 8.4);
        rot(box(s, "cloth2", 6.2, 17.8, 5, 9.8, 19.6, 7.8), "x", -18, 8, 18.6, 6.4);
        rot(box(s, "cloth", 6.8, 19.2, 4.8, 9.2, 21, 7), "x", -28, 8, 20, 5.8);
        box(s, "accent", 4.6, 14.8, 10.6, 11.4, 15.5, 11.8);
        box(s, "glow", 7.4, 15.8, 6, 8.6, 16.8, 7.2);
        // мантия на плечах и рваный плащ
        box(s, "cloth2", 2.4, 10.4, 4, 13.6, 11.8, 11.6);
        box(s, "accent", 2.4, 11.2, 11, 4.4, 11.8, 12);
        box(s, "accent", 11.6, 11.2, 11, 13.6, 11.8, 12);
        box(s, "cloth", 3.6, 1.4, 2.4, 12.4, 12, 4.2);
        box(s, "cloth2", 3.6, 0.4, 2.4, 6.2, 2, 4.2);
        box(s, "cloth2", 6.4, 0.8, 2.4, 9.4, 2.4, 4.2);
        box(s, "cloth2", 9.6, 0.4, 2.4, 12.4, 1.8, 4.2);
        box(s, "glow", 7.4, 4, 3.9, 8.6, 10, 4.4);
        // посох с кристаллом и когтями
        box(s, "wood", 14, 0, 9.2, 15.2, 16.4, 11);
        box(s, "cloth", 13.8, 5, 9, 15.4, 6.4, 11.2);
        box(s, "accent", 13.8, 12, 9, 15.4, 12.8, 11.2);
        box(s, "cloth2", 12.4, 15.2, 9, 13.6, 18, 10.6);
        box(s, "cloth2", 15.6, 15.2, 9, 16.8, 18, 10.6);
        box(s, "cloth2", 13.8, 16.4, 9.2, 15.4, 19, 10.8);
        box(s, "glow", 13.4, 15.6, 10, 15.8, 18.4, 12.6);
        box(s, "accent", 14, 16, 12.2, 15.2, 18, 13.2);
        // парящий гримуар слева
        box(s, "cloth", 0, 10, 11.4, 3.6, 12.6, 12.6);
        box(s, "cloth2", 0, 9.2, 12.6, 3.6, 12, 13.4);
        box(s, "bone", 0.4, 9.4, 11.8, 3.2, 12.2, 13);
        return s;
    }

    static Spec iceGolem() {
        Spec s = new Spec();
        s.faceStyle = "golem";
        s.pal.armor(new Color(0x7DD3FC), new Color(0x0369A1)).skin(new Color(0xBAE6FD), new Color(0x38BDF8)).glow(new Color(0xE0F2FE)).eye(new Color(0xFFFFFF)).cloth(new Color(0x0EA5E9), new Color(0x075985));
        // ледяные ноги и ступни
        box(s, "ice2", 3.6, 0, 5, 7.2, 5.4, 10.8);
        box(s, "ice2", 8.8, 0, 5, 12.4, 5.4, 10.8);
        box(s, "ice", 3.4, 0, 10, 7.4, 2.2, 12.4);
        box(s, "ice", 8.6, 0, 10, 12.6, 2.2, 12.4);
        box(s, "ice2", 3.8, 4.2, 9.6, 7.2, 5.8, 11.8);
        box(s, "ice2", 8.8, 4.2, 9.6, 12.2, 5.8, 11.8);
        box(s, "ice", 4, 1.8, 4.4, 7, 4.2, 5.4);
        box(s, "ice", 9, 1.8, 4.4, 12, 4.2, 5.4);
        // торс из ледяных глыб и светящееся ядро
        box(s, "ice", 3, 5, 3.8, 13, 12.6, 11.8);
        box(s, "ice2", 2.6, 5.4, 3.4, 13.4, 8, 12.2);
        box(s, "ice2", 4.4, 11.4, 4, 11.6, 13.4, 11.2);
        box(s, "ice2", 3, 8, 11.2, 13, 12, 12.6);
        box(s, "ice2", 5.4, 8.4, 12, 10.6, 11.6, 13.2);
        box(s, "glow", 6.4, 8.8, 12.8, 9.6, 11.2, 13.8);
        box(s, "ice", 7, 7.4, 12.8, 9, 8.8, 13.6);
        box(s, "cloth", 3.4, 5, 4.4, 12.6, 6.2, 12);
        box(s, "ice2", 7.2, 5, 12, 8.8, 6.6, 13);
        // огромные плечи с кристаллами
        box(s, "ice", 0, 9, 3.4, 4.4, 13.2, 12);
        box(s, "ice", 11.6, 9, 3.4, 16, 13.2, 12);
        box(s, "ice2", 0.4, 12.2, 3.8, 4.4, 13.8, 11.8);
        box(s, "ice2", 11.6, 12.2, 3.8, 15.6, 13.8, 11.8);
        rot(box(s, "ice2", 1, 13.2, 4.4, 3, 16.4, 6.4), "z", 24, 2, 13.6, 5.4);
        rot(box(s, "ice2", 13, 13.2, 4.4, 15, 16.4, 6.4), "z", -24, 14, 13.6, 5.4);
        rot(box(s, "glow", 2.2, 13.8, 6, 3.4, 15.6, 7.2), "z", 30, 2.8, 14.2, 6.6);
        rot(box(s, "glow", 12.6, 13.8, 6, 13.8, 15.6, 7.2), "z", -30, 13.2, 14.2, 6.6);
        // руки и ледяные кулаки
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
        // голова с ледяной короной и челюстью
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
        // ледяные наросты на спине
        rot(box(s, "ice", 4, 10.6, 1.4, 6.4, 15.6, 3.6), "x", 25, 5.2, 11.2, 2.6);
        rot(box(s, "ice", 9.6, 10.6, 1.4, 12, 15.6, 3.6), "x", 25, 10.8, 11.2, 2.6);
        rot(box(s, "ice2", 7.2, 11.6, 1, 8.8, 17.4, 3.4), "x", 30, 8, 12, 2.2);
        box(s, "ice2", 5, 6, 2.4, 11, 8, 3.8);
        return s;
    }

    static Spec orcWarlord() {
        Spec s = new Spec();
        s.faceStyle = "orc";
        s.pal.skin(new Color(0x365314), new Color(0x1A2E05)).cloth(new Color(0xB91C1C), new Color(0x5B1010)).armor(new Color(0x475569), new Color(0x94A3B8)).gold(new Color(0xFBBF24)).bone(new Color(0xE5E7EB)).horn(new Color(0xD6D3D1)).eye(new Color(0xF87171));
        // ноги, поножи, шипастые сапоги
        box(s, "cloth2", 3, 0, 5, 7, 5.4, 10);
        box(s, "cloth2", 9, 0, 5, 13, 5.4, 10);
        box(s, "armor", 3, 0, 8, 7, 3.2, 11.8);
        box(s, "armor", 9, 0, 8, 13, 3.2, 11.8);
        box(s, "metal", 3, 2.6, 8, 7, 3.6, 12);
        box(s, "metal", 9, 2.6, 8, 13, 3.6, 12);
        box(s, "gold", 3.2, 0.6, 11.4, 6.8, 1.6, 12.6);
        box(s, "gold", 9.2, 0.6, 11.4, 12.8, 1.6, 12.6);
        box(s, "horn", 3.4, 1.4, 11.6, 4.4, 2.4, 13.4);
        box(s, "horn", 5.6, 1.4, 11.6, 6.6, 2.4, 13.4);
        box(s, "horn", 9.4, 1.4, 11.6, 10.4, 2.4, 13.4);
        box(s, "horn", 11.6, 1.4, 11.6, 12.6, 2.4, 13.4);
        // броня, ремни, набедренники
        boxF(s, "armor", "armor", 2, 4.6, 4, 14, 12.4, 12);
        box(s, "metal", 2, 11.4, 11.4, 14, 12.6, 12.8);
        box(s, "gold", 2, 4.6, 11.2, 14, 5.6, 12.6);
        box(s, "gold", 6.2, 5.6, 12, 9.8, 11.2, 13.2);
        box(s, "armor", 7, 6.6, 12.8, 9, 10.2, 13.8);
        box(s, "glow", 7.6, 7.4, 13.6, 8.4, 9.2, 14.2);
        box(s, "cloth2", 2, 5.6, 11.8, 14, 6.4, 13);
        box(s, "armor", 2, 2.6, 4, 7.4, 5.2, 6.4);
        box(s, "armor", 8.6, 2.6, 4, 14, 5.2, 6.4);
        box(s, "cloth", 4.2, 2.8, 11, 7, 5.2, 12.6);
        box(s, "cloth", 9, 2.8, 11, 11.8, 5.2, 12.6);
        box(s, "gold", 5, 2.8, 12.2, 7, 3.8, 13.2);
        box(s, "gold", 9, 2.8, 12.2, 11, 3.8, 13.2);
        box(s, "bone", 3, 4.4, 11.2, 5, 5.8, 12.8);
        box(s, "bone", 11, 4.4, 11.2, 13, 5.8, 12.8);
        // массивные наплечники с черепами и шипами
        box(s, "armor", -1, 9.6, 2.6, 4.8, 13.4, 12.4);
        box(s, "gold", -1, 12.6, 2.6, 4.8, 13.8, 12.8);
        box(s, "armor", 11.2, 9.6, 2.6, 17, 13.4, 12.4);
        box(s, "gold", 11.2, 12.6, 2.6, 17, 13.8, 12.8);
        box(s, "bone", 0.4, 13.2, 7, 3.6, 15.4, 9.6);
        box(s, "bone", 12.4, 13.2, 7, 15.6, 15.4, 9.6);
        box(s, "cloth2", 1.4, 13.4, 9, 2.6, 14.6, 9.8);
        box(s, "cloth2", 13.4, 13.4, 9, 14.6, 14.6, 9.8);
        rot(box(s, "horn", -3.4, 11, 4, -1, 13.4, 7), "z", 40, -1, 12.2, 5.5);
        rot(box(s, "horn", 17, 11, 4, 19.4, 13.4, 7), "z", -40, 17, 12.2, 5.5);
        box(s, "metal", 0.6, 13.4, 5, 3, 15.6, 7);
        box(s, "metal", 13, 13.4, 5, 15.4, 15.6, 7);
        // руки и латные рукавицы
        box(s, "skin", 0, 3.6, 4.8, 3.6, 10, 11.2);
        box(s, "skin", 12.4, 3.6, 4.8, 16, 10, 11.2);
        box(s, "armor", 0, 4.2, 4, 3.6, 6.6, 11.8);
        box(s, "armor", 12.4, 4.2, 4, 16, 6.6, 11.8);
        box(s, "gold", 0, 4.2, 10.8, 3.6, 5, 12.2);
        box(s, "gold", 12.4, 4.2, 10.8, 16, 5, 12.2);
        box(s, "metal", 0, 1.4, 4.4, 3.8, 3.8, 11.4);
        box(s, "metal", 12.2, 1.4, 4.4, 16, 3.8, 11.4);
        box(s, "horn", 0.4, 2.2, 11.2, 3.4, 3.4, 13);
        box(s, "horn", 12.6, 2.2, 11.2, 15.6, 3.4, 13);
        // голова, рогатый шлем, клыки, борода
        boxF(s, "skin", "face", 4, 11, 5, 12, 16, 11);
        box(s, "skin2", 7, 12, 11, 9, 14, 13.4);
        box(s, "skin2", 4.8, 10.4, 10.4, 11.2, 11.8, 12.8);
        box(s, "bone", 5.2, 11.2, 12, 6, 13.4, 13.2);
        box(s, "bone", 10, 11.2, 12, 10.8, 13.4, 13.2);
        box(s, "armor", 3.6, 15, 4.6, 12.4, 16.8, 11.4);
        box(s, "gold", 3.4, 15.8, 4.2, 12.6, 16.6, 11.8);
        box(s, "metal", 7, 12.4, 11.2, 9, 15.4, 12.4);
        box(s, "gold", 7.2, 15.6, 9.6, 8.8, 17.2, 11.2);
        box(s, "glow", 7.6, 16, 11, 8.4, 16.8, 11.6);
        Cube hornL = box(s, "horn", 1.4, 15.4, 5.4, 4.4, 17.4, 8.4);
        rot(hornL, "z", 34, 4, 16.4, 6.9);
        rot(box(s, "horn", -1.8, 16.4, 5.8, 1.6, 18.2, 8), "z", 58, 1.6, 17.2, 6.9);
        rot(box(s, "horn", 0.6, 17.4, 6, 1.6, 18.6, 7.8), "z", 82, 1.2, 18, 6.9);
        Cube hornR = box(s, "horn", 11.6, 15.4, 5.4, 14.6, 17.4, 8.4);
        rot(hornR, "z", -34, 12, 16.4, 6.9);
        rot(box(s, "horn", 14.4, 16.4, 5.8, 17.8, 18.2, 8), "z", -58, 14.4, 17.2, 6.9);
        rot(box(s, "horn", 14.4, 17.4, 6, 15.4, 18.6, 7.8), "z", -82, 14.8, 18, 6.9);
        Cube earL = box(s, "skin", 1, 12.8, 7, 4, 14.8, 9);
        rot(earL, "z", 26, 4, 13.8, 8);
        Cube earR = box(s, "skin", 12, 12.8, 7, 15, 14.8, 9);
        rot(earR, "z", -26, 12, 13.8, 8);
        // алая мантия с меховым воротником и золотом
        box(s, "cloth", 2.2, 1, 2, 13.8, 12, 4);
        box(s, "cloth2", 2.2, 0.4, 2, 13.8, 2, 4.4);
        box(s, "gold", 3, 4.6, 3.8, 13, 5.6, 4.6);
        box(s, "gold", 7.2, 1, 1.8, 8.8, 11.8, 2.6);
        box(s, "fur", 3, 11.6, 3, 13, 13.2, 5.8);
        box(s, "fur", 4, 12.4, 2.6, 8, 13.8, 5.4);
        box(s, "fur", 8, 12.4, 2.6, 12, 13.8, 5.4);
        // знамя на спине
        box(s, "wood", 2.2, 12, 2.4, 3.4, 20.6, 3.6);
        box(s, "cloth", 0.2, 15, 2.6, 3.2, 20, 3.2);
        box(s, "cloth", 3.2, 15, 2.6, 9.6, 20, 3.2);
        box(s, "gold", 0.6, 19.2, 2.2, 9.2, 20, 3.4);
        box(s, "bone", 4.2, 16.4, 3.2, 6, 18.2, 3.6);
        box(s, "bone", 4.6, 18.2, 3.2, 5.6, 18.8, 3.6);
        rot(box(s, "cloth", 6.8, 15.4, 2.6, 9.8, 16.8, 3.2), "z", -10, 8, 16, 2.9);
        rot(box(s, "cloth2", 7.2, 17.2, 2.6, 10, 18.6, 3.2), "z", -14, 8.4, 17.9, 2.9);
        // двуручная секира справа
        box(s, "wood", 14, 0, 10, 15.4, 19.4, 11.8);
        box(s, "cloth2", 13.7, 2, 9.8, 15.7, 4.6, 12);
        box(s, "gold", 13.8, 14.4, 9.8, 15.6, 15.4, 12);
        box(s, "gold", 13.8, 8.2, 9.8, 15.6, 9.2, 12);
        box(s, "metal", 10.4, 13, 9.2, 16.6, 15.4, 12.6);
        box(s, "metal", 10.4, 7.4, 9.2, 16.6, 9.8, 12.6);
        box(s, "metal", 11.4, 9.8, 9.6, 13, 13, 12.2);
        box(s, "metal", 14.2, 9.8, 9.6, 15.8, 13, 12.2);
        box(s, "gold", 13.2, 9.8, 9.4, 14, 13, 12.6);
        box(s, "metal", 8.6, 14.2, 10, 10.4, 15.6, 11.8);
        box(s, "metal", 8.6, 7.2, 10, 10.4, 8.6, 11.8);
        box(s, "gold", 10.4, 12.4, 8.8, 16.4, 13.4, 13);
        box(s, "gold", 10.4, 6.8, 8.8, 16.4, 7.8, 13);
        box(s, "metal", 15.2, 16, 10.2, 16, 19.8, 11.2);
        box(s, "gold", 14.2, 18.8, 10.2, 15.6, 20, 11.6);
        return s;
    }

    static Spec ancientLich() {
        Spec s = new Spec();
        s.faceStyle = "lich";
        s.pal.bone(new Color(0xD1D5DB));
        s.pal.skin(new Color(0x4C1D95), new Color(0x2E1065)).cloth(new Color(0x4C1D95), new Color(0x2E1065)).cloth2(new Color(0x1E1B4B), new Color(0x0F0F2D)).accent(new Color(0x7C3AED)).glow(new Color(0x22D3EE)).gold(new Color(0xFBBF24)).wood(new Color(0x3F2A1D)).metal(new Color(0x64748B)).eye(new Color(0x22D3EE));
        // длинная роба с рваными лентами
        box(s, "cloth", 3, 1.6, 4, 13, 8.4, 12);
        box(s, "cloth2", 2.4, 0.4, 3.6, 13.6, 2.2, 12.4);
        box(s, "cloth", 4.2, 7.6, 4.4, 11.8, 11.4, 11.6);
        box(s, "cloth2", 3.2, 8, 3.8, 12.8, 10.8, 11.2);
        box(s, "gold", 3.2, 1.4, 11.4, 12.8, 2.4, 12.8);
        box(s, "gold", 7.2, 2.4, 11.6, 8.8, 8.6, 12.8);
        box(s, "accent", 7.6, 3, 12.4, 8.4, 7.8, 13.1);
        for (int i = 0; i < 4; i++) {
            double x = 3 + i * 2.6;
            double len = 0.8 + (i % 2) * 0.8;
            box(s, "cloth2", x, len, 4, x + 1.8, 1.6 + len, 11.6);
        }
        // скелетные рёбра и позвоночник поверх робы
        box(s, "bone", 7.3, 5.6, 11.6, 8.7, 12, 12.8);
        for (int i = 0; i < 4; i++) {
            double y = 6.4 + i * 1.5;
            box(s, "bone", 4.4, y, 11.6, 7.2, y + 0.7, 12.7);
            box(s, "bone", 8.8, y, 11.6, 11.6, y + 0.7, 12.7);
        }
        box(s, "bone", 4.4, 11.2, 11.4, 11.6, 12.4, 12.6);
        // высокий воротник и эполеты из костей
        box(s, "cloth2", 3.4, 10.6, 4.2, 8, 15, 6.4);
        box(s, "cloth2", 8, 10.6, 4.2, 12.6, 15, 6.4);
        box(s, "gold", 3.4, 14.4, 4.4, 4.8, 15.2, 6.6);
        box(s, "gold", 11.2, 14.4, 4.4, 12.6, 15.2, 6.6);
        box(s, "bone", 1, 10.6, 4, 4.4, 12.2, 10.8);
        box(s, "bone", 11.6, 10.6, 4, 15, 12.2, 10.8);
        box(s, "cloth2", 1, 10.2, 4, 4.4, 11, 11.2);
        box(s, "cloth2", 11.6, 10.2, 4, 15, 11, 11.2);
        // руки-кости с золотыми браслетами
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
        // череп, золотая корона и челюсть
        boxF(s, "bone", "face", 5, 11, 5.4, 11, 16, 11);
        box(s, "bone", 5.8, 10.2, 7.6, 10.2, 11.2, 11.4);
        box(s, "bone", 6.6, 9.8, 10.6, 9.4, 10.8, 12);
        box(s, "gold", 4.8, 15.6, 5, 11.2, 16.8, 11.2);
        box(s, "gold", 5, 16.8, 5.4, 6.2, 18.6, 8);
        box(s, "gold", 6.8, 16.8, 5.4, 8.2, 20.2, 8);
        box(s, "gold", 8.8, 16.8, 5.4, 10.2, 20.2, 8);
        box(s, "gold", 10.8, 16.8, 5.4, 12, 18.6, 8);
        box(s, "accent", 6.2, 16.8, 8, 7.4, 18.2, 9.2);
        box(s, "glow", 7.5, 18.2, 8, 8.5, 19.4, 9.2);
        box(s, "accent", 9.6, 16.8, 8, 10.8, 18.2, 9.2);
        // филактерия на груди
        box(s, "gold", 7, 7.8, 12.6, 9, 9.6, 13.8);
        box(s, "glow", 7.4, 8.2, 13.4, 8.6, 9.2, 14.2);
        // посох с черепом и пламенем
        box(s, "wood", 14, 0, 9.2, 15.2, 17, 11);
        box(s, "gold", 13.8, 6, 9, 15.4, 7, 11.2);
        box(s, "gold", 13.8, 12.6, 9, 15.4, 13.6, 11.2);
        box(s, "bone", 12.8, 16, 8.8, 16.4, 18.4, 11.8);
        box(s, "glow", 13.8, 14.6, 9.8, 15.4, 16.2, 12.2);
        box(s, "accent", 13, 18.4, 9.4, 14.2, 20.4, 11.2);
        box(s, "accent", 15, 18.4, 9.4, 16.2, 20.4, 11.2);
        box(s, "glow", 14, 19, 9.6, 15.2, 21.4, 11.4);
        box(s, "glow", 13.2, 20.4, 10, 16, 21.6, 11.2);
        // парящие сферы и книга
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
        s.pal.armor(new Color(0x7DD3FC), new Color(0x0369A1)).skin(new Color(0xBAE6FD), new Color(0x0EA5E9)).glow(new Color(0xE0F2FE)).eye(new Color(0xFFFFFF)).cloth(new Color(0x38BDF8), new Color(0x075985));
        // колонны-ноги и ледяные ступни
        box(s, "ice2", 2.8, 0, 4, 7.2, 6.4, 11);
        box(s, "ice2", 8.8, 0, 4, 13.2, 6.4, 11);
        box(s, "ice", 2.4, 0, 10, 7.6, 2.4, 13);
        box(s, "ice", 8.4, 0, 10, 13.6, 2.4, 13);
        box(s, "ice2", 2.4, 4.8, 10.6, 7.6, 7, 12.8);
        box(s, "ice2", 8.4, 4.8, 10.6, 13.6, 7, 12.8);
        box(s, "ice", 3.4, 2, 3.4, 7, 4.4, 4.6);
        box(s, "ice", 9, 2, 3.4, 12.6, 4.4, 4.6);
        // массивный торс из плит льда и ядро
        box(s, "ice", 1.8, 5.8, 3, 14.2, 13.4, 12);
        box(s, "ice2", 1.4, 6.2, 2.6, 14.6, 9.2, 12.4);
        box(s, "ice", 2.4, 9, 3.2, 13.6, 11, 13);
        box(s, "ice2", 3.2, 11, 3.8, 12.8, 14.4, 12);
        box(s, "ice2", 1.8, 9.4, 11.4, 14.2, 13, 13);
        box(s, "ice2", 4.2, 9.8, 12.2, 11.8, 12.8, 13.6);
        box(s, "glow", 5.6, 9.8, 13, 10.4, 12.4, 14.4);
        box(s, "ice", 7, 8.2, 13, 9, 9.8, 14.2);
        box(s, "cloth", 2, 6, 3.6, 14, 7.4, 12.4);
        box(s, "ice2", 6.4, 5.8, 12.2, 9.6, 8.2, 13.6);
        // плечи-ледники и кристаллы
        box(s, "ice", -1.4, 9.6, 2.6, 4.6, 14.6, 12.6);
        box(s, "ice", 11.4, 9.6, 2.6, 17.4, 14.6, 12.6);
        box(s, "ice2", -1.8, 13.6, 2.2, 4.8, 15.6, 13);
        box(s, "ice2", 11.2, 13.6, 2.2, 17.8, 15.6, 13);
        rot(box(s, "ice2", -0.4, 15.2, 3.2, 2.6, 19.4, 6), "z", 24, 1.1, 15.8, 4.6);
        rot(box(s, "ice2", 13.4, 15.2, 3.2, 16.4, 19.4, 6), "z", -24, 14.9, 15.8, 4.6);
        rot(box(s, "glow", 1.4, 16, 5, 3, 18.6, 6.8), "z", 32, 2.2, 16.6, 5.9);
        rot(box(s, "glow", 13, 16, 5, 14.6, 18.6, 6.8), "z", -32, 13.8, 16.6, 5.9);
        box(s, "ice2", 0.6, 14.2, 7, 4.2, 15.8, 10.2);
        box(s, "ice2", 11.8, 14.2, 7, 15.4, 15.8, 10.2);
        // огромные руки и кулаки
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
        // голова с короной из льдин и ледяной бородой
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
        // ледник на спине
        rot(box(s, "ice", 3.2, 11.4, 0.2, 6, 17.4, 2.8), "x", 26, 4.6, 12.2, 1.6);
        rot(box(s, "ice", 10, 11.4, 0.2, 12.8, 17.4, 2.8), "x", 26, 11.4, 12.2, 1.6);
        rot(box(s, "ice2", 6.8, 12.6, -0.8, 9.2, 19.2, 2.2), "x", 32, 8, 13.2, 0.9);
        box(s, "ice2", 4.6, 6.6, 1.8, 11.4, 8.6, 3.4);
        return s;
    }

    static Spec voidDragon() {
        Spec s = new Spec();
        s.faceStyle = "dragon";
        s.pal.skin(new Color(0x4C1D95), new Color(0x1E1B4B)).cloth(new Color(0x6D28D9), new Color(0x2E1065)).accent(new Color(0xA855F7)).glow(new Color(0xF472B6)).horn(new Color(0xC4B5FD)).eye(new Color(0xF472B6)).bone(new Color(0xE9D5FF));
        s.pal.skin2 = new Color(0x2E1065);
        // туловище, грудь и шея
        box(s, "scale", 5, 5.6, 1.6, 11, 10, 11);
        box(s, "scale2", 4.2, 4.6, 7, 11.8, 11, 12);
        box(s, "scale", 5.6, 9.4, 4, 10.4, 11.2, 10);
        box(s, "scale2", 5.2, 4.2, 2, 10.8, 6.4, 10);
        box(s, "scale", 5.8, 9.6, 9, 10.2, 13.2, 12.2);
        box(s, "scale2", 6.2, 11.8, 10, 9.8, 14.6, 13.2);
        box(s, "scale", 5.6, 12.6, 10.6, 10.4, 16.2, 14.6);
        // голова, пасть, зубы, глаза
        boxF(s, "scale", "face", 4.8, 13.4, 12.6, 10.8, 17, 16.2);
        box(s, "scale2", 5.4, 14.6, 16, 10.2, 16.4, 18.2);
        box(s, "scale2", 5.8, 12.4, 13.4, 9.8, 14.4, 17.6);
        box(s, "cloth2", 6.8, 12.8, 17.2, 8.8, 13.8, 18.4);
        box(s, "bone", 5.6, 13, 17, 6.4, 14.6, 18);
        box(s, "bone", 9.2, 13, 17, 10, 14.6, 18);
        box(s, "bone", 7, 12.2, 17.2, 7.8, 13.2, 18);
        box(s, "bone", 8.2, 12.2, 17.2, 9, 13.2, 18);
        // надбровные пластины и рога
        box(s, "scale2", 4.6, 16.4, 12.4, 7, 17.8, 15.8);
        box(s, "scale2", 8.6, 16.4, 12.4, 11, 17.8, 15.8);
        box(s, "horn", 5.6, 17, 13, 7, 19.6, 15);
        rot(box(s, "horn", 4.6, 19, 12.8, 6.2, 21.4, 14.8), "x", -22, 5.4, 20.2, 13.8);
        rot(box(s, "horn", 3.8, 21, 12.2, 5.2, 22.8, 14), "x", -38, 4.5, 21.9, 13.1);
        box(s, "horn", 9, 17, 13, 10.4, 19.6, 15);
        rot(box(s, "horn", 9.8, 19, 12.8, 11.4, 21.4, 14.8), "x", -22, 10.6, 20.2, 13.8);
        rot(box(s, "horn", 10.8, 21, 12.2, 12.2, 22.8, 14), "x", -38, 11.5, 21.9, 13.1);
        // спинные и шейные шипы
        for (int i = 0; i < 5; i++) {
            double z = 9 + i * 1.3;
            double y = 14.4 + i * 0.5;
            Cube sp = box(s, "horn", 7.6, y, z, 8.4, y + 2.2, z + 1);
            rot(sp, "x", -20, 8, y, z + 0.5);
        }
        box(s, "glow", 6.4, 9.8, 11.8, 9.6, 12.8, 12.8);
        box(s, "scale2", 6, 9.4, 12.2, 10, 10, 13.2);
        box(s, "scale2", 6, 12.8, 12.2, 10, 13.4, 13.2);
        // крылья: кости + перепонки из сегментов
        box(s, "scale2", 1, 10.8, 6.2, 5.4, 12.6, 8.2);
        box(s, "scale2", 10.6, 10.8, 6.2, 15, 12.6, 8.2);
        rot(box(s, "scale2", -3.4, 11.6, 6.4, 1.4, 13, 8), "z", 24, 1, 12, 7.2);
        rot(box(s, "scale2", 14.6, 11.6, 6.4, 19.4, 13, 8), "z", -24, 15, 12, 7.2);
        rot(box(s, "scale2", -6.8, 12.4, 6.6, -2.6, 13.6, 8), "z", 36, -3, 12.8, 7.3);
        rot(box(s, "scale2", 18.6, 12.4, 6.6, 22.8, 13.6, 8), "z", -36, 19, 12.8, 7.3);
        box(s, "membrane", -3.2, 7.4, 6.2, 4.8, 11.8, 7.2);
        box(s, "membrane", 11.2, 7.4, 6.2, 19.2, 11.8, 7.2);
        box(s, "membrane", -6.6, 9, 6.4, -2.4, 12.4, 7.2);
        box(s, "membrane", 18.4, 9, 6.4, 22.6, 12.4, 7.2);
        rot(box(s, "membrane", -2.8, 5.6, 6, 1.8, 8, 6.8), "z", 20, 2, 8, 6.4);
        rot(box(s, "membrane", 14.2, 5.6, 6, 18.8, 8, 6.8), "z", -20, 14, 8, 6.4);
        rot(box(s, "membrane", -6.4, 6.8, 6.1, -3.4, 10.6, 6.9), "z", 34, -3, 10.2, 6.5);
        rot(box(s, "membrane", 19.4, 6.8, 6.1, 22.4, 10.6, 6.9), "z", -34, 19, 10.2, 6.5);
        box(s, "accent", -2, 10.6, 5.8, 3.2, 11.8, 6.6);
        box(s, "accent", 12.8, 10.6, 5.8, 18, 11.8, 6.6);
        // четыре лапы с когтями
        for (int side = 0; side < 2; side++) {
            double x1 = side == 0 ? 4.6 : 9.2;
            double x2 = x1 + 2.2;
            box(s, "scale2", x1, 2.6, 8.4, x2, 6, 10.6);
            box(s, "scale", x1, 0.4, 9, x2, 2.8, 12);
            box(s, "bone", x1 + 0.1, 0, 11.6, x1 + 0.8, 1, 13.4);
            box(s, "bone", x2 - 0.8, 0, 11.6, x2 - 0.1, 1, 13.4);
            double bx1 = side == 0 ? 4.8 : 9.2;
            box(s, "scale2", bx1, 3, 3.8, bx1 + 2.2, 6.4, 6);
            box(s, "scale", bx1, 0.4, 3.8, bx1 + 2.2, 3.2, 6.6);
            box(s, "bone", bx1 + 0.1, 0, 6, bx1 + 0.8, 1, 7.6);
            box(s, "bone", bx1 + 1.4, 0, 6, bx1 + 2.1, 1, 7.6);
        }
        // длинный хвост из сегментов с шипами
        Cube tail1 = box(s, "scale2", 6.4, 5.4, -0.2, 9.6, 8, 2.4);
        rot(tail1, "x", -24, 8, 6.8, 1.8);
        Cube tail2 = box(s, "scale", 6.8, 5.2, -2.8, 9.2, 7.4, 0.2);
        rot(tail2, "x", -34, 8, 6.3, -0.2);
        Cube tail3 = box(s, "scale2", 7.1, 5.4, -5, 8.9, 7.2, -2.4);
        rot(tail3, "x", -44, 8, 6.2, -2.6);
        Cube tail4 = box(s, "scale", 7.4, 6.2, -7, 8.6, 7.6, -4.6);
        rot(tail4, "x", -54, 8, 6.4, -4.8);
        Cube tailFin = box(s, "membrane", 6.8, 6.8, -9.4, 9.2, 8.2, -6.8);
        rot(tailFin, "x", -64, 8, 6.8, -7);
        box(s, "horn", 7.7, 7.4, 0, 8.3, 9.2, 1);
        rot(box(s, "horn", 7.7, 7.8, -2.6, 8.3, 9.6, -1.6), "x", -30, 8, 8, -2.1);
        rot(box(s, "horn", 7.7, 8.2, -5, 8.3, 9.8, -4), "x", -40, 8, 8, -4.5);
        // парящие кристаллы бездны вокруг
        box(s, "glow", 0, 14.4, 9.4, 1.4, 15.8, 10.8);
        box(s, "accent", 0.6, 13.6, 9.8, 0.8, 14.4, 10.4);
        box(s, "glow", 14.6, 14.4, 9.4, 16, 15.8, 10.8);
        box(s, "accent", 15.2, 13.6, 9.8, 15.4, 14.4, 10.4);
        box(s, "glow", 7.2, 18, 8.2, 8.8, 19.6, 9.8);
        return s;
    }
}
