package fun.arbuzikland.fishing.skill;

import org.bukkit.Material;

import java.util.Locale;

/** Навыки рыбака. Очко навыка даётся за каждый уровень рыбалки. */
public enum Skill {
    LUCK("Удача", Material.RABBIT_FOOT, 0.025, "+2,5 % удачи за уровень", "Чаще клюёт редкая рыба"),
    PATIENCE("Терпение", Material.CLOCK, 0.04, "+4 % к скорости клёва за уровень", "Рыба клюёт быстрее"),
    STRENGTH("Сила", Material.IRON_INGOT, 0.05, "+5 % хватки за уровень", "Рыба медленнее срывается в подсечке"),
    GIANT("Великан", Material.ANVIL, 0.02, "+2 % к размеру за уровень", "Рыба крупнее и тяжелее"),
    TRADER("Торговец", Material.EMERALD, 0.03, "+3 % к цене улова за уровень", "Скупщик платит больше");

    public static final int MAX = 10;

    private final String title;
    private final Material fallback;
    private final double perLevel;
    private final String perLevelText;
    private final String summary;

    Skill(String title, Material fallback, double perLevel, String perLevelText, String summary) {
        this.title = title;
        this.fallback = fallback;
        this.perLevel = perLevel;
        this.perLevelText = perLevelText;
        this.summary = summary;
    }

    public String title() { return title; }
    public Material fallback() { return fallback; }
    public double perLevel() { return perLevel; }
    public String perLevelText() { return perLevelText; }
    public String summary() { return summary; }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Skill parse(String s) {
        for (Skill k : values()) {
            if (k.name().equalsIgnoreCase(s)) {
                return k;
            }
        }
        return null;
    }
}
