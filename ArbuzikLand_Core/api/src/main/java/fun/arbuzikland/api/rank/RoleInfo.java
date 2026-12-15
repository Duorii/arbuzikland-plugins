package fun.arbuzikland.api.rank;

/**
 * Роль игрока — отдельно от донат-ранга: персонал сервера или медиа.
 *
 * @param id    admin, moder, helper, youtube, tiktok, twitch
 * @param name  название для игроков
 * @param glyph имя значка в шрифте мода
 * @param color цвет, {@code #RRGGBB}
 * @param kind  вид роли
 */
public record RoleInfo(String id, String name, String glyph, String color, Kind kind) {

    public enum Kind {
        /** Администрация, модераторы, помощники. */
        STAFF,
        /** Ютуберы, тиктокеры, стримеры. */
        MEDIA
    }

    public boolean isStaff() {
        return kind == Kind.STAFF;
    }
}
