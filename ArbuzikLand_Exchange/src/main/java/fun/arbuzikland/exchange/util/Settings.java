package fun.arbuzikland.exchange.util;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;

/** Настройки из config.yml, прочитанные один раз (и при /биржа админ перезагрузить). */
public record Settings(
        long durationMillis,
        int maxOrdersPerPlayer,
        double feePercent,
        long minRate,
        long maxRate,
        int maxAmount,
        VisualMode visuals,
        boolean sounds,
        String prefix) {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    public static Settings from(FileConfiguration c) {
        double hours = Math.max(0.05, c.getDouble("order-duration-hours", 12));
        VisualMode visuals;
        try {
            visuals = VisualMode.valueOf(c.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            visuals = VisualMode.AUTO;
        }
        long minRate = Math.max(1, c.getLong("min-rate", 1));
        long maxRate = Math.max(minRate, Math.min(1_000_000_000L, c.getLong("max-rate", 1_000_000)));
        // PlayerPoints хранит ломтики в int; держим запас, чтобы курс × количество не переполнялся
        int maxAmount = (int) Math.max(1, Math.min(1_000_000, c.getLong("max-amount", 10_000)));
        return new Settings(
                (long) (hours * 3_600_000L),
                Math.max(1, c.getInt("max-orders-per-player", 5)),
                Math.max(0, Math.min(100, c.getDouble("fee-percent", 5))),
                minRate,
                maxRate,
                maxAmount,
                visuals,
                c.getBoolean("sounds", true),
                c.getString("prefix", "<#FF5A6E>◆</#FF5A6E> <#FFF1E2>Биржа</#FFF1E2> <#B7A9C9>·</#B7A9C9> <reset>"));
    }

    /** Комиссия с суммы в монетах (округление до ближайшего, половина — вверх). */
    public long fee(long total) {
        if (feePercent <= 0 || total <= 0) {
            return 0;
        }
        return Math.min(total, Math.round(total * feePercent / 100.0));
    }

    public String feeText() {
        return feePercent == Math.floor(feePercent) ? Long.toString((long) feePercent) + "%" : feePercent + "%";
    }

    public long durationHours() {
        return Math.max(1, Math.round(durationMillis / 3_600_000.0));
    }
}
