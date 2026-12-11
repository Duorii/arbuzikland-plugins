package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Нарисованный фон окна. Трюк: заголовок сундука пишется своим шрифтом (assets/arbuzik/font/auction.json),
 * где «буквы» — это две половинки картинки-фона, а пробелы с отрицательной шириной двигают перо.
 * Сам текст заголовка идёт следом обычным шрифтом.
 */
public enum Background {
    GRID('', ''),
    BUY('', ''),
    SELL('', '');

    public static final Key FONT = Key.key("arbuzik", "auction");
    // пробелы из того же шрифта (provider "space"), ширина — в комментариях
    private static final String START = "";   // -8: от места заголовка к левому краю окна
    private static final String JOIN = "";    // -1: склейка половинок
    private static final String RETURN = "";  // -169: обратно к месту заголовка
    private static final String ICON_GAP = ""; // +12: после значка арбуза в шапке

    private final char left;
    private final char right;

    Background(char left, char right) {
        this.left = left;
        this.right = right;
    }

    public Component title(boolean fancy, String text) {
        if (!fancy) {
            return Component.text(text);
        }
        return Component.text()
                .append(Component.text(START + left + JOIN + right + RETURN + ICON_GAP)
                        .font(FONT).color(NamedTextColor.WHITE))
                .append(Component.text(text, Text.CREAM))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }
}
