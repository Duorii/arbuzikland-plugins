package fun.arbuzikland.exchange.util;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;

/** Настройки из config.yml (перечитываются /биржа админ перезагрузить). */
public record Settings(
        long durationMillis,
        int maxOrdersPerPlayer,
        int minAmount,
        int maxAmount,
        long minRate,
        long maxRate,
        double feePercent,
        VisualMode visuals,
        boolean sounds,
        String prefix
) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    public static Settings from(FileConfiguration c) {
        VisualMode mode;
        try {
            mode = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            mode = VisualMode.AUTO;
        }
        double hours = Math.max(0.05, c.getDouble("order-duration-hours", 12));
        return new Settings(
                (long) (hours * 3_600_000L),
                Math.max(1, c.getInt("max-orders-per-player", 5)),
                Math.max(1, c.getInt("min-amount", 1)),
                Math.max(1, c.getInt("max-amount", 10_000)),
                Math.max(1, c.getLong("min-rate", 1)),
                Math.max(1, c.getLong("max-rate", 1_000_000)),
                Math.max(0, Math.min(50, c.getDouble("fee-percent", 5))),
                mode,
                c.getBoolean("sounds", true),
                c.getString("prefix", "<#FFC46B>Биржа <#7C6C90>» <reset>"));
    }

    /** Комиссия с суммы сделки в монетах (округляется вниз, сгорает). */
    public long fee(long coins) {
        return (long) Math.floor(coins * feePercent / 100.0);
    }

    public String feeText() {
        return (feePercent == Math.floor(feePercent) ? String.valueOf((long) feePercent) : String.valueOf(feePercent)) + " %";
    }
}
