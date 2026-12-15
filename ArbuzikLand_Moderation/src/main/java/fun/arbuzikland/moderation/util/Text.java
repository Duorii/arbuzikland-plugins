package fun.arbuzikland.moderation.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Числа, склонения, время и цвета арбузной палитры. */
public final class Text {

    public static final MiniMessage MM = MiniMessage.miniMessage();

    // палитра сайта/мода
    public static final TextColor MELON = TextColor.color(0xFF5A6E);
    public static final TextColor LAMP = TextColor.color(0xFFC46B);
    public static final TextColor RIND = TextColor.color(0x5FD08A);
    public static final TextColor CREAM = TextColor.color(0xFFF1E2);
    public static final TextColor MUTED = TextColor.color(0xB8A6CC);
    public static final TextColor DIM = TextColor.color(0x7C6C90);
    public static final TextColor COIN = TextColor.color(0xFFD35A);
    public static final TextColor BAD = TextColor.color(0xFF6B6B);
    
    private static final java.time.format.DateTimeFormatter DATE =
            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private Text() {}

    /** «22.12.2026 18:00» по времени сервера. */
    public static String date(long millis) {
        return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).format(DATE);
    }

    /** «7 дней» — срок; для истёкшего и навсегда — свои слова. */
    public static String term(long millis) {
        return Durations.human(millis);
    }

    /** 1234567 → «1 234 567» (неразрывные пробелы не нужны: шрифт MC их не любит). */
    public static String num(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder b = new StringBuilder();
        int len = s.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                b.append(' ');
            }
            b.append(s.charAt(i));
        }
        return (n < 0 ? "-" : "") + b;
    }

    /** Склонение: plural(5, "монета", "монеты", "монет") → «монет». */
    public static String plural(long n, String one, String few, String many) {
        long a = Math.abs(n) % 100;
        long b = a % 10;
        if (a > 10 && a < 20) {
            return many;
        }
        if (b == 1) {
            return one;
        }
        if (b >= 2 && b <= 4) {
            return few;
        }
        return many;
    }






    /** Сколько осталось: «1 д 4 ч», «3 ч 12 мин», «45 мин», «меньше минуты». */
    public static String left(long millis) {
        if (millis <= 0) {
            return "истекло";
        }
        long minutes = millis / 60_000L;
        long days = minutes / 1440;
        long hours = minutes % 1440 / 60;
        long mins = minutes % 60;
        if (days > 0) {
            return days + " д " + hours + " ч";
        }
        if (hours > 0) {
            return hours + " ч " + mins + " мин";
        }
        if (mins > 0) {
            return mins + " мин";
        }
        return "меньше минуты";
    }

    /** Строка для названий и описаний предметов: без курсива по умолчанию. */
    public static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static Component line(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }

    /** «Ключ: значение» двумя цветами. */
    public static Component kv(String key, String value, TextColor valueColor) {
        return Component.text()
                .append(Component.text(key + ": ", MUTED))
                .append(Component.text(value, valueColor))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }

    public static Component hint(String mouse, String action) {
        return Component.text()
                .append(Component.text("▸ ", MELON))
                .append(Component.text(mouse, LAMP))
                .append(Component.text(" — " + action, MUTED))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }

    public static Component separator() {
        return Component.text("                              ", DIM)
                .decoration(TextDecoration.STRIKETHROUGH, true)
                .decoration(TextDecoration.ITALIC, false);
    }

    /** Экранировать текст игрока (ники, заметки) перед вставкой в MiniMessage. */
    public static String escape(String raw) {
        return MM.escapeTags(raw);
    }

    public static Component mm(String raw, TagResolver... resolvers) {
        return MM.deserialize(raw, resolvers);
    }

    public static Component gray(String s) {
        return line(s, NamedTextColor.GRAY);
    }
}
