package fun.arbuzikland.fishing.util;

import fun.arbuzikland.fishing.model.Rarity;
import org.bukkit.NamespacedKey;

/**
 * Имена ресурсов мода arbuzik-client (assets/arbuzik/...): модели предметов и стили подсказок.
 * Рисует их tools/gen_art.py.
 */
public final class Art {

    public static final String NS = "arbuzik";

    private Art() {}

    public static NamespacedKey fish(String id) {
        return new NamespacedKey(NS, "fishing/fish/" + id);
    }

    public static NamespacedKey gear(String key) {
        return new NamespacedKey(NS, "fishing/gear/" + key);
    }

    public static NamespacedKey ui(String name) {
        return new NamespacedKey(NS, "fishing/ui/" + name);
    }

    public static NamespacedKey tooltip(Rarity r) {
        return new NamespacedKey(NS, "fishing_" + r.key());
    }

    public static NamespacedKey tooltip() {
        return new NamespacedKey(NS, "fishing");
    }
}
