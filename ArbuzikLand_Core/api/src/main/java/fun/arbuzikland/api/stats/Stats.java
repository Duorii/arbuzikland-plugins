package fun.arbuzikland.api.stats;

/**
 * Общие ключи статистики. Свой ключ — {@code "плагин.что"} латиницей, например {@code "fishing.caught"}.
 */
public final class Stats {
    private Stats() {}

    public static final String FISH_CAUGHT = "fishing.caught";
    /** Самая тяжёлая рыба, граммы (рекорд — через {@link StatsApi#max}). */
    public static final String FISH_BEST_GRAMS = "fishing.best_grams";
    public static final String FISH_EARNED = "fishing.earned";

    public static final String AUCTION_SOLD = "auction.sold";
    public static final String AUCTION_BOUGHT = "auction.bought";
    public static final String AUCTION_EARNED = "auction.earned";

    public static final String EXCHANGE_DEALS = "exchange.deals";
    public static final String EXCHANGE_SLICES = "exchange.slices";

    public static final String PVP_KILLS = "pvp.kills";
    public static final String PVP_DEATHS = "pvp.deaths";

    public static final String PLAYTIME_MIN = "core.playtime_min";
}
