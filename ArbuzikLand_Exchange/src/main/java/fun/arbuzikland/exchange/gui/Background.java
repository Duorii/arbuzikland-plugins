package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Нарисованный фон окна: заголовок сундука пишется шрифтом arbuzik:exchange, где «буквы» —
 * половинки картинки-фона (как у аукциона), а пробелы с отрицательной шириной двигают перо.
 */
public enum Background {
    GRID('', ''),
    DEAL('', ''),
    CREATE('', '');

    public static final Key FONT = Key.key("arbuzik", "exchange");
    private static final String START = "";   // -8
    private static final String JOIN = "";    // -1
    private static final String RETURN = "";  // -169
    private static final String ICON_GAP = ""; // +13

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
