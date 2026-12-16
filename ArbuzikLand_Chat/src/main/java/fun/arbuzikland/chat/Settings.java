package fun.arbuzikland.chat;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** config.yml, прочитанный один раз (чат работает асинхронно — конфиг на каждое сообщение не читаем). */
public record Settings(
        boolean defaultGlobal,
        String globalPrefix,
        double localRadius,
        int globalCooldown,
        String glyphMode,
        String formatGlobal,
        String formatLocal,
        String fallbackGlobal,
        String fallbackLocal,
        String hoverGlobal,
        String hoverLocal,
        String hoverName,
        String nameClick,
        Map<String, String> messages,
        boolean announceEnabled,
        int intervalMinutes,
        boolean randomOrder,
        int minPlayers,
        String sound,
        Map<String, Announcement> announcements,
        boolean welcomeEnabled,
        String welcomeStyle,
        int welcomeDelay,
        List<String> welcomeLines,
        List<String> firstJoinLines,
        JoinQuit joinQuit,
        Mentions mentions) {

    /** Строка в чате всем, когда игрок зашёл или вышел (вместо «присоединился к игре»). */
    public record JoinQuit(boolean enabled, String join, String firstJoin, String quit,
                           String fallbackJoin, String fallbackQuit) {
    }

    /** Упоминание ника в чате (без @): подсветка, звук и надпись над хотбаром упомянутому. */
    public record Mentions(boolean enabled, String color, String selfColor, String hover, String sound,
                           String actionbar, int cooldown) {
    }

    public record Announcement(String id, String style, List<String> lines) {
    }

    public static Settings load(FileConfiguration c, Logger log) {
        Map<String, String> msgs = new LinkedHashMap<>();
        ConfigurationSection m = c.getConfigurationSection("messages");
        if (m != null) for (String k : m.getKeys(false)) msgs.put(k, m.getString(k, ""));

        Map<String, Announcement> ann = new LinkedHashMap<>();
        ConfigurationSection list = c.getConfigurationSection("announcements.list");
        if (list != null) {
            for (String id : list.getKeys(false)) {
                String style = style(list.getString(id + ".style", "arbuz"), id, log);
                List<String> lines = list.getStringList(id + ".lines");
                if (lines.isEmpty() && list.isString(id + ".lines")) lines = List.of(list.getString(id + ".lines"));
                ann.put(id, new Announcement(id, style, new ArrayList<>(lines)));
            }
        }
        String glyphs = c.getString("chat.glyphs", "auto").toLowerCase(Locale.ROOT);
        return new Settings(
                !"local".equalsIgnoreCase(c.getString("chat.default", "local")),
                c.getString("chat.global-prefix", "!"),
                Math.max(1, c.getDouble("chat.local-radius", 100)),
                Math.max(0, c.getInt("chat.global-cooldown", 3)),
                glyphs,
                c.getString("chat.format.global", "<icon> <name>: <message>"),
                c.getString("chat.format.local", "<icon> <name>: <message>"),
                c.getString("chat.fallback-icon.global", "[Г]"),
                c.getString("chat.fallback-icon.local", "[Л]"),
                c.getString("chat.hover.global", ""),
                c.getString("chat.hover.local", ""),
                c.getString("chat.hover.name", ""),
                c.getString("chat.name-click", "/msg <player> "),
                msgs,
                c.getBoolean("announcements.enabled", true),
                Math.max(1, c.getInt("announcements.interval-minutes", 10)),
                c.getBoolean("announcements.random-order", false),
                Math.max(0, c.getInt("announcements.min-players", 1)),
                c.getString("announcements.sound", ""),
                ann,
                c.getBoolean("welcome.enabled", true),
                welcomeStyle(c.getString("welcome.style", Glyphs.WELCOME), log),
                Math.max(0, c.getInt("welcome.delay-ticks", 40)),
                c.getStringList("welcome.lines"),
                c.getStringList("welcome.first-join-lines"),
                new JoinQuit(
                        c.getBoolean("join-quit.enabled", true),
                        c.getString("join-quit.join", "<icon> <rank><name>"),
                        c.getString("join-quit.first-join", "<icon> <rank><name> <#b7a9c9>· впервые у нас!</#b7a9c9>"),
                        c.getString("join-quit.quit", "<icon> <rank><name>"),
                        c.getString("join-quit.fallback-icon.join", "<#5fd08a><bold>+</bold></#5fd08a>"),
                        c.getString("join-quit.fallback-icon.quit", "<#ff6b6b><bold>-</bold></#ff6b6b>")),
                new Mentions(
                        c.getBoolean("mentions.enabled", true),
                        c.getString("mentions.color", "#7dff9a"),
                        c.getString("mentions.self-color", "#ffd36b"),
                        c.getString("mentions.hover", "<#c9bcd8>Упоминание <#ffffff><player></#ffffff>"),
                        c.getString("mentions.sound", "minecraft:entity.experience_orb.pickup"),
                        c.getString("mentions.actionbar", "<#ffd36b><player></#ffd36b> <#f3ecff>упоминает тебя в чате</#f3ecff>"),
                        Math.max(0, c.getInt("mentions.cooldown", 5))));
    }

    /** Для приветствия кроме стилей баннера есть плашка welcome (логотип и «Спасибо, что выбрал нас!»). */
    private static String welcomeStyle(String s, Logger log) {
        if (s != null && Glyphs.WELCOME.equalsIgnoreCase(s.trim())) return Glyphs.WELCOME;
        return style(s, "welcome", log);
    }

    private static String style(String s, String where, Logger log) {
        String v = s == null ? "arbuz" : s.toLowerCase(Locale.ROOT);
        if (!Glyphs.STYLES.contains(v)) {
            log.warning("Неизвестный стиль баннера '" + s + "' в " + where + " — беру arbuz. Есть: " + Glyphs.STYLES);
            return "arbuz";
        }
        return v;
    }

    public String msg(String key) {
        return messages.getOrDefault(key, "<red>messages." + key);
    }
}
