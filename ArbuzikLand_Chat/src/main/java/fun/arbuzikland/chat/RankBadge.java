package fun.arbuzikland.chat;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;

/**
 * Значок ранга и цвет ника из ArbuzikLand_Ranks. Плагин рангов кладёт их в PersistentDataContainer
 * игрока (arbuzikland:rank, rank_name, rank_glyph, rank_color, name_color) — чату не нужна зависимость
 * от него: нет плагина рангов — нет и значков.
 * Картинки значков — шрифт arbuzik:ranks из мода (U+E010..E014: росток, меч, щит, свиток, руна).
 */
final class RankBadge {

    static final Key FONT = Key.key("arbuzik", "ranks");
    private static final NamespacedKey RANK = new NamespacedKey("arbuzikland", "rank");
    private static final NamespacedKey NAME = new NamespacedKey("arbuzikland", "rank_name");
    private static final NamespacedKey GLYPH = new NamespacedKey("arbuzikland", "rank_glyph");
    private static final NamespacedKey COLOR = new NamespacedKey("arbuzikland", "rank_color");
    private static final NamespacedKey NAME_COLOR = new NamespacedKey("arbuzikland", "name_color");
    private static final NamespacedKey ROLE = new NamespacedKey("arbuzikland", "role");
    private static final NamespacedKey ROLE_NAME = new NamespacedKey("arbuzikland", "role_name");
    private static final NamespacedKey ROLE_GLYPH = new NamespacedKey("arbuzikland", "role_glyph");
    private static final NamespacedKey ROLE_COLOR = new NamespacedKey("arbuzikland", "role_color");

    private static final Map<String, Character> GLYPHS = Map.ofEntries(
            Map.entry("sprout", '\uE010'), Map.entry("sword", '\uE011'), Map.entry("shield", '\uE012'),
            Map.entry("scroll", '\uE013'), Map.entry("rune", '\uE014'),
            Map.entry("youtube", '\uE015'), Map.entry("tiktok", '\uE016'), Map.entry("twitch", '\uE017'),
            Map.entry("admin", '\uE018'), Map.entry("moder", '\uE019'), Map.entry("helper", '\uE01A'));

    private RankBadge() {
    }

    /**
     * Значок перед ником. У ранга по умолчанию (росток) — только картинка, у донатных — картинка и название.
     * Пустой компонент, если плагина рангов нет.
     */
    static Component of(Player p, boolean glyphs) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        Component role = role(pdc, glyphs);
        String id = pdc.get(RANK, PersistentDataType.STRING);
        if (id == null) {
            return role;
        }
        String name = pdc.getOrDefault(NAME, PersistentDataType.STRING, id);
        String glyph = pdc.getOrDefault(GLYPH, PersistentDataType.STRING, "sprout");
        TextColor color = color(pdc.getOrDefault(COLOR, PersistentDataType.STRING, "#FFF1E2"));
        boolean basic = "sprout".equals(glyph);
        boolean hasRole = pdc.has(ROLE, PersistentDataType.STRING);
        Component hover = Component.text(name, color).append(Component.newline())
                .append(Component.text(basic ? "Привилегии сервера: " : "Привилегия игрока. Подробнее: ", NamedTextColor.GRAY))
                .append(Component.text("/донат", NamedTextColor.WHITE));
        Component badge;
        Character c = GLYPHS.get(glyph);
        if (glyphs && c != null) {
            if (basic && hasRole) {
                return role;
            }
            // Крестьянин и ранг рядом с ролью — только значок; донатный ранг — плашка «значок + название»
            badge = basic || hasRole ? icon(c) : icon(plate(c));
        } else {
            if (basic || hasRole) {
                return role;
            }
            badge = Component.text("[" + name + "]", color);
        }
        return role.append(badge.hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.runCommand("/донат"))
                .append(space()));
    }

    /** Значок и название роли (Админ, Модер, Хелпер, Ютуб, Тик-Ток, Твич) или пустой компонент. */
    private static Component role(PersistentDataContainer pdc, boolean glyphs) {
        String id = pdc.get(ROLE, PersistentDataType.STRING);
        if (id == null) {
            return Component.empty();
        }
        String name = pdc.getOrDefault(ROLE_NAME, PersistentDataType.STRING, id);
        TextColor color = color(pdc.getOrDefault(ROLE_COLOR, PersistentDataType.STRING, "#FFF1E2"));
        Character c = GLYPHS.get(pdc.getOrDefault(ROLE_GLYPH, PersistentDataType.STRING, id));
        Component badge = glyphs && c != null
                ? icon(plate(c))
                : Component.text("[" + name + "]", color);
        return badge.hoverEvent(HoverEvent.showText(Component.text(name, color)))
                .append(space());
    }

    /** Пробел обычным шрифтом: у компонента-значка шрифт arbuzik:ranks, в нём пробела нет (был бы квадрат). */
    private static Component space() {
        return Component.text(" ").font(Key.key("minecraft", "default"));
    }

    /** Плашка «значок + название» (U+E020..) того же значка (U+E010..). */
    private static char plate(char icon) {
        return (char) (icon + 0x10);
    }

    private static Component icon(char c) {
        return Component.text(String.valueOf(c)).font(FONT).color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none()).decoration(TextDecoration.BOLD, false);
    }

    private static TextColor color(String hex) {
        TextColor c = TextColor.fromHexString(hex);
        return c == null ? NamedTextColor.WHITE : c;
    }

    /** Ник в цвете, который игрок выбрал в /цвет (или null — обычный цвет формата). */
    static Component coloredName(Player p) {
        String v = p.getPersistentDataContainer().get(NAME_COLOR, PersistentDataType.STRING);
        if (v == null || v.isBlank() || v.contains("<") || v.contains(">")) {
            return null;
        }
        String close = v.startsWith("gradient") ? "gradient" : v;
        return MiniMessage.miniMessage().deserialize("<" + v + ">" + MiniMessage.miniMessage().escapeTags(p.getName()) + "</" + close + ">");
    }
}
