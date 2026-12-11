package fun.arbuzikland.fishing.model;

import org.bukkit.Material;

import java.util.Set;

/**
 * Вид рыбы из fish.yml.
 *
 * @param id       ключ (латиницей), он же имя текстуры: arbuzik:fishing/fish/&lt;id&gt;
 * @param fallback обычный предмет для игроков без мода
 * @param when     когда клюёт: ANY, DAY, NIGHT, RAIN
 */
public record FishType(
        String id,
        String name,
        Rarity rarity,
        Set<Water> waters,
        double minLength,
        double maxLength,
        double minWeight,
        double maxWeight,
        long basePrice,
        Material fallback,
        When when,
        String description
) {

    public enum When {
        ANY(""), DAY("клюёт днём"), NIGHT("клюёт ночью"), RAIN("клюёт в дождь");

        private final String hint;

        When(String hint) {
            this.hint = hint;
        }

        public String hint() { return hint; }
    }

    /** Вес по длине: чем длиннее, тем тяжелее (кубическая зависимость, как у живой рыбы) + немного случайности. */
    public double weightFor(double length, double noise) {
        double t = (length - minLength) / Math.max(1e-6, maxLength - minLength);
        t = Math.max(0, Math.min(1, t));
        double w = minWeight + (maxWeight - minWeight) * (0.15 * t + 0.85 * t * t * t);
        w *= 1 + noise;
        return Math.max(minWeight * 0.9, w);
    }

    /** Насколько крупная особь, 0..1 (по весу). */
    public double sizeFraction(double weight) {
        return Math.max(0, Math.min(1, (weight - minWeight) / Math.max(1e-6, maxWeight - minWeight)));
    }
}
