package fun.arbuzikland.fishing.util;

import fun.arbuzikland.fishing.model.Rarity;
import fun.arbuzikland.fishing.rod.Gear;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** Все настройки config.yml, прочитанные один раз. */
public record Settings(
        VisualMode visuals,
        Map<Rarity, Long> prices,
        double trophyBonus,
        int caveDepthY,
        int biteMin,
        int biteMax,
        Fight fight,
        boolean announceLegendary,
        boolean announceEpic,
        boolean announceRecord,
        double treasureChance,
        int treasureMin,
        int treasureMax,
        double wormChance,
        double xpMultiplier,
        long skillResetCost,
        Map<Gear, Long> shop,
        Map<String, Double> dungeonChance,
        double rareGearChance,
        Tournament tournament
) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    public record Fight(boolean enabled, double startProgress, double gain, double loss, double push, double gravity,
                        double zone, int maxSeconds) {}

    public enum TournamentMode {
        TOTAL_WEIGHT("общий вес улова"), BIGGEST("самая тяжёлая рыба"), COUNT("количество рыб");

        private final String title;

        TournamentMode(String title) {
            this.title = title;
        }

        public String title() { return title; }
    }

    public record Tournament(boolean enabled, ZoneId zone, int everyHours, int offsetMinutes, int durationMinutes,
                             TournamentMode mode, int minPlayers, List<Integer> announceBefore, List<Long> prizes,
                             long participation) {}

    public static Settings load(FileConfiguration c, Logger log) {
        VisualMode visuals;
        try {
            visuals = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            visuals = VisualMode.AUTO;
        }
        Map<Rarity, Long> prices = new EnumMap<>(Rarity.class);
        long[] def = {8, 20, 60, 180, 800};
        for (Rarity r : Rarity.values()) {
            prices.put(r, Math.max(1, c.getLong("prices." + r.key(), def[r.ordinal()])));
        }
        Fight fight = new Fight(
                c.getBoolean("fight.enabled", true),
                c.getDouble("fight.start-progress", 0.30),
                c.getDouble("fight.gain", 0.014),
                c.getDouble("fight.loss", 0.010),
                c.getDouble("fight.push", 0.030),
                c.getDouble("fight.gravity", 0.0045),
                c.getDouble("fight.zone", 0.26),
                c.getInt("fight.max-seconds", 45));
        Map<Gear, Long> shop = new EnumMap<>(Gear.class);
        for (Gear g : Gear.values()) {
            shop.put(g, Math.max(0, c.getLong("shop." + g.key(), 0)));
        }
        Map<String, Double> dungeon = new LinkedHashMap<>();
        ConfigurationSection dc = c.getConfigurationSection("dungeon-loot.chance");
        if (dc != null) {
            for (String k : dc.getKeys(false)) {
                dungeon.put(k.toLowerCase(Locale.ROOT), Math.max(0, Math.min(1, dc.getDouble(k))));
            }
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(c.getString("tournament.timezone", "Europe/Warsaw"));
        } catch (RuntimeException e) {
            log.warning("tournament.timezone непонятен — беру Europe/Warsaw");
            zone = ZoneId.of("Europe/Warsaw");
        }
        TournamentMode mode;
        try {
            mode = TournamentMode.valueOf(c.getString("tournament.mode", "total_weight").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            mode = TournamentMode.TOTAL_WEIGHT;
        }
        List<Long> prizes = new ArrayList<>();
        for (Object o : c.getList("tournament.prizes", List.of(2000, 1000, 500))) {
            if (o instanceof Number n) {
                prizes.add(Math.max(0, n.longValue()));
            }
        }
        Tournament t = new Tournament(
                c.getBoolean("tournament.enabled", true), zone,
                Math.max(1, c.getInt("tournament.every-hours", 3)),
                Math.max(0, c.getInt("tournament.offset-minutes", 60)),
                Math.max(1, c.getInt("tournament.duration-minutes", 20)),
                mode,
                Math.max(1, c.getInt("tournament.min-players", 2)),
                c.getIntegerList("tournament.announce-before-minutes"),
                prizes,
                Math.max(0, c.getLong("tournament.participation", 50)));
        int biteMin = Math.max(20, c.getInt("bite.min-wait-ticks", 120));
        int biteMax = Math.max(biteMin + 1, c.getInt("bite.max-wait-ticks", 500));
        return new Settings(visuals, prices,
                c.getDouble("trophy-bonus", 0.25),
                c.getInt("cave-depth-y", 40),
                biteMin, biteMax, fight,
                c.getBoolean("announce.legendary", true),
                c.getBoolean("announce.epic", false),
                c.getBoolean("announce.record", true),
                c.getDouble("treasure.base-chance", 0.008),
                c.getInt("treasure.coins-min", 40),
                Math.max(c.getInt("treasure.coins-min", 40), c.getInt("treasure.coins-max", 260)),
                c.getDouble("worms.chance", 0.035),
                c.getDouble("levels.xp-multiplier", 1.0),
                Math.max(0, c.getLong("skills.reset-cost", 1000)),
                shop, dungeon,
                c.getDouble("dungeon-loot.rare-gear-chance", 0.25),
                t);
    }
}
