package ru.auracode.auraguild.dialog;

import java.util.ArrayList;
import java.util.List;

public final class DialogPage {
    public final String name;
    public final String color;
    public final int portrait;
    public final String text;
    public final List<DialogChoice> choices;

    public DialogPage(String name, String color, int portrait, String text, List<DialogChoice> choices) {
        this.name = name == null || name.isBlank() ? "Мастер гильдии" : name;
        this.color = color == null || color.isBlank() ? "#FBBF24" : color;
        this.portrait = portrait;
        this.text = text == null ? "" : text;
        this.choices = choices == null ? new ArrayList<>() : choices;
    }
}
