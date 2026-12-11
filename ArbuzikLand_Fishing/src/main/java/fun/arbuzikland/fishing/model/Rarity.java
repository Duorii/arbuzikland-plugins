package fun.arbuzikland.fishing.model;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.boss.BarColor;

/**
 * Пять редкостей рыбы. Вес — относительный шанс (до бонусов удачи), {@code luckFactor} — насколько
 * сильно удача поднимает шанс этой редкости (у обычной он отрицательный: удача «отнимает» шанс у мелочи).
 * Боевые параметры: скорость рыбы в мини-игре и то, насколько быстро она уходит.
 */
public enum Rarity {
    COMMON("Обычная", "обычную", TextColor.color(0xD8D0E4), 600, -0.6, 10, 0.012, 0.55, BarColor.WHITE),
    UNCOMMON("Необычная", "необычную", TextColor.color(0x5FD08A), 250, 0.5, 22, 0.016, 0.70, BarColor.GREEN),
    RARE("Редкая", "редкую", TextColor.color(0x5AB4FF), 100, 1.0, 45, 0.021, 0.85, BarColor.BLUE),
    EPIC("Эпическая", "эпическую", TextColor.color(0xC08CFF), 40, 1.6, 100, 0.027, 1.00, BarColor.PURPLE),
    LEGENDARY("Легендарная", "легендарную", TextColor.color(0xFFC46B), 10, 2.4, 260, 0.034, 1.15, BarColor.YELLOW);

    private final String title;
    private final String accusative;
    private final TextColor color;
    private final double weight;
    private final double luckFactor;
    private final int xp;
    private final double fishSpeed;
    private final double escape;
    private final BarColor bar;

    Rarity(String title, String accusative, TextColor color, double weight, double luckFactor, int xp,
           double fishSpeed, double escape, BarColor bar) {
        this.title = title;
        this.accusative = accusative;
        this.color = color;
        this.weight = weight;
        this.luckFactor = luckFactor;
        this.xp = xp;
        this.fishSpeed = fishSpeed;
        this.escape = escape;
        this.bar = bar;
    }

    public String title() { return title; }
    /** «поймал легендарную рыбу» */
    public String accusative() { return accusative; }
    public TextColor color() { return color; }
    public double weight() { return weight; }
    public double luckFactor() { return luckFactor; }
    public int xp() { return xp; }
    /** Скорость рыбы на шкале (доля шкалы за тик, максимум). */
    public double fishSpeed() { return fishSpeed; }
    /** Множитель того, как быстро падает прогресс, если рыба вне зоны. */
    public double escape() { return escape; }
    public BarColor bar() { return bar; }
    /** Звёздочки: ★ ★★ … */
    public String stars() { return "★".repeat(ordinal() + 1); }
    public String key() { return name().toLowerCase(); }

    public static Rarity parse(String s) {
        for (Rarity r : values()) {
            if (r.name().equalsIgnoreCase(s)) {
                return r;
            }
        }
        return null;
    }
}
