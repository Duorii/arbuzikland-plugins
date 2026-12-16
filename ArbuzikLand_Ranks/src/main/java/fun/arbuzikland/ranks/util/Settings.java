package fun.arbuzikland.ranks.util;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Настройки из config.yml, прочитанные один раз (и при /ранги админ перезагрузить). */
public record Settings(
        List<Rank> ranks,
        List<Role> roles,
        int durationDays,
        boolean setupLuckPerms,
        ZoneId zone,
        String grantRank,
        int grantDays,
        int grantPerMonth,
        Map<String, NameColor> nameColors,
        int remindDays,
        String shopUrl,
        VisualMode visuals,
        boolean sounds,
        String prefix
) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    public record NameColor(String id, String name, String value) {
        /** MiniMessage-тег открытия: «<#FF5A6E>» или «<gradient:#a:#b>». */
        public String open() {
            return "<" + value + ">";
        }

        public String close() {
            return value.startsWith("gradient") ? "</gradient>" : "</" + value + ">";
        }
    }

    public static Settings from(FileConfiguration c) {
        List<Rank> ranks = new ArrayList<>();
        ConfigurationSection rs = c.getConfigurationSection("ranks");
        if (rs != null) {
            for (String id : rs.getKeys(false)) {
                ConfigurationSection s = rs.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                TextColor color = TextColor.fromHexString(s.getString("color", "#FFF1E2"));
                ranks.add(new Rank(
                        id.toLowerCase(Locale.ROOT),
                        s.getString("name", id),
                        s.getString("glyph", "sprout"),
                        color == null ? Text.CREAM : color,
                        Math.max(0, s.getInt("price", 0)),
                        s.getInt("weight", 0),
                        Math.max(0, s.getInt("homes", 0)),
                        s.getStringList("perms"),
                        s.getStringList("perks"),
                        s.getBoolean("default", false),
                        0));
            }
        }
        ranks.sort((a, b) -> Integer.compare(a.weight(), b.weight()));
        List<Rank> indexed = new ArrayList<>();
        for (int i = 0; i < ranks.size(); i++) {
            indexed.add(ranks.get(i).withIndex(i));
        }
        List<Role> roles = new ArrayList<>();
        ConfigurationSection ro = c.getConfigurationSection("roles");
        if (ro != null) {
            for (String id : ro.getKeys(false)) {
                ConfigurationSection s = ro.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                TextColor color = TextColor.fromHexString(s.getString("color", "#FFF1E2"));
                roles.add(new Role(id.toLowerCase(Locale.ROOT), s.getString("name", id), s.getString("glyph", id),
                        color == null ? Text.CREAM : color, s.getInt("weight", 1000),
                        s.getString("kind", "media"), roles.size(), s.getStringList("perms")));
            }
        }
        Map<String, NameColor> colors = new LinkedHashMap<>();
        ConfigurationSection cs = c.getConfigurationSection("name-colors");
        if (cs != null) {
            for (String id : cs.getKeys(false)) {
                colors.put(id, new NameColor(id, cs.getString(id + ".name", id), cs.getString(id + ".value", "#FFF1E2")));
            }
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(c.getString("timezone", "Europe/Moscow"));
        } catch (RuntimeException e) {
            zone = ZoneId.of("Europe/Moscow");
        }
        VisualMode mode;
        try {
            mode = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            mode = VisualMode.AUTO;
        }
        return new Settings(
                List.copyOf(indexed),
                List.copyOf(roles),
                Math.max(1, c.getInt("duration-days", 30)),
                c.getBoolean("setup-luckperms", true),
                zone,
                c.getString("grant.rank", "rycar").toLowerCase(Locale.ROOT),
                Math.max(1, c.getInt("grant.days", 30)),
                Math.max(0, c.getInt("grant.per-month", 2)),
                colors,
                Math.max(0, c.getInt("remind-days", 3)),
                c.getString("shop-url", "https://arbuzikland.fun/donate"),
                mode,
                c.getBoolean("sounds", true),
                c.getString("prefix", "<#C08CFF>◆</#C08CFF> <#FFF1E2>Ранги</#FFF1E2> <#B7A9C9>·</#B7A9C9> <reset>"));
    }

    public Rank rank(String id) {
        if (id == null) {
            return null;
        }
        for (Rank r : ranks) {
            if (r.id().equalsIgnoreCase(id) || r.name().equalsIgnoreCase(id)) {
                return r;
            }
        }
        return null;
    }

    public Role role(String id) {
        if (id == null) {
            return null;
        }
        for (Role r : roles) {
            if (r.id().equalsIgnoreCase(id) || r.name().equalsIgnoreCase(id)) {
                return r;
            }
        }
        return null;
    }

    public Rank defaultRank() {
        for (Rank r : ranks) {
            if (r.isDefault()) {
                return r;
            }
        }
        return ranks.isEmpty() ? null : ranks.getFirst();
    }
}
