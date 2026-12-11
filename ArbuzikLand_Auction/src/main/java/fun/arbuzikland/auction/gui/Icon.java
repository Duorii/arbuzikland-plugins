package fun.arbuzikland.auction.gui;

import org.bukkit.Material;

/**
 * Нарисованные кнопки. У каждой — модель из ресурсов мода (assets/arbuzik/items/auction/*.json)
 * и обычный предмет на случай, если у игрока нет мода.
 */
public enum Icon {
    PREV("prev", Material.ARROW),
    PREV_OFF("prev_off", Material.AIR),
    NEXT("next", Material.ARROW),
    NEXT_OFF("next_off", Material.AIR),
    SORT("sort", Material.HOPPER),
    FILTER("filter", Material.COMPASS),
    MY("my", Material.CHEST),
    REFRESH("refresh", Material.SUNFLOWER),
    EXPIRED("expired", Material.CLOCK),
    EXPIRED_FULL("expired_full", Material.CLOCK),
    SELL("sell", Material.EMERALD),
    INFO("info", Material.BOOK),
    WALLET("wallet", Material.GOLD_INGOT),
    BACK("back", Material.OAK_DOOR),
    CONFIRM("confirm", Material.LIME_CONCRETE),
    CONFIRM_OFF("confirm_off", Material.GRAY_CONCRETE),
    CANCEL("cancel", Material.RED_CONCRETE),
    MAX("max", Material.GOLD_BLOCK),
    COIN("coin", Material.GOLD_NUGGET),
    AMOUNT("amount", Material.BUNDLE),
    CLAIM_ALL("claim_all", Material.HOPPER_MINECART),
    EMPTY("empty", Material.GLASS_BOTTLE),
    PICK("pick", Material.ITEM_FRAME),
    PLUS("plus", Material.LIME_STAINED_GLASS_PANE),
    MINUS("minus", Material.RED_STAINED_GLASS_PANE);

    /** Числа, для которых нарисованы кнопки «+N» и «−N». */
    public static final int[] STEPS = {1, 10, 16, 64, 100, 1000};

    private final String model;
    private final Material fallback;

    Icon(String model, Material fallback) {
        this.model = model;
        this.fallback = fallback;
    }

    public String model() { return model; }
    public Material fallback() { return fallback; }
}
