package fun.arbuzikland.exchange.gui;

import org.bukkit.Material;

/**
 * Нарисованные кнопки биржи. У каждой — модель из ресурсов мода (assets/arbuzik/items/exchange/*.json)
 * и обычный предмет на случай, если у игрока нет мода.
 */
public enum Icon {
    PREV("prev", Material.ARROW),
    PREV_OFF("prev_off", Material.AIR),
    NEXT("next", Material.ARROW),
    NEXT_OFF("next_off", Material.AIR),
    SORT("sort", Material.HOPPER),
    FILTER("filter", Material.COMPASS),
    CAT_SLICES("cat_slices", Material.MELON_SLICE),
    CAT_COINS("cat_coins", Material.GOLD_NUGGET),
    MY("my", Material.CHEST),
    REFRESH("refresh", Material.SUNFLOWER),
    RATE("rate", Material.SPYGLASS),
    CREATE("create", Material.WRITABLE_BOOK),
    WALLET("wallet", Material.GOLD_INGOT),
    INFO("info", Material.BOOK),
    BACK("back", Material.OAK_DOOR),
    CONFIRM("confirm", Material.LIME_CONCRETE),
    CONFIRM_OFF("confirm_off", Material.GRAY_CONCRETE),
    CANCEL("cancel", Material.RED_CONCRETE),
    MAX("max", Material.GOLD_BLOCK),
    COIN("coin", Material.GOLD_NUGGET),
    SLICES("slices", Material.MELON_SLICE),
    ORDER_SELL("order_sell", Material.GLISTERING_MELON_SLICE),
    ORDER_BUY("order_buy", Material.GOLD_INGOT),
    ORDER_SELL_MINE("order_sell_mine", Material.GLISTERING_MELON_SLICE),
    ORDER_BUY_MINE("order_buy_mine", Material.GOLD_INGOT),
    SIDE_SELL("side_sell", Material.MELON_SLICE),
    SIDE_BUY("side_buy", Material.SUNFLOWER),
    EMPTY("empty", Material.GLASS_BOTTLE),
    PLUS("plus", Material.LIME_STAINED_GLASS_PANE),
    MINUS("minus", Material.RED_STAINED_GLASS_PANE);

    private final String model;
    private final Material fallback;

    Icon(String model, Material fallback) {
        this.model = model;
        this.fallback = fallback;
    }

    public String model() { return model; }
    public Material fallback() { return fallback; }
}
