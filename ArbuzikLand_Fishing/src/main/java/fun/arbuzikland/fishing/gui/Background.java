package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.fight.FightHud;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Нарисованный фон окна (как у аукциона): заголовок сундука пишется шрифтом arbuzik:fishing,
 * «буквы» которого — две половинки картинки-фона (по 88 px), пробелы любой ширины двигают перо.
 */
public enum Background {
    MAIN(''),
    ROD(''),
    GRID(''),
    SKILLS(''),
    COLLECTION('');

    /** Ширина половинки фона в пикселях интерфейса. Совпадает с tools/gen_art.py. */
    private static final int HALF = 88;
    /** Отступ до текста заголовка после значка-рыбки в шапке. */
    private static final int ICON_GAP = 13;

    private final char left;

    Background(char left) {
        this.left = left;
    }

    public Component title(boolean fancy, String text) {
        if (!fancy) {
            return Component.text(text);
        }
        StringBuilder s = new StringBuilder();
        // перо стоит там, где начинается заголовок (8 px от края окна)
        int pen = FightHud.shift(s, 0, -8);
        s.append(left);
        pen += HALF + 1;
        pen = FightHud.shift(s, pen, pen - 1);
        s.append((char) (left + 1));
        pen += HALF + 1;
        FightHud.shift(s, pen, ICON_GAP);
        return Component.text()
                .append(Component.text(s.toString()).font(FightHud.FONT).color(NamedTextColor.WHITE))
                .append(Component.text(text, Text.CREAM))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }
}
