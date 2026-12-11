package fun.arbuzikland.fishing.rod;

import fun.arbuzikland.fishing.model.Water;
import org.bukkit.Material;

import java.util.Locale;

/**
 * Снасти: поплавки, лески, крючки и приманки. Приманки расходуются по одной за пойманную рыбу,
 * остальное стоит на удочке, пока не снимешь.
 *
 * Бонусы (доли, 0.10 = +10 %): bite — быстрее клюёт, luck — чаще редкая рыба, size — крупнее рыба,
 * zone — шире зелёная зона в подсечке, hold — рыба медленнее срывается.
 */
public enum Gear {
    // поплавки — скорость поклёвки
    FLOAT_CORK(Slot.FLOAT, "Пробковый поплавок", Material.OAK_BUTTON, 0.10, 0, 0, 0, 0, null, false,
            "Простой и честный."),
    FLOAT_MELON(Slot.FLOAT, "Арбузный поплавок", Material.MELON_SLICE, 0.20, 0.03, 0, 0, 0, null, false,
            "Рыба плывёт посмотреть, что это за ягода."),
    FLOAT_GLOW(Slot.FLOAT, "Светящийся поплавок", Material.GLOW_BERRIES, 0.28, 0, 0, 0, 0, null, true,
            "Ночью клюёт ещё быстрее."),

    // лески — рыба медленнее срывается
    LINE_THREAD(Slot.LINE, "Нитяная леска", Material.STRING, 0, 0, 0, 0, 0.10, null, false,
            "Бабушкины нитки. Держат!"),
    LINE_SILK(Slot.LINE, "Шёлковая леска", Material.WHITE_WOOL, 0, 0, 0, 0, 0.22, null, false,
            "Тонкая, но прочная."),
    LINE_SPIDER(Slot.LINE, "Паутинная леска", Material.COBWEB, 0, 0, 0, 0.05, 0.32, null, false,
            "Сплетена пауками из шахты. Им заплатили."),
    LINE_NETHERITE(Slot.LINE, "Незеритовая леска", Material.IRON_CHAIN, 0, 0, 0.03, 0.05, 0.45, null, false,
            "Порвать её не сможет даже Король Тины."),

    // крючки — шире зона подсечки, удача
    HOOK_COPPER(Slot.HOOK, "Медный крючок", Material.COPPER_INGOT, 0, 0, 0, 0.10, 0, null, false,
            "Для первых трофеев."),
    HOOK_IRON(Slot.HOOK, "Железный крючок", Material.IRON_NUGGET, 0, 0, 0.03, 0.18, 0, null, false,
            "Надёжный, острый."),
    HOOK_GOLD(Slot.HOOK, "Золотой крючок", Material.GOLD_NUGGET, 0, 0.06, 0, 0.14, 0, null, false,
            "Рыбы любят блестящее."),
    HOOK_DIAMOND(Slot.HOOK, "Алмазный крючок", Material.DIAMOND, 0, 0.05, 0.04, 0.26, 0, null, false,
            "Подсечка с первого раза."),

    // приманки — расходуются
    BAIT_WORM(Slot.BAIT, "Червяк", Material.BROWN_DYE, 0.15, 0, 0, 0, 0, null, false,
            "Иногда находится, когда копаешь траву."),
    BAIT_BREAD(Slot.BAIT, "Хлебный мякиш", Material.BREAD, 0.10, 0, 0.04, 0, 0, null, false,
            "Карась одобряет."),
    BAIT_GRASSHOPPER(Slot.BAIT, "Кузнечик", Material.WHEAT_SEEDS, 0.05, 0.06, 0, 0, 0, null, false,
            "Прыгает прямо рыбе в рот."),
    BAIT_FIREFLY(Slot.BAIT, "Светлячок", Material.GLOWSTONE_DUST, 0.05, 0.05, 0, 0, 0, null, true,
            "Ночью удача вдвое больше."),
    BAIT_MELON(Slot.BAIT, "Арбузная долька", Material.MELON_SLICE, 0.08, 0.08, 0.05, 0, 0, null, false,
            "Фирменная приманка сервера."),
    BAIT_SHRIMP(Slot.BAIT, "Креветка", Material.PINK_DYE, 0.05, 0.06, 0, 0, 0, Water.OCEAN, false,
            "В морях удача втрое больше."),
    BAIT_MAGIC(Slot.BAIT, "Волшебная наживка", Material.AMETHYST_SHARD, 0.10, 0.18, 0.05, 0, 0, null, false,
            "Сияет. Рыба не может устоять.");

    private final Slot slot;
    private final String title;
    private final Material fallback;
    private final double bite;
    private final double luck;
    private final double size;
    private final double zone;
    private final double hold;
    private final Water sea;
    private final boolean night;
    private final String description;

    Gear(Slot slot, String title, Material fallback, double bite, double luck, double size, double zone, double hold,
         Water sea, boolean night, String description) {
        this.slot = slot;
        this.title = title;
        this.fallback = fallback;
        this.bite = bite;
        this.luck = luck;
        this.size = size;
        this.zone = zone;
        this.hold = hold;
        this.sea = sea;
        this.night = night;
        this.description = description;
    }

    public Slot slot() { return slot; }
    public String title() { return title; }
    public Material fallback() { return fallback; }
    public double bite() { return bite; }
    public double luck() { return luck; }
    public double size() { return size; }
    public double zone() { return zone; }
    public double hold() { return hold; }
    /** Морская приманка: бонус удачи ×3 в океанах (OCEAN означает «любое море»). */
    public Water sea() { return sea; }
    /** Ночная снасть: бонус удвоен ночью. */
    public boolean night() { return night; }
    public String description() { return description; }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Gear parse(String s) {
        if (s == null) {
            return null;
        }
        for (Gear g : values()) {
            if (g.name().equalsIgnoreCase(s)) {
                return g;
            }
        }
        return null;
    }

    public static boolean isSea(Water w) {
        return w == Water.OCEAN || w == Water.WARM || w == Water.COLD || w == Water.DEEP;
    }
}
