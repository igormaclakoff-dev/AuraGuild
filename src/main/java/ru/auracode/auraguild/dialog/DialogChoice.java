package ru.auracode.auraguild.dialog;

public final class DialogChoice {
    private final String label;
    private final Runnable action;

    public DialogChoice(String label, Runnable action) {
        this.label = label == null ? "" : label;
        this.action = action;
    }

    public String label() {
        return this.label;
    }

    public void run() {
        if (this.action != null) {
            this.action.run();
        }
    }
}
