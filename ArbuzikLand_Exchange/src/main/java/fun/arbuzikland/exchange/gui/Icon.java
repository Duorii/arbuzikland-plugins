package fun.arbuzikland.exchange.gui;

import org.bukkit.Material;

/**
 * Нарисованные кнопки биржи: модель из ресурсов мода и обычный предмет без мода.
 * Общие с аукционом кнопки берутся из auction/*, свои — exchange/*.
 */
public enum Icon {
    ORDER_SELL("exchange/order_sell", Material.MELON_SLICE),
    ORDER_BUY("exchange/order_buy", Material.GOLD_NUGGET),
    CREATE("exchange/create", Material.WRITABLE_BOOK),
    RATE("exchange/rate", Material.CLOCK),
    TYPE_SELL("exchange/type_sell", Material.MELON_SLICE),
    TYPE_BUY("exchange/type_buy", Material.GOLD_INGOT),
    AMOUNT("exchange/amount", Material.MELON_SLICE),
    PRICE("exchange/price", Material.GOLD_NUGGET),
    WALLET("exchange/wallet", Material.GOLD_INGOT),
    PLUS("exchange/plus", Material.LIME_STAINED_GLASS_PANE),
    MINUS("exchange/minus", Material.RED_STAINED_GLASS_PANE),
    PREV("auction/prev", Material.ARROW),
    PREV_OFF("auction/prev_off", Material.AIR),
    NEXT("auction/next", Material.ARROW),
    NEXT_OFF("auction/next_off", Material.AIR),
    SORT("auction/sort", Material.HOPPER),
    FILTER("auction/filter", Material.COMPASS),
    MY("auction/my", Material.CHEST),
    REFRESH("auction/refresh", Material.SUNFLOWER),
    INFO("auction/info", Material.BOOK),
    BACK("auction/back", Material.OAK_DOOR),
    CONFIRM("auction/confirm", Material.LIME_CONCRETE),
    CONFIRM_OFF("auction/confirm_off", Material.GRAY_CONCRETE),
    CANCEL("auction/cancel", Material.RED_CONCRETE),
    MAX("auction/max", Material.GOLD_BLOCK),
    COIN("auction/coin", Material.GOLD_NUGGET),
    EMPTY("auction/empty", Material.GLASS_BOTTLE);

    private final String model;
    private final Material fallback;

    Icon(String model, Material fallback) {
        this.model = model;
        this.fallback = fallback;
    }

    public String model() { return model; }
    public Material fallback() { return fallback; }
}
