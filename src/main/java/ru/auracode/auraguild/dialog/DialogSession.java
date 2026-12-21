package ru.auracode.auraguild.dialog;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import ru.auracode.auraguild.AuraGuild;

import java.util.ArrayList;
import java.util.List;

public class DialogSession {
    private static final int[] SET_LINE = {1, 2, 3, 8, 9};

    public static final class Screen {
        final DialogPage page;
        final List<List<DialogFont.Cell>> lines;
        final List<DialogChoice> choices;

        Screen(DialogPage page, List<List<DialogFont.Cell>> lines, List<DialogChoice> choices) {
            this.page = page;
            this.lines = lines;
            this.choices = choices;
        }
    }

    private final AuraGuild plugin;
    private final DialogService service;
    private final Player player;
    private final Location anchor;
    private final List<Screen> screens = new ArrayList<>();
    private int screenIndex;
    private int shown;
    private int total;
    private int tick;
    private boolean closed;

    public DialogSession(AuraGuild plugin, DialogService service, Player player, Location anchor, List<DialogPage> pages) {
        this.plugin = plugin;
        this.service = service;
        this.player = player;
        this.anchor = anchor == null ? player.getLocation().clone() : anchor.clone();
        for (DialogPage page : pages) {
            this.buildScreens(page);
        }
        if (this.screens.isEmpty()) {
            this.screens.add(new Screen(new DialogPage("Мастер гильдии", "#FBBF24", 0, "", new ArrayList<>()),
                    new ArrayList<>(), new ArrayList<>()));
        }
    }

