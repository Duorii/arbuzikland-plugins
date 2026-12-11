package fun.arbuzikland.fishing.rod;

import java.util.Locale;

/**
 * Рыбацкие зачарования. Книги с ними не купить — они лежат только в сундуках данжей.
 * Накладываются в меню удочки (Shift + ЛКМ): кликнуть книгой из инвентаря.
 */
public enum FishEnchant {
    DEEP_CALL("Глубинный зов", 3, "Чаще клюёт редкая рыба", "+6 % удачи за уровень"),
    HEAVY_CATCH("Тяжёлый улов", 3, "Рыба крупнее и тяжелее", "+5 % к размеру за уровень"),
    STEEL_GRIP("Стальная хватка", 3, "Рыба медленнее срывается", "+10 % хватки за уровень"),
    KEEN_FLOAT("Чуткий поплавок", 3, "Клюёт быстрее", "+8 % к скорости клёва за уровень"),
    DOUBLE_BITE("Двойной клёв", 2, "Иногда на крючке сразу две рыбы", "5 % шанс за уровень"),
    MELON_LUCK("Арбузное везение", 2, "Иногда вместе с рыбой — сундучок", "+4 % шанс клада за уровень"),
    CALM_WATER("Тихая вода", 1, "Зелёная зона падает медленнее", "-30 % к падению зоны");

    private final String title;
    private final int maxLevel;
    private final String summary;
    private final String perLevel;

    FishEnchant(String title, int maxLevel, String summary, String perLevel) {
        this.title = title;
        this.maxLevel = maxLevel;
        this.summary = summary;
        this.perLevel = perLevel;
    }

    public String title() { return title; }
    public int maxLevel() { return maxLevel; }
    public String summary() { return summary; }
    public String perLevel() { return perLevel; }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String titled(int level) {
        return maxLevel == 1 ? title : title + " " + roman(level);
    }

    public static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> Integer.toString(n);
        };
    }

    public static FishEnchant parse(String s) {
        if (s == null) {
            return null;
        }
        for (FishEnchant e : values()) {
            if (e.name().equalsIgnoreCase(s)) {
                return e;
            }
        }
        return null;
    }
}
