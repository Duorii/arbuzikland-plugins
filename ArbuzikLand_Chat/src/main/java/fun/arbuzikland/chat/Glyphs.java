package fun.arbuzikland.chat;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.flattener.FlattenerListener;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Глифы шрифта {@code arbuzik-client:chat} из клиентского мода (client-mod/tools/gen_chat_glyphs.py)
 * и сборка баннера-уведомления. Коды символов должны совпадать с генератором.
 */
public final class Glyphs {

    public static final Key FONT = Key.key("arbuzik-client", "chat");

    /** Иконки 16×16, рисуются высотой строчной буквы. */
    public static final Map<String, Character> ICONS = Map.of(
            "globe", '',
            "pin", '',
            "diamond", '',
            "gift", '',
            "pickaxe", '',
            "melon", '',
            "join", '',
            "quit", '');

    /** Стили баннера → номер набора полос (U+E100 + 64·n). */
    public static final List<String> STYLES = List.of("arbuz", "event", "alert");

    /** Плашка приветствия (логотип и «Спасибо, что выбрал нас!»): панель 0 из gen_chat_panels.py. */
    public static final String WELCOME = "welcome";
    private static final int WELCOME_PANEL = 0;
    private static final int WELCOME_HEADER_ROWS = 5;

    private static final char BACK = '';    // назад на ширину полосы баннера
    private static final char INDENT = '';  // отступ текста внутри баннера
    private static final char EDGE = '';    // −4: баннер начинается от края фона чата

    /** Ширина места под текст внутри баннера (GUI-пиксели): 300 − отступ 12 − поля справа. */
    public static final int TEXT_WIDTH = 278;
    public static final int MAX_LINES = 3;

    private Glyphs() {
    }

