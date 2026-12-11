package fun.arbuzikland.fishing.gui;

import org.bukkit.Material;

/** Нарисованные кнопки меню (assets/arbuzik/items/fishing/ui/*.json) и обычные предметы для игроков без мода. */
public enum Icon {
    BACK("back", Material.OAK_DOOR),
    CLOSE("close", Material.BARRIER),
    PREV("prev", Material.ARROW),
    NEXT("next", Material.ARROW),
    PREV_OFF("prev_off", Material.AIR),
    NEXT_OFF("next_off", Material.AIR),
    ROD("rod", Material.FISHING_ROD),
    SHOP("shop", Material.CHEST),
    SELL("sell", Material.GOLD_INGOT),
    SELL_ALL("sell_all", Material.GOLD_BLOCK),
    SKILLS("skills", Material.EXPERIENCE_BOTTLE),
    COLLECTION("collection", Material.BOOKSHELF),
    RECORDS("records", Material.GOLDEN_HELMET),
    TOURNAMENT("tournament", Material.BELL),
    HELP("help", Material.BOOK),
    WALLET("wallet", Material.GOLD_NUGGET),
    STATS("stats", Material.SPYGLASS),
    UNKNOWN("unknown", Material.GRAY_DYE),
    EMPTY_FLOAT("empty_float", Material.LIGHT_GRAY_STAINED_GLASS_PANE),
    EMPTY_LINE("empty_line", Material.LIGHT_GRAY_STAINED_GLASS_PANE),
    EMPTY_HOOK("empty_hook", Material.LIGHT_GRAY_STAINED_GLASS_PANE),
    EMPTY_BAIT("empty_bait", Material.LIGHT_GRAY_STAINED_GLASS_PANE),
    EMPTY_ENCHANT("empty_enchant", Material.PURPLE_STAINED_GLASS_PANE),
    ENCHANT("enchant", Material.ENCHANTED_BOOK),
    RESET("reset", Material.LAVA_BUCKET),
    PROFILE("profile", Material.PLAYER_HEAD),
    LEVEL("level", Material.EXPERIENCE_BOTTLE),
    TROPHY("trophy", Material.GOLD_BLOCK),
    TOP_LEVEL("top_level", Material.EXPERIENCE_BOTTLE),
    TOP_CAUGHT("top_caught", Material.COD_BUCKET),
    TOP_WEIGHT("top_weight", Material.ANVIL),
    TOP_WINS("top_wins", Material.BELL),
    SKILL_LUCK("skill_luck", Material.RABBIT_FOOT),
    SKILL_PATIENCE("skill_patience", Material.CLOCK),
    SKILL_STRENGTH("skill_strength", Material.IRON_INGOT),
    SKILL_GIANT("skill_giant", Material.ANVIL),
    SKILL_TRADER("skill_trader", Material.EMERALD);

    private final String model;
    private final Material fallback;

    Icon(String model, Material fallback) {
        this.model = model;
        this.fallback = fallback;
    }

    public String model() { return model; }
    public Material fallback() { return fallback; }
}
