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

    private static final Map<String, Character> GLYPHS = Map.of(
            "sprout", '', "sword", '', "shield", '', "scroll", '', "rune", '');

    private RankBadge() {
    }

    /**
     * Значок перед ником. У ранга по умолчанию (росток) — только картинка, у донатных — картинка и название.
     * Пустой компонент, если плагина рангов нет.
     */
    static Component of(Player p, boolean glyphs) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        String id = pdc.get(RANK, PersistentDataType.STRING);
        if (id == null) {
            return Component.empty();
        }
        String name = pdc.getOrDefault(NAME, PersistentDataType.STRING, id);
        String glyph = pdc.getOrDefault(GLYPH, PersistentDataType.STRING, "sprout");
        TextColor color = TextColor.fromHexString(pdc.getOrDefault(COLOR, PersistentDataType.STRING, "#FFF1E2"));
        if (color == null) {
            color = NamedTextColor.WHITE;
        }
        boolean basic = "sprout".equals(glyph);
        Component hover = Component.text(name, color).append(Component.newline())
                .append(Component.text(basic ? "Привилегии сервера: " : "Привилегия игрока. Подробнее: ", NamedTextColor.GRAY))
                .append(Component.text("/донат", NamedTextColor.WHITE));
        Component badge;
        Character c = GLYPHS.get(glyph);
        if (glyphs && c != null) {
            Component icon = Component.text(String.valueOf(c)).font(FONT).color(NamedTextColor.WHITE)
                    .shadowColor(ShadowColor.none()).decoration(TextDecoration.BOLD, false);
            badge = basic ? icon : icon.append(Component.text(" " + name, color));
        } else {
            if (basic) {
                return Component.empty();
            }
            badge = Component.text("[" + name + "]", color);
        }
        return badge.hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.runCommand("/донат"))
                .append(Component.text(" "));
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
