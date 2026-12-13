package fun.arbuzikland.fishing.util;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** Ключи PDC: на рыбе, снастях, книгах и удочке. */
public final class Keys {

    public static NamespacedKey FISH;
    public static NamespacedKey LENGTH;
    public static NamespacedKey WEIGHT;
    public static NamespacedKey PRICE;
    public static NamespacedKey CATCHER;
    public static NamespacedKey CAUGHT_AT;
    public static NamespacedKey WATER;
    public static NamespacedKey TROPHY;

    public static NamespacedKey GEAR;
    public static NamespacedKey BOOK;
    public static NamespacedKey BOOK_LEVEL;
    public static NamespacedKey TREASURE;

    public static NamespacedKey ROD_FLOAT;
    public static NamespacedKey ROD_LINE;
    public static NamespacedKey ROD_HOOK;
    public static NamespacedKey ROD_BAIT;
    public static NamespacedKey ROD_BAIT_COUNT;
    public static NamespacedKey ROD_ENCHANTS;

    private Keys() {}

    public static void init(Plugin p) {
        FISH = new NamespacedKey(p, "fish");
        LENGTH = new NamespacedKey(p, "length");
        WEIGHT = new NamespacedKey(p, "weight");
        PRICE = new NamespacedKey(p, "price");
        CATCHER = new NamespacedKey(p, "catcher");
        CAUGHT_AT = new NamespacedKey(p, "caught_at");
        WATER = new NamespacedKey(p, "water");
        TROPHY = new NamespacedKey(p, "trophy");
        GEAR = new NamespacedKey(p, "gear");
        BOOK = new NamespacedKey(p, "book");
        BOOK_LEVEL = new NamespacedKey(p, "book_level");
        TREASURE = new NamespacedKey(p, "treasure");
        ROD_FLOAT = new NamespacedKey(p, "rod_float");
        ROD_LINE = new NamespacedKey(p, "rod_line");
        ROD_HOOK = new NamespacedKey(p, "rod_hook");
        ROD_BAIT = new NamespacedKey(p, "rod_bait");
        ROD_BAIT_COUNT = new NamespacedKey(p, "rod_bait_count");
        ROD_ENCHANTS = new NamespacedKey(p, "rod_enchants");
    }
}
