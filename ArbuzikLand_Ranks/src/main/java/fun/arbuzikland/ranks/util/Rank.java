package fun.arbuzikland.ranks.util;

import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * Ранг из config.yml. {@code id} — имя группы LuckPerms; у ранга по умолчанию это группа {@code default}.
 * {@code index} — место в лестнице (0 — Крестьянин), чем больше, тем главнее.
 */
public record Rank(
        String id,
        String name,
        String glyph,
        TextColor color,
        int price,
        int weight,
        int homes,
        List<String> perms,
        List<String> perks,
        boolean isDefault,
        int index
) {
    public Rank withIndex(int i) {
        return new Rank(id, name, glyph, color, price, weight, homes, perms, perks, isDefault, i);
    }

    /** Группа LuckPerms. */
    public String group() {
        return isDefault ? "default" : id;
    }

    public boolean forSale() {
        return !isDefault && price > 0;
    }

    public String hex() {
        return color.asHexString();
    }
}
