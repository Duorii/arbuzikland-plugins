package fun.arbuzikland.pvp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;

/** Цвета сервера и короткие сообщения в арбузном стиле. Эмодзи в игре не рисуются — только символы шрифта MC. */
public final class Text {
    public static final TextColor MELON = TextColor.color(0xFF5A6E);
    public static final TextColor LAMP = TextColor.color(0xFFC46B);
    public static final TextColor RIND = TextColor.color(0x5FD08A);
    public static final TextColor CREAM = TextColor.color(0xFFF1E2);
    public static final TextColor MUTED = TextColor.color(0xB7A9C9);
    public static final TextColor BAD = TextColor.color(0xFF6B6B);

    private static final MiniMessage MM = MiniMessage.builder()
            .editTags(t -> t
                    .tag("melon", net.kyori.adventure.text.minimessage.tag.Tag.styling(MELON))
                    .tag("lamp", net.kyori.adventure.text.minimessage.tag.Tag.styling(LAMP))
                    .tag("rind", net.kyori.adventure.text.minimessage.tag.Tag.styling(RIND))
                    .tag("cream", net.kyori.adventure.text.minimessage.tag.Tag.styling(CREAM))
                    .tag("muted", net.kyori.adventure.text.minimessage.tag.Tag.styling(MUTED))
                    .tag("bad", net.kyori.adventure.text.minimessage.tag.Tag.styling(BAD)))
            .build();

    private static final Component PREFIX = MM.deserialize("<melon>⚔</melon> <cream>PvP</cream> <muted>·</muted> ");

    private Text() {}

    public static Component mm(String s, TagResolver... r) {
        return MM.deserialize(s, r).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(CommandSender to, String s, TagResolver... r) {
        to.sendMessage(PREFIX.append(mm("<cream>" + s, r)));
    }

    /** «5 минут», «1 минуту», «30 секунд». */
    public static String duration(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        if (s >= 60) {
            long m = (s + 30) / 60;
            if (s % 60 != 0 && s < 600) {
                long mm = s / 60, ss = s % 60;
                return mm + " мин " + ss + " с";
            }
            return m + " " + plural(m, "минуту", "минуты", "минут");
        }
        return s + " " + plural(s, "секунду", "секунды", "секунд");
    }

    /** «4:59». */
    public static String clock(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    public static String plural(long n, String one, String few, String many) {
        long a = Math.abs(n), m100 = a % 100, m10 = a % 10;
        if (m100 >= 11 && m100 <= 14) return many;
        if (m10 == 1) return one;
        if (m10 >= 2 && m10 <= 4) return few;
        return many;
    }
}
