package fun.arbuzikland.pvp;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Рисованные карточки «PvP ON», «PvP OFF» и «Защита новичка» в чате — плашки шрифта
 * {@code arbuzik-client:chat} из мода (client-mod/tools/gen_chat_panels.py, панели 1–3).
 * Шапка карточки — 2 строки чата с картинкой и надписью, под ней строки текста, затем низ.
 * У кого мода нет — обычная строка «⚔ PvP · …».
 */
public final class Cards {

    public enum Kind {
        PVP_ON(1), PVP_OFF(2), NEWBIE(3);

        final int panel;

        Kind(int panel) {
            this.panel = panel;
        }
    }

    private static final Key FONT = Key.key("arbuzik-client", "chat");
    private static final int HEADER_ROWS = 2;
    private static final int CHUNKS = 5;          // полоса 300 px = 5 глифов по 60
    private static final char GAP = '';     // −1 между кусками полосы
    private static final char BACK = '';    // назад на ширину полосы
    private static final char INDENT = '';  // отступ текста внутри плашки
    private static final char EDGE = '';    // −4: плашка от края фона чата

    private Cards() {}

    private static Component glyph(String s) {
        return Component.text(s).font(FONT).color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false);
    }

    private static String slice(int panel, int part) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < CHUNKS; k++) {
            if (k > 0) b.append(GAP);
            b.append((char) (0xE200 + 64 * panel + 8 * part + k));
        }
        return b.toString();
    }

    /** Карточка из готовых строк (каждая не шире ~270 пикселей — примерно 42 буквы). */
    static Component card(Kind kind, List<Component> lines) {
        List<Component> rows = new ArrayList<>();
        for (int j = 0; j < HEADER_ROWS; j++) rows.add(glyph("" + EDGE + slice(kind.panel, j)));
        for (int i = 0; i < lines.size(); i++) {
            boolean last = i == lines.size() - 1;
            Component bg = glyph("" + EDGE + slice(kind.panel, last ? HEADER_ROWS : HEADER_ROWS + 1) + BACK + INDENT);
            rows.add(Component.text().append(bg).append(Component.text().color(Text.CREAM).append(lines.get(i))).build());
        }
        rows.add(glyph("" + EDGE + slice(kind.panel, HEADER_ROWS + 2)));
        return Component.join(JoinConfiguration.newlines(), rows);
    }

    /**
     * Показать карточку игроку с модом, остальным — обычную строку.
     *
     * @param fallback текст строки «⚔ PvP · …» для тех, у кого мода нет
     * @param lines    строки карточки (1–3), MiniMessage с тегами Text
     */
    static void show(ArbuzikPvP plugin, Player p, Kind kind, String fallback, List<String> lines, TagResolver... r) {
        if (!plugin.combat().fancy(p)) {
            Text.send(p, fallback, r);
            return;
        }
        List<Component> parsed = new ArrayList<>();
        for (String line : lines) parsed.add(Text.mm("<cream>" + line, r));
        p.sendMessage(card(kind, parsed));
    }
}