    private static Component glyph(String s) {
        return Component.text(s).font(FONT).color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false);
    }

    public static Component icon(String name) {
        Character c = ICONS.get(name.toLowerCase(Locale.ROOT));
        if (c == null) return Component.empty();
        return glyph(String.valueOf(c));
    }

    private static final char GAP = '\uF805';    // −1 между кусками полосы
    private static final int CHUNKS = 5;          // полоса 300 px = 5 глифов по 60 (атлас шрифта 256×256)

    /** Полоса баннера: стиль, номер полосы (0..4) → 5 глифов подряд шириной 300 GUI-пикселей. */
    private static String slice(String style, int part) {
        int s = Math.max(0, STYLES.indexOf(style));
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < CHUNKS; k++) {
            if (k > 0) b.append(GAP);
            b.append((char) (0xE100 + 64 * s + 8 * part + k));
        }
        return b.toString();
    }

    /** Полоса плашки-панели n (U+E200 + 64·n + 8·j + k), 5 глифов подряд. */
    private static String panelSlice(int panel, int part) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < CHUNKS; k++) {
            if (k > 0) b.append(GAP);
            b.append((char) (0xE200 + 64 * panel + 8 * part + k));
        }
        return b.toString();
    }

    /**
     * Плашка-панель: шапка с рисунком (headerRows строк чата), под ней строки текста, низ.
     * Полосы: 0..h−1 — шапка, h — строка текста, h+1 — пустая полоса для доп. строк, h+2 — низ.
     */
    public static Component panel(int panel, int headerRows, List<Component> lines, TextColor textColor) {
        List<Component> rows = new ArrayList<>();
        for (int j = 0; j < headerRows; j++) rows.add(glyph("" + EDGE + panelSlice(panel, j)));
        if (lines.isEmpty()) lines = List.of(Component.empty());
        for (int i = 0; i < lines.size(); i++) {
            boolean last = i == lines.size() - 1;
            Component bg = glyph("" + EDGE + panelSlice(panel, last ? headerRows : headerRows + 1) + BACK + INDENT);
            rows.add(Component.text().append(bg).append(Component.text().color(textColor).append(lines.get(i))).build());
        }
        rows.add(glyph("" + EDGE + panelSlice(panel, headerRows + 2)));
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), rows);
    }

    /** Плашка приветствия при входе. */
    public static Component welcome(List<Component> lines, TextColor textColor) {
        return panel(WELCOME_PANEL, WELCOME_HEADER_ROWS, lines, textColor);
    }

    /**
     * Баннер для игрока с модом: несколько строк чата одним сообщением.
     * Каждая строка несёт свою полосу высотой 9 пикселей, текст ложится поверх полосы.
     */
    public static Component banner(String style, List<Component> lines, TextColor textColor) {
        List<Component> rows = new ArrayList<>();
        rows.add(glyph("" + EDGE + slice(style, 0)));
        rows.add(glyph("" + EDGE + slice(style, 1)));
        if (lines.isEmpty()) lines = List.of(Component.empty());
        for (int i = 0; i < lines.size(); i++) {
            boolean last = i == lines.size() - 1;
            Component bg = glyph("" + EDGE + slice(style, last ? 2 : 4) + BACK + INDENT);
            rows.add(Component.text().append(bg).append(Component.text().color(textColor).append(lines.get(i))).build());
        }
        rows.add(glyph("" + EDGE + slice(style, 3)));
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), rows);
    }

    /** Баннер текстом — для тех, у кого нет мода (и для консоли). */
    public static Component bannerFallback(String style, List<Component> lines, TextColor textColor) {
        String accent = switch (style) {
            case "event" -> "#ffc24d";
            case "alert" -> "#ff5a6e";
            default -> "#5fe08a";
        };
        MiniMessage mm = MiniMessage.miniMessage();
        List<Component> rows = new ArrayList<>();
        rows.add(Component.empty());
        rows.add(mm.deserialize("<" + accent + ">▍</" + accent + "> <bold><gradient:#ff8ac4:#ff3d8b>Arbuzik</gradient> "
                + "<gradient:#a6ffb8:#3ed46a>Land</gradient></bold>"
                + (WELCOME.equals(style) ? " <#b7a9c9>·</#b7a9c9> <#ffd9ec>Спасибо, что выбрал нас!</#ffd9ec>" : "")));
        for (Component line : lines) {
            rows.add(Component.text().append(mm.deserialize("<" + accent + ">▍</" + accent + "> "))
                    .append(Component.text().color(textColor).append(line)).build());
        }
        rows.add(Component.empty());
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), rows);
    }

    // ------------------------------------------------------------------ ширина текста шрифта Minecraft

    /** Приблизительная ширина символа шрифта Minecraft по умолчанию (с межбуквенным пикселем). */
    public static int charWidth(int cp, boolean bold, Key font) {
        int w;
        if (font != null && font.equals(FONT)) {
            w = cp >= 0xE000 && cp <= 0xE0FF ? 9 : 0;
            return w;
        }
        if ("!,.:;i|'".indexOf(cp) >= 0) w = 2;
        else if ("l`".indexOf(cp) >= 0) w = 3;
        else if ("It[] ".indexOf(cp) >= 0) w = 4;
        else if ("\"()*<>fk{}".indexOf(cp) >= 0) w = 5;
        else if ("@~".indexOf(cp) >= 0) w = 7;
        else if ("ЖжШшЩщЫыЮюМм".indexOf(cp) >= 0) w = 8; // с запасом: широкие буквы кириллицы
        else if (cp >= 0x2500) w = 9;                    // символы юникод-шрифта
        else w = 6;
        return bold && cp != ' ' ? w + 1 : w;
    }

    /** Кусок текста с итоговым (слитым с родителями) стилем. */
    private record Run(String text, Style style) {
    }

    private static List<Run> flatten(Component c) {
        List<Run> runs = new ArrayList<>();
        Deque<Style> stack = new ArrayDeque<>();
        stack.push(Style.empty());
        ComponentFlattener.basic().flatten(c, new FlattenerListener() {
            @Override
            public void pushStyle(Style style) {
                stack.push(style.merge(stack.peek(), Style.Merge.Strategy.IF_ABSENT_ON_TARGET));
            }

            @Override
            public void component(String text) {
                if (!text.isEmpty()) runs.add(new Run(text, stack.peek()));
            }

            @Override
            public void popStyle(Style style) {
                if (stack.size() > 1) stack.pop();
            }
        });
        return runs;
    }

    /**
     * Переносит текст по словам, чтобы каждая строка влезла в баннер (maxWidth пикселей).
     * Переносы \n из исходного текста тоже учитываются. Не больше maxLines строк.
     */
    public static List<Component> wrap(Component text, int maxWidth, int maxLines) {
        List<List<Run>> lines = new ArrayList<>();
        List<Run> cur = new ArrayList<>();
        int width = 0;
        // разбиваем на «слова» с пробелом перед ними, сохраняя стиль каждой буквы
        List<List<Run>> words = new ArrayList<>();
        List<Run> word = new ArrayList<>();
        for (Run r : flatten(text)) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < r.text.length(); i++) {
                char ch = r.text.charAt(i);
                if (ch == '\n' || ch == ' ') {
                    if (sb.length() > 0) word.add(new Run(sb.toString(), r.style));
                    sb.setLength(0);
                    if (!word.isEmpty()) words.add(word);
                    word = new ArrayList<>();
                    if (ch == '\n') words.add(null); // принудительный перенос
                    else word.add(new Run(" ", r.style));
                } else {
                    sb.append(ch);
                }
            }
            if (sb.length() > 0) word.add(new Run(sb.toString(), r.style));
        }
        if (!word.isEmpty()) words.add(word);

        for (List<Run> w : words) {
            if (w == null) {
                lines.add(cur);
                cur = new ArrayList<>();
                width = 0;
                continue;
            }
            List<Run> ww = w;
            if (cur.isEmpty() && !ww.isEmpty() && ww.getFirst().text.equals(" ")) ww = ww.subList(1, ww.size());
            int wWidth = width(ww);
            if (width + wWidth > maxWidth && !cur.isEmpty()) {
                lines.add(cur);
                cur = new ArrayList<>();
                width = 0;
                if (!ww.isEmpty() && ww.getFirst().text.equals(" ")) ww = ww.subList(1, ww.size());
                wWidth = width(ww);
            }
            // слово длиннее строки — режем по буквам
            for (Run r : ww) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < r.text.length(); i++) {
                    int cw = charWidth(r.text.charAt(i), bold(r.style), r.style.font());
                    if (width + cw > maxWidth && (sb.length() > 0 || !cur.isEmpty())) {
                        if (sb.length() > 0) cur.add(new Run(sb.toString(), r.style));
                        sb.setLength(0);
                        lines.add(cur);
                        cur = new ArrayList<>();
                        width = 0;
                    }
                    sb.append(r.text.charAt(i));
                    width += cw;
                }
                if (sb.length() > 0) cur.add(new Run(sb.toString(), r.style));
            }
        }
        if (!cur.isEmpty() || lines.isEmpty()) lines.add(cur);

        List<Component> out = new ArrayList<>();
        for (List<Run> line : lines) {
            if (out.size() == maxLines) break;
            TextComponent.Builder b = Component.text();
            for (Run r : line) b.append(Component.text(r.text, r.style));
            out.add(b.build());
        }
        return out;
    }

    private static boolean bold(Style s) {
        return s.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
    }

    private static int width(List<Run> runs) {
        int w = 0;
        for (Run r : runs) {
            for (int i = 0; i < r.text.length(); i++) w += charWidth(r.text.charAt(i), bold(r.style), r.style.font());
        }
        return w;
    }
}
