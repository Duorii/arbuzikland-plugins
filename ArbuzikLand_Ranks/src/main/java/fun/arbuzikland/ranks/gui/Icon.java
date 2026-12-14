package fun.arbuzikland.ranks.gui;

import org.bukkit.Material;

/**
 * Нарисованные кнопки: модель из ресурсов мода (assets/arbuzik/items/...) и обычный предмет без мода.
 * Часть кнопок общая с аукционом (auction/*), свои — ranks/*.
 */
public enum Icon {
    EMBLEM_SPROUT("ranks/emblem_sprout", Material.WHEAT_SEEDS),
    EMBLEM_SWORD("ranks/emblem_sword", Material.IRON_SWORD),
    EMBLEM_SHIELD("ranks/emblem_shield", Material.SHIELD),
    EMBLEM_SCROLL("ranks/emblem_scroll", Material.PAPER),
    EMBLEM_RUNE("ranks/emblem_rune", Material.AMETHYST_SHARD),
    MY_RANK("ranks/my_rank", Material.PLAYER_HEAD),
    SHOP("ranks/shop", Material.EMERALD),
    CASE("ranks/case", Material.ENDER_CHEST),
    PALETTE("ranks/palette", Material.MAGENTA_DYE),
    PALETTE_OFF("ranks/palette_off", Material.GRAY_DYE),
    GIFT("ranks/gift", Material.CHEST),
    GIFT_OFF("ranks/gift_off", Material.BARREL),
    SWATCH("ranks/swatch", Material.WHITE_DYE),
    RESET("ranks/reset", Material.WATER_BUCKET),
    INFO("auction/info", Material.BOOK),
    BACK("auction/back", Material.OAK_DOOR),
    CLOSE("auction/cancel", Material.BARRIER);

    private final String model;
    private final Material fallback;

    Icon(String model, Material fallback) {
        this.model = model;
        this.fallback = fallback;
    }

    public String model() { return model; }
    public Material fallback() { return fallback; }

    public static Icon emblem(String glyph) {
        return switch (glyph) {
            case "sword" -> EMBLEM_SWORD;
            case "shield" -> EMBLEM_SHIELD;
            case "scroll" -> EMBLEM_SCROLL;
            case "rune" -> EMBLEM_RUNE;
            default -> EMBLEM_SPROUT;
        };
    }
}
