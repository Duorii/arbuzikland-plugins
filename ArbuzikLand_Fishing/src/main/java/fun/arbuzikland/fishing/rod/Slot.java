package fun.arbuzikland.fishing.rod;

/** Гнёзда удочки. */
public enum Slot {
    FLOAT("Поплавок", "поплавок"),
    LINE("Леска", "леску"),
    HOOK("Крючок", "крючок"),
    BAIT("Приманка", "приманку");

    private final String title;
    private final String accusative;

    Slot(String title, String accusative) {
        this.title = title;
        this.accusative = accusative;
    }

    public String title() { return title; }
    public String accusative() { return accusative; }
    public String key() { return name().toLowerCase(); }
}
