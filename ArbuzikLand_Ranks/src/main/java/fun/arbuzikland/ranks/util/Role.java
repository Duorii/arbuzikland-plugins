package fun.arbuzikland.ranks.util;

import net.kyori.adventure.text.format.TextColor;

/**
 * Роль из config.yml (персонал и медиа): Админ, Модер, Хелпер, Ютуб, Тик-Ток, Твич.
 * Это постоянная группа LuckPerms с именем {@code id}. Роль не связана с донатом:
 * значок роли идёт перед значком ранга. {@code priority} — порядок в config.yml (0 — главная).
 */
public record Role(String id, String name, String glyph, TextColor color, int weight, String kind, int priority,
                   java.util.List<String> perms) {

    public String group() {
        return id;
    }

    public String hex() {
        return color.asHexString();
    }

    public boolean staff() {
        return "staff".equals(kind);
    }
}
