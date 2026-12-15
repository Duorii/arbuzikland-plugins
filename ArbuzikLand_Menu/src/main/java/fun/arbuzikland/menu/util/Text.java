package fun.arbuzikland.menu.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Числа, склонения и цвета арбузной палитры (как у аукциона и биржи). */
public final class Text {

    public static final MiniMessage MM = MiniMessage.miniMessage();

    public static final TextColor MELON = TextColor.color(0xFF5A6E);
    public static final TextColor LAMP = TextColor.color(0xFFC46B);
    public static final TextColor RIND = TextColor.color(0x5FD08A);
    public static final TextColor CREAM = TextColor.color(0xFFF1E2);
    public static final TextColor MUTED = TextColor.color(0xB8A6CC);
    public static final TextColor DIM = TextColor.color(0x7C6C90);
    public static final TextColor COIN = TextColor.color(0xFFD35A);
    public static final TextColor BAD = TextColor.color(0xFF6B6B);
    public static final TextColor SLICE = TextColor.color(0xFF7A8C);

    private Text() {}

    /** 1234567 → «1 234 567». */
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

    /** plural(5, "монета", "монеты", "монет") → «монет». */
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

    public static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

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

    public static Component mm(String raw, TagResolver... resolvers) {
        return MM.deserialize(raw, resolvers).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** «2 ч 15 мин», «3 д 4 ч», «12 мин». */
    public static String duration(long seconds) {
        long minutes = seconds / 60;
        long days = minutes / 1440;
        long hours = minutes % 1440 / 60;
        long mins = minutes % 60;
        if (days > 0) {
            return days + " д " + hours + " ч";
        }
        if (hours > 0) {
            return hours + " ч " + mins + " мин";
        }
        return mins + " мин";
    }

    /** Метры → «850 м» или «12,4 км». */
    public static String distance(long cm) {
        long m = cm / 100;
        if (m < 1000) {
            return m + " м";
        }
        long tenths = m / 100;
        return num(tenths / 10) + "," + (tenths % 10) + " км";
    }
}