    private void buildScreens(DialogPage page) {
        List<List<DialogFont.Cell>> lines = DialogFont.parseLines(page.text, DialogFont.DEFAULT_COLOR, DialogFont.TEXT_W);
        int choiceRows = Math.min(4, page.choices.size());
        int maxLines = Math.max(1, 6 - choiceRows);
        List<List<DialogFont.Cell>> chunk = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            chunk.add(lines.get(i));
            boolean last = i == lines.size() - 1;
            if (chunk.size() >= maxLines || last) {
                boolean isLastChunk = last;
                List<DialogFont.Cell> fitted = new ArrayList<>();
                List<List<DialogFont.Cell>> view = new ArrayList<>();
                for (List<DialogFont.Cell> l : chunk) {
                    view.add(fitted(l));
                }
                this.screens.add(new Screen(page, view, isLastChunk ? page.choices : new ArrayList<>()));
                chunk = new ArrayList<>();
            }
        }
        if (chunk.isEmpty() && page.choices.isEmpty() && lines.isEmpty()) {
            this.screens.add(new Screen(page, lines, page.choices));
        }
    }

    private static List<DialogFont.Cell> fitted(List<DialogFont.Cell> line) {
        return DialogFont.fitCells(line, DialogFont.TEXT_W);
    }

    public Player getPlayer() {
        return this.player;
    }

    public Location getAnchor() {
        return this.anchor;
    }

    public boolean inRange() {
        if (this.player.getWorld() != this.anchor.getWorld()) {
            return false;
        }
        double max = Math.max(4.0, this.plugin.getConfig().getDouble("dialog.max-distance", 10.0));
        return this.player.getLocation().distanceSquared(this.anchor) <= max * max;
    }

    public Screen cur() {
        return this.screens.get(Math.max(0, Math.min(this.screens.size() - 1, this.screenIndex)));
    }

    public boolean typing() {
        return this.shown < this.total;
    }

    public boolean choosing() {
        return !this.typing() && !this.cur().choices.isEmpty();
    }

    public void start() {
        this.screenIndex = 0;
        this.startScreen();
    }

    private void startScreen() {
        Screen s = this.cur();
        int n = 0;
        for (List<DialogFont.Cell> line : s.lines) {
            n += line.size();
        }
        this.total = n;
        this.shown = 0;
        this.tick = 0;
        this.renderAndSend();
    }

    public void tick() {
        if (this.closed) {
            return;
        }
        this.tick++;
        if (this.shown < this.total) {
            this.shown = Math.min(this.total, this.shown + 2);
            this.renderAndSend();
        } else if (this.tick % 4 == 0) {
            this.renderAndSend();
        }
    }

    public void advance() {
        if (this.closed) {
            return;
        }
        if (this.shown < this.total) {
            this.shown = this.total;
            this.renderAndSend();
            return;
        }
        if (this.screenIndex + 1 < this.screens.size()) {
            this.screenIndex++;
            this.startScreen();
            return;
        }
        if (this.cur().choices.isEmpty()) {
            this.service.close(this.player);
        }
    }

    public void choose(int idx) {
        if (this.closed) {
            return;
        }
        Screen s = this.cur();
        if (this.shown < this.total) {
            this.shown = this.total;
            this.renderAndSend();
            return;
        }
        if (s.choices.isEmpty() || idx < 0 || idx >= s.choices.size()) {
            return;
        }
        DialogChoice choice = s.choices.get(idx);
        choice.run();
    }

    public void close() {
        this.closed = true;
        this.service.remove(this.player);
        if (this.player.isOnline()) {
            this.player.sendActionBar(Component.empty());
        }
    }

    private void renderAndSend() {
        if (this.closed || !this.player.isOnline()) {
            return;
        }
        Screen s = this.cur();
        DialogOut out = new DialogOut();
        out.add(String.valueOf((char) 62784), "#FFFFFF");
        out.cursor = 181;
        out.move(180);
        out.add(String.valueOf((char) 62787), "#FFFFFF");
        out.cursor = 361;
        out.move(12);
        int port = Math.max(0, Math.min(31, s.page.portrait));
        out.add(String.valueOf((char) (62816 + port)), "#FFFFFF");
        out.cursor += 33;
        out.move(DialogFont.TEXT_X);

        List<DialogFont.Cell> nameCells = DialogFont.fitText(s.page.name, s.page.color, 150);
        out.cells(nameCells, nameCells.size(), 0);

        int remaining = this.shown;
        int caretRow = 0;
        int caretX = DialogFont.TEXT_X;
        boolean caretSet = false;
        for (int i = 0; i < s.lines.size() && i < SET_LINE.length; i++) {
            List<DialogFont.Cell> line = s.lines.get(i);
            int count = Math.max(0, Math.min(remaining, line.size()));
            if (count > 0) {
                out.move(DialogFont.TEXT_X);
                out.cells(line, count, SET_LINE[i]);
                if (!caretSet && count < line.size()) {
                    caretRow = i;
                    caretX = DialogFont.TEXT_X + DialogFont.widthOf(line, count);
                    caretSet = true;
                }
            }
            remaining -= count;
            if (remaining <= 0) {
                if (!caretSet) {
                    caretRow = i;
                    caretX = count > 0 ? DialogFont.TEXT_X + DialogFont.widthOf(line, count) : DialogFont.TEXT_X;
                }
                break;
            }
        }

        String hint = this.plugin.getConfig().getString("dialog.hint", "Shift / F — далее");
        if (this.shown < this.total) {
            if ((this.tick / 4) % 2 == 0) {
                out.move(caretX + 1);
                out.text(String.valueOf((char) 9615), SET_LINE[Math.min(caretRow, SET_LINE.length - 1)], "#F2D27A");
            }
        } else if (!s.choices.isEmpty()) {
            int startRow = Math.min(s.lines.size(), Math.max(0, 6 - s.choices.size()));
            int indent = DialogFont.answersIndent();
            for (int ci = 0; ci < s.choices.size() && startRow + ci < 6; ci++) {
                int row = startRow + ci;
                int lift = SET_LINE[row];
                out.move(DialogFont.TEXT_X);
                out.text("[" + (ci + 1) + "]", lift, "#F2D27A");
                List<DialogFont.Cell> label = DialogFont.fitText(s.choices.get(ci).label(), "#FFFFFF", DialogFont.TEXT_W - indent);
                out.move(DialogFont.TEXT_X + indent);
                out.cells(label, label.size(), lift);
            }
            if (hint != null && !hint.isBlank()) {
                int x = Math.max(0, 350 - DialogFont.width(hint));
                out.move(x);
                out.text(hint, 0, "#8C84B0");
            }
        } else {
            if (hint != null && !hint.isBlank()) {
                int x = Math.max(0, 340 - DialogFont.width(hint));
                out.move(x);
                out.text(hint, 4, "#8C84B0");
            }
            if ((this.tick / 10) % 2 == 0) {
                out.move(344);
                out.add(String.valueOf((char) 62785), "#FFFFFF");
                out.cursor += 8;
            }
        }
        this.player.sendActionBar(out.build());
    }
}
