package fun.arbuzikland.api.rank;

/**
 * Ранг игрока так, как его видят другие плагины.
 *
 * @param id        id ранга из конфига ArbuzikLand_Ranks (он же группа LuckPerms; у ранга по умолчанию — свой id, группа {@code default})
 * @param name      название для игроков: «Крестьянин», «Воин»…
 * @param glyph     имя значка в шрифте мода (sprout, sword, shield, scroll, rune)
 * @param color     цвет ранга, {@code #RRGGBB}
 * @param index     место в лестнице: 0 — ранг по умолчанию, чем больше, тем выше
 * @param isDefault ранг по умолчанию (бесплатный)
 */
public record RankInfo(String id, String name, String glyph, String color, int index, boolean isDefault) {

    /** Не ниже ли этот ранг, чем {@code other}. */
    public boolean atLeast(RankInfo other) {
        return other == null || index >= other.index;
    }
}
