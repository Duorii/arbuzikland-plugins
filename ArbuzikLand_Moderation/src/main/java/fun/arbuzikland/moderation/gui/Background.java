package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Нарисованный фон окна. Заголовок сундука пишется своим шрифтом (assets/arbuzik/font/moderation.json),
 * где «буквы» — две половинки картинки-фона, а пробелы с отрицательной шириной двигают перо.
 * Сам текст заголовка идёт следом обычным шрифтом. Тот же приём, что у аукциона и биржи.
 * Картинки рисует tools/gen_art.py.
 */
public enum Background {
    RULES('', ''),
    TERM('', ''),
    CHECK('', '');

    public static final Key FONT = Key.key("arbuzik", "moderation");
    private static final String START = "";    // -8: от места заголовка к левому краю окна
    private static final String JOIN = "";     // -1: склейка половинок
    private static final String RETURN = "";   // -169: обратно к месту заголовка
    private static final String ICON_GAP = ""; // +13: после значка в шапке

    private final char left;
    private final char right;

    Background(char left, char right) {
        this.left = left;
        this.right = right;
    }

    public Component title(boolean fancy, Component text) {
        if (!fancy) {
            return text;
        }
        return Component.text()
                .append(Component.text(START + left + JOIN + right + RETURN + ICON_GAP)
                        .font(FONT).color(NamedTextColor.WHITE))
                .append(text.colorIfAbsent(Text.CREAM))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }
}
