package fun.arbuzikland.auction.util;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Настройки из config.yml, прочитанные один раз (и при /аукцион админ перезагрузить). */
public record Settings(
        long durationMillis,
        int maxLotsPerPlayer,
        long minPrice,
        long maxPrice,
        int maxAmountPerLot,
        double saleTaxPercent,
        long defaultPrice,
        VisualMode visuals,
        boolean sounds,
        Set<Material> blacklist,
        String prefix
) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    public static Settings from(FileConfiguration c) {
        Set<Material> black = EnumSet.noneOf(Material.class);
        for (String s : c.getStringList("blacklist")) {
            Material m = Material.matchMaterial(s);
            if (m != null) {
                black.add(m);
            }
        }
        VisualMode mode;
        try {
            mode = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            mode = VisualMode.AUTO;
        }
        double hours = Math.max(0.05, c.getDouble("lot-duration-hours", 48));
        return new Settings(
                (long) (hours * 3_600_000L),
                Math.max(1, c.getInt("max-lots-per-player", 12)),
                Math.max(1, c.getLong("min-price", 1)),
                Math.max(1, c.getLong("max-price", 10_000_000)),
                Math.max(1, c.getInt("max-amount-per-lot", 2304)),
                Math.max(0, Math.min(100, c.getDouble("sale-tax-percent", 0))),
                Math.max(1, c.getLong("default-price", 10)),
                mode,
                c.getBoolean("sounds", true),
                black,
                c.getString("prefix", "<#5FD08A>Аукцион <#7C6C90>» <reset>")
        );
    }
}
