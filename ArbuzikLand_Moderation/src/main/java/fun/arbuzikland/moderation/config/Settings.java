package fun.arbuzikland.moderation.config;

import fun.arbuzikland.moderation.util.Durations;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;

/** Настройки из config.yml, прочитанные один раз (и при /moderation reload). */
public record Settings(
        String prefix,
        VisualMode visuals,
        boolean sounds,
        String appeal,
        boolean announcePublic,
        List<StaffRole> roles,
        Map<String, Rule> rules,
        Set<String> muteBlocked,
        int checkMinutes,
        boolean pauseAfterCode,
        String confessRule,
        long confessTerm,
        String refuseRule,
        boolean banOnQuit,
        int reopenSeconds,
        String anydeskUrl,
        Set<String> checkAllowed,
        int followDistance,
        Buyout buyout) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    /**
     * Снятие наказания за деньги (разбан/размут на сайте).
     * @param season метка сезона: «auto» — календарный месяц, иначе своя метка (меняйте после вайпа)
     */
    public record Buyout(boolean enabled, String season, int perSeason, Set<String> banRules, Set<String> muteRules) {
        public Set<String> rules(PunishType type) {
            return type == PunishType.BAN ? banRules : muteRules;
        }
    }

    public static Settings from(FileConfiguration c, Logger log) {
        VisualMode visuals;
        try {
            visuals = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            visuals = VisualMode.AUTO;
        }

        List<StaffRole> roles = new ArrayList<>();
        ConfigurationSection rs = c.getConfigurationSection("roles");
        if (rs != null) {
            for (String id : rs.getKeys(false)) {
                ConfigurationSection r = rs.getConfigurationSection(id);
                if (r == null) {
                    continue;
                }
                roles.add(new StaffRole(id, r.getString("name", id), r.getString("permission", "arbuzik.mod." + id),
                        limit(r.getString("max-ban", "0"), log, id), limit(r.getString("max-mute", "0"), log, id),
                        r.getBoolean("remove-others", false)));
            }
        }

        Map<String, Rule> rules = new LinkedHashMap<>();
        for (Map<?, ?> m : c.getMapList("rules")) {
            String id = String.valueOf(m.get("id"));
            Object typeRaw = m.get("type");
            PunishType type = "mute".equalsIgnoreCase(String.valueOf(typeRaw)) ? PunishType.MUTE : PunishType.BAN;
            List<Long> terms = new ArrayList<>();
            if (m.get("terms") instanceof List<?> list) {
                for (Object o : list) {
                    Long t = Durations.parse(String.valueOf(o));
                    if (t == null) {
                        log.warning("Пункт " + id + ": не понял срок «" + o + "» — пропускаю");
                    } else {
                        terms.add(t);
                    }
                }
            }
            if (terms.isEmpty()) {
                log.warning("Пункт " + id + ": нет сроков — пропускаю пункт");
                continue;
            }
            Object title = m.get("title");
            Object desc = m.get("description");
            Object icon = m.get("icon");
            rules.put(id, new Rule(id, title == null ? id : String.valueOf(title), desc == null ? "" : String.valueOf(desc),
                    type, List.copyOf(terms), icon == null ? "other" : String.valueOf(icon)));
        }

        Long confessTerm = Durations.parse(c.getString("check.confess-term", "14d"));
        return new Settings(
                c.getString("prefix", "<#FF5A6E>◆</#FF5A6E> <#FFF1E2>Модерация</#FFF1E2> <#B7A9C9>·</#B7A9C9> <reset>"),
                visuals,
                c.getBoolean("sounds", true),
                c.getString("appeal", ""),
                c.getBoolean("announce-public", true),
                List.copyOf(roles),
                Collections.unmodifiableMap(rules),
                lower(c.getStringList("mute.blocked-commands")),
                Math.max(1, c.getInt("check.minutes", 7)),
                c.getBoolean("check.pause-after-code", true),
                c.getString("check.confess-rule", "1.1"),
                confessTerm == null ? 14 * 86_400_000L : confessTerm,
                c.getString("check.refuse-rule", "1.5"),
                c.getBoolean("check.ban-on-quit", true),
                Math.max(3, c.getInt("check.reopen-seconds", 15)),
                c.getString("check.anydesk-url", "https://anydesk.com/ru/downloads"),
                lower(c.getStringList("check.allowed-commands")),
                Math.max(8, c.getInt("spec.follow-distance", 48)),
                new Buyout(
                        c.getBoolean("buyout.enabled", true),
                        c.getString("buyout.season", "auto"),
                        Math.max(0, c.getInt("buyout.per-season", 1)),
                        Set.copyOf(c.getStringList("buyout.ban-rules")),
                        Set.copyOf(c.getStringList("buyout.mute-rules"))));
    }

    private static long limit(String raw, Logger log, String role) {
        if (raw == null || raw.isBlank() || raw.trim().equals("0")) {
            return 0;
        }
        Long v = Durations.parse(raw);
        if (v == null) {
            log.warning("Роль " + role + ": не понял предел «" + raw + "» — считаю, что нельзя");
            return 0;
        }
        return v;
    }

    private static Set<String> lower(List<String> list) {
        Set<String> out = new TreeSet<>();
        for (String s : list) {
            out.add(s.toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
        }
        return Collections.unmodifiableSet(out);
    }

    public Rule rule(String id) {
        return id == null ? null : rules.get(id);
    }

    public List<Rule> rules(PunishType type) {
        List<Rule> out = new ArrayList<>();
        for (Rule r : rules.values()) {
            if (r.type() == type) {
                out.add(r);
            }
        }
        return out;
    }

    /** Роль отправителя; консоль — «без пределов». null — не персонал. */
    public StaffRole role(CommandSender sender) {
        if (!(sender instanceof Player)) {
            return new StaffRole("console", "Консоль", "", Durations.PERMANENT, Durations.PERMANENT, true);
        }
        for (StaffRole r : roles) {
            if (sender.hasPermission(r.permission())) {
                return r;
            }
        }
        return null;
    }

    /** Можно ли этой роли выдать такой срок. */
    public static boolean allowed(StaffRole role, PunishType type, long term) {
        if (role == null) {
            return false;
        }
        long max = role.max(type);
        if (max == 0) {
            return false;
        }
        if (max == Durations.PERMANENT) {
            return true;
        }
        return term != Durations.PERMANENT && term <= max;
    }

    public long checkMillis() {
        return checkMinutes * 60_000L;
    }
}
