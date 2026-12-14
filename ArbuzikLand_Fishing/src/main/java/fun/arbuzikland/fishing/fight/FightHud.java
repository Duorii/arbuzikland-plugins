package fun.arbuzikland.fishing.fight;

import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Шкала подсечки над хотбаром.
 * С модом — рисованная (шрифт arbuzik:fishing: фон, кусочки зоны, значок рыбы, пробелы любой ширины),
 * без мода — из символов «|».
 */
public final class FightHud {

    public static final Key FONT = Key.key("arbuzik", "fishing");

    /** Ширина фона шкалы в пикселях и внутренняя дорожка. Совпадает с tools/gen_art.py. */
    static final int BAR_W = 162;
    static final int TRACK_X = 4;
    static final int TRACK_W = 154;
    static final int PIECE = 2;     // кусочек зоны: 2 px (глиф 2 px + сдвиг −1)
    static final int FISH_W = 9;

    private static final char BG = '';
    private static final char ZONE = '';
    private static final char ZONE_ON = '';
    private static final char FISH0 = '';

    private FightHud() {}

    public static Component render(Fight f, boolean fancy) {
        return fancy ? fancy(f) : text(f);
    }

    private static Component fancy(Fight f) {
        StringBuilder s = new StringBuilder();
        s.append(BG);
        int pen = BAR_W + 1;
        // к началу зоны
        int zoneW = Math.max(PIECE * 3, (int) Math.round(f.zoneWidth * TRACK_W));
        int zoneStart = TRACK_X + (int) Math.round((f.zone - f.zoneWidth / 2) * TRACK_W);
        zoneStart = Math.max(TRACK_X, Math.min(TRACK_X + TRACK_W - zoneW, zoneStart));
        pen = shift(s, pen, zoneStart);
        int pieces = zoneW / PIECE;
        char z = f.inside ? ZONE_ON : ZONE;
        for (int i = 0; i < pieces; i++) {
            s.append(z);
            pen += PIECE + 1;
            pen = shift(s, pen, pen - 1);
        }
        // рыба
        int fishX = TRACK_X + (int) Math.round(f.fishPos * TRACK_W) - FISH_W / 2;
        fishX = Math.max(TRACK_X - 2, Math.min(TRACK_X + TRACK_W - FISH_W + 2, fishX));
        pen = shift(s, pen, fishX);
        s.append((char) (FISH0 + f.fish.type().rarity().ordinal()));
        pen += FISH_W + 1;
        // в конец, чтобы ширина строки всегда была одна и та же (центрирование не прыгает)
        shift(s, pen, BAR_W + 1);
        return Component.text(s.toString()).font(FONT).color(NamedTextColor.WHITE);
    }

    /** Добавить пробелы так, чтобы перо оказалось в позиции {@code to}. */
    public static int shift(StringBuilder s, int from, int to) {
        int d = to - from;
        if (d == 0) {
            return to;
        }
        int a = Math.abs(d);
        char base = d < 0 ? '' : '';
        for (int bit = 8; bit >= 0; bit--) {
            int v = 1 << bit;
            while (a >= v) {
                s.append((char) (base + bit));
                a -= v;
            }
        }
        return to;
    }

    private static Component text(Fight f) {
        int n = 40;
        int fishAt = (int) Math.round(f.fishPos * (n - 1));
        int z0 = (int) Math.round((f.zone - f.zoneWidth / 2) * (n - 1));
        int z1 = (int) Math.round((f.zone + f.zoneWidth / 2) * (n - 1));
        TextComponent.Builder b = Component.text();
        b.append(Component.text("[ ", Text.DIM));
        TextColor zoneColor = f.inside ? Text.RIND : TextColor.color(0x3E8A5C);
        for (int i = 0; i < n; i++) {
            if (i == fishAt) {
                b.append(Component.text("◆", f.fish.type().rarity().color()));
            } else if (i >= z0 && i <= z1) {
                b.append(Component.text("|", zoneColor));
            } else {
                b.append(Component.text("|", TextColor.color(0x3A3048)));
            }
        }
        b.append(Component.text(" ]", Text.DIM));
        return b.build();
    }
}
